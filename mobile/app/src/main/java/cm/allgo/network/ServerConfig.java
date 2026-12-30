package cm.allgo.network;

import android.content.Context;
import android.content.SharedPreferences;

/** Adresse du serveur M2 partagée par les écrans (accueil, recherche, authentification). */
public final class ServerConfig {

    public static final String PREFS = "allgo_prefs";
    public static final String KEY_HOST = "server_host";

    /**
     * Aucune adresse n'est codée en dur : l'adresse est saisie à l'écran d'accueil
     * (bouton PING) ou fournie par une configuration explicite de l'appareil.
     */
    private ServerConfig() { }

    public static String host(Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String value = prefs.getString(KEY_HOST, "");
        return value == null ? "" : value.trim();
    }

    public static void save(Context context, String host) {
        context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_HOST, host == null ? "" : host.trim())
                .apply();
    }
}
