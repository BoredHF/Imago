package host.muspelheim.imageapi.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * All tunables live here, bound from the "app" section of application.yml.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String vipsBinary,
        long maxInputBytes,
        int maxDimension,
        int minDimension,
        int processTimeoutSeconds,
        int concurrencyPermits,
        int acquireTimeoutSeconds,
        List<KeyConfig> apiKeys
) {
    public record KeyConfig(String key, String plan, long monthlyLimit) {}

}
