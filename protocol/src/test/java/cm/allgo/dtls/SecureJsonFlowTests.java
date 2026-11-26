package cm.allgo.dtls;

import cm.allgo.protocol.JsonProtocol;
import cm.allgo.protocol.JsonProtocol.*;
import cm.allgo.security.*;
import java.util.*;

/** In-memory test handler only. Not a production router or PostgreSQL integration. */
public class SecureJsonFlowTests {
    static int passed;
    static void check(boolean condition,String label){if(!condition)throw new AssertionError(label);passed++;System.out.println("PASS "+label);}
    static Response call(DtlsChannels.Channel channel,Action action,String token,Map<String,?> payload)throws Exception{
        UUID id=UUID.randomUUID();byte[] request=JsonProtocol.request(id,action,token,payload);
        return JsonProtocol.decodeResponse(channel.exchange(id,request,JsonProtocol::matches));
    }
    public static void main(String[] args)throws Exception{
        DtlsIntegrationTests.Identity ca=DtlsIntegrationTests.issue(null,"ALLGO JSON CA",true,null,0,false);
        DtlsIntegrationTests.Identity serverIdentity=DtlsIntegrationTests.issue(ca,"ALLGO JSON Server",false,"allgo.test",0,true);
        AccessPolicy.Principal alice=new AccessPolicy.Principal("alice",AccessPolicy.Role.TRAVELER,null);
        String fixture="pbkdf2-sha256$600000$AAECAwQFBgcICQoLDA0ODw==$PwcSV13peW5AC4DGr5SwoLKFg9gebajA1/7Kk9BtI24=";
        try(SessionStore sessions=new SessionStore()){
            LoginService login=new LoginService(email->email.equals("alice@example.com")
                ?Optional.of(new LoginService.Account(fixture,alice,true)):Optional.empty(),sessions);
            try(DtlsIntegrationTests.Server server=new DtlsIntegrationTests.Server(serverIdentity,channel->{
                for(int i=0;i<8;i++){
                    byte[] input=channel.receive(5000);if(input==null)throw new AssertionError("missing request");
                    Request request=JsonProtocol.decodeRequest(input);byte[] response;
                    if(request.getAction()==Action.LOGIN){
                        char[] password=((String)request.getPayload().get("password")).toCharArray();
                        LoginService.Result result;
                        try{result=login.login((String)request.getPayload().get("email"),password,java.net.InetAddress.getLoopbackAddress());}
                        finally{Arrays.fill(password,'\0');}
                        if(result.getStatus()!=LoginService.Status.SUCCESS)throw new AssertionError("fixture login");
                        SessionStore.Grant grant=result.getGrant().orElseThrow();
                        response=JsonProtocol.success(request.getId(),Map.of("sessionToken",grant.getToken(),"expiresAt",grant.getExpiresAt().toString()));
                    }else if(!JsonProtocol.requiresSession(request.getAction())){
                        Map<String,Object> data=new LinkedHashMap<>();
                        data.put("items",List.of());data.put("nextCursor",null);
                        response=JsonProtocol.success(request.getId(),data);
                    }else{
                        Optional<AccessPolicy.Principal> principal=sessions.find(request.getToken());
                        if(principal.isEmpty())response=JsonProtocol.error(request.getId(),ErrorCode.UNAUTHENTICATED,"Session invalide");
                        else if((request.getAction()==Action.ADMIN_LIST_BOOKINGS||request.getAction()==Action.LIST_DEPARTS)&&!AccessPolicy.canManageAgenciesAndRoles(principal.get()))
                            response=JsonProtocol.error(request.getId(),ErrorCode.FORBIDDEN,"Accès refusé");
                        else if(request.getAction()==Action.GET_BOOKING_RECEIPT&&!AccessPolicy.canReadBooking(principal.get(),"bob","agency-B"))
                            response=JsonProtocol.error(request.getId(),ErrorCode.FORBIDDEN,"Accès refusé");
                        else if(request.getAction()==Action.LOGOUT){sessions.revoke(request.getToken());response=JsonProtocol.success(request.getId(),Map.of("loggedOut",true));}
                        else if(request.getAction()==Action.LIST_MY_BOOKINGS)response=JsonProtocol.success(request.getId(),Map.of("items",List.of()));
                        else throw new AssertionError("unexpected fixture action");
                    }
                    channel.send(response);
                }
            });DtlsChannels.Channel client=DtlsIntegrationTests.connect(server.address(),ca,"allgo.test")){
                Response connected=call(client,Action.LOGIN,null,Map.of("email","alice@example.com","password","ALLGO-test-é2026"));
                String token=(String)connected.getBody().get("sessionToken");
                check(connected.isOk()&&token!=null,"DTLS JSON login produces server session");
                check(call(client,Action.LIST_MY_BOOKINGS,token,Map.of()).isOk(),"authorized request resolves session over DTLS");
                Response admin=call(client,Action.ADMIN_LIST_BOOKINGS,token,Map.of());
                check(!admin.isOk()&&admin.getBody().get("code").equals("FORBIDDEN"),"traveler admin request refused over DTLS");
                Response receipt=call(client,Action.GET_BOOKING_RECEIPT,token,Map.of("bookingId","booking-bob"));
                check(!receipt.isOk()&&receipt.getBody().get("code").equals("FORBIDDEN"),"foreign receipt refused over DTLS");
                check(call(client,Action.SEARCH_DEPARTS,null,Map.of("agencyId","agency-A")).isOk(),"public depart search answers without a session");
                Response listing=call(client,Action.LIST_DEPARTS,token,Map.of("agencyId","agency-A"));
                check(!listing.isOk()&&listing.getBody().get("code").equals("FORBIDDEN"),"traveler administrative listing refused over DTLS");
                check(call(client,Action.LOGOUT,token,Map.of()).isOk(),"logout revokes session over DTLS");
                Response afterLogout=call(client,Action.LIST_MY_BOOKINGS,token,Map.of());
                check(!afterLogout.isOk()&&afterLogout.getBody().get("code").equals("UNAUTHENTICATED"),"revoked session denied over DTLS");
                server.success();
            }
        }
        System.out.println("ALL PASS: "+passed+" secure JSON flow scenarios");
    }
}
