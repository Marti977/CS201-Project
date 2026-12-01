# CS 201 Project 4 — Nota Hospital Simulation

## Build & Execution (`Makefile`)

### Prerequisites
- Java 17+ (`javac`, `java`)
- JavaFX SDK (configured via `JAVAFX_LIB` in the `Makefile` or passed on the command line)

### Commands
```bash
# Compile all source files into bin/
make JAVAFX_LIB="C:/javafx-sdk-27.0.1.1/lib"

# Launch the JavaFX Hospital & Pharmacy Simulation GUI
make run JAVAFX_LIB="C:/javafx-sdk-27.0.1.1/lib"

# Run automated verification tests (RBAC, stock depletion/restock, SHA-256 audit integrity)
make test JAVAFX_LIB="C:/javafx-sdk-27.0.1.1/lib"

# Remove compiled artifacts
make clean
```

---

## 1. How the New Simulation Works & New Components

### Overview & Updated Tick Lifecycle
Project 4 extends our discrete-time Nota Hospital simulation with a centralized **Pharmacy Inventory & Contraindication System**, **Role-Based Access Control (RBAC)** with senior-staff escalation, a **SHA-256 Hash-Chained Audit Trail**, **Per-Patient Doubly Linked List Prescription Timelines**, and an interactive **JavaFX Pharmacy & Custody Inspector**.

All registered `Patient` and `Doctor` records remain indexed in custom **B-Trees** ($t = 3$) keyed by a composite identifier (`name|age|dob`) for $O(\log_t n)$ lookups, while waiting patients are triaged via a **`PriorityQueue`** ordered by condition severity (`10` = critical), remaining time before critical escalation, and arrival tick.

Each press of **Next Tick (+1)** (`SimulationEngine.stepTime()`) executes five phases in order:
1. **Scheduled Pharmacy Restocks:** `PharmacyManager.processRestockTick(currentTick)` checks depleted medications and replenishes stock once their restock cooldown expires.
2. **Treatment Progression & Discharge:** Active doctors decrement `remainingTreatmentTicks`. Completed patients are restored to `conditionLevel = 0` (healthy) and discharged.
3. **Simultaneous Arrivals:** Patients whose `arrivalTick` matches `currentTick` enter the triage `PriorityQueue`.
4. **Wait Tracking & Critical Escalation:** Queued patients increment `timeWaited`; any patient reaching `criticalTimeLimit` escalates to `conditionLevel = 10` and re-heapifies to the front of triage.
5. **Shift Enforcement, Doctor Assignment & Medication Dispensing:** Available on-shift doctors (`[shiftStart, shiftEnd)`) are paired with the highest-priority waiting patients (`baseDuration` $= \lceil \text{conditionLevel} / \text{skillLevel} \rceil$). Before treatment begins, the assigned doctor queries the pharmacy for a condition-matched medication, triggering RBAC clearance checks, contraindication validation, dosing cooldown checks, or fallback treatment delays if blocked.

---

### New Project 4 Components & Data Structures

#### 1. Central Pharmacy Inventory & Contraindication Engine (`pharmacy.PharmacyManager`)
Manages medication stock loaded from `data/medications.csv` and drug interaction pairs loaded from `data/contraindications.csv`:
- **Medication Lookup & Deduction (`HashMap<String, Medication>`):** Maps medication IDs (e.g., `MED-006`) to stock records for $O(1)$ average-time lookup and inventory deduction during treatment.
- **Low-Stock Priority Alerts (`PriorityQueue<Medication>`):** Orders medications at or below their `restockThreshold` in a min-heap by remaining `quantity` so the most critically depleted drugs appear first in restock alerts.
- **Drug Contraindication Graph (`HashMap<String, HashSet<String>>`):** Stores bidirectional incompatible drug pairs in hash sets, allowing $O(1)$ validation against a patient's currently active medications before dispensing.
- **Out-of-Stock Fallback Delays:** If a required medication has `quantity == 0`, `SimulationEngine` logs `STOCK FALLBACK` and adds `+2` ticks to the patient's treatment duration while scheduling a restock cycle.

#### 2. Role-Based Permission & Access Control System (`models.Role`, `models.ClearanceLevel`)
Classifies hospital staff into three clearance tiers derived from `Doctor.skillLevel` (`NURSE_RESIDENT` for skills 1–3, `ATTENDING` for skills 4–7, `CHIEF_PHARMACIST` for skills 8+) and classifies medications into three restriction tiers (`OTC`, `STANDARD_RX`, `RESTRICTED_NARCOTIC`):
- **Permission Matrix (`EnumMap<Role, EnumSet<ClearanceLevel>>`):** Uses bit-vector `EnumSet` permissions for constant-time $O(1)$ authorization checks whenever staff submit a `DispenseRequest`.
- **Automatic Senior-Doctor Escalation:** When a junior doctor is denied with `INSUFFICIENT_CLEARANCE` (e.g., an `ATTENDING` requesting `Morphine Sulfate` or `Epinephrine`), `SimulationEngine` searches on-shift staff for a higher-ranking authorized doctor (`CHIEF_PHARMACIST`) and re-submits the request under their credentials. If no authorized senior doctor is on shift, a `+1` tick escalation delay is applied.

#### 3. Tamper-Evident Chain-of-Custody Audit Log (`models.AuditEntry`, `PharmacyManager`)
- **Hash-Chained Append-Only Log (`ArrayList<AuditEntry>`):** Records every approved and denied pharmacy request in $O(1)$ amortized time with tick number, staff member, role, patient, medication, decision reason, previous digest (`prevHash`), and current SHA-256 digest (`entryHash`).
- **Cryptographic Integrity Verification (`verifyAuditIntegrity()`):** Recomputes length-prefixed SHA-256 hashes from the genesis block (`0` $\times 64$) through the latest entry so any retroactive tampering breaks the chain and flags `TAMPERED` in the UI.

#### 4. Per-Patient Prescription Timeline (`models.PrescriptionRecord`, `models.Patient`)
- **Chronological Doubly Linked List (`LinkedList<PrescriptionRecord>`):** Each `Patient` maintains a doubly linked list of administered medications (`addLast` in $O(1)$ time).
- **Dosing Cooldown & Double-Dose Prevention:** Before dispensing, `Patient.hasActiveCooldown(...)` traverses recent records backward from the tail (`descendingIterator()`) to verify that the medication's `cooldownTicks` window has elapsed, preventing duplicate dosing and feeding active drug IDs into the contraindication checker.

#### 5. Updated Visual Component (`ui.Main` & `ui.PharmacyInspectorPane`)
The JavaFX interface embeds a vertical `SplitPane` pairing the four-panel triage dashboard (`Waiting Queue`, `Active Treatments`, `On-Shift Doctors & RBAC Clearance`, and `Tick Event Log & Discharged Patients`) with a three-tab **Pharmacy & Custody Inspector**:
- **Pharmacy Inventory & Alerts Tab:** Displays live min-heap `[LOW STOCK]` priority alerts above the full catalog of stock counts, clearance tiers, cooldowns, and condition ranges.
- **Chain-of-Custody Audit Log Tab:** Displays chronological SHA-256 hashed transactions with a live `Chain Integrity: VERIFIED` status badge, a `Denied Only` filter dropdown, and real-time search by staff, patient, drug, or denial reason.
- **Patient Rx History Tab:** Inspects any patient's `LinkedList<PrescriptionRecord>` timeline and remaining dosing cooldown ticks (and syncs automatically when a patient is found via the bottom **B-Tree Record Lookup** bar).

### End-to-End Walkthrough Example (Project 4)
- **Tick 1:** `Jane Smith (Cond 9)` and `James Wilson (Cond 8)` are assigned to `Dr. Baker (CHIEF_PHARMACIST, Skill 9)` and `Dr. Cook (ATTENDING, Skill 4)`. `Dr. Baker` directly dispenses `Morphine Sulfate (10mg)` to `Jane Smith` (`MED-006` drops from `3` to `2`, triggering a `[LOW STOCK]` alert). `Dr. Cook` is denied `Morphine Sulfate` (`INSUFFICIENT_CLEARANCE`), escalating to `Dr. Baker` to approve the dose (`MED-006` drops to `1`).
- **Tick 2:** `Dr. Evans (NURSE_RESIDENT, Skill 3)` takes `John Doe (Cond 7)` and escalates `Morphine Sulfate` to `Dr. Baker`, depleting `MED-006` to `0` (`OUT_OF_STOCK` for subsequent requests until its 5-tick restock cycle completes).
- **Audit & Cooldown Tracking:** All denial and escalation entries appear in **Chain-of-Custody Audit Log** with verified SHA-256 digests, while `Jane Smith`'s **Patient Rx History** records `[Tick 1] Morphine Sulfate (10mg) | ACTIVE COOLDOWN`.

---

## B-Tree Minimum Degree ($t$)
We chose a minimum degree of $t = 3$ because it allows each node to hold up to $2t - 1 = 5$ records and up to $2t = 6$ children. Storing multiple composite-key records (`name|age|dob`) per node keeps tree height shallow as patient and doctor datasets grow while keeping intra-node searches and node splits straightforward.

---

## 2. Team Member Contributions
> **Team Roster Note:** Our original third team member dropped the course during Project 3. All Project 3 and Project 4 architecture, backend, UI, dataset, and documentation deliverables were completed by Martin Devanathan and Ashton Ivy.

- **Martin Devanathan (`feat/sim-patient-ui`, `dev`, `main`):**
  - **Project 4:** Designed the Project 4 architecture and shared `PharmacyService` interface contract (`PharmacyService`, `DispenseRequest`, `DispenseResult`, `Role`, `ClearanceLevel`, `Medication`, `AuditEntry`); implemented `PrescriptionRecord` and the per-patient doubly linked list (`LinkedList<PrescriptionRecord>`) cooldown/double-dose tracker in `Patient`; mapped `Doctor` skill levels to RBAC `Role` tiers; integrated pharmacy dispensing, senior-doctor RBAC escalation, out-of-stock fallback delays, and restock ticks into `SimulationEngine`; built the three-tab JavaFX `PharmacyInspectorPane` and integrated it into `Main` with B-Tree patient lookup synchronization; merged feature branches, updated the UML Class Diagram (`docs/uml_diagram.md`), and authored the Project 4 report.
  - **Project 3:** Designed the core architecture, `Patient`/`Doctor` models, `Makefile`, `SimulationEngine` (`PriorityQueue` triage, critical escalation, shifts), initial JavaFX dashboard, and UML diagram.
- **Ashton Ivy (`feat/pharmacy-rbac-audit`):**
  - **Project 4:** Implemented `PharmacyManager` using `HashMap<String, Medication>` for $O(1)$ stock management, a min-heap `PriorityQueue<Medication>` for low-stock restock prioritization, and cooldown-based restock scheduling; built the $O(1)$ `HashMap<String, HashSet<String>>` drug contraindication graph and `EnumMap<Role, EnumSet<ClearanceLevel>>` RBAC permission matrix; implemented the length-prefixed SHA-256 hash-chained `ArrayList<AuditEntry>` custody log and `verifyAuditIntegrity()`; created and calibrated the pharmacy CSV datasets (`data/medications.csv`, `data/contraindications.csv`), updated `data/doctors.csv` clearance levels, and built `SmokeTest` verification cases.
  - **Project 3:** Implemented the generic `BTree` and `BTreeNode` data structures with node splitting and composite-key search, built `DatasetLoader` and initial patient/doctor CSV datasets, and authored the B-Tree design analysis.
