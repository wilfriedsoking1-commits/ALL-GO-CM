package cm.allgo.network;

import android.content.Context;
import android.content.SharedPreferences;

/** Adresse du serveur M2 partagée par les écrans (accueil, recherche, authentification). */
public final class ServerConfig {

    public static final String PREFS = "allgo_prefs";
    public static final String KEY_HOST = "server_host";

    /**
     * Adresse du serveur ALL GO CM utilisée tant qu'aucune adresse n'a été
     * saisie dans l'application. Modifiable à l'écran d'accueil (bouton Tester).
     */
    public static final String DEFAULT_HOST = "172.20.10.3";

    private ServerConfig() { }

    public static String host(Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String value = prefs.getString(KEY_HOST, "");
        if (value == null || value.trim().isEmpty()) {
            return DEFAULT_HOST;
        }
        return value.trim();
    }

    public static void save(Context context, String host) {
        context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_HOST, host == null ? "" : host.trim())
                .apply();
    }
}
