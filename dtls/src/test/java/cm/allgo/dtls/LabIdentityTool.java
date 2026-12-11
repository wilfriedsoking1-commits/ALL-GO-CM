package cm.allgo.dtls;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.*;
import java.security.cert.Certificate;
import java.util.*;

/** Generates short-lived lab identities locally. Never commit its output. */
public class LabIdentityTool {
    public static void main(String[] args)throws Exception{
        if(args.length!=1)throw new IllegalArgumentException("Output directory required");
        Path dir=Paths.get(args[0]);
        if(Files.exists(dir))throw new IllegalArgumentException("Lab directory already exists; choose a new empty path");
        Files.createDirectories(dir);
        try{Files.setPosixFilePermissions(dir,PosixFilePermissions.fromString("rwx------"));}
        catch(UnsupportedOperationException notPosix){/* Windows: inherited user-directory ACL applies. */}
        DtlsIntegrationTests.Identity ca=DtlsIntegrationTests.issue(null,"ALLGO Ephemeral Lab CA",true,null,0,false);
        DtlsIntegrationTests.Identity server=DtlsIntegrationTests.issue(ca,"ALLGO Lab Server",false,"allgo.test",0,true);
        byte[] entropy=new byte[32];new SecureRandom().nextBytes(entropy);
        String passwordText=Base64.getUrlEncoder().withoutPadding().encodeToString(entropy);
        Arrays.fill(entropy,(byte)0);char[] password=passwordText.toCharArray();
        try{
            KeyStore store=KeyStore.getInstance("PKCS12");store.load(null,password);
            store.setKeyEntry("allgo-server",server.key.getPrivate(),password,new Certificate[]{server.certificate,ca.certificate});
            Path keyFile=dir.resolve("server.p12");
            try(OutputStream out=Files.newOutputStream(keyFile,StandardOpenOption.CREATE_NEW)){store.store(out,password);}
            Path passwordFile=dir.resolve("server-password.txt");
            Files.writeString(passwordFile,passwordText+"\n",StandardCharsets.US_ASCII,StandardOpenOption.CREATE_NEW);
            for(Path privateFile:Arrays.asList(keyFile,passwordFile)){
                try{Files.setPosixFilePermissions(privateFile,PosixFilePermissions.fromString("rw-------"));}
                catch(UnsupportedOperationException notPosix){/* See Windows ACL guidance in README. */}
            }
            String pem="-----BEGIN CERTIFICATE-----\n"+Base64.getMimeEncoder(64,new byte[]{'\n'}).encodeToString(ca.certificate.getEncoded())+"\n-----END CERTIFICATE-----\n";
            Files.writeString(dir.resolve("ca.pem"),pem,StandardCharsets.US_ASCII,StandardOpenOption.CREATE_NEW);
            System.out.println("Generated local lab identity, valid for one hour. Share only ca.pem with the test client.");
        }finally{Arrays.fill(password,'\0');}
    }
}
