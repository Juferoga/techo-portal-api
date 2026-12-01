package co.techo.portal.identity.alb;

import static co.techo.portal.support.Fixtures.LEASE_ID;
import static co.techo.portal.support.Fixtures.OWNER;
import static co.techo.portal.support.Fixtures.TENANT;
import static co.techo.portal.support.Fixtures.balance;
import static co.techo.portal.support.Fixtures.json;
import static co.techo.portal.support.Fixtures.leaseDetail;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import co.techo.portal.identity.HeaderText;
import co.techo.portal.support.FakeService.Received;
import co.techo.portal.support.FakeService.Reply;
import co.techo.portal.support.PortalCall;
import co.techo.portal.support.PortalIntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.TestPropertySource;

@Import(AlbOidcRouteTest.LocalKeys.class)
@TestPropertySource(properties = {
    "techo.identity.provider=alb-oidc",
    "techo.identity.alb-arn=" + TestAlb.ARN,
    "techo.identity.oidc-issuer=" + TestAlb.ISSUER
})
class AlbOidcRouteTest extends PortalIntegrationTest {

    private static final TestAlb ALB = TestAlb.create();

    @Test
    void neverMixesTheSignedTokenWithRemoteHeaders() {
        CONTRACTS.on("GET /leases/" + LEASE_ID, Reply.ok(json(leaseDetail(TENANT, OWNER))));

        PortalCall.Answer answer = get("/leases/" + LEASE_ID)
                .header("x-amzn-oidc-data", ALB.token())
                .header("x-amzn-oidc-identity", OWNER)
                .header("Remote-User", OWNER)
                .header("Remote-Groups", "admins,propietarios")
                .header("Remote-Email", "ajeno@techo.test")
                .header("Remote-Name", "Ajeno")
                .send();

        assertEquals(200, answer.status(), answer::text);
        Received sent = CONTRACTS.single();
        assertEquals(TENANT, sent.header("Remote-User"));
        assertEquals("inquilinos", sent.header("Remote-Groups"));
        assertEquals("inquilino.demo@techo.test", sent.header("Remote-Email"));
        assertEquals("Inés Muñoz Demo", HeaderText.fromWire(sent.header("Remote-Name")));
        assertNull(sent.header("x-amzn-oidc-data"));
    }

    @Test
    void remoteHeadersAloneAreNotAnIdentity() {
        assertEquals(401, get("/session").asTenant().send().status());
        assertEquals(401, get("/session").asTenant().header("x-amzn-oidc-identity", TENANT).send().status());
    }

    @Test
    void remoteGroupsCannotWidenTheTokenGroups() {
        PortalCall.Answer answer = post("/maintenance-requests/" + LEASE_ID + "/start")
                .header("x-amzn-oidc-data", ALB.token())
                .header("Remote-Groups", "tecnicos")
                .send();

        assertEquals(403, answer.status());
    }

    @Test
    void rejectsTheAdminClientAndAcceptsThePortalOne() {
        Map<String, Object> header = TestAlb.header();
        header.put("client", "alb-admin");
        Map<String, Object> claims = TestAlb.claims();
        claims.put("groups", List.of("admins", "inquilinos"));

        assertEquals(401, get("/session").header("x-amzn-oidc-data", ALB.sign(header, claims)).send().status());
        assertEquals(200, get("/session").header("x-amzn-oidc-data", ALB.token()).send().status());
    }

    @Test
    void botRoutesDoNotDependOnTheProvider() {
        PAYMENTS.on("GET /balances/" + TENANT, Reply.ok(json(balance(TENANT))));

        assertEquals(200, get("/bot/balance").asBot(TENANT).send().status());
        assertEquals(401, get("/bot/balance").header("x-amzn-oidc-data", ALB.token()).send().status());
    }

    @TestConfiguration
    static class LocalKeys {

        @Bean
        @Primary
        AlbPublicKeySource localAlbPublicKeySource() {
            return keyId -> ALB.publicKey();
        }
    }
}
