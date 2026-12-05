package cm.allgo.protocol;
import com.fasterxml.jackson.core.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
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
    // Realistic search row: the twelve fields of the v2 contract, one row per departure/tariff pair.
    static Map<String,Object> row(String departureId,int tariffIndex,boolean longValues){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("departureId",departureId);
        m.put("tarifId","7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a7"+tariffIndex);
        m.put("agencyId","b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51");
        m.put("agencyName",longValues?"Agence de voyages interurbains Express du Cameroun Douala Bonaberi _DEMO":"Agence Voyages Express Douala");
        m.put("operator",longValues?"Transport interurbain Express du Cameroun SARL _DEMO _DEMO _DEMO":"Transport Express du Cameroun");
        m.put("service","BUS");
        m.put("origin",longValues?"Yaounde-Etoa-Mefou-Assi-Ekounou-Yaounde-Centre-Totalite-Ville":"Yaoundé");
        m.put("destination",longValues?"Douala-Bonaberi-Njombe-Akwa-Bassa-Bepanda-Totalite-Ville":"Douala");
        m.put("departureAt","2026-12-10T07:30:00Z");
        m.put("priceXaf",6000+tariffIndex);
        m.put("remainingSeats",20);
        m.put("category","STANDARD");
        return m;
    }
    static Map<String,Object> page(List<Object> items,String cursor){
        Map<String,Object> data=new LinkedHashMap<>();data.put("items",items);data.put("nextCursor",cursor);return data;
    }
    static Map<String,Object> page(int count,boolean longValues,String cursor){
        List<Object> items=new ArrayList<>();
        for(int i=0;i<count;i++)items.add(row("d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d3"+i,i,longValues));
        return page(items,cursor);
    }
    static List<Object> rows(String departureId,int tariffs,boolean longValues){
        List<Object> items=new ArrayList<>();
        for(int i=0;i<tariffs;i++)items.add(row(departureId,i,longValues));
        return items;
    }
    static Map<String,Object> tariffGroup(String departureId,int tariffs,boolean longValues){
        return page(rows(departureId,tariffs,longValues),null);
    }
    static int replySize(Map<String,Object> data)throws Exception{return JsonProtocol.success(ID,data).length;}
    static void tooLarge(Map<String,Object> data)throws Exception{
        try{JsonProtocol.success(ID,data);throw new AssertionError("oversized reply encoded");}
        catch(ProtocolException expected){check(expected.getCode()==ErrorCode.RESPONSE_TOO_LARGE,"wrong code "+expected.getCode());}
    }
    static String publicEnvelope(String action,String payload){return "{\"v\":1,\"requestId\":\""+ID+"\",\"action\":\""+action+"\",\"payload\":"+payload+"}";}
    static ProtocolException failure(String input)throws Exception{
        try{JsonProtocol.decodeRequest(bytes(input));}catch(ProtocolException expected){return expected;}
        throw new AssertionError("accepted invalid input");
    }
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
        test("search trajets accepts the public payload without limit",()->{
            JsonProtocol.decodeRequest(bytes(publicEnvelope("SEARCH_TRAJETS","{\"originCity\":\"Yaoundé\",\"destCity\":\"Douala\"}")));
            JsonProtocol.decodeRequest(bytes(publicEnvelope("SEARCH_TRAJETS","{\"originCity\":\"Yaoundé\",\"destCity\":\"Douala\",\"date\":\"2026-12-10\",\"cursor\":null,\"limit\":10}")));
            check(!JsonProtocol.requiresSession(Action.SEARCH_TRAJETS),"SEARCH_TRAJETS must stay public");
        });
        test("search trajets rejects offer fields and undeclared keys",()->{
            reject(publicEnvelope("SEARCH_TRAJETS","{\"originCity\":\"Yaoundé\",\"destCity\":\"Douala\",\"mode\":\"BUS\"}"));
            reject(publicEnvelope("SEARCH_TRAJETS","{\"origin\":\"Yaoundé\",\"destination\":\"Douala\"}"));
            reject(publicEnvelope("SEARCH_TRAJETS","{\"originCity\":\"Yaoundé\"}"));
            reject(publicEnvelope("SEARCH_TRAJETS","{\"originCity\":\"Yaoundé\",\"destCity\":\"Douala\",\"limit\":11}"));
        });
        test("search departs is public and scoped to one agency",()->{
            JsonProtocol.decodeRequest(bytes(publicEnvelope("SEARCH_DEPARTS","{\"agencyId\":\"agency-1\",\"date\":\"2026-12-10\",\"limit\":5}")));
            check(!JsonProtocol.requiresSession(Action.SEARCH_DEPARTS),"SEARCH_DEPARTS must stay public");
            reject(publicEnvelope("SEARCH_DEPARTS","{}"));
            reject(publicEnvelope("SEARCH_DEPARTS","{\"agencyId\":\"-bad\"}"));
        });
        test("list departs is private while search departs is public",()->{
            check(JsonProtocol.requiresSession(Action.LIST_DEPARTS),"LIST_DEPARTS must require a session");
            check(!JsonProtocol.requiresSession(Action.SEARCH_DEPARTS),"SEARCH_DEPARTS must stay public");
            ProtocolException anonymous=failure(publicEnvelope("LIST_DEPARTS","{\"agencyId\":\"agency-1\"}"));
            check(anonymous.getCode()==ErrorCode.UNAUTHENTICATED,"wrong code "+anonymous.getCode());
            check(!anonymous.getMessage().contains("agency-1"),"payload leaked in error");
            JsonProtocol.decodeRequest(bytes(envelope("LIST_DEPARTS","{\"agencyId\":\"agency-1\",\"cursor\":null,\"limit\":10}")));
        });
        test("get depart requires exactly one departure identifier",()->{
            check(!JsonProtocol.requiresSession(Action.GET_DEPART),"GET_DEPART must stay public");
            JsonProtocol.decodeRequest(bytes(publicEnvelope("GET_DEPART","{\"departureId\":\"d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31\"}")));
            reject(publicEnvelope("GET_DEPART","{}"));
            reject(publicEnvelope("GET_DEPART","{\"departureId\":\"\"}"));
            reject(publicEnvelope("GET_DEPART","{\"departureId\":\"dep 1\"}"));
            reject(publicEnvelope("GET_DEPART","{\"departureId\":\"dep-1\",\"agencyId\":\"agency-1\"}"));
        });
        test("admin create depart accepts an exact date and clock",()->{
            String valid=envelope("ADMIN_CREATE_DEPART","{\"agencyId\":\"agency-1\",\"trajetId\":\"trajet-1\",\"service\":\"BUS\",\"date\":\"2026-12-10\",\"time\":\"07:30:00\",\"capacity\":70}");
            JsonProtocol.decodeRequest(bytes(valid));
            reject(valid.replace("07:30:00","7:30:00"));reject(valid.replace("07:30:00","07:30"));
            reject(valid.replace("07:30:00","07:30:00.5"));reject(valid.replace("07:30:00","07:30:60"));
            reject(valid.replace("07:30:00","24:00:00"));reject(valid.replace("07:30:00","07:60:00"));
            reject(valid.replace("07:30:00","073000"));reject(valid.replace("07:30:00","07:30:00Z"));
            reject(valid.replace("2026-12-10","2026-02-30"));reject(valid.replace("\"capacity\":70","\"capacity\":0"));
            reject(valid.replace("\"service\":\"BUS\"","\"service\":\"BOAT\""));reject(valid.replace("\"trajetId\":\"trajet-1\",",""));
        });
        test("admin update depart needs one real change",()->{
            reject(envelope("ADMIN_UPDATE_DEPART","{\"departureId\":\"dep-1\"}"));
            JsonProtocol.decodeRequest(bytes(envelope("ADMIN_UPDATE_DEPART","{\"departureId\":\"dep-1\",\"time\":\"18:45:00\"}")));
            JsonProtocol.decodeRequest(bytes(envelope("ADMIN_UPDATE_DEPART","{\"departureId\":\"dep-1\",\"date\":\"2027-01-05\",\"capacity\":90}")));
            reject(envelope("ADMIN_UPDATE_DEPART","{\"departureId\":\"dep-1\",\"service\":\"BUS\"}"));
            reject(envelope("ADMIN_UPDATE_DEPART","{\"departureId\":\"dep-1\",\"time\":\"18:45\"}"));
        });
        test("create booking v2 requires departure and tariff",()->{
            JsonProtocol.decodeRequest(bytes(envelope("CREATE_BOOKING","{\"departureId\":\"dep-1\",\"tarifId\":\"tarif-1\"}")));
            reject(envelope("CREATE_BOOKING","{\"offerId\":\"offer-1\"}"));
            reject(envelope("CREATE_BOOKING","{\"departureId\":\"dep-1\"}"));
            reject(envelope("CREATE_BOOKING","{\"tarifId\":\"tarif-1\"}"));
            reject(envelope("CREATE_BOOKING","{\"departureId\":\"dep-1\",\"tarifId\":\"tarif-1\",\"priceXaf\":6000}"));
        });
        test("request id authority stays in the envelope",()->{
            String payload="{\"departureId\":\"dep-1\",\"tarifId\":\"tarif-1\",\"requestId\":\""+ID+"\"}";
            reject(envelope("CREATE_BOOKING",payload));
            reject("{\"v\":1,\"action\":\"CREATE_BOOKING\",\"sessionToken\":\""+TOKEN+"\",\"payload\":{\"departureId\":\"dep-1\",\"tarifId\":\"tarif-1\"}}");
            Request request=JsonProtocol.decodeRequest(bytes(envelope("CREATE_BOOKING","{\"departureId\":\"dep-1\",\"tarifId\":\"tarif-1\"}")));
            check(request.getId().equals(ID)&&!request.getPayload().containsKey("requestId"),"envelope id only");
        });
        test("booking payload refuses a client price or departure time",()->{
            reject(envelope("CREATE_BOOKING","{\"departureId\":\"dep-1\",\"tarifId\":\"tarif-1\",\"priceXaf\":1000}"));
            reject(envelope("CREATE_BOOKING","{\"departureId\":\"dep-1\",\"tarifId\":\"tarif-1\",\"departureAt\":\"2026-12-10T07:30:00Z\"}"));
        });
        test("departure tariff and trajet identifiers are bounded",()->{
            JsonProtocol.decodeRequest(bytes(publicEnvelope("GET_DEPART","{\"departureId\":\""+"a".repeat(64)+"\"}")));
            reject(publicEnvelope("GET_DEPART","{\"departureId\":\""+"a".repeat(65)+"\"}"));
            reject(envelope("CREATE_BOOKING","{\"departureId\":\"dep-1\",\"tarifId\":\"_bad\"}"));
            reject(envelope("ADMIN_CREATE_DEPART","{\"agencyId\":\"agency-1\",\"trajetId\":\"a b\",\"service\":\"BUS\",\"date\":\"2026-12-10\",\"time\":\"07:30:00\",\"capacity\":70}"));
        });
        test("new payloads reject undeclared keys",()->{
            reject(envelope("ADMIN_UPDATE_DEPART","{\"departureId\":\"dep-1\",\"agencyId\":\"agency-1\"}"));
            reject(envelope("LIST_DEPARTS","{\"agencyId\":\"agency-1\",\"status\":\"OPEN\"}"));
            reject(envelope("SEARCH_DEPARTS","{\"agencyId\":\"agency-1\",\"originCity\":\"Yaoundé\"}"));
            reject(envelope("ADMIN_CREATE_DEPART","{\"agencyId\":\"agency-1\",\"trajetId\":\"t1\",\"service\":\"BUS\",\"date\":\"2026-12-10\",\"time\":\"07:30:00\",\"capacity\":70,\"placesDispo\":70}"));
        });
        test("ten full search rows can never fit one reply",()->tooLarge(page(10,false,null)));
        test("two full search rows fit and a third does not",()->{
            int two=replySize(page(2,false,null));check(two>800&&two<=1200,"two rows measured "+two);
            tooLarge(page(3,false,null));
        });
        test("long values shrink a page to one row",()->{
            check(replySize(page(1,true,null))<=1200,"one long row must fit");
            tooLarge(page(2,true,null));
        });
        test("a cursor of eighty characters is counted in the budget",()->{
            String cursor="A".repeat(80);
            check(cursor.length()==80,"cursor fixture length");
            check(replySize(page(2,false,cursor))<=1200,"two rows with a full cursor fit");
            tooLarge(page(3,false,cursor));
        });
        test("get depart keeps four tariffs in one reply",()->{
            List<Object> tariffs=new ArrayList<>();String[] categories={"STANDARD","VIP","AFFAIRE","TOURISTE"};
            for(int i=0;i<categories.length;i++){
                Map<String,Object> tariff=new LinkedHashMap<>();tariff.put("tarifId","tarif-"+i);tariff.put("category",categories[i]);
                tariff.put("priceXaf",6000+i*5000);tariff.put("remainingSeats",20);tariffs.add(tariff);
            }
            Map<String,Object> departure=new LinkedHashMap<>(row("dep-1",0,false));
            departure.remove("tarifId");departure.put("capacity",70);departure.put("status","OPEN");departure.put("tariffs",tariffs);
            int bytes=replySize(Map.of("departure",departure));check(bytes<=1200,"departure detail measured "+bytes);
            Response decoded=JsonProtocol.decodeResponse(JsonProtocol.success(ID,Map.of("departure",departure)));
            check(((List<?>)((Map<?,?>)decoded.getBody().get("departure")).get("tariffs")).size()==4,"detail tariffs");
        });
        test("both tariffs of one departure share one page in order",()->{
            Map<String,Object> group=tariffGroup("d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31",2,false);
            Response decoded=JsonProtocol.decodeResponse(JsonProtocol.success(ID,group));
            List<?> items=(List<?>)decoded.getBody().get("items");
            Map<?,?> first=(Map<?,?>)items.get(0),second=(Map<?,?>)items.get(1);
            check(first.get("departureId").equals(second.get("departureId")),"group split");
            check(!first.get("tarifId").equals(second.get("tarifId")),"duplicate tariff");
            check(((Number)second.get("priceXaf")).longValue()==6001,"order lost");
        });
        test("three tariffs of one departure exceed the reply budget",()->tooLarge(tariffGroup("d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31",3,false)));
        test("four tariffs split at pair boundaries keep every pair in order",()->{
            // Representation invariant only: a split in two pages can carry all four pairs of one
            // departure without duplicate or loss. It does not test any server or cursor implementation.
            String departureId="d3f1c2a4-8b1e-4f6a-9c2d-1e5b7a9c0d31";
            List<Object> items=rows(departureId,4,false);
            Map<String,Object> firstPage=page(new ArrayList<>(items.subList(0,2)),"A".repeat(80));
            Map<String,Object> secondPage=page(new ArrayList<>(items.subList(2,4)),null);
            check(replySize(firstPage)<=1200&&replySize(secondPage)<=1200,"one split page exceeds the budget");
            List<String> pairs=new ArrayList<>();
            for(Map<String,Object> pageData:List.of(firstPage,secondPage)){
                Response decoded=JsonProtocol.decodeResponse(JsonProtocol.success(ID,pageData));
                for(Object entry:(List<?>)decoded.getBody().get("items")){
                    Map<?,?> pair=(Map<?,?>)entry;
                    pairs.add(pair.get("departureId")+"|"+pair.get("tarifId"));
                }
            }
            List<String> expected=new ArrayList<>();
            for(int i=0;i<4;i++)expected.add(departureId+"|7a2b9c10-4d5e-4f60-8a7b-2c3d4e5f6a7"+i);
            check(pairs.equals(expected),"split lost, duplicated or reordered a pair: "+pairs);
        });
        test("null is refused everywhere except cursor and a public token",()->{
            reject(envelope("CREATE_BOOKING","{\"departureId\":null,\"tarifId\":\"tarif-1\"}"));
            reject(envelope("CREATE_BOOKING","{\"departureId\":\"dep-1\",\"tarifId\":null}"));
            reject(envelope("SEARCH_TRAJETS","{\"originCity\":\"Yaoundé\",\"destCity\":\"Douala\",\"date\":null}"));
            reject(envelope("SEARCH_DEPARTS","{\"agencyId\":\"agency-1\",\"limit\":null}"));
            reject(envelope("ADMIN_CREATE_DEPART","{\"agencyId\":\"agency-1\",\"trajetId\":\"t1\",\"service\":\"BUS\",\"date\":\"2026-12-10\",\"time\":\"07:30:00\",\"capacity\":null}"));
            reject(envelope("PING","null"));
            JsonProtocol.decodeRequest(bytes(envelope("SEARCH_DEPARTS","{\"agencyId\":\"agency-1\",\"cursor\":null}")));
            JsonProtocol.decodeRequest(bytes(publicEnvelope("PING","{}")));
            ProtocolException anonymous=failure(publicEnvelope("LIST_DEPARTS","{\"agencyId\":\"agency-1\"}"));
            check(anonymous.getCode()==ErrorCode.UNAUTHENTICATED,"private action without token "+anonymous.getCode());
        });
        test("documented bounds reject capacity cursor and city overflow",()->{
            String create=envelope("ADMIN_CREATE_DEPART","{\"agencyId\":\"agency-1\",\"trajetId\":\"t1\",\"service\":\"BUS\",\"date\":\"2026-12-10\",\"time\":\"07:30:00\",\"capacity\":500}");
            JsonProtocol.decodeRequest(bytes(create));
            reject(create.replace("\"capacity\":500","\"capacity\":501"));
            String listing=envelope("LIST_DEPARTS","{\"agencyId\":\"agency-1\",\"cursor\":\"A\"}");
            JsonProtocol.decodeRequest(bytes(listing));
            reject(listing.replace("\"cursor\":\"A\"","\"cursor\":\""+"A".repeat(81)+"\""));
            String search=publicEnvelope("SEARCH_TRAJETS","{\"originCity\":\""+"a".repeat(80)+"\",\"destCity\":\"Douala\"}");
            JsonProtocol.decodeRequest(bytes(search));
            reject(search.replace("a".repeat(80),"a".repeat(81)));
            reject(envelope("CREATE_BOOKING","{\"departureId\":\"dep-1\",\"tarifId\":\""+"a".repeat(65)+"\"}"));
            reject(envelope("CREATE_BOOKING","{\"departureId\":\""+"a".repeat(65)+"\",\"tarifId\":\"t1\"}"));
        });
        test("agency search needs a city or coordinates, service optional",()->{
            JsonProtocol.decodeRequest(bytes(envelope("SEARCH_AGENCIES","{\"city\":\"Douala\"}")));
            JsonProtocol.decodeRequest(bytes(publicEnvelope("SEARCH_AGENCIES","{\"lat\":3.83,\"lon\":11.51}")));
            reject(envelope("SEARCH_AGENCIES","{\"district\":\"Bonaberi\"}"));
            reject(envelope("SEARCH_AGENCIES","{\"city\":\"Douala\",\"service\":\"BOAT\"}"));
            reject(envelope("SEARCH_AGENCIES","{\"city\":\"Douala\",\"lat\":3.83}"));
        });
        test("admin listing accepts an optional agency filter",()->{
            Request filtered=JsonProtocol.decodeRequest(bytes(envelope("ADMIN_LIST_BOOKINGS",
                "{\"agencyId\":\"b1c2d3e4-f5a6-4b7c-8d9e-0f1a2b3c4d51\",\"limit\":5}")));
            check(filtered.getAction()==Action.ADMIN_LIST_BOOKINGS,"agency filter refused");
            check(JsonProtocol.requiresSession(Action.ADMIN_LIST_BOOKINGS),"admin listing must stay private");
            reject(envelope("ADMIN_LIST_BOOKINGS","{\"agencyId\":\"\"}"));
            reject(envelope("ADMIN_LIST_BOOKINGS","{\"agencyId\":null}"));
        });
        test("documented request examples decode with the real codec",()->{
            Path file=Path.of("protocol/request-examples.json");
            if(!Files.exists(file))file=Path.of("request-examples.json");
            check(Files.exists(file),"request-examples.json introuvable depuis "+Path.of("").toAbsolutePath());
            List<String> actions=new ArrayList<>();
            JsonFactory factory=new JsonFactory();
            try(JsonParser array=factory.createParser(file.toFile())){
                if(array.nextToken()!=JsonToken.START_ARRAY)throw new AssertionError("examples must be a JSON array");
                while(array.nextToken()==JsonToken.START_OBJECT){
                    ByteArrayOutputStream buffer=new ByteArrayOutputStream();
                    try(JsonGenerator generator=factory.createGenerator(buffer)){generator.copyCurrentStructure(array);}
                    actions.add(JsonProtocol.decodeRequest(buffer.toByteArray()).getAction().name());
                }
            }
            check(actions.size()>=8,"example count "+actions.size());
            for(Action action:List.of(Action.SEARCH_TRAJETS,Action.SEARCH_DEPARTS,Action.GET_DEPART,Action.CREATE_BOOKING,Action.LIST_DEPARTS,Action.ADMIN_CREATE_DEPART,Action.ADMIN_UPDATE_DEPART))
                check(actions.contains(action.name()),"missing example for "+action);
        });
        System.out.println("ALL PASS: "+passed+" JSON protocol scenarios");
    }
}
