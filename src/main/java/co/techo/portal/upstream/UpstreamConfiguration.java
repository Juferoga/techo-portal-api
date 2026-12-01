package co.techo.portal.upstream;

import co.techo.commons.http.HeaderNames;
import co.techo.portal.identity.BotApiProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.micrometer.tagged.TaggedCircuitBreakerMetrics;
import io.github.resilience4j.micrometer.tagged.TaggedRetryMetrics;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UpstreamConfiguration {

    private static final int HALF_OPEN_CALLS = 3;
    private static final double BACKOFF_MULTIPLIER = 2.0;
    private static final double JITTER = 0.5;

    @Bean
    HttpTransport httpTransport(UpstreamProperties properties) {
        return new HttpTransport(properties.connectTimeout(), properties.requestTimeout());
    }

    @Bean
    CircuitBreakerRegistry circuitBreakerRegistry(UpstreamProperties properties) {
        return CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(properties.breakerWindow())
                .minimumNumberOfCalls(properties.breakerMinimumCalls())
                .failureRateThreshold(properties.breakerFailureRate())
                .waitDurationInOpenState(properties.breakerOpenDuration())
                .permittedNumberOfCallsInHalfOpenState(HALF_OPEN_CALLS)
                .recordException(UpstreamException.class::isInstance)
                .build());
    }

    @Bean
    RetryRegistry retryRegistry(UpstreamProperties properties) {
        return RetryRegistry.of(RetryConfig.custom()
                .maxAttempts(properties.retryAttempts())
                .intervalFunction(IntervalFunction.ofExponentialRandomBackoff(
                        properties.retryBackoff(), BACKOFF_MULTIPLIER, JITTER))
                .retryOnException(UpstreamUnavailableException.class::isInstance)
                .build());
    }

    @Bean
    UpstreamClients upstreamClients(
            UpstreamProperties properties,
            BotApiProperties bot,
            HttpTransport transport,
            CircuitBreakerRegistry breakers,
            RetryRegistry retries,
            ObjectMapper json) {
        Map<UpstreamService, UpstreamClient> clients = new EnumMap<>(UpstreamService.class);
        for (UpstreamService service : UpstreamService.values()) {
            Map<String, String> credentials = service == UpstreamService.BOT
                    ? Map.of(HeaderNames.API_KEY, bot.apiKey())
                    : Map.of();
            clients.put(service, new UpstreamClient(
                    service,
                    properties.urlOf(service),
                    credentials,
                    transport,
                    breakers.circuitBreaker(service.serviceName()),
                    retries.retry(service.serviceName()),
                    json));
        }
        return new UpstreamClients(clients);
    }

    @Bean
    MeterBinder circuitBreakerMetrics(CircuitBreakerRegistry breakers) {
        return TaggedCircuitBreakerMetrics.ofCircuitBreakerRegistry(breakers)::bindTo;
    }

    @Bean
    MeterBinder retryMetrics(RetryRegistry retries) {
        return TaggedRetryMetrics.ofRetryRegistry(retries)::bindTo;
    }
}
