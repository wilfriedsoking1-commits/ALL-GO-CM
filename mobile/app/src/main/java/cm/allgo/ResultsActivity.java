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

import java.util.List;

import cm.allgo.data.DemoOffers;
import cm.allgo.model.Offer;

public class ResultsActivity extends AppCompatActivity {

    public static final String EXTRA_FROM = "from";
    public static final String EXTRA_TO = "to";
    public static final String EXTRA_DATE = "date";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_results);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        String from = getIntent().getStringExtra(EXTRA_FROM);
        String to = getIntent().getStringExtra(EXTRA_TO);
        String date = getIntent().getStringExtra(EXTRA_DATE);
        List<Offer> offers = DemoOffers.search(from, to, date);

        ListView list = findViewById(R.id.listOffers);
        list.setAdapter(new OfferAdapter(this, offers));
        list.setOnItemClickListener((parent, view, position, id) -> {
            Offer offer = offers.get(position);
            Intent intent = new Intent(ResultsActivity.this, DetailActivity.class);
            intent.putExtra(DetailActivity.EXTRA_AGENCY, offer.getAgencyName());
            intent.putExtra(DetailActivity.EXTRA_FROM, offer.getFrom());
            intent.putExtra(DetailActivity.EXTRA_TO, offer.getTo());
            intent.putExtra(DetailActivity.EXTRA_DATE, offer.getDate());
            intent.putExtra(DetailActivity.EXTRA_TIME, offer.getDepartureTime());
            intent.putExtra(DetailActivity.EXTRA_PRICE, offer.getPriceXaf());
            intent.putExtra(DetailActivity.EXTRA_SEATS, offer.getSeatsLeft());
            startActivity(intent);
        });
    }

    private static class OfferAdapter extends ArrayAdapter<Offer> {

        OfferAdapter(@NonNull android.content.Context context, @NonNull List<Offer> offers) {
            super(context, 0, offers);
        }

        @NonNull
        @Override
        public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
            View view = convertView != null
                    ? convertView
                    : LayoutInflater.from(getContext()).inflate(R.layout.item_offer, parent, false);
            Offer offer = getItem(position);
            ((TextView) view.findViewById(R.id.textAgency)).setText(offer.getAgencyName());
            ((TextView) view.findViewById(R.id.textRoute)).setText(
                    offer.getFrom() + " → " + offer.getTo() + " · " + offer.getDepartureTime());
            ((TextView) view.findViewById(R.id.textDate)).setText(
                    getContext().getString(R.string.detail_date, offer.getDate()));
            ((TextView) view.findViewById(R.id.textPrice)).setText(
                    getContext().getString(R.string.price_xaf, offer.getPriceXaf())
                            + " · "
                            + getContext().getString(R.string.seats_left, offer.getSeatsLeft()));
            return view;
        }
    }
}
