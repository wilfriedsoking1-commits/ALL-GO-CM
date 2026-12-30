package cm.allgo.session;

import android.content.Context;
import android.content.SharedPreferences;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Calendar;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Session : jeton renvoyé par le serveur, identité et expiration.
 * Le jeton n'est jamais écrit en clair : il est chiffré avec une clé AndroidKeyStore
 * avant stockage, et gardé en mémoire pendant la vie du processus.
 */
public final class SessionStore {

    private static final String PREFS = "allgo_session";
    private static final String KEY_ENCRYPTED_TOKEN = "token_enc";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_NAME = "display_name";
    private static final String KEY_ROLE = "role";
    private static final String KEY_EXPIRES_AT = "expires_at";

    private static final Pattern EXPIRY_PATTERN = Pattern.compile(
            "(\\d{4})-(\\d{2})-(\\d{2})T(\\d{2}):(\\d{2}):(\\d{2})");

    public static final String ROLE_TRAVELER = "TRAVELER";

    private static volatile String memoryToken;

    private final Context appContext;
    private final SharedPreferences prefs;

    public SessionStore(Context context) {
        appContext = context.getApplicationContext();
        prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void save(String token, String email, String displayName,
                     String role, long expiresAtMillis) {
        String encrypted = TokenCipher.encrypt(appContext, token);
        if (encrypted == null) {
            // Pas de Keystore disponible : on ne persiste aucune session, jamais en clair.
            clear();
            return;
        }
        memoryToken = token;
        prefs.edit()
                .putString(KEY_ENCRYPTED_TOKEN, encrypted)
                .putString(KEY_EMAIL, email)
                .putString(KEY_NAME, displayName)
                .putString(KEY_ROLE, role == null ? ROLE_TRAVELER : role)
                .putLong(KEY_EXPIRES_AT, expiresAtMillis)
                .apply();
    }

    /** Enregistre une session à partir de l'expiration ISO-8601 renvoyée par LOGIN. */
    public void saveFromExpiry(String token, String email, String displayName,
                               String role, String expiresAtIso) {
        long expiresAt = parseExpiry(expiresAtIso);
        if (expiresAt <= System.currentTimeMillis()) {
            // Sécurité : si le format est inattendu, on ne garde pas la session indéfiniment.
            expiresAt = System.currentTimeMillis() + 60L * 60 * 1000;
        }
        save(token, email, displayName, role, expiresAt);
    }

    public boolean isLoggedIn() {
        String token = readToken();
        long expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L);
        if (token == null || token.isEmpty() || expiresAt <= System.currentTimeMillis()) {
            clear();
            return false;
        }
        return true;
    }

    public String getToken() {
        return isLoggedIn() ? readToken() : null;
    }

    /** Retourne le jeton en mémoire ou le déchiffre depuis les préférences. */
    private String readToken() {
        if (memoryToken != null && !memoryToken.isEmpty()) {
            return memoryToken;
        }
        String encrypted = prefs.getString(KEY_ENCRYPTED_TOKEN, null);
        if (encrypted == null || encrypted.isEmpty()) return null;
        memoryToken = TokenCipher.decrypt(appContext, encrypted);
        return memoryToken;
    }

    public String getEmail() {
        return isLoggedIn() ? prefs.getString(KEY_EMAIL, null) : null;
    }

    public String getDisplayName() {
        return isLoggedIn() ? prefs.getString(KEY_NAME, null) : null;
    }

    public String getRole() {
        return isLoggedIn()
                ? prefs.getString(KEY_ROLE, ROLE_TRAVELER)
                : ROLE_TRAVELER;
    }

    public void clear() {
        memoryToken = null;
        prefs.edit().clear().apply();
    }

    /**
     * Clé de stockage des réservations : un compte = un historique.
     * Sans session, les réservations restent en mode invité.
     */
    public static String ownerKey(Context context) {
        SessionStore session = new SessionStore(context);
        String email = session.getEmail();
        if (email == null || email.isEmpty()) {
            return "invite";
        }
        return "u_" + sha256Hex(email.trim().toLowerCase());
    }

    /**
     * Parse l'Instant.toString() du serveur, par exemple 2026-12-06T10:15:30.123Z.
     * java.time n'est pas disponible sous Android 7 (minSdk 24) sans desugaring.
     */
    static long parseExpiry(String iso) {
        if (iso == null) return 0L;
        Matcher matcher = EXPIRY_PATTERN.matcher(iso.trim());
        if (!matcher.find()) return 0L;
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        calendar.clear();
        calendar.set(
                Integer.parseInt(matcher.group(1)),
                Integer.parseInt(matcher.group(2)) - 1,
                Integer.parseInt(matcher.group(3)),
                Integer.parseInt(matcher.group(4)),
                Integer.parseInt(matcher.group(5)),
                Integer.parseInt(matcher.group(6)));
        return calendar.getTimeInMillis();
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(value.hashCode());
        }
    }
}
