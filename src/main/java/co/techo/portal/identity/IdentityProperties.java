package co.techo.portal.identity;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("techo.identity")
public record IdentityProperties(String provider, String environment, String albArn, String oidcIssuer) {
}
