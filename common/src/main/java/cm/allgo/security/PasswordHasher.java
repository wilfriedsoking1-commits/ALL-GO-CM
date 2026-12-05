package cm.allgo.security;

import java.security.*;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Server only. Standard JCA PBKDF2, no homemade cryptographic primitive. */
public final class PasswordHasher {
    private static final String PREFIX = "pbkdf2-sha256$600000$";
    private static final int ITERATIONS = 600000;
    private final SecureRandom random = new SecureRandom();

    public String hash(char[] password) {
        if (password == null || password.length < 12 || password.length > 128)
            throw new IllegalArgumentException("Password must contain 12..128 characters");
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        byte[] derived = derive(password, salt);
        try {
            return PREFIX + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(derived);
        } finally { Arrays.fill(derived, (byte)0); }
    }

    /** Reject malformed or unsupported records before running an attacker-selected work factor. */
    public boolean verify(char[] password, String record) {
        if (password == null || password.length < 1 || password.length > 128
                || record == null || record.length() != 90 || !record.startsWith(PREFIX)) return false;
        String[] parts = record.split("\\$", -1);
        if (parts.length != 4) return false;
        byte[] salt;
        byte[] expected;
        try {
            salt = Base64.getDecoder().decode(parts[2]);
            expected = Base64.getDecoder().decode(parts[3]);
        } catch (IllegalArgumentException invalid) { return false; }
        if (salt.length != 16 || expected.length != 32) return false;
        byte[] actual = derive(password, salt);
        try { return MessageDigest.isEqual(expected, actual); }
        finally { Arrays.fill(actual, (byte)0); Arrays.fill(expected, (byte)0); }
    }

    private static byte[] derive(char[] password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, 256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        catch (GeneralSecurityException unavailable) { throw new IllegalStateException("PBKDF2 unavailable", unavailable); }
        finally { spec.clearPassword(); }
    }
}
