package cm.allgo.session;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Chiffre le jeton de session avec une clé AES-256-GCM hébergée par l'AndroidKeyStore.
 * Aucun repli en clair : si le Keystore est indisponible, le jeton n'est pas conservé.
 */
final class TokenCipher {

    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String ALIAS = "allgo_session_token_key";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;

    private TokenCipher() { }

    static String encrypt(Context context, String token) {
        if (token == null || token.isEmpty()) return null;
        SecretKey key = key();
        if (key == null) return null;
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] iv = cipher.getIV();
            if (iv == null || iv.length != IV_LENGTH) return null;
            byte[] encrypted = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
            return Base64.encodeToString(pack(iv, encrypted), Base64.NO_WRAP);
        } catch (GeneralSecurityException e) {
            return null;
        }
    }

    static String decrypt(Context context, String encoded) {
        if (encoded == null || encoded.isEmpty()) return null;
        SecretKey key = key();
        if (key == null) return null;
        try {
            byte[][] parts = unpack(Base64.decode(encoded, Base64.NO_WRAP));
            if (parts == null) return null;
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, parts[0]));
            return new String(cipher.doFinal(parts[1]), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return null;
        }
    }

    /** Concatène l'IV et le chiffré ; format testable sans appareil Android. */
    static byte[] pack(byte[] iv, byte[] ciphertext) {
        if (iv == null || iv.length != IV_LENGTH || ciphertext == null) return null;
        byte[] blob = new byte[IV_LENGTH + ciphertext.length];
        System.arraycopy(iv, 0, blob, 0, IV_LENGTH);
        System.arraycopy(ciphertext, 0, blob, IV_LENGTH, ciphertext.length);
        return blob;
    }

    /** Sépare l'IV (12 octets) du chiffré ; renvoie null si le format est invalide. */
    static byte[][] unpack(byte[] blob) {
        if (blob == null || blob.length <= IV_LENGTH) return null;
        byte[] iv = new byte[IV_LENGTH];
        byte[] ciphertext = new byte[blob.length - IV_LENGTH];
        System.arraycopy(blob, 0, iv, 0, IV_LENGTH);
        System.arraycopy(blob, IV_LENGTH, ciphertext, 0, ciphertext.length);
        return new byte[][]{iv, ciphertext};
    }

    private static SecretKey key() {
        try {
            KeyStore store = KeyStore.getInstance(KEYSTORE);
            store.load(null);
            KeyStore.Entry entry = store.getEntry(ALIAS, null);
            if (entry instanceof KeyStore.SecretKeyEntry) {
                return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
            }
            KeyGenerator generator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
            KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build();
            generator.init(spec);
            return generator.generateKey();
        } catch (GeneralSecurityException | IOException e) {
            return null;
        }
    }
}
