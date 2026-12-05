package cm.allgo.dtls;

import java.io.*;
import java.math.BigInteger;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.*;
import org.bouncycastle.cert.jcajce.*;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

/** Real DTLS over UDP, generated ephemeral lab certificates, no committed private keys. */
public class DtlsIntegrationTests {
    interface Test {void run() throws Exception;}
    interface Handler {void handle(DtlsChannels.Channel channel) throws Exception;}
    static int passed;
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void test(String name,Test body)throws Exception{body.run();passed++;System.out.println("PASS "+name);}
    static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
    static final class Identity {
        final KeyPair key;final X509Certificate certificate;
        Identity(KeyPair key,X509Certificate certificate){this.key=key;this.certificate=certificate;}
    }
    static Identity issue(Identity issuer,String name,boolean ca,String dns,int validity,boolean serverAuth)throws Exception{
        KeyPairGenerator generator=KeyPairGenerator.getInstance("EC");generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair key=generator.generateKeyPair();
        X500Name subject=new X500Name("CN="+name);
        X500Name issuerName=issuer==null?subject:new X500Name(issuer.certificate.getSubjectX500Principal().getName());
        Instant now=Instant.now();
        Date start=Date.from(now.plusSeconds(validity<0?-172800:validity>0?86400:-60));
        Date end=Date.from(now.plusSeconds(validity<0?-86400:validity>0?172800:3600));
        JcaX509v3CertificateBuilder builder=new JcaX509v3CertificateBuilder(issuerName,
            new BigInteger(120,new SecureRandom()).add(BigInteger.ONE),start,end,subject,key.getPublic());
        builder.addExtension(org.bouncycastle.asn1.x509.Extension.basicConstraints,true,new BasicConstraints(ca));
        builder.addExtension(org.bouncycastle.asn1.x509.Extension.keyUsage,true,new KeyUsage(ca?KeyUsage.keyCertSign|KeyUsage.cRLSign:KeyUsage.digitalSignature));
        if(!ca){
            builder.addExtension(org.bouncycastle.asn1.x509.Extension.subjectAlternativeName,false,
                new GeneralNames(new GeneralName(GeneralName.dNSName,dns)));
            if(serverAuth)builder.addExtension(org.bouncycastle.asn1.x509.Extension.extendedKeyUsage,false,new ExtendedKeyUsage(KeyPurposeId.id_kp_serverAuth));
        }
        X509Certificate cert=new JcaX509CertificateConverter().getCertificate(builder.build(
            new JcaContentSignerBuilder("SHA256withECDSA").build(issuer==null?key.getPrivate():issuer.key.getPrivate())));
        return new Identity(key,cert);
    }
    static final class Server implements AutoCloseable {
        final DatagramSocket socket=new DatagramSocket(0,InetAddress.getLoopbackAddress());
        final ExecutorService executor=Executors.newSingleThreadExecutor();
        final Future<?> result;
        Server(Identity identity,Handler handler)throws Exception{
            result=executor.submit(()->{
                try(DtlsChannels.Channel channel=DtlsChannels.acceptOnce(socket,identity.certificate,identity.key.getPrivate())){
                    handler.handle(channel);
                }catch(Exception failure){throw new CompletionException(failure);}
            });
        }
        InetSocketAddress address(){return new InetSocketAddress(InetAddress.getLoopbackAddress(),socket.getLocalPort());}
        void success()throws Exception{result.get(8,TimeUnit.SECONDS);}
        public void close(){socket.close();result.cancel(true);executor.shutdownNow();}
    }
    static final class Proxy implements AutoCloseable {
        final DatagramSocket socket=new DatagramSocket(0,InetAddress.getLoopbackAddress());
        final Thread thread;
        final List<byte[]> capture=Collections.synchronizedList(new ArrayList<>());
        final AtomicReference<Throwable> failure=new AtomicReference<>();
        final AtomicBoolean alter=new AtomicBoolean(), replay=new AtomicBoolean();
        final AtomicInteger replayCount=new AtomicInteger(),alterCount=new AtomicInteger();
        Proxy(InetSocketAddress server)throws Exception{
            thread=new Thread(()->{
                SocketAddress client=null;
                try{
                    while(!socket.isClosed()){
                        DatagramPacket p=new DatagramPacket(new byte[2048],2048);socket.receive(p);
                        byte[] data=Arrays.copyOf(p.getData(),p.getLength());capture.add(data.clone());
                        if(p.getSocketAddress().equals(server)){
                            if(client!=null)socket.send(new DatagramPacket(data,data.length,client));
                        }else{
                            client=p.getSocketAddress();boolean application=data.length>13&&data[0]==23;
                            if(application&&alter.compareAndSet(true,false)){data[data.length-1]^=1;alterCount.incrementAndGet();}
                            socket.send(new DatagramPacket(data,data.length,server));
                            if(application&&replay.compareAndSet(true,false)){
                                socket.send(new DatagramPacket(data,data.length,server));replayCount.incrementAndGet();
                            }
                        }
                    }
                }catch(SocketException ex){if(!socket.isClosed())failure.set(ex);}
                catch(Throwable ex){failure.set(ex);}
            },"dtls-test-proxy");thread.setDaemon(true);thread.start();
        }
        InetSocketAddress address(){return new InetSocketAddress(InetAddress.getLoopbackAddress(),socket.getLocalPort());}
        public void close(){socket.close();try{thread.join(2000);}catch(InterruptedException ex){Thread.currentThread().interrupt();}
            if(failure.get()!=null)throw new AssertionError(failure.get());}
    }
    static DtlsChannels.Channel connect(InetSocketAddress address,Identity trusted,String dns)throws Exception{
        return DtlsChannels.connect(new DatagramSocket(),address,new ServerCertificateVerifier(trusted.certificate,dns));
    }
    static void reject(Identity serverIdentity,Identity trusted,String dns)throws Exception{
        AtomicBoolean application=new AtomicBoolean();
        try(Server server=new Server(serverIdentity,c->application.set(true))){
            DatagramSocket socket=new DatagramSocket();
            try(DtlsChannels.Channel ignored=DtlsChannels.connect(socket,server.address(),new ServerCertificateVerifier(trusted.certificate,dns))){
                throw new AssertionError("untrusted handshake accepted");
            }catch(IOException expected){check(socket.isClosed(),"failed handshake leaked socket");}
            check(!application.get(),"application handler reached after invalid certificate");
        }
    }
    public static void main(String[] args)throws Exception{
        Identity ca=issue(null,"ALLGO Test CA",true,null,0,false);
        Identity valid=issue(ca,"ALLGO Server",false,"allgo.test",0,true);
        test("DTLS encrypted exchange with valid CA and DNS",()->{
            byte[] secret=bytes("ALLGO-demo-password-token-unique-2026");
            try(Server server=new Server(valid,c->{check(Arrays.equals(c.receive(2000),secret),"wrong plaintext after decrypt");c.send(bytes("PONG"));});
                Proxy proxy=new Proxy(server.address());DtlsChannels.Channel client=connect(proxy.address(),ca,"allgo.test")){
                client.send(secret);check(Arrays.equals(client.receive(2000),bytes("PONG")),"response");server.success();
                check(proxy.capture.stream().anyMatch(p->p.length>13&&p[0]==23),"no application record observed");
                check(proxy.capture.stream().anyMatch(p->p.length>13&&p[0]==22&&p[13]==3),"HelloVerifyRequest cookie not exercised");
                check(proxy.capture.stream().noneMatch(p->new String(p,StandardCharsets.ISO_8859_1).contains("ALLGO-demo-password")),"plaintext visible on wire");
            }
        });
        test("wrong trusted CA rejected",()->{
            Identity other=issue(null,"Untrusted CA",true,null,0,false);reject(valid,other,"allgo.test");
        });
        test("wrong server DNS rejected",()->reject(valid,ca,"other.test"));
        test("expired server certificate rejected",()->reject(issue(ca,"Expired",false,"allgo.test",-1,true),ca,"allgo.test"));
        test("not-yet-valid server certificate rejected",()->reject(issue(ca,"Future",false,"allgo.test",1,true),ca,"allgo.test"));
        test("missing serverAuth usage rejected",()->reject(issue(ca,"No EKU",false,"allgo.test",0,false),ca,"allgo.test"));
        test("tampered application record cannot deliver modified plaintext",()->{
            try(Server server=new Server(valid,c->{
                byte[] actual=c.receive(2000);check(Arrays.equals(actual,bytes("GOOD")),"tampered plaintext delivered");c.send(bytes("OK"));
            });Proxy proxy=new Proxy(server.address());DtlsChannels.Channel client=connect(proxy.address(),ca,"allgo.test")){
                proxy.alter.set(true);client.send(bytes("BAD"));client.send(bytes("GOOD"));
                check(Arrays.equals(client.receive(2000),bytes("OK")),"valid record after tamper lost");
                server.success();check(proxy.alterCount.get()==1,"tamper not exercised");
            }
        });
        test("replayed encrypted record delivered only once",()->{
            try(Server server=new Server(valid,c->{
                check(Arrays.equals(c.receive(2000),bytes("ONCE")),"first record");
                check(c.receive(300)==null,"duplicate record delivered");c.send(bytes("OK"));
            });Proxy proxy=new Proxy(server.address());DtlsChannels.Channel client=connect(proxy.address(),ca,"allgo.test")){
                proxy.replay.set(true);client.send(bytes("ONCE"));check(Arrays.equals(client.receive(2000),bytes("OK")),"response");
                server.success();check(proxy.replayCount.get()==1,"replay not exercised");
            }
        });
        test("application byte limit enforced, 1200-byte boundary accepted",()->{
            try(Server server=new Server(valid,c->{check(c.receive(2000).length==1200,"boundary");c.send(bytes("OK"));});
                DtlsChannels.Channel client=connect(server.address(),ca,"allgo.test")){
                for(int size:new int[]{0,1201})try{client.send(new byte[size]);throw new AssertionError("bad size accepted");}catch(IllegalArgumentException expected){}
                client.send(new byte[1200]);check(Arrays.equals(client.receive(2000),bytes("OK")),"boundary response");server.success();
            }
        });
        test("correlation and retry work through DTLS with stable application bytes",()->{
            UUID id=UUID.randomUUID();byte[] request=bytes("PING "+id);
            try(Server server=new Server(valid,c->{
                byte[] first=c.receive(2000);byte[] second=c.receive(2000);
                check(Arrays.equals(first,request)&&Arrays.equals(first,second),"retry changed bytes");
                c.send(bytes("WRONG"));c.send(bytes("PONG "+id));
            });DtlsChannels.Channel client=connect(server.address(),ca,"allgo.test")){
                byte[] result=client.exchange(id,request,(expected,r)->Arrays.equals(r,bytes("PONG "+expected)));
                check(Arrays.equals(result,bytes("PONG "+id)),"correlation");server.success();
            }
        });
        test("plain UDP rejected, no handshake and no fallback",()->{
            AtomicBoolean application=new AtomicBoolean();
            try(Server server=new Server(valid,c->application.set(true));DatagramSocket plain=new DatagramSocket()){
                byte[] message=bytes("LOGIN demo@example.com demo-only");plain.send(new DatagramPacket(message,message.length,server.address()));
                try{server.success();throw new AssertionError("plaintext accepted");}
                catch(ExecutionException expected){check(!application.get(),"plain UDP reached application");}
            }
        });
        test("close cancels a pending encrypted receive",()->{
            ExecutorService worker=Executors.newSingleThreadExecutor();
            try(Server server=new Server(valid,c->{c.receive(3000);});DtlsChannels.Channel client=connect(server.address(),ca,"allgo.test")){
                CountDownLatch started=new CountDownLatch(1);
                Future<?> read=worker.submit(()->{started.countDown();try{client.receive(10000);}catch(IOException expected){}});
                check(started.await(2,TimeUnit.SECONDS),"receive did not start");client.close();read.get(2,TimeUnit.SECONDS);
            }finally{worker.shutdownNow();}
        });
        System.out.println("ALL PASS: "+passed+" DTLS scenarios");
    }
}
