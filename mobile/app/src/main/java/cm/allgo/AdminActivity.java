package cm.allgo;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

import cm.allgo.admin.AdminBooking;
import cm.allgo.admin.AdminDepartValidator;
import cm.allgo.admin.AdminService;
import cm.allgo.ui.BaseActivity;

/**
 * Administration minimale (M1-S7) : ADMIN_LIST_BOOKINGS et ADMIN_CREATE_DEPART.
 * L'accès est décidé par le serveur (FORBIDDEN pour un voyageur ou une autre agence),
 * jamais par un rôle stocké localement.
 */
public class AdminActivity extends BaseActivity {

    private final List<AdminBooking> bookings = new ArrayList<>();

    private AdminService adminService;
    private String nextCursor;
    private boolean serverAuthorized = true;

    private EditText inputAgencyId;
    private EditText inputTrajetId;
    private EditText inputService;
    private EditText inputDate;
    private EditText inputTime;
    private EditText inputCapacity;
    private TextView textAdminMessage;
    private TextView textLoading;
    private TextView textEmpty;
    private TextView textError;
    private ProgressBar progressAdmin;
    private LinearLayout listBookings;
    private MaterialButton btnCreateDepart;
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

        inputAgencyId = findViewById(R.id.inputAdminAgencyId);
        inputTrajetId = findViewById(R.id.inputAdminTrajetId);
        inputService = findViewById(R.id.inputAdminService);
        inputDate = findViewById(R.id.inputAdminDate);
        inputTime = findViewById(R.id.inputAdminTime);
        inputCapacity = findViewById(R.id.inputAdminCapacity);
        textAdminMessage = findViewById(R.id.textAdminMessage);
        textLoading = findViewById(R.id.textAdminLoading);
        textEmpty = findViewById(R.id.textAdminEmpty);
        textError = findViewById(R.id.textAdminError);
        progressAdmin = findViewById(R.id.progressAdmin);
        listBookings = findViewById(R.id.listAdminBookings);
        btnCreateDepart = findViewById(R.id.btnAdminCreateDepart);
        btnLoadMore = findViewById(R.id.btnAdminLoadMore);
        btnRefresh = findViewById(R.id.btnAdminRefresh);

        btnCreateDepart.setOnClickListener(v -> submitCreateDepart());
        btnRefresh.setOnClickListener(v -> loadBookings(null));
        btnLoadMore.setOnClickListener(v -> loadBookings(nextCursor));

        if (!adminService.hasSession()) {
            showError(getString(R.string.admin_error_unauthenticated));
            setFormEnabled(false);
            return;
        }
        loadBookings(null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adminService != null && !adminService.hasSession()) {
            showError(getString(R.string.admin_error_unauthenticated));
            setFormEnabled(false);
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
                if (status == AdminService.Status.FORBIDDEN
                        || status == AdminService.Status.UNAUTHENTICATED) {
                    serverAuthorized = false;
                    setFormEnabled(false);
                }
                if (bookings.isEmpty()) {
                    showError(message);
                } else {
                    new AlertDialog.Builder(this)
                            .setMessage(message)
                            .setPositiveButton(R.string.btn_done, null)
                            .show();
                }
                return;
            }
            serverAuthorized = true;
            setFormEnabled(true);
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
    }

    private void submitCreateDepart() {
        if (!serverAuthorized) return;
        String agencyId = inputAgencyId.getText().toString().trim();
        String trajetId = inputTrajetId.getText().toString().trim();
        String service = AdminDepartValidator.normalizeService(
                inputService.getText().toString());
        String date = inputDate.getText().toString().trim();
        String time = inputTime.getText().toString().trim();
        String capacityText = inputCapacity.getText().toString().trim();

        AdminDepartValidator.Error error = AdminDepartValidator.validate(
                agencyId, trajetId, service, date, time, capacityText);
        if (error != null) {
            showFormError(error);
            return;
        }
        clearFieldErrors();
        inputService.setText(service);

        textAdminMessage.setTextColor(getColor(R.color.color_primary));
        textAdminMessage.setText(R.string.admin_create_depart_working);
        textAdminMessage.setVisibility(View.VISIBLE);
        setFormEnabled(false);

        int capacity = AdminDepartValidator.parseCapacity(capacityText);
        adminService.createDepart(agencyId, trajetId, service, date, time, capacity,
                (status, message, departureId) -> {
                    if (isFinishing() || isDestroyed()) return;
                    setFormEnabled(true);
                    textAdminMessage.setVisibility(View.VISIBLE);
                    if (status == AdminService.Status.OK) {
                        textAdminMessage.setTextColor(getColor(R.color.color_success));
                    } else {
                        textAdminMessage.setTextColor(getColor(R.color.color_danger));
                        if (status == AdminService.Status.FORBIDDEN) {
                            serverAuthorized = false;
                            setFormEnabled(false);
                        }
                    }
                    textAdminMessage.setText(message);
                });
    }

    private void showFormError(AdminDepartValidator.Error error) {
        EditText field;
        int messageId;
        switch (error) {
            case AGENCY_ID:
                field = inputAgencyId;
                messageId = R.string.admin_error_agency_id;
                break;
            case TRAJET_ID:
                field = inputTrajetId;
                messageId = R.string.admin_error_trajet_id;
                break;
            case SERVICE:
                field = inputService;
                messageId = R.string.admin_error_service;
                break;
            case DATE:
                field = inputDate;
                messageId = R.string.admin_error_date;
                break;
            case TIME:
                field = inputTime;
                messageId = R.string.admin_error_time;
                break;
            default:
                field = inputCapacity;
                messageId = R.string.admin_error_capacity;
                break;
        }
        clearFieldErrors();
        field.setError(getString(messageId));
        field.requestFocus();
    }

    private void clearFieldErrors() {
        inputAgencyId.setError(null);
        inputTrajetId.setError(null);
        inputService.setError(null);
        inputDate.setError(null);
        inputTime.setError(null);
        inputCapacity.setError(null);
    }

    private void setFormEnabled(boolean enabled) {
        boolean allow = enabled && serverAuthorized;
        btnCreateDepart.setEnabled(allow);
        inputAgencyId.setEnabled(allow);
        inputTrajetId.setEnabled(allow);
        inputService.setEnabled(allow);
        inputDate.setEnabled(allow);
        inputTime.setEnabled(allow);
        inputCapacity.setEnabled(allow);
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
