package cm.allgo.session;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

import cm.allgo.R;
import cm.allgo.network.ApiClient;
import cm.allgo.network.ApiResult;
import cm.allgo.network.ServerConfig;

/**
 * Inscription (F01), connexion (F02) et déconnexion contre le serveur réel.
 * REGISTER renvoie seulement l'userId : on enchaîne donc sur LOGIN pour obtenir
 * le sessionToken et son expiration. Aucun compte n'est stocké localement.
 */
public final class ServerAuthService {

    public interface Callback {
        void onResult(AuthResult result);
    }

    private static final String PROFILE_PREFS = "allgo_profiles";
    private static final String PROFILE_PREFIX = "name_";

    private final Context context;
    private final ApiClient api = new ApiClient();
    private final SessionStore session;
    private final SharedPreferences profiles;

    public ServerAuthService(Context context) {
        this.context = context.getApplicationContext();
        this.session = new SessionStore(this.context);
        this.profiles = this.context
                .getSharedPreferences(PROFILE_PREFS, Context.MODE_PRIVATE);
    }

    public boolean hasServer() {
        return !ServerConfig.host(context).isEmpty();
    }

    public void register(String displayName, String email, String password, Callback callback) {
        String host = ServerConfig.host(context);
        if (host.isEmpty()) {
            deliver(callback, missingServer());
            return;
        }
        String normalizedEmail = normalize(email);
        String name = displayName == null ? "" : displayName.trim();

        api.configure(host, ApiClient.DEFAULT_PORT);
        api.register(normalizedEmail, name, password, result -> {
            if (!result.isOk()) {
                deliver(callback, mapRegisterError(result));
                return;
            }
            // Le nom n'est pas renvoyé par LOGIN : on le mémorise pour ce compte local.
            profiles.edit().putString(PROFILE_PREFIX + normalizedEmail, name).apply();
            loginWith(name, normalizedEmail, password, callback);
        });
    }

    public void login(String email, String password, Callback callback) {
        if (!hasServer()) {
            deliver(callback, missingServer());
            return;
        }
        String normalizedEmail = normalize(email);
        String name = profiles.getString(PROFILE_PREFIX + normalizedEmail,
                fallbackName(normalizedEmail));
        loginWith(name, normalizedEmail, password, callback);
    }

    public void logout(Callback callback) {
        final String token = session.getToken();
        final String host = ServerConfig.host(context);

        // On ferme la session locale immédiatement ; le serveur est révoqué en arrière-plan.
        session.clear();
        api.setSessionToken(null);
        deliver(callback, AuthResult.success());

        if (token != null && !host.isEmpty()) {
            ApiClient revoker = new ApiClient();
            revoker.configure(host, ApiClient.DEFAULT_PORT);
            revoker.setSessionToken(token);
            revoker.logout(result -> revoker.shutdown());
        }
    }

    public void shutdown() {
        api.shutdown();
    }

    private void loginWith(String displayName, String email, String password, Callback callback) {
        String host = ServerConfig.host(context);
        api.configure(host, ApiClient.DEFAULT_PORT);
        api.login(email, password, result -> {
            if (!result.isOk()) {
                deliver(callback, mapLoginError(result));
                return;
            }
            try {
                JSONObject data = new JSONObject(result.getData());
                String token = data.optString("sessionToken", "");
                if (token.isEmpty()) {
                    deliver(callback,
                            AuthResult.error(context.getString(R.string.auth_error_bad_session)));
                    return;
                }
                session.saveFromExpiry(token, email, displayName,
                        SessionStore.ROLE_TRAVELER, data.optString("expiresAt", ""));
                api.setSessionToken(token);
                profiles.edit().putString(PROFILE_PREFIX + email, displayName).apply();
                deliver(callback, AuthResult.success());
            } catch (JSONException e) {
                deliver(callback,
                        AuthResult.error(context.getString(R.string.auth_error_bad_session)));
            }
        });
    }

    private AuthResult missingServer() {
        return AuthResult.error(context.getString(R.string.auth_error_server_missing));
    }

    private AuthResult mapRegisterError(ApiResult result) {
        if (result.getKind() == ApiResult.Kind.TIMEOUT) {
            return AuthResult.error(context.getString(R.string.auth_error_server_unreachable));
        }
        if (result.getKind() == ApiResult.Kind.INVALID_RESPONSE) {
            return AuthResult.error(result.getLabel());
        }
        if ("RATE_LIMITED".equals(result.getCode())) {
            return AuthResult.error(context.getString(R.string.auth_error_rate_limited));
        }
        String serverMessage = result.getMessage() == null ? "" : result.getMessage();
        if ("BAD_REQUEST".equals(result.getCode())
                && serverMessage.toLowerCase(Locale.ROOT).contains("email")) {
            return AuthResult.emailExists(context.getString(R.string.auth_error_exists));
        }
        String detail = serverMessage.isEmpty() ? result.getLabel() : serverMessage;
        return AuthResult.error(
                context.getString(R.string.auth_error_register_rejected, detail));
    }

    private AuthResult mapLoginError(ApiResult result) {
        if (result.getKind() == ApiResult.Kind.TIMEOUT) {
            return AuthResult.error(context.getString(R.string.auth_error_server_unreachable));
        }
        if (result.getKind() == ApiResult.Kind.INVALID_RESPONSE) {
            return AuthResult.error(result.getLabel());
        }
        if ("RATE_LIMITED".equals(result.getCode())) {
            return AuthResult.error(context.getString(R.string.auth_error_rate_limited));
        }
        if ("UNAUTHENTICATED".equals(result.getCode())) {
            return AuthResult.invalidCredentials(
                    context.getString(R.string.auth_error_credentials));
        }
        String serverMessage = result.getMessage() == null ? "" : result.getMessage();
        String detail = serverMessage.isEmpty() ? result.getLabel() : serverMessage;
        return AuthResult.error(context.getString(R.string.auth_error_generic, detail));
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    /** Nom lisible quand le serveur ne le renvoie pas : "awa.n" -> "Awa n". */
    private static String fallbackName(String email) {
        int at = email.indexOf('@');
        String local = at > 0 ? email.substring(0, at) : email;
        local = local.replace('.', ' ').replace('_', ' ').replace('-', ' ').trim();
        if (local.isEmpty()) return email;
        return Character.toUpperCase(local.charAt(0)) + local.substring(1);
    }

    private void deliver(Callback callback, AuthResult result) {
        if (callback != null) callback.onResult(result);
    }
}
