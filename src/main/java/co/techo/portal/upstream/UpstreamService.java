package co.techo.portal.upstream;

public enum UpstreamService {

    CONTRACTS("contracts"),
    PAYMENTS("payments"),
    MAINTENANCE("maintenance"),
    BOT("bot");

    private final String serviceName;

    UpstreamService(String serviceName) {
        this.serviceName = serviceName;
    }

    public String serviceName() {
        return serviceName;
    }
}
