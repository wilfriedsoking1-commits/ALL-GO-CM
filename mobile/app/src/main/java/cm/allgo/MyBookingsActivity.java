package cm.allgo;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.List;

import cm.allgo.booking.BookingHistoryStore;
import cm.allgo.booking.BookingRecord;

/** Écran Mes réservations : liste locale des réservations confirmées. */
public class MyBookingsActivity extends AppCompatActivity {

    private final List<BookingRecord> records = new ArrayList<>();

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

        TextView empty = findViewById(R.id.textEmptyBookings);
        records.addAll(new BookingHistoryStore(this).list());
        empty.setVisibility(records.isEmpty() ? View.VISIBLE : View.GONE);

        ListView list = findViewById(R.id.listBookings);
        list.setAdapter(new BookingAdapter(this, records));
        list.setOnItemClickListener((parent, view, position, id) -> {
            Intent intent = new Intent(MyBookingsActivity.this, TicketActivity.class);
            intent.putExtra(TicketActivity.EXTRA_BOOKING_ID, records.get(position).getBookingId());
            startActivity(intent);
        });
    }

    private static class BookingAdapter extends ArrayAdapter<BookingRecord> {

        BookingAdapter(@NonNull android.content.Context context,
                       @NonNull List<BookingRecord> records) {
            super(context, R.layout.item_booking, R.id.textBookingRefItem, records);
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
                    .setText(record.getBookingId());
            ((TextView) view.findViewById(R.id.textBookingRouteItem))
                    .setText(getContext().getString(
                            R.string.detail_route, record.getFrom(), record.getTo()));
            ((TextView) view.findViewById(R.id.textBookingDateItem))
                    .setText(getContext().getString(R.string.detail_date, record.getDate())
                            + " · "
                            + getContext().getString(R.string.detail_time, record.getTime()));
            ((TextView) view.findViewById(R.id.textBookingPriceItem))
                    .setText(getContext().getString(R.string.detail_price, record.getPriceXaf()));
            return view;
        }
    }
}
