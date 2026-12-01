package co.techo.portal.session;

import co.techo.portal.access.Caller;
import co.techo.portal.access.Party;
import co.techo.portal.access.PortalAccess;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SessionController {

    @GetMapping("/session")
    @PortalAccess({Party.TENANT, Party.OWNER, Party.TECHNICIAN})
    Session session(Caller caller) {
        return Session.of(caller.identity());
    }
}
