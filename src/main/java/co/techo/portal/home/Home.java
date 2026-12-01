package co.techo.portal.home;

import co.techo.portal.invoices.Invoice;
import co.techo.portal.leases.Lease;
import co.techo.portal.maintenance.MaintenanceRequest;
import co.techo.portal.payments.Balance;
import java.util.List;

public record Home(
        Balance balance, List<Lease> leases, List<MaintenanceRequest> openRequests, List<Invoice> pendingInvoices) {
}
