package pharmacy;

import models.*;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Manages pharmacy inventory, permissions, and audit records. */
public class PharmacyManager implements PharmacyService {
    private final Map<String, Medication> medications = new LinkedHashMap<>();
    private final Map<String, Set<String>> interactions = new HashMap<>();
    private final Map<Role, EnumSet<ClearanceLevel>> permissions = new EnumMap<>(Role.class);
    private final Map<String, Integer> restockDue = new HashMap<>();
    private final List<AuditEntry> audit = new ArrayList<>();
    private static final String GENESIS = "0".repeat(64);

    public PharmacyManager() {
        this(Paths.get("data", "medications.csv"), Paths.get("data", "contraindications.csv"));
    }

    public PharmacyManager(Path medicationFile, Path contraindicationFile) {
        permissions.put(Role.NURSE_RESIDENT, EnumSet.of(ClearanceLevel.OTC));
        permissions.put(Role.ATTENDING, EnumSet.of(ClearanceLevel.OTC, ClearanceLevel.STANDARD_RX));
        permissions.put(Role.CHIEF_PHARMACIST, EnumSet.allOf(ClearanceLevel.class));

        try {
            loadMedications(medicationFile);
            loadContraindications(contraindicationFile);
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to load pharmacy datasets", e);
        }
    }

    private void loadMedications(Path file) throws IOException {
        List<String> rows = Files.readAllLines(file, StandardCharsets.UTF_8);

        for (int i = 1; i < rows.size(); i++) {
            if (rows.get(i).trim().isEmpty()) {
                continue;
            }

            String[] fields = rows.get(i).split(",", -1);
            if (fields.length != 10) {
                throw new IllegalArgumentException("Invalid medication row " + (i + 1));
            }

            Medication med = new Medication(
                    fields[0].trim(), fields[1].trim(), fields[2].trim(),
                    ClearanceLevel.valueOf(fields[3].trim()), Integer.parseInt(fields[4].trim()),
                    Integer.parseInt(fields[5].trim()), Integer.parseInt(fields[6].trim()),
                    Integer.parseInt(fields[7].trim()), Integer.parseInt(fields[8].trim()),
                    Integer.parseInt(fields[9].trim()));

            if (medications.putIfAbsent(med.getId(), med) != null) {
                throw new IllegalArgumentException("Duplicate medication: " + med.getId());
            }
        }
    }

    private void loadContraindications(Path file) throws IOException {
        List<String> rows = Files.readAllLines(file, StandardCharsets.UTF_8);

        for (int i = 1; i < rows.size(); i++) {
            if (rows.get(i).trim().isEmpty()) {
                continue;
            }

            String[] fields = rows.get(i).split(",", 3);
            if (fields.length < 2) {
                throw new IllegalArgumentException("Invalid contraindication row " + (i + 1));
            }

            String firstId = fields[0].trim();
            String secondId = fields[1].trim();
            if (!medications.containsKey(firstId) || !medications.containsKey(secondId)) {
                throw new IllegalArgumentException("Unknown medication in contraindication row " + (i + 1));
            }

            interactions.computeIfAbsent(firstId, id -> new HashSet<>()).add(secondId);
            interactions.computeIfAbsent(secondId, id -> new HashSet<>()).add(firstId);
        }
    }

    @Override
    public DispenseResult requestMedication(DispenseRequest request) {
        Objects.requireNonNull(request, "request");
        Medication med = medications.get(request.getMedicationId());
        String reason = null;

        if (med == null) {
            reason = "MEDICATION_NOT_FOUND";
        } else if (!permissions.getOrDefault(request.getStaffRole(),
                EnumSet.noneOf(ClearanceLevel.class)).contains(med.getClearanceLevel())) {
            reason = "INSUFFICIENT_CLEARANCE";
        } else {
            Set<String> incompatible = interactions.getOrDefault(med.getId(), Collections.emptySet());
            for (String activeId : request.getActiveMedicationIds()) {
                if (incompatible.contains(activeId)) {
                    reason = "CONTRAINDICATION";
                    break;
                }
            }

            if (reason == null && !med.deductOne()) {
                reason = "OUT_OF_STOCK";
            }
            if (reason == null && med.isLowStock()) {
                restockDue.putIfAbsent(med.getId(), request.getTick() + med.getCooldownTicks());
            }
        }

        boolean approved = reason == null;
        if (approved) {
            reason = "DISPENSED";
        }

        AuditEntry entry = appendLog(request, med, approved, reason);
        if (approved) {
            return DispenseResult.approved(med, entry);
        }
        return DispenseResult.denied(reason, med, entry);
    }

    private AuditEntry appendLog(DispenseRequest request, Medication med, boolean approved, String reason) {
        String previousHash = audit.isEmpty() ? GENESIS : audit.get(audit.size() - 1).getEntryHash();
        String medName = med == null ? "Unknown Med" : med.getName();
        AuditEntry entry = new AuditEntry(audit.size() + 1, request.getTick(), request.getStaffName(),
                request.getStaffRole(), request.getPatientName(), request.getMedicationId(), medName,
                approved, reason, previousHash, "");
        entry = new AuditEntry(entry.getEntryId(), entry.getTick(), entry.getStaffName(), entry.getStaffRole(),
                entry.getPatientName(), entry.getMedicationId(), entry.getMedicationName(), entry.isApproved(),
                entry.getReason(), previousHash, hash(entry));
        audit.add(entry);
        return entry;
    }

    @Override
    public void processRestockTick(int currentTick) {
        for (Medication med : medications.values()) {
            if (!med.isLowStock()) {
                restockDue.remove(med.getId());
                continue;
            }

            int due = restockDue.computeIfAbsent(med.getId(), id -> currentTick + med.getCooldownTicks());
            if (currentTick >= due) {
                med.restock();
                restockDue.remove(med.getId());
                if (med.isLowStock()) {
                    restockDue.put(med.getId(), currentTick + med.getCooldownTicks());
                }
            }
        }
    }

    @Override
    public List<Medication> getLowStockAlerts() {
        PriorityQueue<Medication> queue = new PriorityQueue<>(
                Comparator.comparingInt(Medication::getQuantity).thenComparing(Medication::getId));
        for (Medication med : medications.values()) {
            if (med.isLowStock()) {
                queue.add(med);
            }
        }

        List<Medication> alerts = new ArrayList<>();
        while (!queue.isEmpty()) {
            alerts.add(queue.remove());
        }
        return alerts;
    }

    @Override
    public List<Medication> getAllMedications() {
        return new ArrayList<>(medications.values());
    }

    @Override
    public Optional<Medication> findMedicationForCondition(int conditionLevel) {
        return medications.values().stream()
                .filter(med -> conditionLevel >= med.getMinConditionLevel()
                        && conditionLevel <= med.getMaxConditionLevel())
                .findFirst();
    }

    @Override
    public List<AuditEntry> getAuditLog() {
        return Collections.unmodifiableList(new ArrayList<>(audit));
    }

    @Override
    public List<AuditEntry> getDeniedAuditLog() {
        List<AuditEntry> denied = new ArrayList<>();
        for (AuditEntry entry : audit) {
            if (!entry.isApproved()) {
                denied.add(entry);
            }
        }
        return Collections.unmodifiableList(denied);
    }

    @Override
    public boolean verifyAuditIntegrity() {
        String previousHash = GENESIS;
        int expectedId = 1;
        for (AuditEntry entry : audit) {
            if (entry.getEntryId() != expectedId++ || !previousHash.equals(entry.getPrevHash())
                    || !hash(entry).equals(entry.getEntryHash())) {
                return false;
            }
            previousHash = entry.getEntryHash();
        }
        return true;
    }

    private static String hash(AuditEntry entry) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            Object[] fields = {entry.getEntryId(), entry.getTick(), entry.getStaffName(), entry.getStaffRole(),
                    entry.getPatientName(), entry.getMedicationId(), entry.getMedicationName(), entry.isApproved(),
                    entry.getReason(), entry.getPrevHash()};

            // Include each field's length so different values cannot produce the same input.
            for (Object field : fields) {
                byte[] bytes = String.valueOf(field).getBytes(StandardCharsets.UTF_8);
                digest.update(new byte[] {(byte) (bytes.length >>> 24), (byte) (bytes.length >>> 16),
                        (byte) (bytes.length >>> 8), (byte) bytes.length});
                digest.update(bytes);
            }

            StringBuilder result = new StringBuilder();
            for (byte b : digest.digest()) {
                result.append(String.format("%02x", b & 255));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
