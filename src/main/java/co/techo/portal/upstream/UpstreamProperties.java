package co.techo.portal.upstream;

import co.techo.portal.config.Settings;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("techo.upstream")
public record UpstreamProperties(
        String contractsUrl,
        String paymentsUrl,
        String maintenanceUrl,
        String botUrl,
        Duration connectTimeout,
        Duration requestTimeout,
        int retryAttempts,
        Duration retryBackoff,
        int breakerWindow,
        int breakerMinimumCalls,
        float breakerFailureRate,
        Duration breakerOpenDuration) {

    public URI urlOf(UpstreamService service) {
        return switch (service) {
            case CONTRACTS -> Settings.requiredHttpUrl(contractsUrl, "CONTRACTS_URL");
            case PAYMENTS -> Settings.requiredHttpUrl(paymentsUrl, "PAYMENTS_URL");
            case MAINTENANCE -> Settings.requiredHttpUrl(maintenanceUrl, "MAINTENANCE_URL");
            case BOT -> Settings.requiredHttpUrl(botUrl, "BOT_URL");
        };
    }
}
