package co.techo.portal.units;

public record UnitLocation(String unitCode, String buildingName, String buildingAddress) {

    public static final UnitLocation UNKNOWN = new UnitLocation(null, null, null);
}
