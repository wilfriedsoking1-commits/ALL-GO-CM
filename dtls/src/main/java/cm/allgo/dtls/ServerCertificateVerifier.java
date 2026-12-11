package cm.allgo.dtls;

import java.io.*;
import java.security.GeneralSecurityException;
import java.security.cert.*;
import java.time.Clock;
import java.util.*;

/** Lab CA trust with PKIX path, validity, serverAuth EKU and exact DNS SAN checks. */
public final class ServerCertificateVerifier {
    private final X509Certificate ca;
    private final String expectedDns;
    private final Clock clock;
    public ServerCertificateVerifier(X509Certificate ca, String expectedDns) {
        this(ca, expectedDns, Clock.systemUTC());
    }
    public ServerCertificateVerifier(X509Certificate ca, String expectedDns, Clock clock) {
        this.ca = Objects.requireNonNull(ca);
        this.clock = Objects.requireNonNull(clock);
        Objects.requireNonNull(expectedDns);
        if (ca.getBasicConstraints() < 0 || expectedDns.length() > 253 || expectedDns.isEmpty())
            throw new IllegalArgumentException("CA and exact ASCII DNS name required");
        for (String label : expectedDns.split("\\.",-1))
            if (!label.matches("[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?"))
                throw new IllegalArgumentException("Invalid DNS identity");
        this.expectedDns = expectedDns.toLowerCase(Locale.ROOT);
    }
    public void verify(org.bouncycastle.tls.Certificate chain) throws IOException {
        try {
            if (chain == null || chain.getLength() < 1 || chain.getLength() > 4)
                throw new CertificateException("Missing or oversized certificate chain");
            Date now = Date.from(clock.instant());
            ca.checkValidity(now);
            List<X509Certificate> certificates = new ArrayList<>();
            CertificateFactory factory = CertificateFactory.getInstance("X.509");
            for (int i=0;i<chain.getLength();i++) {
                X509Certificate certificate = (X509Certificate)factory.generateCertificate(
                    new ByteArrayInputStream(chain.getCertificateAt(i).getEncoded()));
                certificate.checkValidity(now);
                if (!certificate.equals(ca)) certificates.add(certificate);
            }
            if (certificates.isEmpty()) throw new CertificateException("Missing leaf");
            X509Certificate leaf = certificates.get(0);
            if (leaf.getBasicConstraints() >= 0) throw new CertificateException("CA used as server leaf");
            List<String> usage = leaf.getExtendedKeyUsage();
            if (usage == null || !usage.contains("1.3.6.1.5.5.7.3.1")) throw new CertificateException("serverAuth required");
            boolean[] keyUsage = leaf.getKeyUsage();
            if (keyUsage == null || keyUsage.length == 0 || !keyUsage[0]) throw new CertificateException("Signing key required");
            boolean nameMatches = false;
            Collection<List<?>> sans = leaf.getSubjectAlternativeNames();
            if (sans != null) for (List<?> san : sans)
                if (Integer.valueOf(2).equals(san.get(0)) && expectedDns.equalsIgnoreCase(String.valueOf(san.get(1))))
                    nameMatches = true;
            if (!nameMatches) throw new CertificateException("DNS SAN does not match expected server");
            PKIXParameters params = new PKIXParameters(Collections.singleton(new TrustAnchor(ca,null)));
            params.setDate(now);
            // Isolated, short-lived lab CA; no OCSP/CRL service exists. Not a production revocation policy.
            params.setRevocationEnabled(false);
            CertPathValidator.getInstance("PKIX").validate(factory.generateCertPath(certificates),params);
        } catch (GeneralSecurityException invalid) {
            throw new IOException("Server certificate validation failed", invalid);
        }
    }
}
