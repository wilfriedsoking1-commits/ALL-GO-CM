package cm.allgo;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

public class DetailActivity extends AppCompatActivity {

    public static final String EXTRA_DEPARTURE_ID = "departure_id";
    public static final String EXTRA_TARIF_ID = "tarif_id";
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
        setContentView(R.layout.activity_detail);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        String agency = getIntent().getStringExtra(EXTRA_AGENCY);
        String departureId = getIntent().getStringExtra(EXTRA_DEPARTURE_ID);
        String tarifId = getIntent().getStringExtra(EXTRA_TARIF_ID);
        String from = getIntent().getStringExtra(EXTRA_FROM);
        String to = getIntent().getStringExtra(EXTRA_TO);
        String date = getIntent().getStringExtra(EXTRA_DATE);
        String time = getIntent().getStringExtra(EXTRA_TIME);
        int price = getIntent().getIntExtra(EXTRA_PRICE, 0);
        int seats = getIntent().getIntExtra(EXTRA_SEATS, 0);

        ((TextView) findViewById(R.id.textDetailAgency)).setText(
                getString(R.string.detail_agency, agency));
        ((TextView) findViewById(R.id.textDetailRoute)).setText(
                getString(R.string.detail_route, from, to));
        ((TextView) findViewById(R.id.textDetailDate)).setText(
                getString(R.string.detail_date, date));
        ((TextView) findViewById(R.id.textDetailTime)).setText(
                getString(R.string.detail_time, time));
        ((TextView) findViewById(R.id.textDetailPrice)).setText(
                getString(R.string.detail_price, price));
        ((TextView) findViewById(R.id.textDetailSeats)).setText(
                getString(R.string.detail_seats, seats));

        findViewById(R.id.btnBook).setOnClickListener(v -> {
            Intent intent = new Intent(DetailActivity.this, BookingActivity.class);
            intent.putExtra(BookingActivity.EXTRA_DEPARTURE_ID, departureId);
            intent.putExtra(BookingActivity.EXTRA_TARIF_ID, tarifId);
            intent.putExtra(BookingActivity.EXTRA_AGENCY, agency);
            intent.putExtra(BookingActivity.EXTRA_FROM, from);
            intent.putExtra(BookingActivity.EXTRA_TO, to);
            intent.putExtra(BookingActivity.EXTRA_DATE, date);
            intent.putExtra(BookingActivity.EXTRA_TIME, time);
            intent.putExtra(BookingActivity.EXTRA_PRICE, price);
            intent.putExtra(BookingActivity.EXTRA_SEATS, seats);
            startActivity(intent);
        });
    }
}
