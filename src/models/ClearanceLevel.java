package models;

public enum ClearanceLevel {
    OTC("Over-the-Counter"),
    STANDARD_RX("Standard Prescription"),
    RESTRICTED_NARCOTIC("Restricted Narcotic / Critical Care");

    private final String displayName;

    ClearanceLevel(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}