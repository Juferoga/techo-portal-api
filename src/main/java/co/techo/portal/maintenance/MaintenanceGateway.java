package co.techo.portal.maintenance;

import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import co.techo.portal.access.Caller;
import co.techo.portal.uploads.Attachment;
import co.techo.portal.uploads.ConfirmationCommand;
import co.techo.portal.uploads.UploadCommand;
import co.techo.portal.uploads.UploadTicket;
import co.techo.portal.upstream.UpstreamClient;
import co.techo.portal.upstream.UpstreamClients;
import co.techo.portal.upstream.UpstreamRequest;
import co.techo.portal.upstream.UpstreamService;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class MaintenanceGateway {

    private static final String REQUESTS = "requests";
    private static final String ATTACHMENTS = "attachments";

    private final UpstreamClient maintenance;

    public MaintenanceGateway(UpstreamClients clients) {
        this.maintenance = clients.of(UpstreamService.MAINTENANCE);
    }

    public MaintenanceRequestDetail request(Caller caller, String requestId) {
        return maintenance.fetch(caller, UpstreamRequest.get(REQUESTS, requestId), MaintenanceRequestDetail.class);
    }

    public UploadTicket uploadTicket(Caller caller, UploadCommand command) {
        return maintenance.fetch(
                caller, UpstreamRequest.post(command, ATTACHMENTS, "upload-url"), UploadTicket.class);
    }

    public Attachment confirm(Caller caller, String attachmentId, ConfirmationCommand command) {
        return maintenance.fetch(
                caller, UpstreamRequest.post(command, ATTACHMENTS, attachmentId, "confirmation"), Attachment.class);
    }

    Page<MaintenanceRequest> requests(Caller caller, Map<String, String> filters, PageRequest page) {
        return maintenance.fetchPage(caller, filters, page, MaintenanceRequest.class, REQUESTS);
    }

    MaintenanceRequestDetail create(Caller caller, Submission submission) {
        return maintenance.fetch(
                caller, UpstreamRequest.post(submission, REQUESTS), MaintenanceRequestDetail.class);
    }

    MaintenanceRequestDetail start(Caller caller, String requestId) {
        return maintenance.fetch(
                caller, UpstreamRequest.post(null, REQUESTS, requestId, "start"), MaintenanceRequestDetail.class);
    }

    MaintenanceRequestDetail close(Caller caller, String requestId, ClosureNotes notes) {
        return maintenance.fetch(
                caller, UpstreamRequest.post(notes, REQUESTS, requestId, "closure"), MaintenanceRequestDetail.class);
    }

    void cancel(Caller caller, String requestId) {
        maintenance.discard(caller, UpstreamRequest.delete(REQUESTS, requestId));
    }
}
