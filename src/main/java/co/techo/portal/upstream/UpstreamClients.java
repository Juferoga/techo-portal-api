package co.techo.portal.upstream;

import java.util.Map;

public class UpstreamClients {

    private final Map<UpstreamService, UpstreamClient> clients;

    UpstreamClients(Map<UpstreamService, UpstreamClient> clients) {
        this.clients = Map.copyOf(clients);
    }

    public UpstreamClient of(UpstreamService service) {
        return clients.get(service);
    }
}
