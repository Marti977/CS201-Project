package ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import models.AuditEntry;
import models.Medication;
import models.PrescriptionRecord;
import pharmacy.PharmacyService;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JavaFX Inspector component for Project 4 providing three live views:
 * 1. Central Pharmacy Stock & Min-Heap Low-Inventory Alerts
 * 2. Tamper-Evident Chain-of-Custody Audit Log with SHA-256 Integrity Check
 * 3. Per-Patient Doubly Linked List Prescription History & Cooldown Tracker
 */
public class PharmacyInspectorPane extends TabPane {
    private final PharmacyService pharmacyService;

    // Tab 1: Inventory & Low-Stock Alerts
    private final Label lowStockBanner = new Label("Low-Stock Alerts: 0");
    private final ListView<String> lowStockList = new ListView<>();
    private final ListView<String> inventoryList = new ListView<>();

    // Tab 2: Chain-of-Custody Audit Trail
    private final ComboBox<String> auditFilterBox = new ComboBox<>();
    private final TextField auditSearchField = new TextField();
    private final Label integrityLabel = new Label("Chain Integrity: VERIFIED");
    private final ListView<String> auditList = new ListView<>();

    // Tab 3: Patient Prescription History (LinkedList<PrescriptionRecord>)
    private final ComboBox<String> patientSelector = new ComboBox<>();
    private final ListView<String> patientRxList = new ListView<>();

    private int latestTick = 0;
    private Map<String, List<PrescriptionRecord>> latestPatientTimelines = new LinkedHashMap<>();

    public PharmacyInspectorPane(PharmacyService pharmacyService) {
        this.pharmacyService = pharmacyService;
        setTabClosingPolicy(TabClosingPolicy.UNAVAILABLE);

        Tab inventoryTab = new Tab("Pharmacy Inventory & Alerts", buildInventoryTab());
        Tab auditTab = new Tab("Chain-of-Custody Audit Log", buildAuditTab());
        Tab patientRxTab = new Tab("Patient Rx History", buildPatientRxTab());

        getTabs().addAll(inventoryTab, auditTab, patientRxTab);
        refresh(0, Collections.emptyMap());
    }

    private VBox buildInventoryTab() {
        lowStockBanner.setStyle("-fx-font-weight: bold; -fx-text-fill: #1e293b;");

        Label alertsHeading = new Label("Priority Restock Alerts (Min-Heap Order)");
        alertsHeading.setStyle("-fx-font-weight: bold; -fx-text-fill: #334155;");
        lowStockList.setMinHeight(68);
        lowStockList.setPrefHeight(75);
        VBox.setVgrow(lowStockList, Priority.NEVER);

        Label allHeading = new Label("Central Pharmacy Stock & Clearance Tiers");
        allHeading.setStyle("-fx-font-weight: bold; -fx-text-fill: #334155;");
        VBox.setVgrow(inventoryList, Priority.ALWAYS);

        VBox box = new VBox(6, lowStockBanner, alertsHeading, lowStockList, allHeading, inventoryList);
        box.setPadding(new Insets(10));
        return box;
    }

    private VBox buildAuditTab() {
        auditFilterBox.getItems().addAll("All Transactions", "Denied Only");
        auditFilterBox.setValue("All Transactions");
        auditFilterBox.setOnAction(e -> refreshAuditView());

        auditSearchField.setPromptText("Filter by staff, patient, drug, or reason...");
        auditSearchField.textProperty().addListener((obs, oldVal, newVal) -> refreshAuditView());
        HBox.setHgrow(auditSearchField, Priority.ALWAYS);

        integrityLabel.setStyle("-fx-font-weight: bold;");

        HBox controls = new HBox(10, auditFilterBox, auditSearchField, integrityLabel);
        controls.setAlignment(Pos.CENTER_LEFT);

        VBox.setVgrow(auditList, Priority.ALWAYS);

        VBox box = new VBox(8, controls, auditList);
        box.setPadding(new Insets(10));
        return box;
    }

    private VBox buildPatientRxTab() {
        Label selectLabel = new Label("Select Patient (Name|Age|DOB):");
        selectLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #334155;");

        patientSelector.setPromptText("Choose a patient to inspect prescription timeline");
        patientSelector.setPrefWidth(340);
        patientSelector.setOnAction(e -> refreshPatientRxView());

        HBox header = new HBox(10, selectLabel, patientSelector);
        header.setAlignment(Pos.CENTER_LEFT);

        VBox.setVgrow(patientRxList, Priority.ALWAYS);

        VBox box = new VBox(8, header, patientRxList);
        box.setPadding(new Insets(10));
        return box;
    }

    /** Refreshes all three inspector tabs after each simulation tick or dataset reload. */
    public void refresh(int currentTick, Map<String, List<PrescriptionRecord>> patientTimelines) {
        this.latestTick = currentTick;
        this.latestPatientTimelines = patientTimelines == null
                ? Collections.emptyMap()
                : new LinkedHashMap<>(patientTimelines);

        refreshInventoryView();
        refreshAuditView();
        refreshPatientSelectorAndView();
    }

    /** Focuses the Patient Rx History tab on a specific patient key (e.g. from B-Tree lookup). */
    public void selectPatient(String patientKey) {
        if (patientKey != null && latestPatientTimelines.containsKey(patientKey)) {
            patientSelector.setValue(patientKey);
            getSelectionModel().select(2);
            refreshPatientRxView();
        }
    }

    private void refreshInventoryView() {
        List<Medication> alerts = pharmacyService.getLowStockAlerts();
        lowStockBanner.setText("Low-Stock Alerts: " + alerts.size());
        lowStockList.getItems().clear();
        if (alerts.isEmpty()) {
            lowStockList.getItems().add("All medications above restock thresholds.");
        } else {
            for (Medication med : alerts) {
                lowStockList.getItems().add(String.format("[LOW STOCK] %s (%s) — Qty: %d / Threshold: %d (+%d on restock)",
                        med.getName(), med.getDosage(), med.getQuantity(), med.getRestockThreshold(), med.getRestockAmount()));
            }
        }

        inventoryList.getItems().clear();
        for (Medication med : pharmacyService.getAllMedications()) {
            inventoryList.getItems().add(String.format("%s | %s (%s) | Clearance: %s | Qty: %d | Cooldown: %d ticks | Condition: %d-%d",
                    med.getId(), med.getName(), med.getDosage(), med.getClearanceLevel().name(),
                    med.getQuantity(), med.getCooldownTicks(), med.getMinConditionLevel(), med.getMaxConditionLevel()));
        }
    }

    private void refreshAuditView() {
        boolean valid = pharmacyService.verifyAuditIntegrity();
        integrityLabel.setText(valid ? "Chain Integrity: VERIFIED" : "Chain Integrity: TAMPERED");
        integrityLabel.setStyle(valid
                ? "-fx-font-weight: bold; -fx-text-fill: #1b7f37;"
                : "-fx-font-weight: bold; -fx-text-fill: #c92a2a;");

        List<AuditEntry> source = "Denied Only".equals(auditFilterBox.getValue())
                ? pharmacyService.getDeniedAuditLog()
                : pharmacyService.getAuditLog();

        String query = auditSearchField.getText() == null ? "" : auditSearchField.getText().trim().toLowerCase();

        auditList.getItems().clear();
        for (AuditEntry entry : source) {
            boolean matches = query.isEmpty()
                    || entry.getStaffName().toLowerCase().contains(query)
                    || entry.getPatientName().toLowerCase().contains(query)
                    || entry.getMedicationName().toLowerCase().contains(query)
                    || entry.getReason().toLowerCase().contains(query);
            if (matches) {
                String status = entry.isApproved() ? "APPROVED" : "DENIED: " + entry.getReason();
                String shortHash = entry.getEntryHash().substring(0, Math.min(10, entry.getEntryHash().length()));
                auditList.getItems().add(String.format("[Tick %d] #%d | %s (%s) -> %s for %s | %s | Hash: %s",
                        entry.getTick(), entry.getEntryId(), entry.getStaffName(), entry.getStaffRole().name(),
                        entry.getMedicationName(), entry.getPatientName(), status, shortHash));
            }
        }
    }

    private void refreshPatientSelectorAndView() {
        String previousSelection = patientSelector.getValue();
        patientSelector.getItems().setAll(latestPatientTimelines.keySet());
        if (previousSelection != null && latestPatientTimelines.containsKey(previousSelection)) {
            patientSelector.setValue(previousSelection);
        } else if (!patientSelector.getItems().isEmpty()) {
            patientSelector.getSelectionModel().selectFirst();
        }
        refreshPatientRxView();
    }

    private void refreshPatientRxView() {
        patientRxList.getItems().clear();
        String selectedPatient = patientSelector.getValue();
        if (selectedPatient == null || !latestPatientTimelines.containsKey(selectedPatient)) {
            patientRxList.getItems().add("No patient selected.");
            return;
        }

        List<PrescriptionRecord> records = latestPatientTimelines.get(selectedPatient);
        if (records == null || records.isEmpty()) {
            patientRxList.getItems().add("No medications administered yet for " + selectedPatient + ".");
            return;
        }

        for (PrescriptionRecord rec : records) {
            String cooldownStatus = rec.isOnCooldown(latestTick)
                    ? String.format("ACTIVE COOLDOWN (%d ticks left)", rec.getRemainingCooldown(latestTick))
                    : "COOLDOWN COMPLETE";
            patientRxList.getItems().add(String.format("[Tick %d] %s (%s) — Administered by %s (%s) | %s",
                    rec.getTickAdministered(), rec.getMedicationName(), rec.getDosage(),
                    rec.getAdministeredBy(), rec.getStaffRole().name(), cooldownStatus));
        }
    }
}