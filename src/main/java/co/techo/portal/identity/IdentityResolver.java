package co.techo.portal.identity;

import co.techo.commons.identity.UserIdentity;

@FunctionalInterface
public interface IdentityResolver {

    UserIdentity resolve(HeaderSource headers);
}
