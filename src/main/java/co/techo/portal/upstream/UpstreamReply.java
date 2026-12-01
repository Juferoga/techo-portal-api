package co.techo.portal.upstream;

public record UpstreamReply<T>(int status, T body) {
}
