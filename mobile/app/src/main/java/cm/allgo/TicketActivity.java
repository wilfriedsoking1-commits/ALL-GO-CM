package cm.allgo;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.File;

import cm.allgo.booking.BookingHistoryStore;
import cm.allgo.booking.BookingRecord;
import cm.allgo.booking.ReceiptPdfGenerator;

/** Billet et reçu PDF partageable via FileProvider. */
public class TicketActivity extends AppCompatActivity {

    public static final String EXTRA_BOOKING_ID = "booking_id";

    private BookingRecord record;
    private TextView textTicketStatus;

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
        record = new BookingHistoryStore(this).find(bookingId);
        if (record == null) {
            finish();
            return;
        }

        textTicketStatus = findViewById(R.id.textTicketStatus);
        ((TextView) findViewById(R.id.textTicketRef)).setText(
                getString(R.string.confirmation_ref, record.getBookingId()));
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
}
