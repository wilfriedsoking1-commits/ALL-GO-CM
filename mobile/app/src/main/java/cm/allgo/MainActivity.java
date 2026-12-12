package cm.allgo;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;

import cm.allgo.network.ApiClient;
import cm.allgo.network.ApiResult;
import cm.allgo.network.ServerConfig;
import cm.allgo.session.ServerAuthService;
import cm.allgo.session.SessionStore;

public class MainActivity extends AppCompatActivity {

    private ApiClient apiClient;
    private ServerAuthService authService;
    private SessionStore session;

    private TextView textAccountName;
    private TextView textAccountHint;
    private MaterialButton btnAccountAction;
    private MaterialButton btnOpenAdmin;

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

        authService = new ServerAuthService(this);
        session = new SessionStore(this);

        textAccountName = findViewById(R.id.textAccountName);
        textAccountHint = findViewById(R.id.textAccountHint);
        btnAccountAction = findViewById(R.id.btnAccountAction);
        btnOpenAdmin = findViewById(R.id.btnOpenAdmin);

        EditText inputHost = findViewById(R.id.inputServerHost);
        TextView status = findViewById(R.id.textConnectionStatus);
        inputHost.setText(ServerConfig.host(this));

        apiClient = new ApiClient();

        findViewById(R.id.btnOpenSearch).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, SearchActivity.class)));

        findViewById(R.id.btnMyBookings).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, MyBookingsActivity.class)));

        findViewById(R.id.btnNearby).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, NearbyAgenciesActivity.class)));

        btnAccountAction.setOnClickListener(v -> onAccountAction());
        btnOpenAdmin.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, AdminActivity.class)));

        findViewById(R.id.btnPing).setOnClickListener(v -> {
            String host = inputHost.getText().toString().trim();
            if (host.isEmpty()) {
                status.setText(R.string.server_host_required);
                inputHost.requestFocus();
                return;
            }
            ServerConfig.save(this, host);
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
    protected void onResume() {
        super.onResume();
        refreshAccount();
    }

    private void refreshAccount() {
        if (textAccountName == null || textAccountHint == null || btnAccountAction == null) {
            return;
        }
        if (session != null && session.isLoggedIn()) {
            String name = session.getDisplayName();
            String email = session.getEmail();
            if (name == null || name.trim().isEmpty()) {
                name = email;
            }
            textAccountName.setText(name);
            textAccountHint.setText(email == null ? "" : email);
            btnAccountAction.setText(R.string.btn_logout);
            btnOpenAdmin.setVisibility(View.VISIBLE);
        } else {
            textAccountName.setText(R.string.account_guest);
            textAccountHint.setText(R.string.account_guest_hint);
            btnAccountAction.setText(R.string.btn_login_open);
            btnOpenAdmin.setVisibility(View.GONE);
        }
    }

    private void onAccountAction() {
        if (session == null || !session.isLoggedIn()) {
            startActivity(new Intent(MainActivity.this, AuthActivity.class));
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.logout_confirm_title)
                .setMessage(R.string.logout_confirm_message)
                .setPositiveButton(R.string.logout_yes, (dialog, which) -> logout())
                .setNegativeButton(R.string.cancel_no, null)
                .show();
    }

    private void logout() {
        btnAccountAction.setEnabled(false);
        authService.logout(result -> {
            if (isFinishing() || isDestroyed()) return;
            btnAccountAction.setEnabled(true);
            refreshAccount();
            Toast.makeText(this, R.string.logged_out, Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    protected void onDestroy() {
        if (authService != null) authService.shutdown();
        if (apiClient != null) apiClient.shutdown();
        super.onDestroy();
    }
}
