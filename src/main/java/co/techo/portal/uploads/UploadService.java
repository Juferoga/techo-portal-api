package co.techo.portal.uploads;

import co.techo.portal.access.Caller;
import co.techo.portal.access.Party;
import co.techo.portal.maintenance.MaintenanceGateway;
import org.springframework.stereotype.Service;

@Service
public class UploadService {

    private final MaintenanceGateway maintenance;

    public UploadService(MaintenanceGateway maintenance) {
        this.maintenance = maintenance;
    }

    public UploadTicket request(Caller caller, UploadCommand command) {
        command.verify();
        Party author = UploadKind.valueOf(command.kind()).author();
        caller.requireAny(author);
        caller.requireOwnership(maintenance.request(caller, command.requestId()), author);
        return maintenance.uploadTicket(caller, command);
    }

    public Attachment confirm(Caller caller, String attachmentId, ConfirmationCommand command) {
        command.verify();
        caller.requireOwnership(
                maintenance.request(caller, command.requestId()), Party.TENANT, Party.TECHNICIAN);
        return maintenance.confirm(caller, attachmentId, command);
    }
}
