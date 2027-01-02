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
import cm.allgo.booking.BookingResult;
import cm.allgo.booking.ServerBookingHistory;
import cm.allgo.model.BookingSummary;
import cm.allgo.network.BookingMapper;
import cm.allgo.ui.BaseActivity;

/** Écran Mes réservations : historique lu sur le serveur, billet et annulation (F07/M1-S5). */
public class MyBookingsActivity extends BaseActivity {

    private final List<BookingSummary> items = new ArrayList<>();

    private ServerBookingHistory history;
    private ApiBookingService apiService;
    private BookingAdapter adapter;
    private View empty;
    private TextView notice;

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

        history = new ServerBookingHistory(this);
        apiService = new ApiBookingService(this);
        empty = findViewById(R.id.textEmptyBookings);
        notice = findViewById(R.id.textBookingsNotice);

        ListView list = findViewById(R.id.listBookings);
        adapter = new BookingAdapter(this, items, this::confirmCancel);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            Intent intent = new Intent(MyBookingsActivity.this, TicketActivity.class);
            intent.putExtra(TicketActivity.EXTRA_BOOKING_ID, items.get(position).getId());
            startActivity(intent);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    /** Recharge l'historique depuis LIST_MY_BOOKINGS (source : serveur). */
    private void reload() {
        notice.setText(R.string.my_bookings_loading);
        history.listAll((rows, error) -> {
            items.clear();
            items.addAll(rows);
            adapter.notifyDataSetChanged();
            empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            if (error != null) {
                notice.setText(getString(R.string.my_bookings_error, error));
            } else {
                notice.setText(R.string.my_bookings_notice);
            }
        });
    }

    private void confirmCancel(BookingSummary item) {
        if (item.isCancelled()) {
            Toast.makeText(this, R.string.booking_already_cancelled, Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.cancel_confirm_title)
                .setMessage(R.string.cancel_confirm_message)
                .setPositiveButton(R.string.cancel_yes, (dialog, which) -> cancel(item))
                .setNegativeButton(R.string.cancel_no, null)
                .show();
    }

    private void cancel(BookingSummary item) {
        Toast.makeText(this, R.string.cancelling, Toast.LENGTH_SHORT).show();
        apiService.cancelBooking(item.getId(), result -> {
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

    private static class BookingAdapter extends ArrayAdapter<BookingSummary> {

        interface OnCancelListener {
            void onCancel(BookingSummary item);
        }

        private final OnCancelListener cancelListener;

        BookingAdapter(@NonNull Context context,
                       @NonNull List<BookingSummary> items,
                       @NonNull OnCancelListener cancelListener) {
            super(context, R.layout.item_booking, R.id.textBookingRefItem, items);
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
            BookingSummary item = getItem(position);
            String[] when = BookingMapper.splitDepartureAt(item.getDepartureAt());

            ((TextView) view.findViewById(R.id.textBookingRefItem))
                    .setText(item.getDisplayReference());
            ((TextView) view.findViewById(R.id.textBookingRouteItem))
                    .setText(getContext().getString(
                            R.string.detail_route, item.getOrigin(), item.getDestination()));
            String dateLine = when[0].isEmpty() ? "" : getContext().getString(R.string.detail_date, when[0]);
            String timeLine = when[1].isEmpty() ? "" : getContext().getString(R.string.detail_time, when[1]);
            ((TextView) view.findViewById(R.id.textBookingDateItem))
                    .setText(dateLine + (dateLine.isEmpty() || timeLine.isEmpty()
                            ? timeLine : " · " + timeLine));
            ((TextView) view.findViewById(R.id.textBookingPriceItem))
                    .setText(getContext().getString(R.string.detail_price, item.getPriceXaf()));

            TextView status = view.findViewById(R.id.textBookingStatusItem);
            View cancel = view.findViewById(R.id.btnCancelBookingItem);
            if (item.isCancelled()) {
                status.setText(R.string.status_cancelled);
                status.setBackgroundResource(R.drawable.bg_badge_danger);
                status.setTextColor(getContext().getColor(R.color.color_danger));
                cancel.setVisibility(View.GONE);
            } else {
                status.setText(R.string.status_confirmed);
                status.setBackgroundResource(R.drawable.bg_badge_success);
                status.setTextColor(getContext().getColor(R.color.color_success));
                cancel.setVisibility(View.VISIBLE);
                cancel.setOnClickListener(v -> cancelListener.onCancel(item));
            }
            return view;
        }
    }

    @Override
    protected void onDestroy() {
        if (apiService != null) apiService.shutdown();
        if (history != null) history.shutdown();
        super.onDestroy();
    }
}
