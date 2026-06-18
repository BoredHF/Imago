package host.muspelheim.imageapi.apikey;

import host.muspelheim.imageapi.config.AppProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keys seeded from configuration. Fine for a single-node v1.
 * For real billing, replace with a JDBC/JPA implementation of ApiKeyService and
 * have a Stripe webhook upsert keys + plans.
 */
@Service
public class InMemoryApiKeyService implements ApiKeyService {

    private final ConcurrentHashMap<String, ApiKeyRecord> keys = new ConcurrentHashMap<>();

    public InMemoryApiKeyService(AppProperties props) {
        List<AppProperties.KeyConfig> configured = props.apiKeys();
        if (configured != null) {
            for (AppProperties.KeyConfig k : configured) {
                if (k.key() != null && !k.key().isBlank()) {
                    keys.put(k.key(), new ApiKeyRecord(k.key(), k.plan(), k.monthlyLimit()));
                }
            }
        }
    }

    @Override
    public Optional<ApiKeyRecord> find(String key) {
        if (key == null || key.isBlank()) return Optional.empty();
        return Optional.ofNullable(keys.get(key));
    }

    /** Naive monthly reset at 00:00 on the 1st. In-memory, so also resets on restart. */
    @Scheduled(cron = "0 0 0 1 * *")
    public void resetMonthlyUsage() {
        keys.values().forEach(ApiKeyRecord::resetUsage);
    }
}
