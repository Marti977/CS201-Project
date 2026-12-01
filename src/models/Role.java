package models;

public enum Role {
    NURSE_RESIDENT("Nurse / Resident"),
    ATTENDING("Attending Physician"),
    CHIEF_PHARMACIST("Chief of Medicine / Pharmacist");

    private final String displayName;

    Role(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** Maps existing numeric doctor skill levels (1-10) to a Role if CSV lacks an explicit role column. */
    public static Role fromSkillLevel(int skillLevel) {
        if (skillLevel >= 8) {
            return CHIEF_PHARMACIST;
        } else if (skillLevel >= 4) {
            return ATTENDING;
        }
        return NURSE_RESIDENT;
    }
}