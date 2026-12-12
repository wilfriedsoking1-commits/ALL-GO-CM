package cm.allgo;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

public class SearchActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_search);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        EditText inputFrom = findViewById(R.id.inputFrom);
        EditText inputTo = findViewById(R.id.inputTo);
        EditText inputDate = findViewById(R.id.inputDate);

        findViewById(R.id.btnSearch).setOnClickListener(v -> {
            String from = inputFrom.getText().toString().trim();
            String to = inputTo.getText().toString().trim();
            if (from.isEmpty()) {
                inputFrom.setError(getString(R.string.error_required));
                inputFrom.requestFocus();
                Toast.makeText(this, R.string.error_required, Toast.LENGTH_SHORT).show();
                return;
            }
            if (to.isEmpty()) {
                inputTo.setError(getString(R.string.error_required));
                inputTo.requestFocus();
                Toast.makeText(this, R.string.error_required, Toast.LENGTH_SHORT).show();
                return;
            }
            String date = inputDate.getText().toString().trim();
            if (date.isEmpty()) {
                date = getString(R.string.date_not_specified);
            }
            Intent intent = new Intent(SearchActivity.this, ResultsActivity.class);
            intent.putExtra(ResultsActivity.EXTRA_FROM, from);
            intent.putExtra(ResultsActivity.EXTRA_TO, to);
            intent.putExtra(ResultsActivity.EXTRA_DATE, date);
            startActivity(intent);
        });
    }
}