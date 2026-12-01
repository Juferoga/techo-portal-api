package co.techo.portal.identity.alb;

import java.net.URI;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record AlbArn(String value, String region) {

    private static final Pattern ARN = Pattern.compile(
            "arn:aws:elasticloadbalancing:([a-z]{2}(?:-[a-z]+)+-[0-9]):[0-9]{12}:loadbalancer/app/[A-Za-z0-9-]+/[a-z0-9]+");
    private static final String GOVERNMENT_PREFIX = "us-gov-";

    public static AlbArn parse(String candidate) {
        Matcher matcher = ARN.matcher(candidate);
        if (!matcher.matches() || matcher.group(1).startsWith(GOVERNMENT_PREFIX)) {
            throw new IllegalStateException("ALB_ARN debe ser el ARN de un Application Load Balancer");
        }
        return new AlbArn(candidate, matcher.group(1));
    }

    public URI publicKeyEndpoint() {
        return URI.create("https://public-keys.auth.elb." + region + ".amazonaws.com");
    }
}
