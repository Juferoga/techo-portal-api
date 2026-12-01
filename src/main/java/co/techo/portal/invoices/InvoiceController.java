package co.techo.portal.invoices;

import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import co.techo.portal.access.Caller;
import co.techo.portal.access.Party;
import co.techo.portal.access.PortalAccess;
import co.techo.portal.web.ResourceIds;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/invoices")
public class InvoiceController {

    private final InvoiceService invoices;

    public InvoiceController(InvoiceService invoices) {
        this.invoices = invoices;
    }

    @GetMapping
    @PortalAccess({Party.TENANT, Party.OWNER})
    Page<Invoice> list(
            Caller caller,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "page", required = false) String page,
            @RequestParam(name = "size", required = false) String size) {
        return invoices.list(caller, status, PageRequest.parse(page, size));
    }

    @GetMapping("/{invoiceId}")
    @PortalAccess({Party.TENANT, Party.OWNER})
    InvoiceDetail get(Caller caller, @PathVariable("invoiceId") String invoiceId) {
        return invoices.get(caller, ResourceIds.fromPath(invoiceId));
    }
}
