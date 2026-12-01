package co.techo.portal.identity.alb;

import co.techo.commons.identity.UserIdentity;
import co.techo.portal.identity.HeaderSource;
import co.techo.portal.identity.IdentityResolver;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.LinkedHashSet;
import java.util.Set;

public class AlbOidcIdentityResolver implements IdentityResolver {

    public static final String TOKEN_HEADER = "x-amzn-oidc-data";

    private final AlbTokenVerifier verifier;

    public AlbOidcIdentityResolver(AlbTokenVerifier verifier) {
        this.verifier = verifier;
    }

    @Override
    public UserIdentity resolve(HeaderSource headers) {
        JsonNode claims = verifier.verifiedClaims(
                headers.single(TOKEN_HEADER).orElseThrow(AlbTokenVerifier::rejected));
        try {
            return new UserIdentity(
                    claims.path("preferred_username").textValue(),
                    optionalText(claims, "email"),
                    optionalText(claims, "name"),
                    groups(claims.get("groups")));
        } catch (IllegalArgumentException invalid) {
            throw AlbTokenVerifier.rejected();
        }
    }

    private static String optionalText(JsonNode claims, String name) {
        JsonNode value = claims.get(name);
        if (value == null || value.isNull()) {
            return "";
        }
        return value.textValue();
    }

    private static Set<String> groups(JsonNode claim) {
        Set<String> groups = new LinkedHashSet<>();
        if (claim == null || claim.isNull()) {
            return groups;
        }
        if (!claim.isArray()) {
            throw AlbTokenVerifier.rejected();
        }
        for (JsonNode group : claim) {
            if (!group.isTextual() || group.textValue().contains(",")) {
                throw AlbTokenVerifier.rejected();
            }
            groups.add(group.textValue());
        }
        return groups;
    }
}
