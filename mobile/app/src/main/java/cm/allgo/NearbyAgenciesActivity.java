package cm.allgo;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import cm.allgo.data.DemoAgencies;
import cm.allgo.model.Agency;

/** Agences proches : GPS à la demande, distance à vol d'oiseau, saisie manuelle. */
public class NearbyAgenciesActivity extends AppCompatActivity {

    private static final int REQ_LOCATION = 42;
    private static final long LOCATION_TIMEOUT_MS = 5000L;

    private final List<AgencyItem> items = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private ArrayAdapter<AgencyItem> adapter;
    private Location lastLocation;
    private TextView textStatus;
    private EditText inputCity;
    private LocationManager locationManager;

    @SuppressWarnings("deprecation")
    private final LocationListener locationListener = new LocationListener() {
        @Override
        public void onLocationChanged(Location location) {
            handler.removeCallbacks(locationTimeout);
            stopUpdates();
            showWithLocation(location);
        }

        @Override
        @SuppressWarnings("deprecation")
        public void onStatusChanged(String provider, int status, Bundle extras) { }

        @Override
        public void onProviderEnabled(String provider) { }

        @Override
        public void onProviderDisabled(String provider) { }
    };

    private final Runnable locationTimeout = () -> {
        stopUpdates();
        if (lastLocation == null) {
            textStatus.setText(R.string.location_unavailable);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_nearby);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        textStatus = findViewById(R.id.textLocationStatus);
        inputCity = findViewById(R.id.inputCity);
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        adapter = new AgencyAdapter(this, items);
        ListView list = findViewById(R.id.listAgencies);
        list.setAdapter(adapter);

        findViewById(R.id.btnUseLocation).setOnClickListener(v -> useLocation());
        findViewById(R.id.btnSearchCity).setOnClickListener(v -> filterManual());

        textStatus.setText(R.string.location_hint);
        fill("", false);
    }

    private void useLocation() {
        textStatus.setText(R.string.location_requesting);
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            if (ActivityCompat.shouldShowRequestPermissionRationale(
                    this, Manifest.permission.ACCESS_COARSE_LOCATION)) {
                textStatus.setText(R.string.location_rationale);
            }
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
            return;
        }
        readLocation();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_LOCATION) return;
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            readLocation();
        } else {
            textStatus.setText(R.string.location_denied);
            fill(inputCity.getText().toString().trim(), false);
        }
    }

    @SuppressLint("MissingPermission")
    private void readLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            textStatus.setText(R.string.location_denied);
            return;
        }
        Location location = null;
        if (locationManager != null) {
            try {
                location = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            } catch (SecurityException ignored) {
                // Permission insuffisante : on essaie l'autre fournisseur.
            }
            if (location == null) {
                try {
                    location = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                } catch (SecurityException ignored) {
                    // Pas de position immédiate : écoute ci-dessous.
                }
            }
        }
        if (location != null) {
            showWithLocation(location);
            return;
        }

        boolean started = false;
        if (locationManager != null) {
            try {
                locationManager.requestSingleUpdate(
                        LocationManager.NETWORK_PROVIDER, locationListener, Looper.getMainLooper());
                started = true;
            } catch (Exception ignored) {
                // Fournisseur indisponible : tentative GPS ci-dessous.
            }
            if (!started) {
                try {
                    locationManager.requestSingleUpdate(
                            LocationManager.GPS_PROVIDER, locationListener, Looper.getMainLooper());
                    started = true;
                } catch (Exception ignored) {
                    // Aucun fournisseur : saisie manuelle.
                }
            }
        }
        if (started) {
            handler.postDelayed(locationTimeout, LOCATION_TIMEOUT_MS);
        } else {
            textStatus.setText(R.string.location_unavailable);
        }
    }

    private void stopUpdates() {
        if (locationManager == null) return;
        try {
            locationManager.removeUpdates(locationListener);
        } catch (SecurityException ignored) {
            // Rien à nettoyer.
        }
    }

    private void showWithLocation(Location location) {
        lastLocation = location;
        textStatus.setText(R.string.location_found);
        fill(inputCity.getText().toString().trim(), true);
    }

    private void filterManual() {
        fill(inputCity.getText().toString().trim(), lastLocation != null);
    }

    private void fill(String query, boolean sortByDistance) {
        items.clear();
        String normalizedQuery = normalize(query);
        for (Agency agency : DemoAgencies.all()) {
            if (!normalizedQuery.isEmpty()
                    && !normalize(agency.getCity()).contains(normalizedQuery)
                    && !normalize(agency.getName()).contains(normalizedQuery)) {
                continue;
            }
            Float distance = null;
            if (sortByDistance && lastLocation != null) {
                distance = distanceKm(lastLocation.getLatitude(), lastLocation.getLongitude(),
                        agency.getLatitude(), agency.getLongitude());
            }
            items.add(new AgencyItem(agency, distance));
        }

        if (sortByDistance && lastLocation != null) {
            Collections.sort(items, (a, b) -> Float.compare(a.distance, b.distance));
        } else {
            Collections.sort(items, (a, b) -> a.agency.getName().compareTo(b.agency.getName()));
        }
        adapter.notifyDataSetChanged();
        if (items.isEmpty()) {
            textStatus.setText(R.string.no_agencies);
        }
    }

    private static String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT);
    }

    /** Distance à vol d'oiseau en km (formule de Haversine). */
    static float distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return (float) (6371.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)));
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(locationTimeout);
        stopUpdates();
        super.onDestroy();
    }

    private static final class AgencyItem {
        private final Agency agency;
        private final Float distance;

        AgencyItem(Agency agency, Float distance) {
            this.agency = agency;
            this.distance = distance;
        }
    }

    private static class AgencyAdapter extends ArrayAdapter<AgencyItem> {

        AgencyAdapter(@NonNull android.content.Context context,
                      @NonNull List<AgencyItem> items) {
            super(context, R.layout.item_agency, R.id.textAgencyName, items);
        }

        @NonNull
        @Override
        public View getView(int position, @Nullable View convertView,
                            @NonNull ViewGroup parent) {
            View view = convertView != null
                    ? convertView
                    : LayoutInflater.from(getContext())
                            .inflate(R.layout.item_agency, parent, false);
            AgencyItem item = getItem(position);
            ((TextView) view.findViewById(R.id.textAgencyName))
                    .setText(item.agency.getName());
            ((TextView) view.findViewById(R.id.textAgencyCity))
                    .setText(item.agency.getCity());
            TextView distanceView = view.findViewById(R.id.textAgencyDistance);
            if (item.distance == null) {
                distanceView.setText("");
            } else {
                distanceView.setText(
                        getContext().getString(R.string.distance_km, item.distance));
            }
            return view;
        }
    }
}
