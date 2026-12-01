package co.techo.portal.upstream;

public abstract class UpstreamException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    protected UpstreamException(String reason) {
        super(reason);
    }
}
