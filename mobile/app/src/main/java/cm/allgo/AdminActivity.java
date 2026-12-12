package cm.allgo;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import cm.allgo.admin.AdminBooking;
import cm.allgo.admin.AdminService;

/**
 * Écran d'administration (F08/M06) : liste des réservations et désactivation
 * d'un départ. Le rôle est contrôlé par le serveur (FORBIDDEN pour un voyageur).
 */
public class AdminActivity extends AppCompatActivity {

    private final List<AdminBooking> bookings = new ArrayList<>();
    private final Set<String> disabledDepartures = new HashSet<>();

    private AdminService adminService;
    private String nextCursor;

    private EditText inputOfferId;
    private TextView textAdminMessage;
    private TextView textLoading;
    private TextView textEmpty;
    private TextView textError;
    private ProgressBar progressAdmin;
    private LinearLayout listBookings;
    private MaterialButton btnDisable;
    private MaterialButton btnLoadMore;
    private MaterialButton btnRefresh;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_admin);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        adminService = new AdminService(this);

        inputOfferId = findViewById(R.id.inputOfferId);
        textAdminMessage = findViewById(R.id.textAdminMessage);
        textLoading = findViewById(R.id.textAdminLoading);
        textEmpty = findViewById(R.id.textAdminEmpty);
        textError = findViewById(R.id.textAdminError);
        progressAdmin = findViewById(R.id.progressAdmin);
        listBookings = findViewById(R.id.listAdminBookings);
        btnDisable = findViewById(R.id.btnDisableOffer);
        btnLoadMore = findViewById(R.id.btnAdminLoadMore);
        btnRefresh = findViewById(R.id.btnAdminRefresh);

        btnDisable.setOnClickListener(v -> submitManual());
        btnRefresh.setOnClickListener(v -> loadBookings(null));
        btnLoadMore.setOnClickListener(v -> loadBookings(nextCursor));

        if (!adminService.hasSession()) {
            showError(getString(R.string.admin_error_unauthenticated));
            btnDisable.setEnabled(false);
            return;
        }
        loadBookings(null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adminService != null && !adminService.hasSession()) {
            showError(getString(R.string.admin_error_unauthenticated));
            btnDisable.setEnabled(false);
        }
    }

    private void loadBookings(String cursor) {
        showLoading();
        hideError();
        if (cursor == null) {
            bookings.clear();
            renderBookings();
            nextCursor = null;
        }

        adminService.listBookings(cursor, (status, message, page) -> {
            if (isFinishing() || isDestroyed()) return;
            hideLoading();
            if (status != AdminService.Status.OK || page == null) {
                if (bookings.isEmpty()) {
                    showError(message);
                } else {
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                }
                return;
            }
            bookings.addAll(page.getBookings());
            renderBookings();
            nextCursor = page.getNextCursor();
            btnLoadMore.setVisibility(page.hasMore() ? View.VISIBLE : View.GONE);
            listBookings.setVisibility(View.VISIBLE);
        });
    }

    private void renderBookings() {
        listBookings.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (AdminBooking booking : bookings) {
            View item = inflater.inflate(R.layout.item_admin_booking, listBookings, false);
            bindBooking(item, booking);
            listBookings.addView(item);
        }
        textEmpty.setVisibility(bookings.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void bindBooking(View item, AdminBooking booking) {
        ((TextView) item.findViewById(R.id.textAdminRefItem))
                .setText(booking.getReference());
        ((TextView) item.findViewById(R.id.textAdminRouteItem))
                .setText(getString(R.string.detail_route,
                        booking.getOrigin(), booking.getDestination()));
        ((TextView) item.findViewById(R.id.textAdminMetaItem))
                .setText(getString(R.string.detail_date, booking.getDate())
                        + " · "
                        + getString(R.string.detail_time, booking.getTime()));
        ((TextView) item.findViewById(R.id.textAdminAgencyItem))
                .setText(getString(R.string.admin_agency_line, booking.getAgencyName()));
        ((TextView) item.findViewById(R.id.textAdminOfferItem))
                .setText(getString(R.string.admin_offer_id, booking.getDepartureId()));
        ((TextView) item.findViewById(R.id.textAdminPriceItem))
                .setText(getString(R.string.detail_price, booking.getPriceXaf()));

        TextView status = item.findViewById(R.id.textAdminStatusItem);
        if (booking.isCancelled()) {
            status.setText(R.string.status_cancelled);
            status.setBackgroundResource(R.drawable.bg_badge_danger);
            status.setTextColor(getColor(R.color.color_danger));
        } else {
            status.setText(R.string.status_confirmed);
            status.setBackgroundResource(R.drawable.bg_badge_success);
            status.setTextColor(getColor(R.color.color_success));
        }

        MaterialButton disable = item.findViewById(R.id.btnAdminDisableItem);
        String departureId = booking.getDepartureId();
        if (departureId == null || departureId.isEmpty()) {
            disable.setVisibility(View.GONE);
        } else {
            boolean alreadyDisabled = disabledDepartures.contains(normalize(departureId));
            disable.setVisibility(View.VISIBLE);
            disable.setEnabled(!alreadyDisabled);
            disable.setText(alreadyDisabled
                    ? R.string.admin_disabled_label
                    : R.string.btn_admin_disable);
            if (!alreadyDisabled) {
                disable.setOnClickListener(v -> confirmDisable(departureId, false));
            }
        }

        item.setOnClickListener(v -> {
            if (departureId == null || departureId.isEmpty()) return;
            inputOfferId.setText(departureId);
            inputOfferId.setError(null);
            Toast.makeText(this, R.string.admin_offer_picked, Toast.LENGTH_SHORT).show();
        });
    }

    private void submitManual() {
        String offerId = inputOfferId.getText().toString().trim();
        if (offerId.isEmpty()) {
            inputOfferId.setError(getString(R.string.admin_error_offer_required));
            inputOfferId.requestFocus();
            return;
        }
        if (!isUuid(offerId)) {
            inputOfferId.setError(getString(R.string.admin_error_offer_invalid));
            inputOfferId.requestFocus();
            return;
        }
        inputOfferId.setError(null);
        confirmDisable(offerId, true);
    }

    private void confirmDisable(String offerId, boolean fromField) {
        if (!isUuid(offerId)) {
            if (fromField) {
                inputOfferId.setError(getString(R.string.admin_error_offer_invalid));
                inputOfferId.requestFocus();
            }
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.admin_disable_confirm_title)
                .setMessage(getString(R.string.admin_disable_confirm_message, offerId))
                .setPositiveButton(R.string.admin_disable_yes,
                        (dialog, which) -> disable(offerId, fromField))
                .setNegativeButton(R.string.cancel_no, null)
                .show();
    }

    private void disable(String offerId, boolean fromField) {
        textAdminMessage.setTextColor(getColor(R.color.color_primary));
        textAdminMessage.setText(R.string.admin_disable_working);
        textAdminMessage.setVisibility(View.VISIBLE);
        setActionsEnabled(false);

        adminService.disableOffer(offerId, (status, message, active) -> {
            if (isFinishing() || isDestroyed()) return;
            setActionsEnabled(true);
            if (status == AdminService.Status.OK) {
                disabledDepartures.add(normalize(offerId));
                if (fromField) inputOfferId.setText("");
                textAdminMessage.setTextColor(getColor(R.color.color_success));
                renderBookings();
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
            } else {
                textAdminMessage.setTextColor(getColor(R.color.color_danger));
            }
            textAdminMessage.setText(message);
        });
    }

    private void setActionsEnabled(boolean enabled) {
        btnDisable.setEnabled(enabled);
        btnRefresh.setEnabled(enabled);
        inputOfferId.setEnabled(enabled);
    }

    private static boolean isUuid(String value) {
        try {
            UUID.fromString(value.trim());
            return true;
        } catch (IllegalArgumentException | NullPointerException e) {
            return false;
        }
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private void showLoading() {
        progressAdmin.setVisibility(View.VISIBLE);
        textLoading.setVisibility(View.VISIBLE);
    }

    private void hideLoading() {
        progressAdmin.setVisibility(View.GONE);
        textLoading.setVisibility(View.GONE);
    }

    private void showError(String message) {
        listBookings.setVisibility(View.GONE);
        btnLoadMore.setVisibility(View.GONE);
        textEmpty.setVisibility(View.GONE);
        textError.setText(message);
        textError.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        textError.setVisibility(View.GONE);
    }

    @Override
    protected void onDestroy() {
        if (adminService != null) adminService.shutdown();
        super.onDestroy();
    }
}
