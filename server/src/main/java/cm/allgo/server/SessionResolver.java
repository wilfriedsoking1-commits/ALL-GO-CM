package cm.allgo.server;

import cm.allgo.security.AccessPolicy.Principal;
import cm.allgo.security.SessionStore;
import java.util.Objects;
import java.util.Optional;

/** Resout l'identite exclusivement depuis SessionStore cote serveur. */
public final class SessionResolver {
    private final SessionStore store;

    public SessionResolver(SessionStore store) {
        this.store = Objects.requireNonNull(store);
    }

    public Optional<Principal> resolve(String token) {
        return store.find(token);
    }
}
