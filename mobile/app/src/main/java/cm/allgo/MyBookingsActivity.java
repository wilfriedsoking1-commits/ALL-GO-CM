package cm.allgo;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.List;

import cm.allgo.booking.ApiBookingService;
import cm.allgo.booking.BookingHistoryStore;
import cm.allgo.booking.BookingRecord;
import cm.allgo.booking.BookingResult;
import cm.allgo.booking.BookingService;
import cm.allgo.booking.DemoBookingService;
import cm.allgo.ui.BaseActivity;

/** Écran Mes réservations : liste locale, ouverture du billet et annulation (F07). */
public class MyBookingsActivity extends BaseActivity {

    private final List<BookingRecord> records = new ArrayList<>();

    private DemoBookingService demoService;
    private ApiBookingService apiService;
    private BookingAdapter adapter;
    private View empty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_my_bookings);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        demoService = new DemoBookingService(this);
        apiService = new ApiBookingService(this);
        empty = findViewById(R.id.textEmptyBookings);

        ListView list = findViewById(R.id.listBookings);
        adapter = new BookingAdapter(this, records, this::confirmCancel);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            Intent intent = new Intent(MyBookingsActivity.this, TicketActivity.class);
            intent.putExtra(TicketActivity.EXTRA_BOOKING_ID, records.get(position).getBookingId());
            startActivity(intent);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    /** Recharge l'historique local (après annulation ou retour du billet). */
    private void reload() {
        records.clear();
        records.addAll(new BookingHistoryStore(this).list());
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
        if (empty != null) {
            empty.setVisibility(records.isEmpty() ? View.VISIBLE : View.GONE);
        }
        TextView notice = findViewById(R.id.textBookingsNotice);
        if (notice != null) {
            boolean anyRemote = false;
            for (BookingRecord record : records) {
                if (record.isRemote()) {
                    anyRemote = true;
                    break;
                }
            }
            notice.setText(anyRemote
                    ? R.string.my_bookings_notice
                    : R.string.booking_notice);
        }
    }

    private void confirmCancel(BookingRecord record) {
        if (record.isCancelled()) {
            Toast.makeText(this, R.string.booking_already_cancelled, Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.cancel_confirm_title)
                .setMessage(R.string.cancel_confirm_message)
                .setPositiveButton(R.string.cancel_yes, (dialog, which) -> cancel(record))
                .setNegativeButton(R.string.cancel_no, null)
                .show();
    }

    private void cancel(BookingRecord record) {
        Toast.makeText(this, R.string.cancelling, Toast.LENGTH_SHORT).show();
        BookingService service = record.isRemote() ? apiService : demoService;
        service.cancelBooking(record.getBookingId(), result -> {
            if (result.getStatus() != BookingResult.Status.CANCELLED) {
                Toast.makeText(this,
                        getString(R.string.cancel_error,
                                result.getMessage() == null ? "" : result.getMessage()),
                        Toast.LENGTH_LONG).show();
                return;
            }
            Toast.makeText(this, R.string.booking_cancelled, Toast.LENGTH_SHORT).show();
            reload();
        });
    }

    private static class BookingAdapter extends ArrayAdapter<BookingRecord> {

        interface OnCancelListener {
            void onCancel(BookingRecord record);
        }

        private final OnCancelListener cancelListener;

        BookingAdapter(@NonNull Context context,
                       @NonNull List<BookingRecord> records,
                       @NonNull OnCancelListener cancelListener) {
            super(context, R.layout.item_booking, R.id.textBookingRefItem, records);
            this.cancelListener = cancelListener;
        }

        @NonNull
        @Override
        public View getView(int position, @Nullable View convertView,
                            @NonNull ViewGroup parent) {
            View view = convertView != null
                    ? convertView
                    : LayoutInflater.from(getContext())
                            .inflate(R.layout.item_booking, parent, false);
            BookingRecord record = getItem(position);

            ((TextView) view.findViewById(R.id.textBookingRefItem))
                    .setText(record.getDisplayReference());
            ((TextView) view.findViewById(R.id.textBookingRouteItem))
                    .setText(getContext().getString(
                            R.string.detail_route, record.getFrom(), record.getTo()));
            ((TextView) view.findViewById(R.id.textBookingDateItem))
                    .setText(getContext().getString(R.string.detail_date, record.getDate())
                            + " · "
                            + getContext().getString(R.string.detail_time, record.getTime()));
            ((TextView) view.findViewById(R.id.textBookingPriceItem))
                    .setText(getContext().getString(R.string.detail_price, record.getPriceXaf()));

            TextView status = view.findViewById(R.id.textBookingStatusItem);
            View cancel = view.findViewById(R.id.btnCancelBookingItem);
            if (record.isCancelled()) {
                status.setText(R.string.status_cancelled);
                status.setBackgroundResource(R.drawable.bg_badge_danger);
                status.setTextColor(getContext().getColor(R.color.color_danger));
                cancel.setVisibility(View.GONE);
            } else {
                status.setText(R.string.status_confirmed);
                status.setBackgroundResource(R.drawable.bg_badge_success);
                status.setTextColor(getContext().getColor(R.color.color_success));
                cancel.setVisibility(View.VISIBLE);
                cancel.setOnClickListener(v -> cancelListener.onCancel(record));
            }
            return view;
        }
    }

    @Override
    protected void onDestroy() {
        if (apiService != null) apiService.shutdown();
        super.onDestroy();
    }
}
