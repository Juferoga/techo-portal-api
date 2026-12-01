package co.techo.portal.leases;

import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import co.techo.portal.access.Caller;
import co.techo.portal.upstream.UpstreamClient;
import co.techo.portal.upstream.UpstreamClients;
import co.techo.portal.upstream.UpstreamRequest;
import co.techo.portal.upstream.UpstreamService;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class ContractsGateway {

    private static final String LEASES = "leases";

    private final UpstreamClient contracts;

    public ContractsGateway(UpstreamClients clients) {
        this.contracts = clients.of(UpstreamService.CONTRACTS);
    }

    public Page<Lease> leases(Caller caller, Map<String, String> filters, PageRequest page) {
        return contracts.fetchPage(caller, filters, page, Lease.class, LEASES);
    }

    public LeaseDetail lease(Caller caller, String leaseId) {
        return contracts.fetch(caller, UpstreamRequest.get(LEASES, leaseId), LeaseDetail.class);
    }
}
