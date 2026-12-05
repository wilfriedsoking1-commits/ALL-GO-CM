package cm.allgo.dtls;

import cm.allgo.network.UdpTransport;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import org.bouncycastle.crypto.util.PrivateKeyFactory;
import org.bouncycastle.tls.*;
import org.bouncycastle.tls.crypto.TlsCryptoParameters;
import org.bouncycastle.tls.crypto.impl.bc.*;

/** DTLS 1.2 lab adapter. No plaintext fallback. One channel per peer, not a multi-client server. */
public final class DtlsChannels {
    private DtlsChannels() {}
    private static final int WIRE_LIMIT = 1280;
    private static final int HANDSHAKE_MS = 5000;
    private static final int[] CIPHERS = {CipherSuite.TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256};

    /** Owns the supplied socket after invocation, including on handshake failure. */
    public static Channel connect(DatagramSocket socket, InetSocketAddress server,
            ServerCertificateVerifier verifier) throws IOException {
        Objects.requireNonNull(socket); Objects.requireNonNull(server); Objects.requireNonNull(verifier);
        if (server.isUnresolved() || server.getPort()==0) {socket.close();throw new IllegalArgumentException("Resolved server required");}
        try {
            socket.connect(server);
            RawUdp wire = new RawUdp(socket);
            BcTlsCrypto crypto = new BcTlsCrypto(new SecureRandom());
            DefaultTlsClient client = new DefaultTlsClient(crypto) {
                @Override protected ProtocolVersion[] getSupportedVersions() { return new ProtocolVersion[]{ProtocolVersion.DTLSv12}; }
                @Override protected int[] getSupportedCipherSuites() { return CIPHERS.clone(); }
                @Override public int getHandshakeTimeoutMillis() { return HANDSHAKE_MS; }
                @Override public int getMaxCertificateChainLength() { return 4; }
                @Override public int getMaxHandshakeMessageSize() { return 16384; }
                @Override public boolean requiresExtendedMasterSecret() { return true; }
                @Override public int getRenegotiationPolicy() { return RenegotiationPolicy.DENY; }
                @Override public TlsAuthentication getAuthentication() {
                    return new TlsAuthentication() {
                        public void notifyServerCertificate(TlsServerCertificate serverCertificate) throws IOException {
                            verifier.verify(serverCertificate.getCertificate());
                        }
                        public TlsCredentials getClientCredentials(CertificateRequest request) { return null; }
                    };
                }
            };
            return new Channel(new DTLSClientProtocol().connect(client,wire),wire);
        } catch (IOException | RuntimeException failure) { socket.close(); throw failure; }
    }

    /** Single-peer proof with address-bound HelloVerifyRequest BEFORE handshake state allocation. */
    public static Channel acceptOnce(DatagramSocket socket, X509Certificate certificate,
            PrivateKey privateKey) throws IOException {
        return acceptOnce(socket, certificate, privateKey, HANDSHAKE_MS);
    }
    public static Channel acceptOnce(DatagramSocket socket, X509Certificate certificate,
            PrivateKey privateKey, int cookieWaitMillis) throws IOException {
        Objects.requireNonNull(socket); Objects.requireNonNull(certificate); Objects.requireNonNull(privateKey);
        if(cookieWaitMillis<1 || cookieWaitMillis>60000){socket.close();throw new IllegalArgumentException("Cookie wait must be 1..60000 ms");}
        try {
            BcTlsCrypto crypto = new BcTlsCrypto(new SecureRandom());
            DTLSVerifier cookies = new DTLSVerifier(crypto);
            long deadline = System.nanoTime()+cookieWaitMillis*1000000L;
            DTLSRequest verified = null;
            for(int count=0;count<128 && verified==null;count++) {
                long remaining=deadline-System.nanoTime();
                if(remaining<=0)throw new SocketTimeoutException("DTLS cookie deadline expired");
                socket.setSoTimeout((int)Math.max(1,(remaining+999999)/1000000));
                DatagramPacket packet=new DatagramPacket(new byte[WIRE_LIMIT+1],WIRE_LIMIT+1);
                socket.receive(packet);
                if(packet.getLength()>WIRE_LIMIT)continue;
                byte[] ip=packet.getAddress().getAddress();
                byte[] identity=ByteBuffer.allocate(ip.length+2).put(ip).putShort((short)packet.getPort()).array();
                verified=cookies.verifyRequest(identity,packet.getData(),0,packet.getLength(),
                    new DatagramSender() {
                        public int getSendLimit(){return WIRE_LIMIT;}
                        public void send(byte[] buf,int off,int len) throws IOException {
                            socket.send(new DatagramPacket(buf,off,len,packet.getSocketAddress()));
                        }
                    });
                if(verified!=null)socket.connect(packet.getSocketAddress());
            }
            if(verified==null)throw new IOException("DTLS cookie packet bound reached");
            RawUdp wire=new RawUdp(socket);
            DefaultTlsServer server=new DefaultTlsServer(crypto) {
                @Override protected ProtocolVersion[] getSupportedVersions(){return new ProtocolVersion[]{ProtocolVersion.DTLSv12};}
                @Override protected int[] getSupportedCipherSuites(){return CIPHERS.clone();}
                @Override public int getHandshakeTimeoutMillis(){return HANDSHAKE_MS;}
                @Override public int getMaxHandshakeMessageSize(){return 16384;}
                @Override public boolean requiresExtendedMasterSecret(){return true;}
                @Override public int getRenegotiationPolicy(){return RenegotiationPolicy.DENY;}
                @Override protected TlsCredentialedSigner getECDSASignerCredentials() throws IOException {
                    try {
                        org.bouncycastle.tls.Certificate chain=new org.bouncycastle.tls.Certificate(
                            new org.bouncycastle.tls.crypto.TlsCertificate[]{crypto.createCertificate(certificate.getEncoded())});
                        return new BcDefaultTlsCredentialedSigner(new TlsCryptoParameters(context),crypto,
                            PrivateKeyFactory.createKey(privateKey.getEncoded()),chain,
                            new SignatureAndHashAlgorithm(HashAlgorithm.sha256,SignatureAlgorithm.ecdsa));
                    }catch(GeneralSecurityException ex){throw new IOException("Invalid server credentials",ex);}
                }
            };
            return new Channel(new DTLSServerProtocol().accept(server,wire,verified),wire);
        }catch(IOException | RuntimeException failure){socket.close();throw failure;}
    }

    /** Serial calls per channel. close cancels a receive by closing its socket. */
    public static final class Channel implements AutoCloseable {
        private final DTLSTransport dtls;
        private final RawUdp wire;
        private Channel(DTLSTransport dtls,RawUdp wire){this.dtls=dtls;this.wire=wire;}
        public synchronized void send(byte[] message) throws IOException {
            Objects.requireNonNull(message);
            if(message.length<1 || message.length>1200 || message.length>dtls.getSendLimit())
                throw new IllegalArgumentException("Application message must fit 1..1200 bytes and DTLS send limit");
            dtls.send(message,0,message.length);
        }
        /** Returns null on timeout; never returns oversized application data. */
        public synchronized byte[] receive(int waitMillis) throws IOException {
            if(waitMillis<1 || waitMillis>10000)throw new IllegalArgumentException("Wait 1..10000 ms required");
            byte[] data=new byte[1201];
            long deadline=System.nanoTime()+waitMillis*1000000L;
            while(true){
                long remaining=deadline-System.nanoTime();if(remaining<=0)return null;
                int length=dtls.receive(data,0,data.length,(int)Math.max(1,(remaining+999999)/1000000));
                if(length<0)return null;
                if(length>0 && length<=1200)return Arrays.copyOf(data,length);
            }
        }
        public synchronized byte[] exchange(UUID id,byte[] message,UdpTransport.ResponseMatcher matcher) throws IOException {
            Objects.requireNonNull(id);Objects.requireNonNull(matcher);Objects.requireNonNull(message);
            byte[] stable=message.clone();
            for(int wait:new int[]{1000,2000,4000}){
                send(stable);long deadline=System.nanoTime()+wait*1000000L;
                while(System.nanoTime()<deadline){
                    int remaining=(int)Math.max(1,(deadline-System.nanoTime()+999999)/1000000);
                    byte[] response=receive(remaining);
                    if(response==null)break;
                    if(matcher.matches(id,response))return response;
                }
            }
            throw new UdpTransport.UnknownOutcomeException(id);
        }
        @Override public void close(){
            wire.close(); // Unblock concurrent receive first; close_notify is best-effort only.
            try{dtls.close();}catch(IOException alreadyClosed){/* socket intentionally closed */}
        } // Local channel closure is not application LOGOUT.
    }

    private static final class RawUdp implements DatagramTransport {
        private final DatagramSocket socket;
        RawUdp(DatagramSocket socket){this.socket=socket;}
        public int getReceiveLimit(){return WIRE_LIMIT;}
        public int getSendLimit(){return WIRE_LIMIT;}
        public int receive(byte[] buf,int off,int len,int waitMillis) throws IOException {
            if(waitMillis<=0)return -1;
            long deadline=System.nanoTime()+waitMillis*1000000L;
            while(true){
                long remaining=deadline-System.nanoTime();if(remaining<=0)return -1;
                socket.setSoTimeout((int)Math.max(1,(remaining+999999)/1000000));
                DatagramPacket packet=new DatagramPacket(new byte[WIRE_LIMIT+1],WIRE_LIMIT+1);
                try{socket.receive(packet);}catch(SocketTimeoutException timeout){return -1;}
                if(packet.getLength()>WIRE_LIMIT || packet.getLength()>len)continue;
                System.arraycopy(packet.getData(),0,buf,off,packet.getLength());return packet.getLength();
            }
        }
        public void send(byte[] buf,int off,int len) throws IOException {
            if(len>WIRE_LIMIT)throw new IOException("DTLS wire limit exceeded");
            socket.send(new DatagramPacket(buf,off,len));
        }
        public void close(){socket.close();}
    }
}
