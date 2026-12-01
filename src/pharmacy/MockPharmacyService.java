package pharmacy;

import models.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Temporary stub so SimulationEngine and JavaFX UI can be built and tested
 * in parallel before swapping in Person A's PharmacyManager.
 */
public class MockPharmacyService implements PharmacyService {
    private final Map<String, Medication> meds = new LinkedHashMap<>();
    private final List<AuditEntry> logs = new ArrayList<>();

    public MockPharmacyService() {
        meds.put("MED-001", new Medication("MED-001", "Acetaminophen", "500mg", ClearanceLevel.OTC, 25, 5, 20, 2, 1, 3));
        meds.put("MED-003", new Medication("MED-003", "Amoxicillin", "500mg", ClearanceLevel.STANDARD_RX, 12, 4, 15, 3, 4, 6));
        meds.put("MED-005", new Medication("MED-005", "Morphine Sulfate", "10mg", ClearanceLevel.RESTRICTED_NARCOTIC, 6, 3, 10, 4, 7, 9));
        meds.put("MED-007", new Medication("MED-007", "Epinephrine", "1mg", ClearanceLevel.RESTRICTED_NARCOTIC, 4, 2, 8, 2, 10, 10));
    }

    @Override
    public DispenseResult requestMedication(DispenseRequest req) {
        Medication med = meds.get(req.getMedicationId());
        if (med == null) {
            AuditEntry entry = appendLog(req, "Unknown Med", false, "MEDICATION_NOT_FOUND");
            return DispenseResult.denied("MEDICATION_NOT_FOUND", null, entry);
        }
        if (med.getClearanceLevel() == ClearanceLevel.RESTRICTED_NARCOTIC
                && req.getStaffRole() == Role.NURSE_RESIDENT) {
            AuditEntry entry = appendLog(req, med.getName(), false, "INSUFFICIENT_CLEARANCE");
            return DispenseResult.denied("INSUFFICIENT_CLEARANCE", med, entry);
        }
        if (!med.deductOne()) {
            AuditEntry entry = appendLog(req, med.getName(), false, "OUT_OF_STOCK");
            return DispenseResult.denied("OUT_OF_STOCK", med, entry);
        }
        AuditEntry entry = appendLog(req, med.getName(), true, "DISPENSED");
        return DispenseResult.approved(med, entry);
    }

    @Override
    public void processRestockTick(int currentTick) {
        if (currentTick > 0 && currentTick % 5 == 0) {
            for (Medication m : meds.values()) {
                if (m.isLowStock()) m.restock();
            }
        }
    }

    @Override
    public List<Medication> getLowStockAlerts() {
        return meds.values().stream().filter(Medication::isLowStock).sorted().collect(Collectors.toList());
    }

    @Override
    public List<Medication> getAllMedications() {
        return new ArrayList<>(meds.values());
    }

    @Override
    public Optional<Medication> findMedicationForCondition(int conditionLevel) {
        return meds.values().stream()
                .filter(m -> conditionLevel >= m.getMinConditionLevel() && conditionLevel <= m.getMaxConditionLevel())
                .findFirst();
    }

    @Override
    public List<AuditEntry> getAuditLog() {
        return Collections.unmodifiableList(logs);
    }

    @Override
    public List<AuditEntry> getDeniedAuditLog() {
        return logs.stream().filter(e -> !e.isApproved()).collect(Collectors.toList());
    }

    @Override
    public boolean verifyAuditIntegrity() {
        return true;
    }

    private AuditEntry appendLog(DispenseRequest req, String medName, boolean approved, String reason) {
        String prev = logs.isEmpty() ? "00000000" : logs.get(logs.size() - 1).getEntryHash();
        String mockHash = Integer.toHexString((prev + req.getStaffName() + req.getTick() + reason).hashCode());
        AuditEntry entry = new AuditEntry(
                logs.size() + 1, req.getTick(), req.getStaffName(), req.getStaffRole(),
                req.getPatientName(), req.getMedicationId(), medName, approved, reason, prev, mockHash);
        logs.add(entry);
        return entry;
    }
}