package co.techo.portal.access;

import co.techo.commons.error.ForbiddenException;
import co.techo.commons.http.ClientKind;
import co.techo.commons.identity.UserIdentity;
import co.techo.commons.trace.RequestContext;
import co.techo.portal.web.ResourceIds;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public record Caller(UserIdentity identity, Set<Party> parties, RequestContext context, ClientKind client) {

    public Caller {
        parties = Set.copyOf(parties);
    }

    public static Caller portal(UserIdentity identity, RequestContext context) {
        EnumSet<Party> parties = EnumSet.noneOf(Party.class);
        Arrays.stream(Party.values())
                .filter(party -> identity.hasGroup(party.group()))
                .forEach(parties::add);
        return new Caller(identity, parties, context, ClientKind.WEB);
    }

    public static Caller bot(String userId, RequestContext context) {
        return new Caller(
                new UserIdentity(userId, "", "", Set.of()), Set.of(Party.TENANT), context, ClientKind.BOT);
    }

    public String userId() {
        return identity.userId();
    }

    public List<Party> actingAs(Party... allowed) {
        return Arrays.stream(allowed).filter(parties::contains).distinct().toList();
    }

    public void requireAny(Party... allowed) {
        if (actingAs(allowed).isEmpty()) {
            throw new ForbiddenException("Tu perfil no permite esta operación.");
        }
    }

    public boolean isParty(Owned resource, Party party) {
        return parties.contains(party) && userId().equals(resource.userIdFor(party));
    }

    public <T extends Owned> T requireOwnership(T resource, Party... allowed) {
        if (Arrays.stream(allowed).noneMatch(party -> isParty(resource, party))) {
            throw ResourceIds.notFound();
        }
        return resource;
    }
}
