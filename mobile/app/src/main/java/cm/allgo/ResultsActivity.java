package cm.allgo;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import cm.allgo.ui.BaseActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import cm.allgo.data.DemoOffers;
import cm.allgo.model.DepartureGroup;
import cm.allgo.model.Offer;
import cm.allgo.network.ApiClient;
import cm.allgo.network.DepartureLoader;
import cm.allgo.network.ServerConfig;
import cm.allgo.ui.DepartureListAdapter;

/** Comparatif des départs : agence, heure, catégorie, prix XAF et places. */
public class ResultsActivity extends BaseActivity {

    public static final String EXTRA_FROM = "from";
    public static final String EXTRA_TO = "to";
    public static final String EXTRA_DATE = "date";
    /** Activé au jalon 3 quand le serveur M2 est disponible. */
    public static final String EXTRA_USE_SERVER = "use_server";

    private final List<DepartureGroup> groups = new ArrayList<>();
    private DepartureListAdapter adapter;
    private ApiClient apiClient;
    private DepartureLoader loader;

    private String from;
    private String to;
    private String date;

    private TextView textNotice;
    private TextView textCompareSummary;
    private TextView textLoading;
    private TextView textError;
    private ProgressBar progressLoading;
    private View errorContainer;
    private ListView list;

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
        textCompareSummary = findViewById(R.id.textCompareSummary);
        textLoading = findViewById(R.id.textLoading);
        textError = findViewById(R.id.textError);
        progressLoading = findViewById(R.id.progressLoading);
        errorContainer = findViewById(R.id.errorContainer);
        list = findViewById(R.id.listOffers);

        adapter = new DepartureListAdapter(this, groups, this::openTariff);
        list.setAdapter(adapter);

        findViewById(R.id.btnRetry).setOnClickListener(v -> loadDepartures());
        findViewById(R.id.btnUseDemo).setOnClickListener(v -> showDemo());

        String host = ServerConfig.host(this);
        boolean useServer = getIntent().getBooleanExtra(EXTRA_USE_SERVER, !host.isEmpty());

        if (useServer && !host.isEmpty()) {
            textNotice.setText(R.string.server_notice);
            apiClient = new ApiClient();
            apiClient.configure(host, ApiClient.DEFAULT_PORT);
            loader = new DepartureLoader(apiClient);
            loadDepartures();
        } else {
            showDemo();
        }
    }

    /** Source de repli : offres fictives, sans réseau. */
    private void showDemo() {
        hideProgress();
        hideError();
        textNotice.setText(R.string.demo_notice);
        groups.clear();
        List<Offer> demoOffers = DemoOffers.search(from, to, date);
        for (Offer offer : demoOffers) {
            groups.add(new DepartureGroup(offer));
        }
        adapter.notifyDataSetChanged();
        updateSummary();
        list.setVisibility(View.VISIBLE);
    }

    private void loadDepartures() {
        showProgress();
        hideError();
        groups.clear();
        adapter.notifyDataSetChanged();
        textCompareSummary.setVisibility(View.GONE);
        loader.loadTrajets(from, to, date, new DepartureLoader.Listener() {
            @Override
            public void onGroups(List<DepartureGroup> updated, boolean complete, int pageCount) {
                if (isFinishing() || isDestroyed()) return;
                groups.clear();
                groups.addAll(updated);
                adapter.notifyDataSetChanged();
                if (complete) {
                    hideProgress();
                    updateSummary();
                    if (groups.isEmpty()) {
                        showError(getString(R.string.no_offers));
                    }
                }
            }

            @Override
            public void onError(String label) {
                if (isFinishing() || isDestroyed()) return;
                hideProgress();
                if (groups.isEmpty()) {
                    showError(label);
                }
            }
        });
    }

    private void updateSummary() {
        int tariffCount = 0;
        Set<String> agencies = new HashSet<>();
        for (DepartureGroup group : groups) {
            tariffCount += group.getTariffs().size();
            agencies.add(group.getAgencyName());
        }
        textCompareSummary.setText(getString(R.string.compare_summary,
                groups.size(), agencies.size(), tariffCount));
        textCompareSummary.setVisibility(groups.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void openTariff(DepartureGroup group, Offer tariff) {
        Intent intent = new Intent(this, DetailActivity.class);
        intent.putExtra(DetailActivity.EXTRA_OFFER_ID, group.getDepartureId());
        intent.putExtra(DetailActivity.EXTRA_TARIF_ID, tariff.getTarifId());
        intent.putExtra(DetailActivity.EXTRA_AGENCY, group.getAgencyName());
        intent.putExtra(DetailActivity.EXTRA_FROM, group.getFrom());
        intent.putExtra(DetailActivity.EXTRA_TO, group.getTo());
        intent.putExtra(DetailActivity.EXTRA_DATE, group.getDate());
        intent.putExtra(DetailActivity.EXTRA_TIME, group.getDepartureTime());
        intent.putExtra(DetailActivity.EXTRA_PRICE, tariff.getPriceXaf());
        intent.putExtra(DetailActivity.EXTRA_SEATS, tariff.getSeatsLeft());
        startActivity(intent);
    }

    private void showError(String message) {
        list.setVisibility(View.GONE);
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
        if (loader != null) loader.cancel();
        if (apiClient != null) apiClient.shutdown();
        super.onDestroy();
    }
}
