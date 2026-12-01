package co.techo.portal.payments;

import co.techo.commons.http.HeaderNames;
import co.techo.portal.access.Caller;
import co.techo.portal.access.Party;
import co.techo.portal.access.PortalAccess;
import co.techo.portal.upstream.UpstreamReply;
import co.techo.portal.web.ResourceIds;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Collections;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/payments")
public class PaymentController {

    private final PaymentService payments;

    public PaymentController(PaymentService payments) {
        this.payments = payments;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PortalAccess(Party.TENANT)
    ResponseEntity<PaymentConfirmation> register(
            Caller caller, HttpServletRequest request, @RequestBody PaymentOrder order) {
        String key = IdempotencyKeys.require(Collections.list(request.getHeaders(HeaderNames.IDEMPOTENCY_KEY)));
        UpstreamReply<PaymentConfirmation> reply = payments.register(caller, key, order);
        return ResponseEntity.status(reply.status()).body(reply.body());
    }

    @GetMapping("/{paymentId}/receipt")
    @PortalAccess({Party.TENANT, Party.OWNER})
    Receipt receipt(Caller caller, @PathVariable("paymentId") String paymentId) {
        return payments.receipt(caller, ResourceIds.fromPath(paymentId));
    }
}
