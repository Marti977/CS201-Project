package models;

/**
 * Represents a hospital physician with skill-based treatment speed, shift hours,
 * and an RBAC {@link Role} clearance tier for pharmacy withdrawals.
 */
public class Doctor implements Comparable<Doctor> {
    public String name;
    public int age;
    public String dob;
    public int skillLevel;              // Higher skill = fewer ticks needed per patient
    public Role role;                   // RBAC clearance tier derived from skillLevel
    public int shiftStart;
    public int shiftEnd;
    public boolean isBusy;
    public int remainingTreatmentTicks;
    public String currentPatientKey;

    public Doctor(String name, int age, String dob, int skillLevel, int shiftStart, int shiftEnd) {
        this(name, age, dob, skillLevel, Role.fromSkillLevel(skillLevel), shiftStart, shiftEnd);
    }

    public Doctor(String name, int age, String dob, int skillLevel, Role role, int shiftStart, int shiftEnd) {
        this.name = name;
        this.age = age;
        this.dob = dob;
        this.skillLevel = skillLevel;
        this.role = role != null ? role : Role.fromSkillLevel(skillLevel);
        this.shiftStart = shiftStart;
        this.shiftEnd = shiftEnd;
        this.isBusy = false;
        this.remainingTreatmentTicks = 0;
        this.currentPatientKey = "";
    }

    // Lookup key constructor for B-Tree searches
    public Doctor(String name, int age, String dob) {
        this(name, age, dob, 1, Role.NURSE_RESIDENT, 0, 24);
    }

    public String getKey() {
        return name + "|" + age + "|" + dob;
    }

    @Override
    public int compareTo(Doctor other) {
        return this.getKey().compareTo(other.getKey());
    }

    @Override
    public String toString() {
        return name + " [" + role.getDisplayName() + ", Skill " + skillLevel + "] | Shift: "
                + shiftStart + "-" + shiftEnd + (isBusy ? " [Busy]" : " [Available]");
    }
}