package co.techo.portal.identity;

import co.techo.portal.config.Settings;
import co.techo.portal.identity.alb.AlbArn;
import co.techo.portal.identity.alb.AlbOidcIdentityResolver;
import co.techo.portal.identity.alb.AlbPublicKeySource;
import co.techo.portal.identity.alb.AlbTokenVerifier;
import co.techo.portal.identity.alb.CachingAlbPublicKeySource;
import co.techo.portal.identity.alb.HttpAlbPublicKeySource;
import co.techo.portal.upstream.HttpTransport;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.Set;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class IdentityConfiguration {

    static final String PORTAL_CLIENT = "alb-portal";

    private static final Set<String> TRUSTED_HEADER_ENVIRONMENTS = Set.of("local", "dev");

    @Bean
    BotAuthenticator botAuthenticator(BotApiProperties properties) {
        return new BotAuthenticator(new ApiKeyVerifier(properties.apiKey()));
    }

    @Bean
    @ConditionalOnProperty(name = "techo.identity.provider", havingValue = "alb-oidc")
    AlbPublicKeySource albPublicKeySource(IdentityProperties properties, HttpTransport transport) {
        AlbArn arn = AlbArn.parse(Settings.required(properties.albArn(), "ALB_ARN"));
        return new CachingAlbPublicKeySource(new HttpAlbPublicKeySource(arn.publicKeyEndpoint(), transport));
    }

    @Bean
    IdentityResolver identityResolver(
            IdentityProperties properties,
            ObjectProvider<AlbPublicKeySource> publicKeys,
            ObjectMapper json,
            Clock clock) {
        return switch (IdentityProvider.from(properties.provider())) {
            case GATEWAY_HEADERS -> gatewayHeaders(properties.environment());
            case ALB_OIDC -> new AlbOidcIdentityResolver(new AlbTokenVerifier(
                    publicKeys.getObject(),
                    AlbArn.parse(Settings.required(properties.albArn(), "ALB_ARN")).value(),
                    Settings.requiredHttpUrl(properties.oidcIssuer(), "OIDC_ISSUER").toString(),
                    PORTAL_CLIENT,
                    json,
                    clock));
        };
    }

    private static IdentityResolver gatewayHeaders(String environment) {
        if (environment == null || !TRUSTED_HEADER_ENVIRONMENTS.contains(environment)) {
            throw new IllegalStateException(
                    "IDENTITY_PROVIDER gateway-headers solo se permite cuando APP_ENV es local o dev");
        }
        return new GatewayHeadersIdentityResolver();
    }
}
