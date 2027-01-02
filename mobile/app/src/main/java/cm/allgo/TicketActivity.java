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
import cm.allgo.booking.BookingResult;
import cm.allgo.booking.ReceiptPdfGenerator;
import cm.allgo.booking.ServerBookingHistory;
import cm.allgo.model.BookingReceipt;
import cm.allgo.network.BookingMapper;
import cm.allgo.ui.BaseActivity;

/** Billet et « Reçu de réservation » PDF lus sur le serveur (F07/M1-S5). */
public class TicketActivity extends BaseActivity {

    public static final String EXTRA_BOOKING_ID = "booking_id";

    private String bookingId;
    private BookingReceipt receipt;
    private ServerBookingHistory history;
    private ApiBookingService apiService;
    private TextView textTicketStatus;
    private TextView textTicketBadge;
    private TextView textTicketNotice;
    private View btnShareReceipt;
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

        bookingId = getIntent().getStringExtra(EXTRA_BOOKING_ID);
        if (bookingId == null || bookingId.trim().isEmpty()) {
            finish();
            return;
        }
        history = new ServerBookingHistory(this);
        apiService = new ApiBookingService(this);

        textTicketStatus = findViewById(R.id.textTicketStatus);
        textTicketBadge = findViewById(R.id.textTicketBadge);
        textTicketNotice = findViewById(R.id.textTicketNotice);
        btnShareReceipt = findViewById(R.id.btnShareReceipt);
        btnCancelTicket = findViewById(R.id.btnCancelTicket);
        btnShareReceipt.setOnClickListener(v -> shareReceipt());
        btnCancelTicket.setOnClickListener(v -> confirmCancel());

        load();
    }

    /** Charge GET_BOOKING_RECEIPT : le reçu serveur est la seule source du billet. */
    private void load() {
        textTicketStatus.setText("");
        textTicketNotice.setText(R.string.ticket_loading);
        btnShareReceipt.setEnabled(false);
        btnCancelTicket.setVisibility(View.GONE);
        history.getReceipt(bookingId, (loaded, error) -> {
            if (loaded == null) {
                receipt = null;
                textTicketNotice.setText(getString(R.string.ticket_error,
                        error == null ? "" : error));
                return;
            }
            receipt = loaded;
            String[] when = BookingMapper.splitDepartureAt(receipt.getDepartureAt());
            textTicketNotice.setText(R.string.receipt_not_unpaid);
            ((TextView) findViewById(R.id.textTicketRef)).setText(
                    getString(R.string.confirmation_ref, receipt.getReference()));
            ((TextView) findViewById(R.id.textTicketRequest)).setText(
                    getString(R.string.receipt_passenger, receipt.getPassengerDisplayName()));
            ((TextView) findViewById(R.id.textTicketAgency)).setText(receipt.getAgencyName());
            ((TextView) findViewById(R.id.textTicketRoute)).setText(
                    getString(R.string.detail_route, receipt.getOrigin(), receipt.getDestination()));
            ((TextView) findViewById(R.id.textTicketDate)).setText(
                    when[0].isEmpty() ? "" : getString(R.string.detail_date, when[0]));
            ((TextView) findViewById(R.id.textTicketTime)).setText(
                    when[1].isEmpty() ? "" : getString(R.string.detail_time, when[1]));
            ((TextView) findViewById(R.id.textTicketPrice)).setText(
                    getString(R.string.detail_price, receipt.getPriceXaf()));
            ((TextView) findViewById(R.id.textTicketSeats)).setText(
                    getString(R.string.receipt_category, receipt.getCategory()));
            btnShareReceipt.setEnabled(true);
            refreshStatus();
        });
    }

    private void refreshStatus() {
        if (receipt == null || receipt.isCancelled()) {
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
        if (receipt != null && receipt.isCancelled()) {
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
        apiService.cancelBooking(bookingId, result -> {
            if (result.getStatus() != BookingResult.Status.CANCELLED) {
                textTicketStatus.setText(getString(R.string.cancel_error,
                        result.getMessage() == null ? "" : result.getMessage()));
                return;
            }
            Toast.makeText(this, R.string.booking_cancelled, Toast.LENGTH_SHORT).show();
            load(); // L'état CANCELLED est relu depuis le serveur.
        });
    }

    private void shareReceipt() {
        if (receipt == null) return;
        try {
            File pdf = ReceiptPdfGenerator.generate(this, receipt);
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
        if (history != null) history.shutdown();
        super.onDestroy();
    }
}
