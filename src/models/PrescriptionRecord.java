package models;

/**
 * Represents a single administered medication event stored inside a patient's
 * chronological {@code LinkedList<PrescriptionRecord>} prescription timeline.
 * Enforces per-medication dosing cooldowns and prevents double-dosing.
 */
public class PrescriptionRecord {
    private final String medicationId;
    private final String medicationName;
    private final String dosage;
    private final String administeredBy;
    private final Role staffRole;
    private final int tickAdministered;
    private final int cooldownUntilTick;

    public PrescriptionRecord(
            String medicationId,
            String medicationName,
            String dosage,
            String administeredBy,
            Role staffRole,
            int tickAdministered,
            int cooldownTicks) {
        this.medicationId = medicationId;
        this.medicationName = medicationName;
        this.dosage = dosage;
        this.administeredBy = administeredBy;
        this.staffRole = staffRole;
        this.tickAdministered = tickAdministered;
        this.cooldownUntilTick = tickAdministered + cooldownTicks;
    }

    public String getMedicationId() { return medicationId; }
    public String getMedicationName() { return medicationName; }
    public String getDosage() { return dosage; }
    public String getAdministeredBy() { return administeredBy; }
    public Role getStaffRole() { return staffRole; }
    public int getTickAdministered() { return tickAdministered; }
    public int getCooldownUntilTick() { return cooldownUntilTick; }

    /** Returns true if the medication's dosing cooldown window is still active at currentTick. */
    public boolean isOnCooldown(int currentTick) {
        return currentTick < cooldownUntilTick;
    }

    /** Returns the remaining simulation ticks before another dose may be safely administered. */
    public int getRemainingCooldown(int currentTick) {
        return Math.max(0, cooldownUntilTick - currentTick);
    }

    @Override
    public String toString() {
        return String.format("[Tick %d] %s (%s) — by %s (%s) | Cooldown until Tick %d",
                tickAdministered, medicationName, dosage, administeredBy, staffRole.name(), cooldownUntilTick);
    }
}