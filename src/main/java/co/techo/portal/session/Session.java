package co.techo.portal.session;

import co.techo.commons.identity.UserIdentity;
import java.util.List;

public record Session(String userId, String name, String email, List<String> groups) {

    static Session of(UserIdentity identity) {
        return new Session(
                identity.userId(),
                identity.name(),
                identity.email(),
                identity.groups().stream().sorted().toList());
    }
}
