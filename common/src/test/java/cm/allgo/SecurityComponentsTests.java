package cm.allgo;

import cm.allgo.security.*;
import cm.allgo.security.AccessPolicy.Principal;
import cm.allgo.security.AccessPolicy.Role;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Tests of security components, including independent Python hashlib PBKDF2 fixture. */
public class SecurityComponentsTests {
    interface Test { void run() throws Exception; }
    static int passed;
    static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    static void test(String name, Test body) throws Exception {
        body.run(); passed++; System.out.println("PASS " + name);
    }
    static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-11-10T12:00:00Z");
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zone) { if (!ZoneOffset.UTC.equals(zone)) throw new IllegalArgumentException(); return this; }
        public Instant instant() { return now; }
        void advance(Duration amount) { now = now.plus(amount); }
    }
    static final Principal ALICE = new Principal("alice",Role.TRAVELER,null);
    static final Principal BOB = new Principal("bob",Role.AGENCY_MANAGER,"agency-B");
    public static void main(String[] args) throws Exception {
        PasswordHasher hasher = new PasswordHasher();
        test("PBKDF2 interoperability with independent Python hashlib UTF-8 vector", () -> {
            String fixture = "pbkdf2-sha256$600000$AAECAwQFBgcICQoLDA0ODw==$PwcSV13peW5AC4DGr5SwoLKFg9gebajA1/7Kk9BtI24=";
            check(hasher.verify("ALLGO-test-é2026".toCharArray(),fixture),"independent vector mismatch");
        });
        test("salt changes each password record; correct and incorrect verification", () -> {
            char[] password = "Demo-only-passphrase-2026".toCharArray();
            try {
                String first=hasher.hash(password), second=hasher.hash(password);
                check(!first.equals(second),"salt reused");
                check(hasher.verify(password,first),"valid password rejected");
                check(!hasher.verify("Wrong-demo-passphrase".toCharArray(),first),"wrong password accepted");
                check(!first.contains("Demo-only"),"plaintext leaked");
            } finally { Arrays.fill(password,'\0'); }
        });
        test("malformed password records and injected work factor rejected", () -> {
            for(String record : new String[]{"", "plaintext", "pbkdf2-sha256$2147483647$a$b",
                "pbkdf2-sha256$600000$!!!!!!!!!!!!!!!!!!!!!!!!$!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!"})
                check(!hasher.verify("Demo-passphrase".toCharArray(),record),"invalid record accepted");
            check(!hasher.verify(null,null),"null accepted");
            for(int length:new int[]{0,11,129}) {
                try { hasher.hash(new char[length]); throw new AssertionError("password length accepted"); }
                catch(IllegalArgumentException expected) { }
            }
        });
        test("session resolves verified identity and never accepts arbitrary token", () -> {
            try(SessionStore store=new SessionStore()) {
                SessionStore.Grant grant=store.issue(ALICE);
                check(grant.getToken().length()==43,"token size");
                check(store.find(grant.getToken()).orElseThrow()==ALICE,"identity changed");
                for(String bad:new String[]{"", "invented", "A".repeat(43), "x".repeat(10000)})
                    check(store.find(bad).isEmpty(),"invalid token accepted");
                check(store.find(null).isEmpty(),"null token");
                check(!grant.toString().contains(grant.getToken()),"token in toString");
            }
        });
        test("session expires at exact boundary without sliding renewal", () -> {
            MutableClock clock=new MutableClock();
            try(SessionStore store=new SessionStore(clock,Duration.ofMinutes(30),10)) {
                SessionStore.Grant grant=store.issue(ALICE);
                clock.advance(Duration.ofMinutes(29));check(store.find(grant.getToken()).isPresent(),"early expiry");
                clock.advance(Duration.ofMinutes(1));check(store.find(grant.getToken()).isEmpty(),"expired accepted");
            }
        });
        test("logout and user-wide revocation keep other users sessions", () -> {
            try(SessionStore store=new SessionStore()) {
                String a=store.issue(ALICE).getToken(), a2=store.issue(ALICE).getToken(), b=store.issue(BOB).getToken();
                store.revoke(a);check(store.find(a).isEmpty(),"logout ignored");
                store.revokeUser("alice");check(store.find(a2).isEmpty(),"old role session still active");
                check(store.find(b).isPresent(),"other user logged out");
                store.revoke(a);store.revoke(null);
            }
        });
        test("session capacity rejects new sessions rather than evicting valid users", () -> {
            MutableClock clock=new MutableClock();
            try(SessionStore store=new SessionStore(clock,Duration.ofSeconds(1),1)) {
                String first=store.issue(ALICE).getToken();
                try {store.issue(BOB);throw new AssertionError("capacity exceeded");}
                catch(IllegalStateException expected) {check(store.find(first).isPresent(),"valid session evicted");}
                clock.advance(Duration.ofSeconds(1));
                check(store.find(store.issue(BOB).getToken()).isPresent(),"expired capacity not reclaimed");
            }
        });
        test("closed session store rejects issue and invalidates tokens", () -> {
            SessionStore store=new SessionStore();String token=store.issue(ALICE).getToken();store.close();
            check(store.find(token).isEmpty(),"closed lookup");
            try{store.issue(ALICE);throw new AssertionError("closed issue");}catch(IllegalStateException expected){}
        });
        test("concurrent session issue remains within capacity with distinct tokens", () -> {
            ExecutorService pool=Executors.newFixedThreadPool(4);
            try(SessionStore store=new SessionStore(Clock.systemUTC(),Duration.ofMinutes(1),8)) {
                Set<String> tokens=ConcurrentHashMap.newKeySet();List<Future<?>> tasks=new ArrayList<>();
                for(int i=0;i<16;i++)tasks.add(pool.submit(()->{
                    try{tokens.add(store.issue(ALICE).getToken());}catch(IllegalStateException capacity){}
                }));
                for(Future<?> task:tasks)task.get(3,TimeUnit.SECONDS);
                check(tokens.size()==8,"capacity or uniqueness");
            }finally{pool.shutdownNow();}
        });
        test("rate limit exact window and separate sources", () -> {
            AtomicLong clock=new AtomicLong();FixedWindowRateLimiter limiter=new FixedWindowRateLimiter(2,Duration.ofSeconds(1),10,clock::get);
            check(limiter.tryAcquire("sourceA")&&limiter.tryAcquire("sourceA"),"burst denied");
            check(!limiter.tryAcquire("sourceA")&&limiter.tryAcquire("sourceB"),"source quotas mixed");
            clock.set(999999999);check(!limiter.tryAcquire("sourceA"),"early refill");
            clock.set(1000000000);check(limiter.tryAcquire("sourceA"),"boundary refill failed");
        });
        test("rate keys bounded without eviction quota bypass", () -> {
            AtomicLong clock=new AtomicLong();FixedWindowRateLimiter limiter=new FixedWindowRateLimiter(1,Duration.ofSeconds(1),1,clock::get);
            check(limiter.tryAcquire("A"),"first");check(!limiter.tryAcquire("B"),"key capacity");
            check(!limiter.tryAcquire("A"),"quota reset by other key");
            check(!limiter.tryAcquire(null)&&!limiter.tryAcquire("")&&!limiter.tryAcquire("x".repeat(129)),"key validation");
            clock.set(1000000000);check(limiter.tryAcquire("B"),"expired keys not reclaimed");
        });
        test("concurrent rate requests cannot exceed quota", () -> {
            FixedWindowRateLimiter limiter=new FixedWindowRateLimiter(5,Duration.ofMinutes(1),10);
            AtomicInteger accepted=new AtomicInteger();ExecutorService pool=Executors.newFixedThreadPool(8);
            try{List<Future<?>> tasks=new ArrayList<>();
                for(int i=0;i<100;i++)tasks.add(pool.submit(()->{if(limiter.tryAcquire("same"))accepted.incrementAndGet();}));
                for(Future<?> task:tasks)task.get(3,TimeUnit.SECONDS);
                check(accepted.get()==5,"race bypass");
            }finally{pool.shutdownNow();}
        });
        test("invalid bounds rejected", () -> {
            try{new SessionStore(Clock.systemUTC(),Duration.ZERO,1);throw new AssertionError();}catch(IllegalArgumentException expected){}
            try{new FixedWindowRateLimiter(1,Duration.ZERO,1);throw new AssertionError();}catch(IllegalArgumentException expected){}
        });
        test("geographical validation rejects non-finite and out-of-range inputs", () -> {
            check(!LocationPolicy.valid(Double.NaN,11)&&!LocationPolicy.valid(3,Double.POSITIVE_INFINITY),"non-finite accepted");
            check(!LocationPolicy.valid(90.1,0)&&!LocationPolicy.valid(0,-180.1),"range accepted");
            check(LocationPolicy.valid(-90,180),"boundary rejected");
            try{LocationPolicy.distanceKm(0,0,91,0);throw new AssertionError();}catch(IllegalArgumentException expected){}
        });
        test("great-circle distance known points, identity and antipodes", () -> {
            check(LocationPolicy.distanceKm(3.83,11.51,3.83,11.51)<0.000001,"identity");
            check(Math.abs(LocationPolicy.distanceKm(0,0,0,1)-111.195)<0.01,"one degree");
            check(Math.abs(LocationPolicy.distanceKm(0,0,0,180)-20015.114)<0.01,"antipodes");
            check(Math.abs(LocationPolicy.distanceKm(3,11,4,12)-LocationPolicy.distanceKm(4,12,3,11))<0.000001,"symmetry");
        });
        final String fixture = "pbkdf2-sha256$600000$AAECAwQFBgcICQoLDA0ODw==$PwcSV13peW5AC4DGr5SwoLKFg9gebajA1/7Kk9BtI24=";
        test("login authenticates repository identity and grants authorized session", () -> {
            try(SessionStore store=new SessionStore()) {
                LoginService service=new LoginService(email -> email.equals("alice@example.com")
                    ? Optional.of(new LoginService.Account(fixture,ALICE,true)) : Optional.empty(),store);
                LoginService.Result result=service.login(" Alice@Example.com ","ALLGO-test-é2026".toCharArray(),java.net.InetAddress.getLoopbackAddress());
                check(result.getStatus()==LoginService.Status.SUCCESS,"login failed");
                String token=result.getGrant().orElseThrow().getToken();
                check(store.find(token).orElseThrow()==ALICE,"client-controlled identity");
                check(!result.toString().contains(token),"login result leaked token");
            }
        });
        test("unknown and disabled accounts return same generic credential error", () -> {
            try(SessionStore store=new SessionStore()) {
                LoginService service=new LoginService(email -> email.equals("disabled@example.com")
                    ? Optional.of(new LoginService.Account(fixture,BOB,false)) : Optional.empty(),store);
                for(String email:new String[]{"unknown@example.com","disabled@example.com"}) {
                    LoginService.Result result=service.login(email,"ALLGO-test-é2026".toCharArray(),java.net.InetAddress.getLoopbackAddress());
                    check(result.getStatus()==LoginService.Status.INVALID_CREDENTIALS&&result.getGrant().isEmpty(),"account oracle or disabled login");
                }
            }
        });
        test("login source limit blocks before repository or password hashing", () -> {
            AtomicInteger calls=new AtomicInteger();
            try(SessionStore store=new SessionStore()) {
                LoginService service=new LoginService(email->{calls.incrementAndGet();return Optional.empty();},store);
                for(int i=0;i<10;i++) service.login("alice@example.com",null,java.net.InetAddress.getLoopbackAddress());
                check(service.login("alice@example.com",null,java.net.InetAddress.getLoopbackAddress()).getStatus()==LoginService.Status.RATE_LIMITED,"source quota bypass");
                check(calls.get()==0,"invalid input queried repository");
            }
        });
        test("per-account quota and wrong password never create session", () -> {
            try(SessionStore store=new SessionStore()) {
                LoginService service=new LoginService(email->Optional.of(new LoginService.Account(fixture,ALICE,true)),store);
                for(int i=0;i<5;i++) check(service.login("alice@example.com","Wrong-demo-password".toCharArray(),java.net.InetAddress.getLoopbackAddress()).getStatus()==LoginService.Status.INVALID_CREDENTIALS,"wrong password accepted");
                check(service.login("alice@example.com","ALLGO-test-é2026".toCharArray(),java.net.InetAddress.getLoopbackAddress()).getStatus()==LoginService.Status.RATE_LIMITED,"account quota bypass");
            }
        });
        test("repository failure releases expensive-work permit", () -> {
            AtomicInteger calls=new AtomicInteger();
            try(SessionStore store=new SessionStore()) {
                LoginService service=new LoginService(email->{if(calls.incrementAndGet()<=2)throw new IllegalStateException("synthetic repository unavailable");return Optional.empty();},store);
                for(int i=0;i<2;i++)try{service.login("alice@example.com","ALLGO-test-é2026".toCharArray(),java.net.InetAddress.getLoopbackAddress());throw new AssertionError();}catch(IllegalStateException expected){}
                check(service.login("alice@example.com","ALLGO-test-é2026".toCharArray(),java.net.InetAddress.getLoopbackAddress()).getStatus()==LoginService.Status.INVALID_CREDENTIALS,"permit leaked");
            }
        });
        test("login concurrency bounds expensive work to two requests", () -> {
            CountDownLatch entered=new CountDownLatch(2), release=new CountDownLatch(1);
            ExecutorService pool=Executors.newFixedThreadPool(2);
            try(SessionStore store=new SessionStore()) {
                LoginService service=new LoginService(email->{
                    entered.countDown();
                    try{if(!release.await(3,TimeUnit.SECONDS))throw new AssertionError("repository latch expired");}
                    catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException(ex);}
                    return Optional.empty();
                },store);
                Future<?> first=pool.submit(()->service.login("a@example.com","ALLGO-test-é2026".toCharArray(),java.net.InetAddress.getLoopbackAddress()));
                Future<?> second=pool.submit(()->service.login("b@example.com","ALLGO-test-é2026".toCharArray(),java.net.InetAddress.getLoopbackAddress()));
                try {
                    check(entered.await(2,TimeUnit.SECONDS),"workers not active");
                    check(service.login("c@example.com","ALLGO-test-é2026".toCharArray(),java.net.InetAddress.getLoopbackAddress()).getStatus()==LoginService.Status.TEMPORARILY_UNAVAILABLE,"work concurrency unbounded");
                }finally{release.countDown();}
                first.get(3,TimeUnit.SECONDS);second.get(3,TimeUnit.SECONDS);
            }finally{release.countDown();pool.shutdownNow();}
        });
        System.out.println("ALL PASS: "+passed+" security component scenarios");
    }
}
