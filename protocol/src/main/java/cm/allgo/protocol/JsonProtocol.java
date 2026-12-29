package cm.allgo.protocol;

import com.fasterxml.jackson.core.*;
import cm.allgo.security.LocationPolicy;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

/** Strict version-1 envelopes. Parsing grants no identity or permission. */
public final class JsonProtocol {
    public enum Action {
        PING, REGISTER, LOGIN, LOGOUT, SEARCH_OFFERS, GET_OFFER, CREATE_BOOKING,
        GET_REQUEST_STATUS, LIST_MY_BOOKINGS, CANCEL_BOOKING, ADMIN_CREATE_OFFER,
        ADMIN_UPDATE_OFFER, ADMIN_DISABLE_OFFER, ADMIN_LIST_BOOKINGS, SEARCH_AGENCIES,
        GET_AGENCY, GET_BOOKING_RECEIPT, ADMIN_CREATE_AGENCY, ADMIN_UPDATE_AGENCY, ADMIN_ASSIGN_MANAGER,
        SEARCH_TRAJETS, SEARCH_DEPARTS, GET_DEPART, LIST_DEPARTS, ADMIN_CREATE_DEPART, ADMIN_UPDATE_DEPART
    }
    public enum ErrorCode {
        BAD_REQUEST, UNSUPPORTED_VERSION, UNKNOWN_ACTION, UNAUTHENTICATED, FORBIDDEN,
        NOT_FOUND, NO_CAPACITY, ALREADY_DEPARTED, REQUEST_ID_CONFLICT, RATE_LIMITED,
        RESPONSE_TOO_LARGE, INTERNAL_ERROR, TEMPORARILY_UNAVAILABLE
    }
    public static final class ProtocolException extends IOException {
        private static final long serialVersionUID=1L;
        private final ErrorCode code;
        ProtocolException(ErrorCode code){super("Invalid protocol message: "+code);this.code=code;}
        public ErrorCode getCode(){return code;}
    }
    public static final class Request {
        private final UUID id;private final Action action;private final String token;private final Map<String,Object> payload;
        Request(UUID id,Action action,String token,Map<String,Object> payload){this.id=id;this.action=action;this.token=token;this.payload=payload;}
        public UUID getId(){return id;}public Action getAction(){return action;}
        public String getToken(){return token;}public Map<String,Object> getPayload(){return payload;}
        @Override public String toString(){return "Request["+action+", "+id+", payload/token REDACTED]";}
    }
    public static final class Response {
        private final UUID id;private final boolean ok;private final Map<String,Object> body;
        Response(UUID id,boolean ok,Map<String,Object> body){this.id=id;this.ok=ok;this.body=body;}
        public UUID getId(){return id;}public boolean isOk(){return ok;}public Map<String,Object> getBody(){return body;}
        @Override public String toString(){return "Response["+id+", ok="+ok+", body REDACTED]";}
    }
    private static final JsonFactory FACTORY=JsonFactory.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(8)
            .maxStringLength(512).maxNameLength(64).maxNumberLength(24).build()).build();
    private JsonProtocol(){}
    private static ProtocolException bad(){return new ProtocolException(ErrorCode.BAD_REQUEST);}
    @SuppressWarnings("unchecked")
    private static Map<String,Object> object(Object value)throws ProtocolException{
        if(!(value instanceof Map))throw bad();return (Map<String,Object>)value;
    }
    private static Map<String,Object> parse(byte[] message)throws IOException{
        if(message==null || message.length==0 || message.length>1200)throw bad();
        try(JsonParser parser=FACTORY.createParser(message)){
            if(parser.nextToken()!=JsonToken.START_OBJECT)throw bad();
            Map<String,Object> root=object(read(parser,0));
            if(parser.nextToken()!=null)throw bad();return root;
        }catch(ProtocolException e){throw e;}
        catch(IOException|RuntimeException invalid){throw bad();} // Never include input/parser excerpts in errors.
    }
    private static Object read(JsonParser p,int depth)throws IOException{
        if(depth>8)throw bad();
        switch(p.currentToken()){
            case START_OBJECT:{
                Map<String,Object> map=new LinkedHashMap<>();
                while(p.nextToken()!=JsonToken.END_OBJECT){
                    if(p.currentToken()!=JsonToken.FIELD_NAME || map.size()>=40)throw bad();
                    String name=p.currentName();if(name.length()>64)throw bad();
                    if(p.nextToken()==null)throw bad();map.put(name,read(p,depth+1));
                }
                return Collections.unmodifiableMap(map);
            }
            case START_ARRAY:{
                List<Object> list=new ArrayList<>();
                while(p.nextToken()!=JsonToken.END_ARRAY){if(list.size()>=50)throw bad();list.add(read(p,depth+1));}
                return Collections.unmodifiableList(list);
            }
            case VALUE_STRING:return p.getText();
            case VALUE_NUMBER_INT:return p.getLongValue();
            case VALUE_NUMBER_FLOAT:{double number=p.getDoubleValue();if(!Double.isFinite(number))throw bad();return number;}
            case VALUE_TRUE:return Boolean.TRUE;
            case VALUE_FALSE:return Boolean.FALSE;
            case VALUE_NULL:return null;
            default:throw bad();
        }
    }
    private static void fields(Map<String,Object> map,String required,String optional)throws ProtocolException{
        Set<String> must=words(required),allow=words(required);allow.addAll(words(optional));
        if(!map.keySet().containsAll(must)||!allow.containsAll(map.keySet()))throw bad();
    }
    private static Set<String> words(String text){return new HashSet<>(text.isEmpty()?Collections.emptyList():Arrays.asList(text.split(" ")));}
    private static String string(Object value,int min,int max)throws ProtocolException{
        if(!(value instanceof String))throw bad();String s=(String)value;
        if(s.length()<min||s.length()>max||s.indexOf('\0')>=0)throw bad();return s;
    }
    private static UUID uuid(Object value)throws ProtocolException{
        String text=string(value,36,36);
        try{UUID id=UUID.fromString(text);if(!id.toString().equals(text))throw bad();return id;}
        catch(IllegalArgumentException invalid){throw bad();}
    }
    private static long integer(Object value,long min,long max)throws ProtocolException{
        if(!(value instanceof Long)||((Long)value)<min||((Long)value)>max)throw bad();return (Long)value;
    }
    public static Request decodeRequest(byte[] message)throws IOException{
        Map<String,Object> root=parse(message);fields(root,"v requestId action payload","sessionToken");
        if(!(root.get("v") instanceof Long)||((Long)root.get("v"))!=1)throw new ProtocolException(ErrorCode.UNSUPPORTED_VERSION);
        UUID id=uuid(root.get("requestId"));Action action;
        try{action=Action.valueOf(string(root.get("action"),1,40));}
        catch(IllegalArgumentException invalid){throw new ProtocolException(ErrorCode.UNKNOWN_ACTION);}
        Object raw=root.get("sessionToken");String token=null;
        if(raw!=null){token=string(raw,43,43);if(!token.matches("[A-Za-z0-9_-]{43}"))throw bad();}
        Map<String,Object> payload=object(root.get("payload"));validatePayload(action,payload);
        if(requiresSession(action)&&token==null)throw new ProtocolException(ErrorCode.UNAUTHENTICATED);
        return new Request(id,action,token,payload);
    }
    public static boolean requiresSession(Action action){
        return !EnumSet.of(Action.PING,Action.REGISTER,Action.LOGIN,Action.SEARCH_OFFERS,
            Action.GET_OFFER,Action.SEARCH_AGENCIES,Action.GET_AGENCY,
            Action.SEARCH_TRAJETS,Action.SEARCH_DEPARTS,Action.GET_DEPART).contains(action);
    }
    private static void validatePayload(Action action,Map<String,Object> p)throws ProtocolException{
        switch(action){
            case PING:case LOGOUT:fields(p,"","");break;
            case REGISTER:fields(p,"email password displayName","");break;
            case LOGIN:fields(p,"email password","");break;
            case SEARCH_OFFERS:fields(p,"mode origin destination date","agencyId cursor limit");break;
            case GET_OFFER:case ADMIN_DISABLE_OFFER:fields(p,"offerId","");break;
            case CREATE_BOOKING:fields(p,"departureId tarifId","");break;
            case SEARCH_TRAJETS:fields(p,"originCity destCity","date cursor limit");break;
            case SEARCH_DEPARTS:case LIST_DEPARTS:fields(p,"agencyId","date cursor limit");break;
            case GET_DEPART:fields(p,"departureId","");break;
            case ADMIN_CREATE_DEPART:fields(p,"agencyId trajetId service date time capacity","");break;
            case ADMIN_UPDATE_DEPART:
                fields(p,"departureId","date time capacity");if(p.size()<2)throw bad();break;
            case GET_REQUEST_STATUS:fields(p,"originalRequestId","");break;
            case LIST_MY_BOOKINGS:fields(p,"","cursor limit");break;
            case ADMIN_LIST_BOOKINGS:fields(p,"","agencyId cursor limit");break;
            case CANCEL_BOOKING:case GET_BOOKING_RECEIPT:fields(p,"bookingId","");break;
            case ADMIN_CREATE_OFFER:fields(p,"agencyId mode operator origin destination departureAt priceXaf capacity","");break;
            case ADMIN_UPDATE_OFFER:
                fields(p,"offerId","mode operator origin destination departureAt priceXaf capacity");if(p.size()<2)throw bad();break;
            case SEARCH_AGENCIES:
                fields(p,"","service city district lat lon cursor limit");
                if(!p.containsKey("city")&&!(p.containsKey("lat")&&p.containsKey("lon")))throw bad();
                if(p.containsKey("lat")!=p.containsKey("lon"))throw bad();break;
            case GET_AGENCY:fields(p,"agencyId","");break;
            case ADMIN_CREATE_AGENCY:fields(p,"name service city district address latitude longitude","description active");break;
            case ADMIN_UPDATE_AGENCY:
                fields(p,"agencyId","name service city district address latitude longitude description active");
                if(p.size()<2||p.containsKey("latitude")!=p.containsKey("longitude"))throw bad();break;
            case ADMIN_ASSIGN_MANAGER:fields(p,"userId agencyId","");break;
            default:throw new ProtocolException(ErrorCode.UNKNOWN_ACTION);
        }
        for(Map.Entry<String,Object> field:p.entrySet()){
            String key=field.getKey();Object value=field.getValue();
            switch(key){
                case "offerId":case "bookingId":case "agencyId":case "userId":
                case "departureId":case "tarifId":case "trajetId":
                    if(!string(value,1,64).matches("[A-Za-z0-9][A-Za-z0-9_-]{0,63}"))throw bad();break;
                case "originCity":case "destCity":string(value,1,80);break;
                case "originalRequestId":uuid(value);break;
                case "email":if(!string(value,3,254).matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))throw bad();break;
                case "password":string(value,action==Action.REGISTER?12:1,128);break;
                case "displayName":case "name":string(value,1,100);break;
                case "operator":string(value,1,80);break;
                case "origin":case "destination":case "city":case "district":string(value,1,80);break;
                case "address":string(value,1,160);break;
                case "description":string(value,0,200);break;
                case "cursor":if(value!=null)string(value,1,80);break;
                case "limit":integer(value,1,10);break;
                case "priceXaf":integer(value,0,10000000);break;
                case "capacity":integer(value,1,500);break;
                case "active":if(!(value instanceof Boolean))throw bad();break;
                case "date":try{LocalDate.parse(string(value,10,10));}catch(DateTimeException invalid){throw bad();}break;
                case "departureAt":try{Instant.parse(string(value,20,30));}catch(DateTimeException invalid){throw bad();}break;
                case "time":{
                    String clock=string(value,8,8);
                    if(!clock.matches("([01][0-9]|2[0-3]):[0-5][0-9]:[0-5][0-9]"))throw bad();
                    try{LocalTime.parse(clock);}catch(DateTimeException invalid){throw bad();}
                    break;
                }
                case "mode":case "service":if(!words("BUS MOTO TAXI TRAIN AVION").contains(string(value,1,10)))throw bad();break;
                case "lat":case "lon":case "latitude":case "longitude":if(!(value instanceof Number))throw bad();break;
                default:throw bad();
            }
        }
        String lat=p.containsKey("latitude")?"latitude":"lat",lon=p.containsKey("longitude")?"longitude":"lon";
        if(p.containsKey(lat)&&p.containsKey(lon)&&!LocationPolicy.valid(((Number)p.get(lat)).doubleValue(),((Number)p.get(lon)).doubleValue()))throw bad();
    }
    public static Response decodeResponse(byte[] message)throws IOException{
        Map<String,Object> root=parse(message);fields(root,"v requestId ok","data error");
        if(!(root.get("v") instanceof Long)||((Long)root.get("v"))!=1)throw new ProtocolException(ErrorCode.UNSUPPORTED_VERSION);
        UUID id=uuid(root.get("requestId"));if(!(root.get("ok") instanceof Boolean))throw bad();boolean ok=(Boolean)root.get("ok");
        if(ok){if(!root.containsKey("data")||root.containsKey("error"))throw bad();return new Response(id,true,object(root.get("data")));}
        if(!root.containsKey("error")||root.containsKey("data"))throw bad();Map<String,Object> error=object(root.get("error"));fields(error,"code message","");
        try{ErrorCode.valueOf(string(error.get("code"),1,40));}catch(IllegalArgumentException invalid){throw bad();}
        string(error.get("message"),1,160);return new Response(id,false,error);
    }
    public static boolean matches(UUID id,byte[] message){try{return id.equals(decodeResponse(message).getId());}catch(IOException invalid){return false;}}
    public static byte[] request(UUID id,Action action,String token,Map<String,?> payload)throws IOException{
        Map<String,Object> root=new LinkedHashMap<>();root.put("v",1);root.put("requestId",id.toString());root.put("action",action.name());root.put("sessionToken",token);root.put("payload",payload);
        byte[] encoded=encode(root);decodeRequest(encoded);return encoded;
    }
    public static byte[] success(UUID id,Map<String,?> data)throws IOException{
        Map<String,Object> root=new LinkedHashMap<>();root.put("v",1);root.put("requestId",id.toString());root.put("ok",true);root.put("data",data);
        byte[] encoded=encode(root);decodeResponse(encoded);return encoded;
    }
    public static byte[] error(UUID id,ErrorCode code,String message)throws IOException{
        Map<String,Object> root=new LinkedHashMap<>();root.put("v",1);root.put("requestId",id.toString());root.put("ok",false);root.put("error",Map.of("code",code.name(),"message",message));
        byte[] encoded=encode(root);decodeResponse(encoded);return encoded;
    }
    private static byte[] encode(Map<String,?> root)throws IOException{
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        OutputStream bounded=new OutputStream(){
            public void write(int b)throws IOException{if(data.size()>=1200)throw new ProtocolException(ErrorCode.RESPONSE_TOO_LARGE);data.write(b);}
            public void write(byte[] b,int off,int len)throws IOException{if(data.size()+len>1200)throw new ProtocolException(ErrorCode.RESPONSE_TOO_LARGE);data.write(b,off,len);}
        };
        try(JsonGenerator generator=FACTORY.createGenerator(bounded)){write(generator,root,0);}
        return data.toByteArray();
    }
    private static void write(JsonGenerator g,Object v,int depth)throws IOException{
        if(depth>8)throw bad();
        if(v==null)g.writeNull();
        else if(v instanceof String){if(((String)v).length()>512)throw bad();g.writeString((String)v);}
        else if(v instanceof Boolean)g.writeBoolean((Boolean)v);
        else if(v instanceof Integer||v instanceof Long)g.writeNumber(((Number)v).longValue());
        else if(v instanceof Double||v instanceof Float){double n=((Number)v).doubleValue();if(!Double.isFinite(n))throw bad();g.writeNumber(n);}
        else if(v instanceof Map){
            Map<?,?> map=(Map<?,?>)v;if(map.size()>40)throw bad();g.writeStartObject();
            for(Map.Entry<?,?> e:map.entrySet()){g.writeFieldName(string(e.getKey(),1,64));write(g,e.getValue(),depth+1);}g.writeEndObject();
        }else if(v instanceof List){List<?> list=(List<?>)v;if(list.size()>50)throw bad();g.writeStartArray();for(Object item:list)write(g,item,depth+1);g.writeEndArray();}
        else throw bad();
    }
}
