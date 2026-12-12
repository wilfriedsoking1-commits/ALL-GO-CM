package cm.allgo;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONException;

import cm.allgo.booking.ApiBookingService;
import cm.allgo.booking.BookingHistoryStore;
import cm.allgo.booking.BookingRecord;
import cm.allgo.booking.BookingRequest;
import cm.allgo.booking.BookingRequestStore;
import cm.allgo.booking.BookingResult;
import cm.allgo.booking.BookingService;
import cm.allgo.booking.DemoBookingService;
import cm.allgo.model.Offer;
import cm.allgo.network.ServerConfig;
import cm.allgo.session.SessionStore;
import cm.allgo.ui.BaseActivity;

/** Écran Réservation : serveur réel pour les offres serveur, démo sinon. */
public class BookingActivity extends BaseActivity {

    public static final String EXTRA_OFFER_ID = "offerId";
    public static final String EXTRA_TARIF_ID = "tarifId";
    public static final String EXTRA_AGENCY = "agency";
    public static final String EXTRA_FROM = "from";
    public static final String EXTRA_TO = "to";
    public static final String EXTRA_DATE = "date";
    public static final String EXTRA_TIME = "time";
    public static final String EXTRA_PRICE = "price";
    public static final String EXTRA_SEATS = "seats";

    private BookingRequestStore store;
    private DemoBookingService demoService;
    private ApiBookingService apiService;
    private BookingService service;

    private Offer offer;
    private String requestId;
    private boolean serverOffer;
    private boolean serverReady;
    private boolean submitting;

    private ProgressBar progress;
    private TextView textStatus;
    private TextView textNotice;
    private Button btnConfirm;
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
                getIntent().getStringExtra(EXTRA_OFFER_ID),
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
        textNotice = findViewById(R.id.textBookNotice);
        btnConfirm = findViewById(R.id.btnBookConfirm);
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
        demoService = new DemoBookingService(this);
        apiService = new ApiBookingService(this);

        btnConfirm.setOnClickListener(v -> submit());
        btnCheck.setOnClickListener(v -> checkStatus());
        configureMode();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (offer != null && !submitting) {
            configureMode();
        }
    }

    /** Choisit serveur/démo et adapte le bouton selon la connexion. */
    private void configureMode() {
        serverOffer = offer.isServerOffer();
        btnCheck.setVisibility(View.GONE);

        if (!serverOffer) {
            serverReady = true;
            service = demoService;
            textNotice.setText(R.string.booking_notice);
            textStatus.setText("");
            btnConfirm.setText(R.string.btn_book);
            btnConfirm.setEnabled(true);
            btnConfirm.setOnClickListener(v -> submit());
            showPendingIfAny();
            return;
        }

        textNotice.setText(R.string.booking_server_notice);
        if (ServerConfig.host(this).isEmpty()) {
            serverReady = false;
            textStatus.setText(R.string.booking_error_no_server);
            btnConfirm.setEnabled(false);
            return;
        }
        if (!new SessionStore(this).isLoggedIn()) {
            serverReady = false;
            textStatus.setText(R.string.booking_login_required);
            btnConfirm.setText(R.string.btn_login_open);
            btnConfirm.setEnabled(true);
            btnConfirm.setOnClickListener(v ->
                    startActivity(new Intent(this, AuthActivity.class)));
            return;
        }

        serverReady = true;
        service = apiService;
        textStatus.setText("");
        btnConfirm.setText(R.string.btn_book);
        btnConfirm.setEnabled(true);
        btnConfirm.setOnClickListener(v -> submit());
        showPendingIfAny();
    }

    private void showPendingIfAny() {
        if (store.hasPendingFor(offer)) {
            textStatus.setText(R.string.booking_pending);
            btnCheck.setVisibility(View.VISIBLE);
        }
    }

    private void submit() {
        if (!serverReady || service == null) return;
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
        if (!serverReady || service == null) return;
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
        switch (result.getStatus()) {
            case CONFIRMED:
                saveRecord(result);
                store.markResolved();
                goToConfirmation(result);
                break;
            case CANCELLED:
                textStatus.setText(R.string.booking_cancelled);
                store.markResolved();
                break;
            case FAILED:
                textStatus.setText(getString(R.string.booking_failed,
                        safeMessage(result.getMessage())));
                store.markResolved();
                break;
            default:
                textStatus.setText(getString(R.string.booking_unknown,
                        safeMessage(result.getMessage())));
                btnCheck.setVisibility(View.VISIBLE);
                break;
        }
    }

    private void saveRecord(BookingResult result) {
        BookingRecord record = new BookingRecord(
                result.getBookingId(),
                requestId,
                offer.getAgencyName(),
                offer.getFrom(),
                offer.getTo(),
                offer.getDate(),
                offer.getDepartureTime(),
                offer.getPriceXaf(),
                offer.getSeatsLeft(),
                BookingRecord.STATUS_CONFIRMED,
                null,
                result.getReference(),
                serverOffer);
        try {
            new BookingHistoryStore(this).save(record);
        } catch (JSONException e) {
            textStatus.setText(R.string.booking_history_error);
        }
    }

    private void goToConfirmation(BookingResult result) {
        String display = result.getReference() == null || result.getReference().trim().isEmpty()
                ? result.getBookingId()
                : result.getReference();
        Intent intent = new Intent(this, ConfirmationActivity.class);
        intent.putExtra(ConfirmationActivity.EXTRA_BOOKING_ID, display);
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

    private String safeMessage(String message) {
        return message == null || message.trim().isEmpty()
                ? getString(R.string.booking_error_server)
                : message;
    }

    private void showLoading() {
        submitting = true;
        progress.setVisibility(View.VISIBLE);
        textStatus.setText(R.string.booking_sending);
        btnCheck.setVisibility(View.GONE);
        btnConfirm.setEnabled(false);
    }

    private void hideLoading() {
        submitting = false;
        progress.setVisibility(View.GONE);
        btnConfirm.setEnabled(true);
    }

    @Override
    protected void onDestroy() {
        if (apiService != null) apiService.shutdown();
        super.onDestroy();
    }
}
