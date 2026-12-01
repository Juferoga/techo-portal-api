package co.techo.portal.uploads;

import co.techo.portal.access.Caller;
import co.techo.portal.access.Party;
import co.techo.portal.access.PortalAccess;
import co.techo.portal.web.ResourceIds;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/uploads")
public class UploadController {

    private final UploadService uploads;

    public UploadController(UploadService uploads) {
        this.uploads = uploads;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PortalAccess({Party.TENANT, Party.TECHNICIAN})
    UploadTicket request(Caller caller, @RequestBody UploadCommand command) {
        return uploads.request(caller, command);
    }

    @PostMapping(path = "/{attachmentId}/confirmation", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PortalAccess({Party.TENANT, Party.TECHNICIAN})
    Attachment confirm(
            Caller caller,
            @PathVariable("attachmentId") String attachmentId,
            @RequestBody ConfirmationCommand command) {
        return uploads.confirm(caller, ResourceIds.fromPath(attachmentId), command);
    }
}
