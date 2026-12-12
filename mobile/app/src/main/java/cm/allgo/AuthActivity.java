package cm.allgo;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;

import cm.allgo.network.ApiClient;
import cm.allgo.network.ServerConfig;
import cm.allgo.session.AuthResult;
import cm.allgo.session.ServerAuthService;
import cm.allgo.session.SessionStore;

/** Inscription (F01) et connexion (F02) contre le serveur réel. */
public class AuthActivity extends AppCompatActivity {

    private ServerAuthService authService;

    private EditText inputName;
    private EditText inputEmail;
    private EditText inputPassword;
    private View labelName;
    private MaterialButton btnSubmit;
    private TextView textAuthTitle;
    private TextView textAuthError;
    private TextView textAuthServer;

    private boolean registerMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_auth);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        authService = new ServerAuthService(this);

        inputName = findViewById(R.id.inputName);
        inputEmail = findViewById(R.id.inputEmail);
        inputPassword = findViewById(R.id.inputPassword);
        labelName = findViewById(R.id.labelName);
        btnSubmit = findViewById(R.id.btnSubmit);
        textAuthTitle = findViewById(R.id.textAuthTitle);
        textAuthError = findViewById(R.id.textAuthError);
        textAuthServer = findViewById(R.id.textAuthServer);

        String host = ServerConfig.host(this);
        textAuthServer.setText(host.isEmpty()
                ? getString(R.string.auth_server_missing)
                : getString(R.string.auth_server_ok, host, ApiClient.DEFAULT_PORT));

        MaterialButtonToggleGroup toggle = findViewById(R.id.toggleAuthMode);
        toggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            registerMode = checkedId == R.id.btnModeRegister;
            applyMode();
        });
        toggle.check(R.id.btnModeLogin);

        btnSubmit.setOnClickListener(v -> submit());
    }

    private void applyMode() {
        textAuthTitle.setText(registerMode
                ? R.string.auth_register_title
                : R.string.auth_login_title);
        btnSubmit.setText(registerMode ? R.string.btn_register : R.string.btn_login);
        int nameVisibility = registerMode ? View.VISIBLE : View.GONE;
        labelName.setVisibility(nameVisibility);
        inputName.setVisibility(nameVisibility);
        hideError();
    }

    private void submit() {
        String name = inputName.getText().toString().trim();
        String email = inputEmail.getText().toString().trim();
        String password = inputPassword.getText().toString();

        if (registerMode && name.isEmpty()) {
            inputName.setError(getString(R.string.auth_error_name));
            inputName.requestFocus();
            return;
        }
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            inputEmail.setError(getString(R.string.auth_error_email));
            inputEmail.requestFocus();
            return;
        }
        if (registerMode ? password.length() < 12 : password.isEmpty()) {
            inputPassword.setError(getString(R.string.auth_error_password));
            inputPassword.requestFocus();
            return;
        }

        hideError();
        btnSubmit.setEnabled(false);
        btnSubmit.setText(R.string.auth_working);

        ServerAuthService.Callback callback = result -> {
            btnSubmit.setEnabled(true);
            btnSubmit.setText(registerMode ? R.string.btn_register : R.string.btn_login);
            if (isFinishing() || isDestroyed()) return;

            if (result.isSuccess()) {
                SessionStore session = new SessionStore(this);
                String displayName = session.getDisplayName();
                Toast.makeText(this,
                        getString(R.string.auth_success,
                                displayName == null ? email : displayName),
                        Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
                return;
            }
            showResultError(result);
        };

        if (registerMode) {
            authService.register(name, email, password, callback);
        } else {
            authService.login(email, password, callback);
        }
    }

    private void showResultError(AuthResult result) {
        switch (result.getStatus()) {
            case EMAIL_EXISTS:
                showError(getString(R.string.auth_error_exists));
                break;
            case INVALID_CREDENTIALS:
                showError(getString(R.string.auth_error_credentials));
                break;
            default:
                String detail = result.getMessage();
                showError(TextUtils.isEmpty(detail)
                        ? getString(R.string.auth_error_generic, "erreur")
                        : detail);
                break;
        }
    }

    private void showError(String message) {
        textAuthError.setText(message);
        textAuthError.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        textAuthError.setText("");
        textAuthError.setVisibility(View.GONE);
    }

    @Override
    protected void onDestroy() {
        if (authService != null) authService.shutdown();
        super.onDestroy();
    }
}
