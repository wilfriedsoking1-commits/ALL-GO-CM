package cm.allgo.network;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import cm.allgo.model.DepartureDetail;
import cm.allgo.model.DepartureGroup;
import cm.allgo.model.Offer;

/**
 * Charge toutes les pages d'une recherche (SEARCH_TRAJETS ou SEARCH_DEPARTS),
 * regroupe les items par departureId puis complète chaque départ avec GET_DEPART
 * pour disposer de tous ses tarifs, même répartis sur plusieurs pages.
 */
public final class DepartureLoader {

    private static final int PAGE_SIZE = 10;
    private static final int MAX_PAGES = 25;

    public interface Listener {
        /** groups est prêt à être affiché ; complete vrai une fois tous les GET_DEPART reçus. */
        void onGroups(List<DepartureGroup> groups, boolean complete, int pageCount);
        void onError(String label);
    }

    private interface PageFetch {
        void fetch(String cursor, ApiClient.Callback callback);
    }

    private final ApiClient api;
    private int version;

    public DepartureLoader(ApiClient api) {
        this.api = api;
    }

    public void cancel() {
        version++;
    }

    public void loadTrajets(String from, String to, String date, Listener listener) {
        int v = ++version;
        fetchPage(v, (cursor, callback) ->
                api.searchOffers(from, to, date, cursor, PAGE_SIZE, callback),
                listener, null, new ArrayList<>(), new HashSet<>(), 0);
    }

    public void loadDeparts(String agencyId, String date, Listener listener) {
        int v = ++version;
        fetchPage(v, (cursor, callback) ->
                api.searchDeparts(agencyId, date, cursor, PAGE_SIZE, callback),
                listener, null, new ArrayList<>(), new HashSet<>(), 0);
    }

    private void fetchPage(int v, PageFetch fetch, Listener listener, String cursor,
                           List<Offer> collected, Set<String> seenCursors, int pageCount) {
        if (v != version) return;
        if (cursor != null && !seenCursors.add(cursor)) {
            listener.onError("pagination répétée par le serveur");
            return;
        }
        if (pageCount >= MAX_PAGES) {
            finish(v, collected, listener, pageCount);
            return;
        }
        fetch.fetch(cursor, result -> {
            if (v != version) return;
            if (!result.isOk()) {
                listener.onError(result.getLabel());
                return;
            }
            try {
                OfferMapper.OffersPage page = OfferMapper.fromApiResult(result);
                collected.addAll(page.getOffers());
                int loadedPages = pageCount + 1;
                if (page.hasMore()) {
                    fetchPage(v, fetch, listener, page.getNextCursor(),
                            collected, seenCursors, loadedPages);
                } else {
                    finish(v, collected, listener, loadedPages);
                }
            } catch (JSONException e) {
                listener.onError("réponse serveur invalide");
            }
        });
    }

    private void finish(int v, List<Offer> collected, Listener listener, int pageCount) {
        if (v != version) return;
        List<DepartureGroup> groups = sort(DepartureMapper.groupByDepartureId(collected));
        if (groups.isEmpty()) {
            listener.onGroups(groups, true, pageCount);
            return;
        }
        listener.onGroups(new ArrayList<>(groups), false, pageCount);
        enrich(v, groups, 0, pageCount, listener);
    }

    private void enrich(int v, List<DepartureGroup> groups, int index,
                        int pageCount, Listener listener) {
        if (v != version) return;
        if (index >= groups.size()) {
            listener.onGroups(new ArrayList<>(groups), true, pageCount);
            return;
        }
        DepartureGroup group = groups.get(index);
        api.getDepart(group.getDepartureId(), result -> {
            if (v != version) return;
            if (result.isOk()) {
                try {
                    DepartureDetail detail = DepartureMapper.fromApiResult(result);
                    List<Offer> tariffs = DepartureMapper.toOffers(detail);
                    if (!tariffs.isEmpty()) {
                        group.setTariffs(tariffs);
                    }
                } catch (JSONException ignored) {
                    // Les tarifs issus de la recherche restent affichés en repli.
                }
            }
            listener.onGroups(new ArrayList<>(groups), index == groups.size() - 1, pageCount);
            enrich(v, groups, index + 1, pageCount, listener);
        });
    }

    private static List<DepartureGroup> sort(List<DepartureGroup> groups) {
        groups.sort(Comparator.comparing(DepartureGroup::getDepartureTime)
                .thenComparing(DepartureGroup::getAgencyName, String.CASE_INSENSITIVE_ORDER)
                .thenComparingInt(DepartureGroup::getCheapestPriceXaf));
        return groups;
    }
}
