package cm.allgo.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

import cm.allgo.R;
import cm.allgo.model.DepartureGroup;
import cm.allgo.model.Offer;

/** Comparatif par départ : agence, heure, puis une ligne par catégorie tarifaire. */
public final class DepartureListAdapter extends ArrayAdapter<DepartureGroup> {

    public interface OnTariffClickListener {
        void onTariff(DepartureGroup group, Offer tariff);
    }

    private final OnTariffClickListener listener;

    public DepartureListAdapter(@NonNull Context context, @NonNull List<DepartureGroup> groups,
                                @Nullable OnTariffClickListener listener) {
        super(context, 0, groups);
        this.listener = listener;
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        View view = convertView != null
                ? convertView
                : LayoutInflater.from(getContext())
                        .inflate(R.layout.item_departure, parent, false);
        DepartureGroup group = getItem(position);
        if (group == null) return view;

        ((TextView) view.findViewById(R.id.textAgency)).setText(
                group.getAgencyName() + " · " + group.getDepartureTime());
        ((TextView) view.findViewById(R.id.textRoute)).setText(
                group.getFrom() + " → " + group.getTo());
        ((TextView) view.findViewById(R.id.textDate)).setText(
                getContext().getString(R.string.detail_date, group.getDate()));

        LinearLayout container = view.findViewById(R.id.tariffContainer);
        container.removeAllViews();
        for (Offer tariff : group.getTariffs()) {
            View row = LayoutInflater.from(getContext())
                    .inflate(R.layout.item_tariff, container, false);
            String category = tariff.getCategory().isEmpty()
                    ? getContext().getString(R.string.tariff_category_unspecified)
                    : tariff.getCategory();
            ((TextView) row.findViewById(R.id.textCategory)).setText(category);
            ((TextView) row.findViewById(R.id.textSeats)).setText(
                    getContext().getString(R.string.seats_left, tariff.getSeatsLeft()));
            ((TextView) row.findViewById(R.id.textPrice)).setText(
                    getContext().getString(R.string.price_xaf, tariff.getPriceXaf()));
            row.setOnClickListener(v -> {
                if (listener != null) listener.onTariff(group, tariff);
            });
            container.addView(row);
        }
        return view;
    }
}
