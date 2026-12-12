package cm.allgo;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import cm.allgo.ui.BaseActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONException;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import cm.allgo.data.DemoOffers;
import cm.allgo.model.Offer;
import cm.allgo.network.ApiClient;
import cm.allgo.network.ApiResult;
import cm.allgo.network.OfferMapper;
import cm.allgo.network.ServerConfig;

public class ResultsActivity extends BaseActivity {

    public static final String EXTRA_FROM = "from";
    public static final String EXTRA_TO = "to";
    public static final String EXTRA_DATE = "date";
    /** Activé au jalon 3 quand le serveur M2 est disponible. */
    public static final String EXTRA_USE_SERVER = "use_server";

    private static final int PAGE_SIZE = 5;

    private final List<Offer> offers = new ArrayList<>();
    private OfferAdapter adapter;
    private ApiClient apiClient;

    private String from;
    private String to;
    private String date;
    private String nextCursor;

    private TextView textNotice;
    private TextView textLoading;
    private TextView textError;
    private ProgressBar progressLoading;
    private View errorContainer;
    private ListView list;
    private Button btnLoadMore;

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

        from = getIntent().getStringExtra(EXTRA_FROM);
        to = getIntent().getStringExtra(EXTRA_TO);
        date = getIntent().getStringExtra(EXTRA_DATE);
        if (date == null || date.trim().isEmpty()
                || getString(R.string.date_not_specified).equals(date.trim())) {
            date = new SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(new Date());
        }

        textNotice = findViewById(R.id.textNotice);
        textLoading = findViewById(R.id.textLoading);
        textError = findViewById(R.id.textError);
        progressLoading = findViewById(R.id.progressLoading);
        errorContainer = findViewById(R.id.errorContainer);
        list = findViewById(R.id.listOffers);
        btnLoadMore = findViewById(R.id.btnLoadMore);

        adapter = new OfferAdapter(this, offers);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            Offer offer = offers.get(position);
            Intent intent = new Intent(ResultsActivity.this, DetailActivity.class);
            intent.putExtra(DetailActivity.EXTRA_OFFER_ID, offer.getOfferId());
            intent.putExtra(DetailActivity.EXTRA_TARIF_ID, offer.getTarifId());
            intent.putExtra(DetailActivity.EXTRA_AGENCY, offer.getAgencyName());
            intent.putExtra(DetailActivity.EXTRA_FROM, offer.getFrom());
            intent.putExtra(DetailActivity.EXTRA_TO, offer.getTo());
            intent.putExtra(DetailActivity.EXTRA_DATE, offer.getDate());
            intent.putExtra(DetailActivity.EXTRA_TIME, offer.getDepartureTime());
            intent.putExtra(DetailActivity.EXTRA_PRICE, offer.getPriceXaf());
            intent.putExtra(DetailActivity.EXTRA_SEATS, offer.getSeatsLeft());
            startActivity(intent);
        });

        findViewById(R.id.btnRetry).setOnClickListener(v -> loadOffers(null));
        findViewById(R.id.btnUseDemo).setOnClickListener(v -> showDemo());
        btnLoadMore.setOnClickListener(v -> loadOffers(nextCursor));

        String host = ServerConfig.host(this);
        boolean useServer = getIntent().getBooleanExtra(EXTRA_USE_SERVER, !host.isEmpty());

        if (useServer && !host.isEmpty()) {
            textNotice.setText(R.string.server_notice);
            apiClient = new ApiClient();
            apiClient.configure(host, ApiClient.DEFAULT_PORT);
            loadOffers(null);
        } else {
            showDemo();
        }
    }

    /** Source par défaut : offres fictives, sans réseau. */
    private void showDemo() {
        hideProgress();
        hideError();
        textNotice.setText(R.string.demo_notice);
        offers.clear();
        offers.addAll(DemoOffers.search(from, to, date));
        adapter.notifyDataSetChanged();
        nextCursor = null;
        btnLoadMore.setVisibility(View.GONE);
        list.setVisibility(View.VISIBLE);
    }

    private void loadOffers(String cursor) {
        showProgress();
        hideError();
        if (cursor == null) {
            offers.clear();
            adapter.notifyDataSetChanged();
        }

        apiClient.searchOffers(from, to, date, cursor, PAGE_SIZE, (ApiResult result) -> {
            hideProgress();
            if (!result.isOk()) {
                if (offers.isEmpty()) {
                    showError(result.getLabel());
                } else {
                    Toast.makeText(this, result.getLabel(), Toast.LENGTH_LONG).show();
                }
                return;
            }
            try {
                OfferMapper.OffersPage page = OfferMapper.fromApiResult(result);
                offers.addAll(page.getOffers());
                adapter.notifyDataSetChanged();
                nextCursor = page.getNextCursor();
                btnLoadMore.setVisibility(page.hasMore() ? View.VISIBLE : View.GONE);
                if (offers.isEmpty()) {
                    showError(getString(R.string.no_offers));
                }
            } catch (JSONException e) {
                showError(getString(R.string.error_mapping));
            }
        });
    }

    private void showError(String message) {
        list.setVisibility(View.GONE);
        btnLoadMore.setVisibility(View.GONE);
        textError.setText(getString(R.string.results_error, message));
        errorContainer.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        errorContainer.setVisibility(View.GONE);
        list.setVisibility(View.VISIBLE);
    }

    private void showProgress() {
        progressLoading.setVisibility(View.VISIBLE);
        textLoading.setVisibility(View.VISIBLE);
    }

    private void hideProgress() {
        progressLoading.setVisibility(View.GONE);
        textLoading.setVisibility(View.GONE);
    }

    @Override
    protected void onDestroy() {
        if (apiClient != null) apiClient.shutdown();
        super.onDestroy();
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
