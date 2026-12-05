package cm.allgo.dtls;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.*;

/** Anonymous encrypted PING only. Single-client lab, no accounts or reservation endpoints. */
public final class DtlsDemo {
    public static void main(String[] args)throws Exception{
        if(args.length<2)throw new IllegalArgumentException("server|client LAB_DIRECTORY [HOST] [PORT]");
        Path lab=Paths.get(args[1]);
        String host=args.length>2?args[2]:"127.0.0.1";
        int port=args.length>3?Integer.parseInt(args[3]):50001;
        if(port<1||port>65535)throw new IllegalArgumentException("Invalid port");
        if("server".equals(args[0])){
            char[] password=Files.readString(lab.resolve("server-password.txt"),StandardCharsets.US_ASCII).trim().toCharArray();
            KeyStore store=KeyStore.getInstance("PKCS12");
            try(InputStream in=Files.newInputStream(lab.resolve("server.p12"))){store.load(in,password);}
            PrivateKey key;
            try{key=(PrivateKey)store.getKey("allgo-server",password);}finally{Arrays.fill(password,'\0');}
            X509Certificate certificate=(X509Certificate)store.getCertificate("allgo-server");
            try(DatagramSocket socket=new DatagramSocket(new InetSocketAddress(host,port))){
                System.out.println("DTLS demo listening on "+host+":"+port+" (one client)");
                try(DtlsChannels.Channel channel=DtlsChannels.acceptOnce(socket,certificate,key,60000)){
                    byte[] request=channel.receive(5000);
                    if(request==null)throw new SocketTimeoutException("No PING received");
                    String ping=new String(request,StandardCharsets.UTF_8);
                    if(!ping.matches("PING [0-9a-f-]{36}"))throw new IOException("Expected PING UUID");
                    UUID id=UUID.fromString(ping.substring(5));
                    channel.send(("PONG "+id).getBytes(StandardCharsets.UTF_8));
                    System.out.println("Encrypted PING processed; demonstration complete");
                }
            }
        }else if("client".equals(args[0])){
            X509Certificate ca;
            try(InputStream in=Files.newInputStream(lab.resolve("ca.pem"))){ca=(X509Certificate)CertificateFactory.getInstance("X.509").generateCertificate(in);}
            UUID id=UUID.randomUUID();
            try(DtlsChannels.Channel channel=DtlsChannels.connect(new DatagramSocket(),
                    new InetSocketAddress(host,port),new ServerCertificateVerifier(ca,"allgo.test"))){
                byte[] response=channel.exchange(id,("PING "+id).getBytes(StandardCharsets.UTF_8),
                    (expected,data)->new String(data,StandardCharsets.UTF_8).equals("PONG "+expected));
                System.out.println(new String(response,StandardCharsets.UTF_8));
                System.out.println("DTLS certificate chain and DNS identity validated");
            }
        }else throw new IllegalArgumentException("Use server or client");
    }
}
