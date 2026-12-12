package cm.allgo;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONException;

import cm.allgo.booking.BookingHistoryStore;
import cm.allgo.booking.ApiBookingService;
import cm.allgo.booking.BookingRecord;
import cm.allgo.booking.BookingRequest;
import cm.allgo.booking.BookingRequestStore;
import cm.allgo.booking.BookingResult;
import cm.allgo.booking.BookingService;
import cm.allgo.booking.DemoBookingService;
import cm.allgo.model.Offer;

/** Écran Réservation : garde le même UUID tant que le résultat n'est pas sûr. */
public class BookingActivity extends AppCompatActivity {

    public static final String EXTRA_DEPARTURE_ID = "departure_id";
    public static final String EXTRA_TARIF_ID = "tarif_id";
    public static final String EXTRA_AGENCY = "agency";
    public static final String EXTRA_FROM = "from";
    public static final String EXTRA_TO = "to";
    public static final String EXTRA_DATE = "date";
    public static final String EXTRA_TIME = "time";
    public static final String EXTRA_PRICE = "price";
    public static final String EXTRA_SEATS = "seats";

    private BookingRequestStore store;
    private BookingService service;
    private Offer offer;
    private String requestId;

    private ProgressBar progress;
    private TextView textStatus;
    private Button btnCheck;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_booking);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        offer = new Offer(
                getIntent().getStringExtra(EXTRA_DEPARTURE_ID),
                getIntent().getStringExtra(EXTRA_TARIF_ID),
                getIntent().getStringExtra(EXTRA_AGENCY),
                getIntent().getStringExtra(EXTRA_FROM),
                getIntent().getStringExtra(EXTRA_TO),
                getIntent().getStringExtra(EXTRA_DATE),
                getIntent().getStringExtra(EXTRA_TIME),
                getIntent().getIntExtra(EXTRA_PRICE, 0),
                getIntent().getIntExtra(EXTRA_SEATS, 0));

        progress = findViewById(R.id.progressBooking);
        textStatus = findViewById(R.id.textBookingStatus);
        btnCheck = findViewById(R.id.btnCheckStatus);

        ((TextView) findViewById(R.id.textBookAgency)).setText(offer.getAgencyName());
        ((TextView) findViewById(R.id.textBookRoute)).setText(
                getString(R.string.detail_route, offer.getFrom(), offer.getTo()));
        ((TextView) findViewById(R.id.textBookDate)).setText(
                getString(R.string.detail_date, offer.getDate()));
        ((TextView) findViewById(R.id.textBookTime)).setText(
                getString(R.string.detail_time, offer.getDepartureTime()));
        ((TextView) findViewById(R.id.textBookPrice)).setText(
                getString(R.string.detail_price, offer.getPriceXaf()));
        ((TextView) findViewById(R.id.textBookSeats)).setText(
                getString(R.string.detail_seats, offer.getSeatsLeft()));

        store = new BookingRequestStore(this);
        service = offer.isServerOffer()
                ? new ApiBookingService(this)
                : new DemoBookingService(this);

        if (store.hasPendingFor(offer)) {
            textStatus.setText(R.string.booking_pending);
            btnCheck.setVisibility(View.VISIBLE);
        }

        findViewById(R.id.btnBookConfirm).setOnClickListener(v -> submit());
        btnCheck.setOnClickListener(v -> checkStatus());
    }

    private void submit() {
        BookingRequest request = store.getOrCreate(offer);
        requestId = request.getRequestId();
        boolean simulateLost =
                ((CheckBox) findViewById(R.id.checkSimulateLost)).isChecked();
        showLoading();
        service.createBooking(request, simulateLost, result -> {
            hideLoading();
            handle(result);
        });
    }

    private void checkStatus() {
        String id = requestId != null ? requestId : store.pendingRequestId();
        if (id == null) return;
        requestId = id;
        showLoading();
        service.checkStatus(id, result -> {
            hideLoading();
            handle(result);
        });
    }

    private void handle(BookingResult result) {
        if (result.getStatus() == BookingResult.Status.CONFIRMED) {
            BookingRecord record = new BookingRecord(
                    result.getBookingId(),
                    requestId,
                    offer.getAgencyName(),
                    offer.getFrom(),
                    offer.getTo(),
                    offer.getDate(),
                    offer.getDepartureTime(),
                    offer.getPriceXaf(),
                    offer.getSeatsLeft());
            try {
                new BookingHistoryStore(this).save(record);
            } catch (JSONException e) {
                textStatus.setText(R.string.booking_history_error);
            }
            store.markResolved();
            goToConfirmation(result.getBookingId());
        } else {
            textStatus.setText(getString(R.string.booking_unknown, result.getMessage()));
            btnCheck.setVisibility(View.VISIBLE);
        }
    }

    private void goToConfirmation(String bookingId) {
        Intent intent = new Intent(this, ConfirmationActivity.class);
        intent.putExtra(ConfirmationActivity.EXTRA_BOOKING_ID, bookingId);
        intent.putExtra(ConfirmationActivity.EXTRA_REQUEST_ID, requestId);
        intent.putExtra(ConfirmationActivity.EXTRA_AGENCY, offer.getAgencyName());
        intent.putExtra(ConfirmationActivity.EXTRA_FROM, offer.getFrom());
        intent.putExtra(ConfirmationActivity.EXTRA_TO, offer.getTo());
        intent.putExtra(ConfirmationActivity.EXTRA_DATE, offer.getDate());
        intent.putExtra(ConfirmationActivity.EXTRA_TIME, offer.getDepartureTime());
        intent.putExtra(ConfirmationActivity.EXTRA_PRICE, offer.getPriceXaf());
        intent.putExtra(ConfirmationActivity.EXTRA_SEATS, offer.getSeatsLeft());
        startActivity(intent);
        finish();
    }

    private void showLoading() {
        progress.setVisibility(View.VISIBLE);
        textStatus.setText(R.string.booking_sending);
        btnCheck.setVisibility(View.GONE);
    }

    private void hideLoading() {
        progress.setVisibility(View.GONE);
    }

    @Override
    protected void onDestroy() {
        if (service instanceof ApiBookingService) {
            ((ApiBookingService) service).shutdown();
        }
        super.onDestroy();
    }
}
