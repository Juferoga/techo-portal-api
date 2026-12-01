package co.techo.portal.home;

import co.techo.portal.access.Caller;
import co.techo.portal.access.Party;
import co.techo.portal.access.PortalAccess;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HomeController {

    private final HomeService home;

    public HomeController(HomeService home) {
        this.home = home;
    }

    @GetMapping("/home")
    @PortalAccess({Party.TENANT, Party.OWNER, Party.TECHNICIAN})
    Home home(Caller caller) {
        return home.summary(caller);
    }
}
