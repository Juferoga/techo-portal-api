package co.techo.portal.identity;

import co.techo.commons.error.UnauthenticatedException;
import co.techo.commons.identity.UserIdentity;

public class GatewayHeadersIdentityResolver implements IdentityResolver {

    @Override
    public UserIdentity resolve(HeaderSource headers) {
        return UserIdentity.from(name -> headers.single(name).map(HeaderText::fromWire).orElse(null))
                .orElseThrow(() -> new UnauthenticatedException("Inicia sesión para continuar."));
    }
}
