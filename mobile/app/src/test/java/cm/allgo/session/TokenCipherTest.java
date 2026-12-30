package cm.allgo.session;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Vérifie le format du jeton chiffré sans dépendre de l'AndroidKeyStore. */
public class TokenCipherTest {

    @Test
    public void packAndUnpackPreserveIvAndCiphertext() {
        byte[] iv = new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12};
        byte[] ciphertext = new byte[]{42, 7, 99, 0, 13};

        byte[] blob = TokenCipher.pack(iv, ciphertext);
        byte[][] parts = TokenCipher.unpack(blob);

        assertArrayEquals(iv, parts[0]);
        assertArrayEquals(ciphertext, parts[1]);
    }

    @Test
    public void unpackRejectsTruncatedBlob() {
        byte[] shortBlob = new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12};
        assertNull(TokenCipher.unpack(shortBlob));
        assertNull(TokenCipher.unpack(null));
    }

    @Test
    public void packRejectsWrongIvLength() {
        assertNull(TokenCipher.pack(new byte[16], new byte[]{1}));
    }
}
