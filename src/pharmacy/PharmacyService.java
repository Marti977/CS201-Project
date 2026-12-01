package pharmacy;

import models.AuditEntry;
import models.DispenseRequest;
import models.DispenseResult;
import models.Medication;
import java.util.List;
import java.util.Optional;

public interface PharmacyService {
    DispenseResult requestMedication(DispenseRequest request);
    void processRestockTick(int currentTick);
    List<Medication> getLowStockAlerts();
    List<Medication> getAllMedications();
    Optional<Medication> findMedicationForCondition(int conditionLevel);
    List<AuditEntry> getAuditLog();
    List<AuditEntry> getDeniedAuditLog();
    boolean verifyAuditIntegrity();
}