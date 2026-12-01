package models;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class DispenseRequest {
    private final String staffName;
    private final Role staffRole;
    private final String patientName;
    private final int patientCondition;
    private final Set<String> activeMedicationIds;
    private final String medicationId;
    private final int tick;

    public DispenseRequest(
            String staffName,
            Role staffRole,
            String patientName,
            int patientCondition,
            Set<String> activeMedicationIds,
            String medicationId,
            int tick) {
        this.staffName = staffName;
        this.staffRole = staffRole;
        this.patientName = patientName;
        this.patientCondition = patientCondition;
        this.activeMedicationIds = activeMedicationIds == null
                ? Collections.emptySet()
                : Collections.unmodifiableSet(new HashSet<>(activeMedicationIds));
        this.medicationId = medicationId;
        this.tick = tick;
    }

    public String getStaffName() { return staffName; }
    public Role getStaffRole() { return staffRole; }
    public String getPatientName() { return patientName; }
    public int getPatientCondition() { return patientCondition; }
    public Set<String> getActiveMedicationIds() { return activeMedicationIds; }
    public String getMedicationId() { return medicationId; }
    public int getTick() { return tick; }
}