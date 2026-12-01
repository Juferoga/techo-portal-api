package co.techo.portal.bot;

import co.techo.portal.access.BotAccess;
import co.techo.portal.access.Caller;
import co.techo.portal.leases.Lease;
import co.techo.portal.leases.LeaseService;
import co.techo.portal.maintenance.MaintenanceRequestDetail;
import co.techo.portal.maintenance.MaintenanceService;
import co.techo.portal.payments.Balance;
import co.techo.portal.payments.PaymentService;
import co.techo.portal.uploads.Attachment;
import co.techo.portal.uploads.ConfirmationCommand;
import co.techo.portal.uploads.UploadCommand;
import co.techo.portal.uploads.UploadKind;
import co.techo.portal.uploads.UploadService;
import co.techo.portal.uploads.UploadTicket;
import co.techo.portal.web.ResourceIds;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@BotAccess
@RestController
@RequestMapping("/bot")
public class BotController {

    private final PaymentService payments;
    private final LeaseService leases;
    private final MaintenanceService maintenance;
    private final UploadService uploads;

    public BotController(
            PaymentService payments,
            LeaseService leases,
            MaintenanceService maintenance,
            UploadService uploads) {
        this.payments = payments;
        this.leases = leases;
        this.maintenance = maintenance;
        this.uploads = uploads;
    }

    @GetMapping("/balance")
    Balance balance(Caller caller) {
        return payments.balance(caller);
    }

    @GetMapping("/leases")
    List<Lease> leases(Caller caller) {
        return leases.active(caller);
    }

    @PostMapping(path = "/maintenance-requests", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    MaintenanceRequestDetail createRequest(Caller caller, @RequestBody BotMaintenanceRequest request) {
        return maintenance.create(caller, request.toCommand());
    }

    @PostMapping(path = "/uploads", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    UploadTicket requestUpload(Caller caller, @RequestBody UploadCommand command) {
        return uploads.request(caller, command.defaultingTo(UploadKind.REPORT));
    }

    @PostMapping(path = "/uploads/{attachmentId}/confirmation", consumes = MediaType.APPLICATION_JSON_VALUE)
    Attachment confirmUpload(
            Caller caller,
            @PathVariable("attachmentId") String attachmentId,
            @RequestBody ConfirmationCommand command) {
        return uploads.confirm(caller, ResourceIds.fromPath(attachmentId), command);
    }
}
