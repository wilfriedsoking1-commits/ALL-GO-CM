package cm.allgo;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import cm.allgo.network.ApiClient;
import cm.allgo.network.ApiResult;

public class MainActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "allgo_prefs";
    private static final String KEY_SERVER_HOST = "server_host";

    private ApiClient apiClient;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        EditText inputHost = findViewById(R.id.inputServerHost);
        TextView status = findViewById(R.id.textConnectionStatus);
        inputHost.setText(prefs.getString(KEY_SERVER_HOST, ""));

        apiClient = new ApiClient();

        findViewById(R.id.btnOpenSearch).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, SearchActivity.class)));

        findViewById(R.id.btnMyBookings).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, MyBookingsActivity.class)));

        findViewById(R.id.btnNearby).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, NearbyAgenciesActivity.class)));

        findViewById(R.id.btnPing).setOnClickListener(v -> {
            String host = inputHost.getText().toString().trim();
            if (host.isEmpty()) {
                status.setText(R.string.server_host_required);
                inputHost.requestFocus();
                return;
            }
            prefs.edit().putString(KEY_SERVER_HOST, host).apply();
            apiClient.configure(host, ApiClient.DEFAULT_PORT);
            status.setText(R.string.ping_sending);
            apiClient.ping((ApiResult result) -> {
                if (result.isOk()) {
                    status.setText(R.string.server_connected);
                } else {
                    status.setText(getString(R.string.ping_failed, result.getLabel()));
                }
            });
        });
    }

    @Override
    protected void onDestroy() {
        if (apiClient != null) apiClient.shutdown();
        super.onDestroy();
    }
}
