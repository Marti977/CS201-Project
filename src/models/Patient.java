package models;

import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

/**
 * Represents a hospital patient with condition severity, critical escalation timer,
 * and a chronological doubly linked list ({@link LinkedList}) of administered prescriptions.
 */
public class Patient implements Comparable<Patient> {
    public String name;
    public int age;
    public String dob;               // Unique combined with name + age
    public int conditionLevel;       // 0 = healthy, 10 = critical
    public int criticalTimeLimit;    // Ticks before escalating to critical (10)
    public int arrivalTick;
    public int timeWaited;
    public boolean isBeingSeen;
    public boolean isDischarged;

    // Doubly linked list maintaining chronological prescription history and dosing cooldowns
    private final LinkedList<PrescriptionRecord> prescriptionHistory = new LinkedList<>();

    public Patient(String name, int age, String dob, int conditionLevel, int criticalTimeLimit, int arrivalTick) {
        this.name = name;
        this.age = age;
        this.dob = dob;
        this.conditionLevel = conditionLevel;
        this.criticalTimeLimit = criticalTimeLimit;
        this.arrivalTick = arrivalTick;
        this.timeWaited = 0;
        this.isBeingSeen = false;
        this.isDischarged = false;
    }

    // Lookup key constructor for B-Tree searches
    public Patient(String name, int age, String dob) {
        this(name, age, dob, 0, 0, 0);
    }

    public String getKey() {
        return name + "|" + age + "|" + dob;
    }

    /** Appends a newly administered medication to the tail of the patient's doubly linked list. */
    public void addPrescription(PrescriptionRecord record) {
        if (record != null) {
            prescriptionHistory.addLast(record);
        }
    }

    /** Returns an unmodifiable view of the patient's chronological prescription timeline. */
    public List<PrescriptionRecord> getPrescriptionHistory() {
        return Collections.unmodifiableList(prescriptionHistory);
    }

    /**
     * Traverses recent prescriptions backward from the tail of the doubly linked list
     * to check if {@code medicationId} is still within its dosing cooldown window.
     */
    public boolean hasActiveCooldown(String medicationId, int currentTick) {
        Iterator<PrescriptionRecord> reverseIt = prescriptionHistory.descendingIterator();
        while (reverseIt.hasNext()) {
            PrescriptionRecord rec = reverseIt.next();
            if (rec.getMedicationId().equals(medicationId)) {
                return rec.isOnCooldown(currentTick);
            }
        }
        return false;
    }

    /**
     * Collects medication IDs currently active in the patient's system (on cooldown)
     * for O(1) contraindication checks before dispensing new drugs.
     */
    public Set<String> getActiveMedicationIds(int currentTick) {
        Set<String> activeIds = new HashSet<>();
        for (PrescriptionRecord rec : prescriptionHistory) {
            if (rec.isOnCooldown(currentTick)) {
                activeIds.add(rec.getMedicationId());
            }
        }
        return activeIds;
    }

    @Override
    public int compareTo(Patient other) {
        return this.getKey().compareTo(other.getKey());
    }

    @Override
    public String toString() {
        return name + " (Age " + age + ", DOB: " + dob + ") | Cond: " + conditionLevel
                + "/10 | Waited: " + timeWaited + "/" + criticalTimeLimit
                + " | Rx: " + prescriptionHistory.size();
    }
}