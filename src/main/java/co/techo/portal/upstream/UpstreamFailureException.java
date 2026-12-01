package co.techo.portal.upstream;

public class UpstreamFailureException extends UpstreamException {

    private static final long serialVersionUID = 1L;

    public UpstreamFailureException(String reason) {
        super(reason);
    }
}
