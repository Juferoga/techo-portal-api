package co.techo.portal.leases;

import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import co.techo.portal.access.Caller;
import co.techo.portal.access.Orders;
import co.techo.portal.access.OwnedListing;
import co.techo.portal.access.Party;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class LeaseService {

    private static final Party[] READERS = {Party.TENANT, Party.OWNER};
    private static final Map<String, String> ACTIVE = Map.of("status", "ACTIVE");

    private final ContractsGateway contracts;

    public LeaseService(ContractsGateway contracts) {
        this.contracts = contracts;
    }

    public Page<Lease> list(Caller caller, PageRequest page) {
        return listing(caller).page(caller, caller.actingAs(READERS), Map.of(), page);
    }

    public List<Lease> active(Caller caller) {
        OwnedListing<Lease> listing = listing(caller);
        return listing.merge(caller.actingAs(READERS).stream()
                .flatMap(party -> listing.every(caller, party, ACTIVE).stream())
                .toList());
    }

    public LeaseDetail get(Caller caller, String leaseId) {
        return caller.requireOwnership(contracts.lease(caller, leaseId), READERS);
    }

    public LeaseDetail requireTenancy(Caller caller, String leaseId) {
        return caller.requireOwnership(contracts.lease(caller, leaseId), Party.TENANT);
    }

    private OwnedListing<Lease> listing(Caller caller) {
        return new OwnedListing<>(
                (filters, page) -> contracts.leases(caller, filters, page),
                Lease::id,
                Orders.newestFirst(Lease::startDate, Lease::id));
    }
}
