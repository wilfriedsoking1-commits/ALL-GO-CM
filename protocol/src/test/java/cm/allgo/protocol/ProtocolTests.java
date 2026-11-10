package cm.allgo.protocol;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import cm.allgo.protocol.JsonProtocol.*;

public class ProtocolTests {
    interface Test{void run()throws Exception;}static int passed;
    static final UUID ID=UUID.fromString("838ef290-9312-4f61-8fd6-bd3f0f4e26ef");
    static final String TOKEN="A".repeat(43);
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static byte[] bytes(String text){return text.getBytes(StandardCharsets.UTF_8);}
    static void test(String name,Test body)throws Exception{body.run();passed++;System.out.println("PASS "+name);}
    static String envelope(String action,String payload){return "{\"v\":1,\"requestId\":\""+ID+"\",\"action\":\""+action+"\",\"sessionToken\":\""+TOKEN+"\",\"payload\":"+payload+"}";}
    static void reject(String input)throws Exception{try{JsonProtocol.decodeRequest(bytes(input));throw new AssertionError("accepted invalid input");}catch(ProtocolException expected){check(!expected.getMessage().contains(TOKEN),"input leaked");}}
    public static void main(String[] args)throws Exception{
        test("request roundtrip with Unicode",()->{
            byte[] encoded=JsonProtocol.request(ID,Action.SEARCH_OFFERS,null,Map.of("mode","BUS","origin","Yaoundé","destination","Douala","date","2026-12-10","limit",5));
            Request r=JsonProtocol.decodeRequest(encoded);check(r.getId().equals(ID)&&r.getPayload().get("origin").equals("Yaoundé"),"roundtrip");
        });
        test("duplicate envelope field rejected",()->reject(envelope("PING","{}").replace("\"v\":1","\"v\":1,\"v\":1")));
        test("duplicate payload field rejected",()->reject(envelope("LOGIN","{\"email\":\"a@example.com\",\"email\":\"b@example.com\",\"password\":\"demo\"}")));
        test("unknown envelope and action rejected",()->{
            reject(envelope("PING","{}").replace("\"v\":1","\"role\":\"PLATFORM_ADMIN\",\"v\":1"));reject(envelope("NOT_AN_ACTION","{}"));
        });
        test("version integer one required",()->{reject(envelope("PING","{}").replace("\"v\":1","\"v\":2"));reject(envelope("PING","{}").replace("\"v\":1","\"v\":1.0"));});
        test("canonical UUID required",()->reject(envelope("PING","{}").replace(ID.toString(),"1-1-1-1-1")));
        test("trailing document, comments and non-JSON syntax rejected",()->{
            reject(envelope("PING","{}")+" {}");reject("/*comment*/"+envelope("PING","{}"));reject(envelope("PING","{} ").replace("\"PING\"","'PING'"));
        });
        test("UTF-8 invalid byte sequence rejected",()->{
            byte[] encoded=bytes(envelope("LOGIN","{\"email\":\"a@example.com\",\"password\":\"xy\"}"));
            int at=new String(encoded,StandardCharsets.UTF_8).indexOf("xy");encoded[at]=(byte)0xc3;encoded[at+1]=(byte)0x28;
            try{JsonProtocol.decodeRequest(encoded);throw new AssertionError("bad UTF8 accepted");}catch(ProtocolException expected){}
        });
        test("size, nesting and strings bounded",()->{
            reject(" ".repeat(1201));reject(envelope("LOGIN","{\"email\":\"a@example.com\",\"password\":\""+"x".repeat(513)+"\"}"));
            String nested="{\"v\":1,\"requestId\":\""+ID+"\",\"ok\":true,\"data\":{"+"\"x\":{".repeat(10)+"\"x\":1"+"}".repeat(11)+"}";
            try{JsonProtocol.decodeResponse(bytes(nested));throw new AssertionError("deep accepted");}catch(ProtocolException expected){}
        });
        test("private actions require token but parsing never grants authority",()->{
            reject(envelope("GET_BOOKING_RECEIPT","{\"bookingId\":\"b1\"}").replace(TOKEN,"bad"));
            reject(envelope("LIST_MY_BOOKINGS","{}").replace("\""+TOKEN+"\"","null"));
            check(JsonProtocol.decodeRequest(bytes(envelope("ADMIN_LIST_BOOKINGS","{}"))).getAction()==Action.ADMIN_LIST_BOOKINGS,"syntax");
        });
        test("role injection and extra payload rejected",()->reject(envelope("REGISTER","{\"email\":\"a@example.com\",\"password\":\"Demo-password-2026\",\"displayName\":\"A\",\"role\":\"PLATFORM_ADMIN\"}")));
        test("required fields and scalar types checked",()->{
            reject(envelope("LOGIN","{\"email\":\"a@example.com\"}"));reject(envelope("LOGIN","{\"email\":\"a@example.com\",\"password\":123}"));reject(envelope("PING","[]"));
        });
        test("search date, mode and pagination checked",()->{
            String valid=envelope("SEARCH_OFFERS","{\"mode\":\"BUS\",\"origin\":\"Yaoundé\",\"destination\":\"Douala\",\"date\":\"2026-12-10\",\"limit\":5}");
            reject(valid.replace("2026-12-10","2026-02-30"));reject(valid.replace("BUS","BOAT"));reject(valid.replace("\"limit\":5","\"limit\":0"));reject(valid.replace("\"limit\":5","\"limit\":1.5"));
        });
        test("coordinates finite paired and ranged",()->{
            JsonProtocol.decodeRequest(bytes(envelope("SEARCH_AGENCIES","{\"service\":\"BUS\",\"lat\":3.83,\"lon\":11.51}")));
            reject(envelope("SEARCH_AGENCIES","{\"service\":\"BUS\",\"lat\":3.83}"));reject(envelope("SEARCH_AGENCIES","{\"service\":\"BUS\",\"lat\":91,\"lon\":11}"));reject(envelope("SEARCH_AGENCIES","{\"service\":\"BUS\",\"lat\":1e999,\"lon\":11}"));
        });
        test("money capacity and timestamps checked",()->{
            String offer=envelope("ADMIN_CREATE_OFFER","{\"agencyId\":\"a1\",\"mode\":\"BUS\",\"operator\":\"Demo\",\"origin\":\"Yaoundé\",\"destination\":\"Douala\",\"departureAt\":\"2026-12-10T07:30:00Z\",\"priceXaf\":6000,\"capacity\":20}");
            JsonProtocol.decodeRequest(bytes(offer));reject(offer.replace("6000","-1"));reject(offer.replace("\"capacity\":20","\"capacity\":0"));reject(offer.replace("2026-12-10T07:30:00Z","2026-12-10 07:30"));
        });
        test("error replies correlated without treating them as network loss",()->{
            byte[] error=JsonProtocol.error(ID,ErrorCode.FORBIDDEN,"Accès refusé");
            check(JsonProtocol.matches(ID,error),"valid error ignored");check(!JsonProtocol.decodeResponse(error).isOk(),"error marked success");
            check(!JsonProtocol.matches(UUID.randomUUID(),error),"wrong response accepted");
        });
        test("response shape rejects data and error together or invalid code",()->{
            String invalid="{\"v\":1,\"requestId\":\""+ID+"\",\"ok\":true,\"data\":{},\"error\":{}}";
            check(!JsonProtocol.matches(ID,bytes(invalid)),"ambiguous reply accepted");
            String error=new String(JsonProtocol.error(ID,ErrorCode.FORBIDDEN,"Refus"),StandardCharsets.UTF_8).replace("FORBIDDEN","MADE_UP");check(!JsonProtocol.matches(ID,bytes(error)),"unknown error accepted");
        });
        test("encoding rejects overlarge response",()->{
            try{JsonProtocol.success(ID,Map.of("items",List.of("x".repeat(500),"y".repeat(500),"z".repeat(500))));throw new AssertionError("oversized reply encoded");}catch(ProtocolException expected){}
        });
        test("parsed payload immutable and toString redacted",()->{
            Request request=JsonProtocol.decodeRequest(bytes(envelope("LOGIN","{\"email\":\"a@example.com\",\"password\":\"Secret-demo-only\"}")));
            try{request.getPayload().put("role","ADMIN");throw new AssertionError("mutable payload");}catch(UnsupportedOperationException expected){}
            check(!request.toString().contains("Secret-demo-only")&&!request.toString().contains(TOKEN),"log disclosure");
        });
        test("agency manager assignment has exact resource fields",()->{
            JsonProtocol.decodeRequest(bytes(envelope("ADMIN_ASSIGN_MANAGER","{\"userId\":\"user-1\",\"agencyId\":\"agency-1\"}")));
            reject(envelope("ADMIN_ASSIGN_MANAGER","{\"userId\":\"user-1\",\"agencyId\":\"agency-1\",\"role\":\"ADMIN\"}"));
        });
        System.out.println("ALL PASS: "+passed+" JSON protocol scenarios");
    }
}
