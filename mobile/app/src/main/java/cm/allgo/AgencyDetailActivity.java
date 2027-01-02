package cm.allgo;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

import cm.allgo.model.Agency;
import cm.allgo.model.DepartureGroup;
import cm.allgo.model.Offer;
import cm.allgo.network.ApiClient;
import cm.allgo.network.AgencyMapper;
import cm.allgo.network.DepartureLoader;
import cm.allgo.network.ServerConfig;
import cm.allgo.ui.BaseActivity;
import cm.allgo.ui.DepartureListAdapter;

/** Fiche agence (GET_AGENCY) avec ses départs (SEARCH_DEPARTS) et tarifs (GET_DEPART). */
public class AgencyDetailActivity extends BaseActivity {

    public static final String EXTRA_AGENCY_ID = "agencyId";
    public static final String EXTRA_AGENCY_NAME = "agencyName";

    private final ApiClient apiClient = new ApiClient();
    private final List<DepartureGroup> groups = new ArrayList<>();
    private DepartureLoader loader;
    private DepartureListAdapter adapter;

    private TextView textAgencyName;
    private TextView textAgencyMeta;
    private TextView textStatus;
    private TextView textSummary;
    private View btnOpenMaps;
    private double latitude = Double.NaN;
    private double longitude = Double.NaN;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_agency_detail);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        String agencyId = getIntent().getStringExtra(EXTRA_AGENCY_ID);
        String fallbackName = getIntent().getStringExtra(EXTRA_AGENCY_NAME);
        textAgencyName = findViewById(R.id.textAgencyName);
        textAgencyMeta = findViewById(R.id.textAgencyMeta);
        textStatus = findViewById(R.id.textStatus);
        textSummary = findViewById(R.id.textSummary);
        btnOpenMaps = findViewById(R.id.btnOpenMaps);
        if (fallbackName != null && !fallbackName.isEmpty()) {
            textAgencyName.setText(fallbackName);
        }

        adapter = new DepartureListAdapter(this, groups, this::openTariff);
        ListView list = findViewById(R.id.listDepartures);
        list.setAdapter(adapter);

        btnOpenMaps.setOnClickListener(v -> openMaps());

        String host = ServerConfig.host(this);
        if (agencyId == null || agencyId.isEmpty() || host.isEmpty()) {
            textStatus.setText(R.string.agency_detail_missing_host);
            return;
        }
        apiClient.configure(host, ApiClient.DEFAULT_PORT);
        loader = new DepartureLoader(apiClient);
        loadAgency(agencyId);
        loadDeparts(agencyId);
    }

    private void loadAgency(String agencyId) {
        apiClient.getAgency(agencyId, result -> {
            if (isFinishing() || isDestroyed()) return;
            if (!result.isOk()) {
                textStatus.setText(getString(R.string.agency_detail_load_error, result.getLabel()));
                return;
            }
            try {
                Agency agency = AgencyMapper.fromAgencyDataJson(result.getData());
                textAgencyName.setText(agency.getName());
                String meta = agency.getOperator();
                if (!agency.getCity().isEmpty()) {
                    meta += "\n" + agency.getCity();
                    if (!agency.getDistrict().isEmpty()) meta += " · " + agency.getDistrict();
                }
                if (!agency.getAddress().isEmpty()) meta += "\n" + agency.getAddress();
                textAgencyMeta.setText(meta);
                double lat = agency.getLatitude();
                double lon = agency.getLongitude();
                if (Double.isFinite(lat) && Double.isFinite(lon)
                        && Math.abs(lat) <= 90 && Math.abs(lon) <= 180) {
                    latitude = lat;
                    longitude = lon;
                    btnOpenMaps.setVisibility(View.VISIBLE);
                }
            } catch (JSONException e) {
                textStatus.setText(getString(R.string.agency_detail_load_error,
                        "réponse serveur invalide"));
            }
        });
    }

    private void loadDeparts(String agencyId) {
        textStatus.setText(R.string.agency_detail_loading);
        loader.loadDeparts(agencyId, null, new DepartureLoader.Listener() {
            @Override
            public void onGroups(List<DepartureGroup> updated, boolean complete, int pageCount) {
                if (isFinishing() || isDestroyed()) return;
                groups.clear();
                groups.addAll(updated);
                adapter.notifyDataSetChanged();
                if (complete) {
                    int tariffCount = 0;
                    for (DepartureGroup group : groups) tariffCount += group.getTariffs().size();
                    textSummary.setText(getString(R.string.agency_summary,
                            groups.size(), tariffCount));
                    textSummary.setVisibility(groups.isEmpty() ? View.GONE : View.VISIBLE);
                    textStatus.setText(groups.isEmpty()
                            ? getString(R.string.agency_departures_empty)
                            : "");
                    textStatus.setVisibility(groups.isEmpty() ? View.VISIBLE : View.GONE);
                } else {
                    textStatus.setVisibility(View.VISIBLE);
                    textStatus.setText(R.string.agency_detail_loading);
                }
            }

            @Override
            public void onError(String label) {
                if (isFinishing() || isDestroyed()) return;
                textStatus.setVisibility(View.VISIBLE);
                textStatus.setText(getString(R.string.agency_detail_load_error, label));
            }
        });
    }

    private void openMaps() {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)) return;
        String coordinates = latitude + "," + longitude;
        String name = textAgencyName.getText().toString();
        Uri uri = Uri.parse("geo:" + coordinates + "?q=" + coordinates
                + "(" + Uri.encode(name) + ")");
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, R.string.agency_maps_unavailable, Toast.LENGTH_SHORT).show();
        }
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

    @Override
    protected void onDestroy() {
        if (loader != null) loader.cancel();
        apiClient.shutdown();
        super.onDestroy();
    }
}
