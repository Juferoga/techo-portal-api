package co.techo.portal.home;

import co.techo.portal.access.Caller;
import co.techo.portal.access.Party;
import co.techo.portal.invoices.InvoiceService;
import co.techo.portal.leases.LeaseService;
import co.techo.portal.maintenance.MaintenanceService;
import co.techo.portal.payments.PaymentService;
import org.springframework.stereotype.Service;

@Service
public class HomeService {

    private final LeaseService leases;
    private final InvoiceService invoices;
    private final MaintenanceService maintenance;
    private final PaymentService payments;

    public HomeService(
            LeaseService leases,
            InvoiceService invoices,
            MaintenanceService maintenance,
            PaymentService payments) {
        this.leases = leases;
        this.invoices = invoices;
        this.maintenance = maintenance;
        this.payments = payments;
    }

    Home summary(Caller caller) {
        return new Home(
                caller.parties().contains(Party.TENANT) ? payments.balance(caller) : null,
                leases.active(caller),
                maintenance.unresolved(caller),
                invoices.unsettled(caller));
    }
}
