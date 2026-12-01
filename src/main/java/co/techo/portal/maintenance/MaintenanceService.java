package co.techo.portal.maintenance;

import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import co.techo.portal.access.Caller;
import co.techo.portal.access.Orders;
import co.techo.portal.access.OwnedListing;
import co.techo.portal.access.Party;
import co.techo.portal.leases.LeaseService;
import co.techo.portal.units.UnitDirectory;
import co.techo.portal.units.UnitLocation;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

@Service
public class MaintenanceService {

    private static final Party[] READERS = {Party.TENANT, Party.OWNER, Party.TECHNICIAN};
    private static final List<String> UNRESOLVED = List.of("OPEN", "ASSIGNED", "IN_PROGRESS");

    private final MaintenanceGateway maintenance;
    private final LeaseService leases;
    private final UnitDirectory units;

    public MaintenanceService(MaintenanceGateway maintenance, LeaseService leases, UnitDirectory units) {
        this.maintenance = maintenance;
        this.leases = leases;
        this.units = units;
    }

    public Page<MaintenanceRequest> list(Caller caller, PageRequest page) {
        Page<MaintenanceRequest> found = listing(caller).page(caller, caller.actingAs(READERS), Map.of(), page);
        return new Page<>(located(caller, found.items()), found.page(), found.size(), found.total());
    }

    public List<MaintenanceRequest> unresolved(Caller caller) {
        OwnedListing<MaintenanceRequest> listing = listing(caller);
        List<MaintenanceRequest> found = new ArrayList<>();
        for (Party party : caller.actingAs(READERS)) {
            UNRESOLVED.forEach(status -> found.addAll(listing.every(caller, party, Map.of("status", status))));
        }
        return located(caller, listing.merge(found));
    }

    public MaintenanceRequestDetail get(Caller caller, String requestId) {
        return located(caller, caller.requireOwnership(maintenance.request(caller, requestId), READERS));
    }

    public MaintenanceRequestDetail create(Caller caller, NewMaintenanceRequest command) {
        caller.requireAny(Party.TENANT);
        command.verify();
        leases.requireTenancy(caller, command.leaseId());
        return located(caller, maintenance.create(caller, new Submission(
                command.leaseId(), caller.userId(), command.category(), command.priority(), command.description())));
    }

    public MaintenanceRequestDetail start(Caller caller, String requestId) {
        requireOwn(caller, requestId, Party.TECHNICIAN);
        return located(caller, maintenance.start(caller, requestId));
    }

    public MaintenanceRequestDetail close(Caller caller, String requestId, ClosureNotes notes) {
        notes.verify();
        requireOwn(caller, requestId, Party.TECHNICIAN);
        return located(caller, maintenance.close(caller, requestId, notes));
    }

    public void cancel(Caller caller, String requestId) {
        requireOwn(caller, requestId, Party.TENANT);
        maintenance.cancel(caller, requestId);
    }

    private void requireOwn(Caller caller, String requestId, Party party) {
        caller.requireOwnership(maintenance.request(caller, requestId), party);
    }

    private List<MaintenanceRequest> located(Caller caller, List<MaintenanceRequest> requests) {
        Map<String, UnitLocation> locations = units.locate(
                caller, requests.stream().map(MaintenanceRequest::unitId).toList());
        return requests.stream()
                .map(request -> request.locatedAt(locations.getOrDefault(request.unitId(), UnitLocation.UNKNOWN)))
                .toList();
    }

    private MaintenanceRequestDetail located(Caller caller, MaintenanceRequestDetail request) {
        Map<String, UnitLocation> locations = units.locate(caller, Stream.ofNullable(request.unitId()).toList());
        return request.locatedAt(locations.getOrDefault(request.unitId(), UnitLocation.UNKNOWN));
    }

    private OwnedListing<MaintenanceRequest> listing(Caller caller) {
        return new OwnedListing<>(
                (filters, page) -> maintenance.requests(caller, filters, page),
                MaintenanceRequest::id,
                Orders.newestFirst(MaintenanceRequest::createdAt, MaintenanceRequest::id));
    }
}
