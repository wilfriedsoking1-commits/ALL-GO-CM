package cm.allgo;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.File;

import cm.allgo.booking.ApiBookingService;
import cm.allgo.booking.BookingHistoryStore;
import cm.allgo.booking.BookingRecord;
import cm.allgo.booking.BookingResult;
import cm.allgo.booking.BookingService;
import cm.allgo.booking.DemoBookingService;
import cm.allgo.booking.ReceiptPdfGenerator;
import cm.allgo.ui.BaseActivity;

/** Billet et reçu PDF partageable via FileProvider. Annulation possible avant départ (F07). */
public class TicketActivity extends BaseActivity {

    public static final String EXTRA_BOOKING_ID = "booking_id";

    private BookingRecord record;
    private DemoBookingService demoService;
    private ApiBookingService apiService;
    private BookingHistoryStore history;
    private TextView textTicketStatus;
    private TextView textTicketBadge;
    private TextView textTicketNotice;
    private View btnCancelTicket;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_ticket);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        String bookingId = getIntent().getStringExtra(EXTRA_BOOKING_ID);
        history = new BookingHistoryStore(this);
        demoService = new DemoBookingService(this);
        apiService = new ApiBookingService(this);
        record = history.find(bookingId);
        if (record == null) {
            finish();
            return;
        }

        textTicketStatus = findViewById(R.id.textTicketStatus);
        textTicketBadge = findViewById(R.id.textTicketBadge);
        textTicketNotice = findViewById(R.id.textTicketNotice);
        btnCancelTicket = findViewById(R.id.btnCancelTicket);
        textTicketNotice.setText(record.isRemote()
                ? R.string.ticket_notice_server
                : R.string.booking_notice);

        ((TextView) findViewById(R.id.textTicketRef)).setText(
                getString(R.string.confirmation_ref, record.getDisplayReference()));
        ((TextView) findViewById(R.id.textTicketRequest)).setText(
                getString(R.string.confirmation_request_id, record.getRequestId()));
        ((TextView) findViewById(R.id.textTicketAgency)).setText(record.getAgency());
        ((TextView) findViewById(R.id.textTicketRoute)).setText(
                getString(R.string.detail_route, record.getFrom(), record.getTo()));
        ((TextView) findViewById(R.id.textTicketDate)).setText(
                getString(R.string.detail_date, record.getDate()));
        ((TextView) findViewById(R.id.textTicketTime)).setText(
                getString(R.string.detail_time, record.getTime()));
        ((TextView) findViewById(R.id.textTicketPrice)).setText(
                getString(R.string.detail_price, record.getPriceXaf()));
        ((TextView) findViewById(R.id.textTicketSeats)).setText(
                getString(R.string.detail_seats, record.getSeats()));

        findViewById(R.id.btnShareReceipt).setOnClickListener(v -> shareReceipt());
        btnCancelTicket.setOnClickListener(v -> confirmCancel());

        refreshStatus();
    }

    private void refreshStatus() {
        if (record.isCancelled()) {
            textTicketBadge.setText(R.string.status_cancelled);
            textTicketBadge.setBackgroundResource(R.drawable.bg_badge_danger);
            textTicketBadge.setTextColor(getColor(R.color.color_danger));
            btnCancelTicket.setVisibility(View.GONE);
        } else {
            textTicketBadge.setText(R.string.status_confirmed);
            textTicketBadge.setBackgroundResource(R.drawable.bg_badge_success);
            textTicketBadge.setTextColor(getColor(R.color.color_success));
            btnCancelTicket.setVisibility(View.VISIBLE);
        }
    }

    private void confirmCancel() {
        if (record.isCancelled()) {
            Toast.makeText(this, R.string.booking_already_cancelled, Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.cancel_confirm_title)
                .setMessage(R.string.cancel_confirm_message)
                .setPositiveButton(R.string.cancel_yes, (dialog, which) -> cancel())
                .setNegativeButton(R.string.cancel_no, null)
                .show();
    }

    private void cancel() {
        BookingService service = record.isRemote() ? apiService : demoService;
        service.cancelBooking(record.getBookingId(), result -> {
            if (result.getStatus() != BookingResult.Status.CANCELLED) {
                textTicketStatus.setText(getString(R.string.cancel_error,
                        result.getMessage() == null ? "" : result.getMessage()));
                return;
            }
            record = history.find(record.getBookingId());
            if (record == null) {
                finish();
                return;
            }
            textTicketStatus.setText("");
            refreshStatus();
            Toast.makeText(this, R.string.booking_cancelled, Toast.LENGTH_SHORT).show();
        });
    }

    private void shareReceipt() {
        try {
            File pdf = ReceiptPdfGenerator.generate(this, record);
            Uri uri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", pdf);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("application/pdf");
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, getString(R.string.share_receipt)));
        } catch (Exception e) {
            textTicketStatus.setText(getString(R.string.receipt_error, e.getMessage()));
        }
    }

    @Override
    protected void onDestroy() {
        if (apiService != null) apiService.shutdown();
        super.onDestroy();
    }
}
