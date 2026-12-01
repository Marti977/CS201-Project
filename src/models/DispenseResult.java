package models;

public class DispenseResult {
    private final boolean approved;
    private final String failureReason;
    private final Medication dispensedMedication;
    private final AuditEntry auditEntry;

    private DispenseResult(
            boolean approved,
            String failureReason,
            Medication dispensedMedication,
            AuditEntry auditEntry) {
        this.approved = approved;
        this.failureReason = failureReason;
        this.dispensedMedication = dispensedMedication;
        this.auditEntry = auditEntry;
    }

    public static DispenseResult approved(Medication med, AuditEntry entry) {
        return new DispenseResult(true, null, med, entry);
    }

    public static DispenseResult denied(String reason, Medication med, AuditEntry entry) {
        return new DispenseResult(false, reason, med, entry);
    }

    public boolean isApproved() { return approved; }
    public String getFailureReason() { return failureReason; }
    public Medication getDispensedMedication() { return dispensedMedication; }
    public AuditEntry getAuditEntry() { return auditEntry; }
}