package host.muspelheim.imageapi.apikey;

import java.util.Optional;

/**
 * The rest of the app depends only on this interface, so swapping the in-memory
 * store for a Postgres-backed one (when you add Stripe) is a drop-in change.
 */
public interface ApiKeyService {
    Optional<ApiKeyRecord> find(String key);
}
