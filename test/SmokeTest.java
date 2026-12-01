import models.*;
import pharmacy.*;
import java.util.Collections;
import java.util.List;
import java.util.Arrays;
import java.util.HashSet;

public class SmokeTest {
    public static void main(String[] args) throws Exception {
        testRoleMapping();
        testOtcDispenseSuccess();
        testAttendingStandardRxSuccess();
        testRbacDenialAndEscalation();
        testStockDepletionAndRestock();
        testAuditLogIntegrity();
        PharmacyManagerTest.main(args);
        System.out.println("ALL SMOKE TESTS PASSED!");
    }

    private static void testRoleMapping() {
        assert Role.fromSkillLevel(2) == Role.NURSE_RESIDENT : "Skill 2 should map to NURSE_RESIDENT";
        assert Role.fromSkillLevel(5) == Role.ATTENDING : "Skill 5 should map to ATTENDING";
        assert Role.fromSkillLevel(9) == Role.CHIEF_PHARMACIST : "Skill 9 should map to CHIEF_PHARMACIST";
    }

    private static void testOtcDispenseSuccess() {
        PharmacyService pharmacy = new MockPharmacyService();
        DispenseRequest req = new DispenseRequest(
                "Nurse Joy", Role.NURSE_RESIDENT, "John Doe", 2,
                Collections.emptySet(), "MED-001", 1);

        DispenseResult res = pharmacy.requestMedication(req);
        assert res.isApproved() : "Nurse should be allowed to dispense OTC MED-001";
        assert res.getDispensedMedication().getQuantity() == 24 : "Stock should decrement from 25 to 24";
    }

    private static void testAttendingStandardRxSuccess() {
        PharmacyService pharmacy = new MockPharmacyService();
        DispenseRequest req = new DispenseRequest(
                "Dr. Smith", Role.ATTENDING, "Alex Roe", 5,
                Collections.emptySet(), "MED-003", 1);

        DispenseResult res = pharmacy.requestMedication(req);
        assert res.isApproved() : "Attending should be allowed to dispense STANDARD_RX MED-003";
        assert res.getDispensedMedication().getQuantity() == 11 : "Stock should decrement from 12 to 11";
    }

    private static void testRbacDenialAndEscalation() {
        PharmacyService pharmacy = new MockPharmacyService();

        // 1. Nurse attempts restricted narcotic -> Denied
        DispenseRequest deniedReq = new DispenseRequest(
                "Nurse Joy", Role.NURSE_RESIDENT, "Jane Doe", 8,
                Collections.emptySet(), "MED-005", 2);
        DispenseResult deniedRes = pharmacy.requestMedication(deniedReq);

        assert !deniedRes.isApproved() : "Nurse must be denied RESTRICTED_NARCOTIC";
        assert "INSUFFICIENT_CLEARANCE".equals(deniedRes.getFailureReason()) : "Expected INSUFFICIENT_CLEARANCE";

        // 2. Escalate to Chief Pharmacist -> Approved
        DispenseRequest escalatedReq = new DispenseRequest(
                "Dr. House", Role.CHIEF_PHARMACIST, "Jane Doe", 8,
                Collections.emptySet(), "MED-005", 2);
        DispenseResult approvedRes = pharmacy.requestMedication(escalatedReq);

        assert approvedRes.isApproved() : "Chief Pharmacist should be approved for MED-005";
        assert approvedRes.getDispensedMedication().getQuantity() == 5 : "MED-005 stock should decrement to 5";
    }

    private static void testStockDepletionAndRestock() {
        PharmacyService pharmacy = new MockPharmacyService();

        // Drain MED-007 (initial stock = 4, restockThreshold = 2, restockAmount = 8)
        for (int i = 0; i < 4; i++) {
            DispenseResult r = pharmacy.requestMedication(new DispenseRequest(
                    "Dr. House", Role.CHIEF_PHARMACIST, "Patient-" + i, 10,
                    Collections.emptySet(), "MED-007", 3));
            assert r.isApproved() : "Dispense #" + (i + 1) + " should succeed";
        }

        // 5th attempt should fail with OUT_OF_STOCK
        DispenseResult emptyRes = pharmacy.requestMedication(new DispenseRequest(
                "Dr. House", Role.CHIEF_PHARMACIST, "Patient-5", 10,
                Collections.emptySet(), "MED-007", 3));
        assert !emptyRes.isApproved() : "5th dispense should fail when stock is 0";
        assert "OUT_OF_STOCK".equals(emptyRes.getFailureReason()) : "Expected OUT_OF_STOCK";
        assert !pharmacy.getLowStockAlerts().isEmpty() : "Low-stock alert list should include MED-007";

        // Tick 5 triggers restock (+8)
        pharmacy.processRestockTick(5);
        DispenseResult afterRestock = pharmacy.requestMedication(new DispenseRequest(
                "Dr. House", Role.CHIEF_PHARMACIST, "Patient-5", 10,
                Collections.emptySet(), "MED-007", 5));
        assert afterRestock.isApproved() : "Dispense should succeed after restock at tick 5";
        assert afterRestock.getDispensedMedication().getQuantity() == 7 : "Stock should be 8 - 1 = 7";
    }

    private static void testAuditLogIntegrity() {
        PharmacyService pharmacy = new MockPharmacyService();
        pharmacy.requestMedication(new DispenseRequest(
                "Nurse Joy", Role.NURSE_RESIDENT, "Jane Doe", 8,
                Collections.emptySet(), "MED-005", 1));
        pharmacy.requestMedication(new DispenseRequest(
                "Dr. House", Role.CHIEF_PHARMACIST, "Jane Doe", 8,
                Collections.emptySet(), "MED-005", 1));

        List<AuditEntry> allLogs = pharmacy.getAuditLog();
        List<AuditEntry> deniedLogs = pharmacy.getDeniedAuditLog();

        assert allLogs.size() == 2 : "Expected 2 total audit entries";
        assert deniedLogs.size() == 1 : "Expected 1 denied audit entry";
        assert pharmacy.verifyAuditIntegrity() : "Audit chain integrity should validate";
    }
}
class PharmacyManagerTest {
    public static void main(String[] args) throws Exception {
        testCsvPermissionsAndInteractions();
        testStockAndRestock();
        testAuditTampering();
        System.out.println("ALL PHARMACY MANAGER TESTS PASSED!");
    }

    private static DispenseRequest request(Role role, String med, int tick, String... active) {
        return new DispenseRequest("Staff", role, "Patient", 5,
                new HashSet<>(Arrays.asList(active)), med, tick);
    }

    private static void testCsvPermissionsAndInteractions() {
        PharmacyManager pharmacy = new PharmacyManager();
        assert pharmacy.getAllMedications().size() == 8 : "Expected 8 medications from CSV";
        assert pharmacy.findMedicationForCondition(10).get().getId().equals("MED-008");

        Medication aspirin = pharmacy.getAllMedications().stream()
                .filter(med -> med.getId().equals("MED-005")).findFirst().get();
        assert !pharmacy.requestMedication(request(Role.NURSE_RESIDENT, "MED-005", 1)).isApproved();
        assert !pharmacy.requestMedication(request(Role.ATTENDING, "MED-006", 1)).isApproved();
        assert pharmacy.requestMedication(request(Role.ATTENDING, "MED-005", 1, "MED-004"))
                .getFailureReason().equals("CONTRAINDICATION");
        assert aspirin.getQuantity() == 15 : "Denied requests must not reduce stock";
        assert pharmacy.requestMedication(request(Role.ATTENDING, "MED-004", 1, "MED-005"))
                .getFailureReason().equals("CONTRAINDICATION");
        assert pharmacy.requestMedication(request(Role.ATTENDING, "MED-005", 1)).isApproved();
        assert pharmacy.requestMedication(request(Role.CHIEF_PHARMACIST, "missing", 1))
                .getFailureReason().equals("MEDICATION_NOT_FOUND");
        assert pharmacy.getDeniedAuditLog().size() == 5;
        assert pharmacy.verifyAuditIntegrity();
    }

    private static void testStockAndRestock() {
        PharmacyManager pharmacy = new PharmacyManager();
        for (int i = 0; i < 5; i++) {
            assert pharmacy.requestMedication(request(Role.CHIEF_PHARMACIST, "MED-008", 10)).isApproved();
        }
        assert pharmacy.requestMedication(request(Role.CHIEF_PHARMACIST, "MED-008", 10))
                .getFailureReason().equals("OUT_OF_STOCK");

        for (int i = 0; i < 4; i++) {
            assert pharmacy.requestMedication(request(Role.CHIEF_PHARMACIST, "MED-007", 10)).isApproved();
        }
        assert pharmacy.getLowStockAlerts().size() == 2;
        assert pharmacy.getLowStockAlerts().get(0).getId().equals("MED-008");
        assert pharmacy.getLowStockAlerts().get(1).getId().equals("MED-007");

        pharmacy.processRestockTick(11);
        assert pharmacy.getLowStockAlerts().get(0).getQuantity() == 0;
        pharmacy.processRestockTick(12);
        Medication epinephrine = pharmacy.getAllMedications().stream()
                .filter(med -> med.getId().equals("MED-008")).findFirst().get();
        assert epinephrine.getQuantity() == 8;
    }

    private static void testAuditTampering() throws Exception {
        PharmacyManager pharmacy = new PharmacyManager();
        pharmacy.requestMedication(request(Role.NURSE_RESIDENT, "MED-005", 1));
        pharmacy.requestMedication(request(Role.ATTENDING, "MED-005", 1));
        assert pharmacy.verifyAuditIntegrity();

        java.lang.reflect.Field field = PharmacyManager.class.getDeclaredField("audit");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<AuditEntry> log = (List<AuditEntry>) field.get(pharmacy);
        AuditEntry original = log.get(0);
        log.set(0, new AuditEntry(original.getEntryId(), original.getTick(), "Tampered",
                original.getStaffRole(), original.getPatientName(), original.getMedicationId(),
                original.getMedicationName(), original.isApproved(), original.getReason(),
                original.getPrevHash(), original.getEntryHash()));
        assert !pharmacy.verifyAuditIntegrity() : "Tampering should be detected";
    }
}
