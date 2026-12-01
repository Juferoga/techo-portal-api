package co.techo.portal.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.portal.identity.alb.AlbOidcIdentityResolver;
import co.techo.portal.upstream.HttpTransport;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class IdentityConfigurationTest {

    private static final String ARN =
            "arn:aws:elasticloadbalancing:us-east-1:000000000000:loadbalancer/app/techo-prueba/0123456789abcdef";
    private static final String ISSUER = "https://auth.techo.test";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(Support.class, IdentityConfiguration.class)
            .withBean(HttpTransport.class, () -> new HttpTransport(Duration.ofSeconds(1), Duration.ofSeconds(1)))
            .withBean(ObjectMapper.class, ObjectMapper::new)
            .withBean(Clock.class, Clock::systemUTC)
            .withPropertyValues("techo.bot.api-key=llave");

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "-", value = {
        "-          | -   | -      | IDENTITY_PROVIDER",
        "cabeceras  | -   | -      | IDENTITY_PROVIDER",
        "alb-oidc   | -   | issuer | ALB_ARN",
        "alb-oidc   | arn:mal | issuer | ALB_ARN",
        "alb-oidc   | arn | -      | OIDC_ISSUER",
        "alb-oidc   | arn | texto  | OIDC_ISSUER"
    })
    void refusesToStartWithAnUnsafeIdentitySetup(String provider, String arn, String issuer, String variable) {
        String[] properties = Stream.of(
                        property("provider", provider),
                        property("alb-arn", "arn".equals(arn) ? ARN : arn),
                        property("oidc-issuer", "issuer".equals(issuer) ? ISSUER : issuer))
                .filter(value -> value != null)
                .toArray(String[]::new);

        runner.withPropertyValues(properties).run(context -> {
            Throwable failure = context.getStartupFailure();
            assertTrue(failure != null, Arrays.toString(properties));
            assertTrue(rootCause(failure).getMessage().contains(variable), rootCause(failure).getMessage());
        });
    }

    @Test
    void buildsOneResolverPerProvider() {
        runner.withPropertyValues(
                        "techo.identity.provider=alb-oidc",
                        "techo.identity.alb-arn=" + ARN,
                        "techo.identity.oidc-issuer=" + ISSUER)
                .run(context -> assertInstanceOf(
                        AlbOidcIdentityResolver.class, context.getBean(IdentityResolver.class)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"local", "dev"})
    void trustsGatewayHeadersOnlyInLocalAndDev(String environment) {
        deployedWith("APP_ENV=" + environment).run(context -> assertInstanceOf(
                GatewayHeadersIdentityResolver.class, context.getBean(IdentityResolver.class)));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "staging", "prod", "LOCAL", "desarrollo"})
    void refusesToTrustGatewayHeadersAnywhereElse(String environment) {
        String[] variables = environment == null ? new String[0] : new String[] {"APP_ENV=" + environment};

        deployedWith(variables).run(context -> {
            Throwable failure = rootCause(context.getStartupFailure());
            assertEquals(
                    "IDENTITY_PROVIDER gateway-headers solo se permite cuando APP_ENV es local o dev",
                    failure.getMessage());
        });
    }

    @Test
    void demandsTheBotKeyAndNeverPrintsIt() {
        assertThrows(IllegalStateException.class, () -> new BotApiProperties(" "));
        assertFalse(new BotApiProperties("secreta").toString().contains("secreta"));
        assertEquals("secreta", new BotApiProperties(" secreta ").apiKey());
    }

    private ApplicationContextRunner deployedWith(String... variables) {
        return runner.withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("IDENTITY_PROVIDER=gateway-headers", "API_KEY_BOT=llave")
                .withPropertyValues(variables);
    }

    private static Throwable rootCause(Throwable failure) {
        Throwable cause = failure;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause;
    }

    private static String property(String name, String value) {
        return value == null ? null : "techo.identity." + name + "=" + value;
    }

    @Configuration
    @EnableConfigurationProperties({IdentityProperties.class, BotApiProperties.class})
    static class Support {
    }
}
