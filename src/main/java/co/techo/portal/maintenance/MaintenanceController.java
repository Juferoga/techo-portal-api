package co.techo.portal.maintenance;

import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import co.techo.portal.access.Caller;
import co.techo.portal.access.Party;
import co.techo.portal.access.PortalAccess;
import co.techo.portal.web.ResourceIds;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/maintenance-requests")
public class MaintenanceController {

    private final MaintenanceService maintenance;

    public MaintenanceController(MaintenanceService maintenance) {
        this.maintenance = maintenance;
    }

    @GetMapping
    @PortalAccess({Party.TENANT, Party.OWNER, Party.TECHNICIAN})
    Page<MaintenanceRequest> list(
            Caller caller,
            @RequestParam(name = "page", required = false) String page,
            @RequestParam(name = "size", required = false) String size) {
        return maintenance.list(caller, PageRequest.parse(page, size));
    }

    @GetMapping("/{requestId}")
    @PortalAccess({Party.TENANT, Party.OWNER, Party.TECHNICIAN})
    MaintenanceRequestDetail get(Caller caller, @PathVariable("requestId") String requestId) {
        return maintenance.get(caller, ResourceIds.fromPath(requestId));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PortalAccess(Party.TENANT)
    MaintenanceRequestDetail create(Caller caller, @RequestBody NewMaintenanceRequest command) {
        return maintenance.create(caller, command);
    }

    @PostMapping("/{requestId}/start")
    @PortalAccess(Party.TECHNICIAN)
    MaintenanceRequestDetail start(Caller caller, @PathVariable("requestId") String requestId) {
        return maintenance.start(caller, ResourceIds.fromPath(requestId));
    }

    @PostMapping(path = "/{requestId}/closure", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PortalAccess(Party.TECHNICIAN)
    MaintenanceRequestDetail close(
            Caller caller, @PathVariable("requestId") String requestId, @RequestBody ClosureNotes notes) {
        return maintenance.close(caller, ResourceIds.fromPath(requestId), notes);
    }

    @DeleteMapping("/{requestId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PortalAccess(Party.TENANT)
    void cancel(Caller caller, @PathVariable("requestId") String requestId) {
        maintenance.cancel(caller, ResourceIds.fromPath(requestId));
    }
}
