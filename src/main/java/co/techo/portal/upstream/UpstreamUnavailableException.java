package co.techo.portal.upstream;

public class UpstreamUnavailableException extends UpstreamException {

    private static final long serialVersionUID = 1L;

    public UpstreamUnavailableException(String reason) {
        super(reason);
    }
}
