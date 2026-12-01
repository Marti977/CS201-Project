package models;

public class AuditEntry {
    private final int entryId;
    private final int tick;
    private final String staffName;
    private final Role staffRole;
    private final String patientName;
    private final String medicationId;
    private final String medicationName;
    private final boolean approved;
    private final String reason;
    private final String prevHash;
    private final String entryHash;

    public AuditEntry(
            int entryId,
            int tick,
            String staffName,
            Role staffRole,
            String patientName,
            String medicationId,
            String medicationName,
            boolean approved,
            String reason,
            String prevHash,
            String entryHash) {
        this.entryId = entryId;
        this.tick = tick;
        this.staffName = staffName;
        this.staffRole = staffRole;
        this.patientName = patientName;
        this.medicationId = medicationId;
        this.medicationName = medicationName;
        this.approved = approved;
        this.reason = reason;
        this.prevHash = prevHash;
        this.entryHash = entryHash;
    }

    public int getEntryId() { return entryId; }
    public int getTick() { return tick; }
    public String getStaffName() { return staffName; }
    public Role getStaffRole() { return staffRole; }
    public String getPatientName() { return patientName; }
    public String getMedicationId() { return medicationId; }
    public String getMedicationName() { return medicationName; }
    public boolean isApproved() { return approved; }
    public String getReason() { return reason; }
    public String getPrevHash() { return prevHash; }
    public String getEntryHash() { return entryHash; }

    @Override
    public String toString() {
        String status = approved ? "APPROVED" : "DENIED (" + reason + ")";
        return String.format("[Tick %d] #%d | %s (%s) -> %s for %s | %s | Hash: %s",
                tick, entryId, staffName, staffRole, medicationName, patientName, status,
                entryHash.substring(0, Math.min(8, entryHash.length())));
    }
}