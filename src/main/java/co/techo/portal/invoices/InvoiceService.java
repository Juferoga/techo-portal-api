package co.techo.portal.invoices;

import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import co.techo.portal.access.Caller;
import co.techo.portal.access.Orders;
import co.techo.portal.access.OwnedListing;
import co.techo.portal.access.Party;
import co.techo.portal.payments.PaymentsGateway;
import co.techo.portal.web.Violations;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class InvoiceService {

    private static final Party[] READERS = {Party.TENANT, Party.OWNER};
    private static final Set<String> STATUSES = Set.of("PENDING", "PARTIAL", "PAID", "OVERDUE");
    private static final List<String> UNSETTLED = List.of("PENDING", "PARTIAL", "OVERDUE");

    private final PaymentsGateway payments;

    public InvoiceService(PaymentsGateway payments) {
        this.payments = payments;
    }

    public Page<Invoice> list(Caller caller, String status, PageRequest page) {
        Map<String, String> filters = Map.of();
        if (status != null) {
            new Violations().requireOneOf(status, STATUSES, "status").verify();
            filters = Map.of("status", status);
        }
        return listing(caller).page(caller, caller.actingAs(READERS), filters, page);
    }

    public List<Invoice> unsettled(Caller caller) {
        OwnedListing<Invoice> listing = listing(caller);
        List<Invoice> found = new ArrayList<>();
        for (Party party : caller.actingAs(READERS)) {
            UNSETTLED.forEach(status -> found.addAll(listing.every(caller, party, Map.of("status", status))));
        }
        return listing.merge(found);
    }

    public InvoiceDetail get(Caller caller, String invoiceId) {
        return caller.requireOwnership(payments.invoice(caller, invoiceId), READERS);
    }

    private OwnedListing<Invoice> listing(Caller caller) {
        return new OwnedListing<>(
                (filters, page) -> payments.invoices(caller, filters, page),
                Invoice::id,
                Orders.newestFirst(Invoice::dueDate, Invoice::id));
    }
}
