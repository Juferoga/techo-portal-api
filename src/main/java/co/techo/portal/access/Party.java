package co.techo.portal.access;

import co.techo.commons.identity.UserGroups;

public enum Party {

    TENANT(UserGroups.TENANTS, "tenantUserId"),
    OWNER(UserGroups.OWNERS, "ownerUserId"),
    TECHNICIAN(UserGroups.TECHNICIANS, "technicianUserId");

    private final String group;
    private final String filterName;

    Party(String group, String filterName) {
        this.group = group;
        this.filterName = filterName;
    }

    public String group() {
        return group;
    }

    public String filterName() {
        return filterName;
    }
}
