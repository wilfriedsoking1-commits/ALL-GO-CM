package cm.allgo;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

/** Confirmation d'une réservation de démonstration. */
public class ConfirmationActivity extends AppCompatActivity {

    public static final String EXTRA_BOOKING_ID = "booking_id";
    public static final String EXTRA_REQUEST_ID = "request_id";
    public static final String EXTRA_AGENCY = "agency";
    public static final String EXTRA_FROM = "from";
    public static final String EXTRA_TO = "to";
    public static final String EXTRA_DATE = "date";
    public static final String EXTRA_TIME = "time";
    public static final String EXTRA_PRICE = "price";
    public static final String EXTRA_SEATS = "seats";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_confirmation);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        String bookingId = getIntent().getStringExtra(EXTRA_BOOKING_ID);
        String requestId = getIntent().getStringExtra(EXTRA_REQUEST_ID);
        String agency = getIntent().getStringExtra(EXTRA_AGENCY);
        String from = getIntent().getStringExtra(EXTRA_FROM);
        String to = getIntent().getStringExtra(EXTRA_TO);
        String date = getIntent().getStringExtra(EXTRA_DATE);
        String time = getIntent().getStringExtra(EXTRA_TIME);
        int price = getIntent().getIntExtra(EXTRA_PRICE, 0);
        int seats = getIntent().getIntExtra(EXTRA_SEATS, 0);

        ((TextView) findViewById(R.id.textBookingRef)).setText(
                getString(R.string.confirmation_ref, bookingId));
        ((TextView) findViewById(R.id.textRequestRef)).setText(
                getString(R.string.confirmation_request_id, requestId));
        ((TextView) findViewById(R.id.textConfAgency)).setText(agency);
        ((TextView) findViewById(R.id.textConfRoute)).setText(
                getString(R.string.detail_route, from, to));
        ((TextView) findViewById(R.id.textConfDate)).setText(
                getString(R.string.detail_date, date));
        ((TextView) findViewById(R.id.textConfTime)).setText(
                getString(R.string.detail_time, time));
        ((TextView) findViewById(R.id.textConfPrice)).setText(
                getString(R.string.detail_price, price));
        ((TextView) findViewById(R.id.textConfSeats)).setText(
                getString(R.string.detail_seats, seats));

        findViewById(R.id.btnDone).setOnClickListener(v -> {
            Intent intent = new Intent(this, ResultsActivity.class);
            intent.putExtra(ResultsActivity.EXTRA_FROM, from);
            intent.putExtra(ResultsActivity.EXTRA_TO, to);
            intent.putExtra(ResultsActivity.EXTRA_DATE, date);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            finish();
        });
    }
}
