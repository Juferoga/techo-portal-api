package co.techo.portal.identity;

import java.util.Arrays;

public enum IdentityProvider {

    GATEWAY_HEADERS("gateway-headers"),
    ALB_OIDC("alb-oidc");

    private final String value;

    IdentityProvider(String value) {
        this.value = value;
    }

    public static IdentityProvider from(String configured) {
        return Arrays.stream(values())
                .filter(provider -> provider.value.equals(configured))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "IDENTITY_PROVIDER debe ser gateway-headers o alb-oidc"));
    }
}
