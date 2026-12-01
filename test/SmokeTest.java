import models.*;
import pharmacy.*;
import java.util.Collections;
import java.util.List;

public class SmokeTest {
    public static void main(String[] args) {
        testRoleMapping();
        testOtcDispenseSuccess();
        testAttendingStandardRxSuccess();
        testRbacDenialAndEscalation();
        testStockDepletionAndRestock();
        testAuditLogIntegrity();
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