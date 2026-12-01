package co.techo.portal.units;

import co.techo.portal.access.Caller;
import co.techo.portal.upstream.UpstreamClient;
import co.techo.portal.upstream.UpstreamClients;
import co.techo.portal.upstream.UpstreamRequest;
import co.techo.portal.upstream.UpstreamService;
import org.springframework.stereotype.Component;

@Component
public class UnitsGateway {

    private final UpstreamClient contracts;

    public UnitsGateway(UpstreamClients clients) {
        this.contracts = clients.of(UpstreamService.CONTRACTS);
    }

    UnitSummary unit(Caller caller, String unitId) {
        return contracts.fetch(caller, UpstreamRequest.get("units", unitId).withoutRetry(), UnitSummary.class);
    }

    BuildingSummary building(Caller caller, String buildingId) {
        return contracts.fetch(
                caller, UpstreamRequest.get("buildings", buildingId).withoutRetry(), BuildingSummary.class);
    }
}
