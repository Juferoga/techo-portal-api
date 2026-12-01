package co.techo.portal.support;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Fixtures {

    public static final String TENANT = "inquilino.demo";
    public static final String OWNER = "propietario.demo";
    public static final String TECHNICIAN = "tecnico.demo";
    public static final String STRANGER = "otra.persona";

    public static final String LEASE_ID = "11111111-1111-4111-8111-111111111111";
    public static final String INVOICE_ID = "22222222-2222-4222-8222-222222222222";
    public static final String PAYMENT_ID = "33333333-3333-4333-8333-333333333333";
    public static final String REQUEST_ID = "44444444-4444-4444-8444-444444444444";
    public static final String ATTACHMENT_ID = "55555555-5555-4555-8555-555555555555";
    public static final String OTHER_ID = "99999999-9999-4999-8999-999999999999";

    private static final ObjectMapper JSON = new ObjectMapper();

    private Fixtures() {
    }

    public static String json(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException(failure);
        }
    }

    public static Map<String, Object> object(Object... pairs) {
        Map<String, Object> object = new LinkedHashMap<>();
        for (int index = 0; index < pairs.length; index += 2) {
            if (pairs[index + 1] != null) {
                object.put((String) pairs[index], pairs[index + 1]);
            }
        }
        return object;
    }

    public static Map<String, Object> page(Object... items) {
        return object("items", List.of(items), "page", 0, "size", 100, "total", items.length);
    }

    public static Map<String, Object> lease(String id, String tenant, String owner, String startDate) {
        return object("id", id, "unitId", OTHER_ID, "unitCode", "A-101", "buildingName", "Edificio de prueba",
                "tenantUserId", tenant, "ownerUserId", owner, "rentAmount", 850000, "paymentDay", 5,
                "startDate", startDate, "endDate", "2027-12-31", "status", "ACTIVE", "version", 1);
    }

    public static Map<String, Object> leaseDetail(String tenant, String owner) {
        Map<String, Object> detail = lease(LEASE_ID, tenant, owner, "2026-01-01");
        detail.put("guarantors", List.of(object("fullName", "Persona Ficticia", "documentNumber", "000000",
                "phone", "0000000", "email", "fiadora@techo.test")));
        detail.put("documents", List.of());
        detail.put("rentChanges", List.of());
        return detail;
    }

    public static Map<String, Object> invoice(String id, String tenant, String owner, String dueDate) {
        return object("id", id, "leaseId", LEASE_ID, "unitId", OTHER_ID, "tenantUserId", tenant,
                "ownerUserId", owner, "period", "2026-12", "issueDate", "2026-12-01", "dueDate", dueDate,
                "totalAmount", 850000, "paidAmount", 0, "pendingAmount", 850000, "status", "PENDING");
    }

    public static Map<String, Object> invoiceDetail(String tenant, String owner) {
        Map<String, Object> detail = invoice(INVOICE_ID, tenant, owner, "2026-12-05");
        detail.put("items", List.of(object("concept", "RENT", "description", "Canon", "amount", 850000)));
        detail.put("payments", List.of());
        return detail;
    }

    public static Map<String, Object> paymentWithParties(String tenant, String owner) {
        return object("id", PAYMENT_ID, "invoiceId", INVOICE_ID, "amount", 100000, "method", "SIMULATED_CARD",
                "paidAt", "2026-12-01T10:00:00-05:00", "tenantUserId", tenant, "ownerUserId", owner);
    }

    public static Map<String, Object> paymentConfirmation() {
        return object(
                "payment", object("id", PAYMENT_ID, "invoiceId", INVOICE_ID, "amount", 100000,
                        "method", "SIMULATED_CARD", "paidAt", "2026-12-01T10:00:00-05:00"),
                "invoice", object("status", "PARTIAL", "pendingAmount", 750000),
                "receipt", object("id", OTHER_ID, "number", "TECHO-2026-000001", "status", "REQUESTED"));
    }

    public static Map<String, Object> receipt() {
        return object("id", OTHER_ID, "paymentId", PAYMENT_ID, "number", "TECHO-2026-000001", "status", "REQUESTED");
    }

    public static Map<String, Object> balance(String tenant) {
        return object("tenantUserId", tenant, "pendingAmount", 850000, "overdueAmount", 0, "openInvoices", 1);
    }

    public static Map<String, Object> maintenanceRequest(
            String id, String tenant, String owner, String technician, String createdAt) {
        return object("id", id, "unitId", OTHER_ID, "leaseId", LEASE_ID, "tenantUserId", tenant,
                "ownerUserId", owner, "technicianUserId", technician, "category", "PLUMBING", "priority", "MEDIUM",
                "description", "Gotea la llave", "status", "ASSIGNED", "channel", "web", "createdAt", createdAt);
    }

    public static Map<String, Object> requestDetail(
            String tenant, String owner, String technician, Object... attachments) {
        Map<String, Object> detail =
                maintenanceRequest(REQUEST_ID, tenant, owner, technician, "2026-12-01T09:00:00-05:00");
        detail.put("attachments", List.of(attachments));
        detail.put("history", List.of());
        return detail;
    }

    public static Map<String, Object> attachment(String kind) {
        return object("id", ATTACHMENT_ID, "kind", kind, "contentType", "image/png",
                "url", "https://files.techo.localhost:8443/techo-files/maintenance/foto");
    }

    public static Map<String, Object> uploadTicket() {
        return object("attachmentId", ATTACHMENT_ID,
                "uploadUrl", "https://files.techo.localhost:8443/techo-files/maintenance/carga",
                "expiresAt", "2026-12-01T10:15:00-05:00");
    }
}
