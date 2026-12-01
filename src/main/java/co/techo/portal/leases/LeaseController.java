package co.techo.portal.leases;

import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import co.techo.portal.access.Caller;
import co.techo.portal.access.Party;
import co.techo.portal.access.PortalAccess;
import co.techo.portal.web.ResourceIds;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/leases")
public class LeaseController {

    private final LeaseService leases;

    public LeaseController(LeaseService leases) {
        this.leases = leases;
    }

    @GetMapping
    @PortalAccess({Party.TENANT, Party.OWNER})
    Page<Lease> list(
            Caller caller,
            @RequestParam(name = "page", required = false) String page,
            @RequestParam(name = "size", required = false) String size) {
        return leases.list(caller, PageRequest.parse(page, size));
    }

    @GetMapping("/{leaseId}")
    @PortalAccess({Party.TENANT, Party.OWNER})
    LeaseDetail get(Caller caller, @PathVariable("leaseId") String leaseId) {
        return leases.get(caller, ResourceIds.fromPath(leaseId));
    }
}
