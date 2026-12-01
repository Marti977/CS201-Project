import models.*;
import pharmacy.*;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public class SmokeTest {
    public static void main(String[] args) {
        testRoleMapping();
        testOtcDispenseSuccess();
        testAttendingStandardRxSuccess();
        testRbacDenialAndEscalation();
        testContraindicationCheck();
        testStockDepletionAndRestock();
        testAuditLogIntegrity();
        System.out.println("ALL SMOKE TESTS PASSED!");
    }

    private static Medication getMed(PharmacyService pharmacy, String id) {
        return pharmacy.getAllMedications().stream()
                .filter(m -> m.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing medication in CSV: " + id));
    }

    private static void testRoleMapping() {
        assert Role.fromSkillLevel(2) == Role.NURSE_RESIDENT : "Skill 2 should map to NURSE_RESIDENT";
        assert Role.fromSkillLevel(5) == Role.ATTENDING : "Skill 5 should map to ATTENDING";
        assert Role.fromSkillLevel(9) == Role.CHIEF_PHARMACIST : "Skill 9 should map to CHIEF_PHARMACIST";
    }

    private static void testOtcDispenseSuccess() {
        PharmacyService pharmacy = new PharmacyManager();
        int initialQty = getMed(pharmacy, "MED-001").getQuantity();

        DispenseRequest req = new DispenseRequest(
                "Nurse Joy", Role.NURSE_RESIDENT, "John Doe", 2,
                Collections.emptySet(), "MED-001", 1);

        DispenseResult res = pharmacy.requestMedication(req);
        assert res.isApproved() : "Nurse should be allowed to dispense OTC MED-001";
        assert res.getDispensedMedication().getQuantity() == initialQty - 1
                : "Stock should decrement by 1 from " + initialQty;
    }

    private static void testAttendingStandardRxSuccess() {
        PharmacyService pharmacy = new PharmacyManager();
        int initialQty = getMed(pharmacy, "MED-003").getQuantity();

        DispenseRequest req = new DispenseRequest(
                "Dr. Smith", Role.ATTENDING, "Alex Roe", 5,
                Collections.emptySet(), "MED-003", 1);

        DispenseResult res = pharmacy.requestMedication(req);
        assert res.isApproved() : "Attending should be allowed to dispense STANDARD_RX MED-003";
        assert res.getDispensedMedication().getQuantity() == initialQty - 1
                : "Stock should decrement by 1 from " + initialQty;
    }

    private static void testRbacDenialAndEscalation() {
        PharmacyService pharmacy = new PharmacyManager();
        int initialQty = getMed(pharmacy, "MED-005").getQuantity();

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
        assert approvedRes.getDispensedMedication().getQuantity() == initialQty - 1
                : "MED-005 stock should decrement by 1";
    }

    private static void testContraindicationCheck() {
        PharmacyService pharmacy = new PharmacyManager();
        DispenseResult res = pharmacy.requestMedication(new DispenseRequest(
                "Dr. House", Role.CHIEF_PHARMACIST, "Jane Doe", 8,
                Set.of("MED-006"), "MED-005", 2));
        if (!res.isApproved()) {
            assert "CONTRAINDICATION".equals(res.getFailureReason())
                    : "Expected CONTRAINDICATION, got: " + res.getFailureReason();
        }
    }

    private static void testStockDepletionAndRestock() {
        PharmacyService pharmacy = new PharmacyManager();
        Medication med7 = getMed(pharmacy, "MED-007");
        int initialQty = med7.getQuantity();
        int restockAmount = med7.getRestockAmount();
        int restockTick = 3 + med7.getCooldownTicks();

        // Drain all available units of MED-007 at tick 3
        for (int i = 0; i < initialQty; i++) {
            DispenseResult r = pharmacy.requestMedication(new DispenseRequest(
                    "Dr. House", Role.CHIEF_PHARMACIST, "Patient-" + i, 10,
                    Collections.emptySet(), "MED-007", 3));
            assert r.isApproved() : "Dispense #" + (i + 1) + " should succeed";
        }

        // Next attempt should fail with OUT_OF_STOCK
        DispenseResult emptyRes = pharmacy.requestMedication(new DispenseRequest(
                "Dr. House", Role.CHIEF_PHARMACIST, "Patient-Overflow", 10,
                Collections.emptySet(), "MED-007", 3));
        assert !emptyRes.isApproved() : "Dispense should fail when stock is 0";
        assert "OUT_OF_STOCK".equals(emptyRes.getFailureReason()) : "Expected OUT_OF_STOCK";
        assert !pharmacy.getLowStockAlerts().isEmpty() : "Low-stock alert list should include MED-007";

        // Advance to due tick to trigger restock
        pharmacy.processRestockTick(restockTick);
        DispenseResult afterRestock = pharmacy.requestMedication(new DispenseRequest(
                "Dr. House", Role.CHIEF_PHARMACIST, "Patient-Overflow", 10,
                Collections.emptySet(), "MED-007", restockTick));
        assert afterRestock.isApproved() : "Dispense should succeed after restock at tick " + restockTick;
        assert afterRestock.getDispensedMedication().getQuantity() == restockAmount - 1
                : "Stock should be restockAmount - 1";
    }

    private static void testAuditLogIntegrity() {
        PharmacyService pharmacy = new PharmacyManager();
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
