# Nota Hospital Simulation — UML Class Diagram

```mermaid
classDiagram
    class Main {
        -SimulationEngine engine
        -Label tickLabel
        -ListView~String~ waitingList
        -ListView~String~ activeList
        -ListView~String~ doctorList
        -ListView~String~ eventAndDischargedList
        -Label searchResultLabel
        -PharmacyInspectorPane pharmacyInspector
        +start(Stage primaryStage) void
        -refreshUI() void
        +main(String[] args)\$ void
    }

    class PharmacyInspectorPane {
        -PharmacyService pharmacyService
        -Label lowStockBanner
        -ListView~String~ lowStockList
        -ListView~String~ inventoryList
        -ComboBox~String~ auditFilterBox
        -TextField auditSearchField
        -Label integrityLabel
        -ListView~String~ auditList
        -ComboBox~String~ patientSelector
        -ListView~String~ patientRxList
        +PharmacyInspectorPane(PharmacyService pharmacyService)
        +refresh(int currentTick, Map~String, List~PrescriptionRecord~~ timelines) void
        +selectPatient(String patientKey) void
    }

    class SimulationEngine {
        -int currentTick
        -BTree~Patient~ patientTree
        -BTree~Doctor~ doctorTree
        -PharmacyService pharmacyService
        -PriorityQueue~Patient~ waitingQueue
        -List~Patient~ allRegisteredPatients
        -List~Patient~ scheduledArrivals
        -List~Patient~ activePatients
        -List~Patient~ dischargedPatients
        -List~Doctor~ allDoctors
        +SimulationEngine()
        +SimulationEngine(PharmacyService pharmacyService)
        +loadDatasets(String patientFile, String doctorFile) void
        +stepTime() void
        +isDoctorOnShift(Doctor doc, int tick) boolean
        -administerMedicationWithEscalation(Doctor doc, Patient patient) int
        -findSeniorDoctorOnShift(Doctor juniorDoc) Optional~Doctor~
        +getPharmacyService() PharmacyService
        +getAllPatientTimelines() Map~String, List~PrescriptionRecord~~
        +getWaitingPatients() List~Patient~
        +getActivePatients() List~Patient~
        +getActiveDoctors() List~Doctor~
        +lookupPatient(String name, int age, String dob) Patient
        +lookupDoctor(String name, int age, String dob) Doctor
    }

    class DatasetLoader {
        +loadPatients(String fileName)\$ List~Patient~
        +loadDoctors(String fileName)\$ List~Doctor~
    }

    class BTree~T~ {
        -int minimumDegree
        -BTreeNode~T~ root
        +BTree(int minimumDegree)
        +insert(T item) void
        +search(T item) T
        +getDegree() int
    }

    class BTreeNode~T~ {
        ~Object[] keys
        ~BTreeNode~T~[] children
        ~int keyCount
        ~boolean isLeaf
        ~BTreeNode(int minimumDegree, boolean isLeaf)
        ~getKey(int index) T
    }

    class Patient {
        +String name
        +int age
        +String dob
        +int conditionLevel
        +int criticalTimeLimit
        +int arrivalTick
        +int timeWaited
        +boolean isBeingSeen
        +boolean isDischarged
        -LinkedList~PrescriptionRecord~ prescriptionHistory
        +getKey() String
        +addPrescription(PrescriptionRecord record) void
        +getPrescriptionHistory() List~PrescriptionRecord~
        +hasActiveCooldown(String medicationId, int currentTick) boolean
        +getActiveMedicationIds(int currentTick) Set~String~
        +compareTo(Patient other) int
    }

    class Doctor {
        +String name
        +int age
        +String dob
        +int skillLevel
        +Role role
        +int shiftStart
        +int shiftEnd
        +boolean isBusy
        +int remainingTreatmentTicks
        +String currentPatientKey
        +getKey() String
        +compareTo(Doctor other) int
    }

    class PharmacyService {
        <<interface>>
        +requestMedication(DispenseRequest request) DispenseResult
        +processRestockTick(int currentTick) void
        +getLowStockAlerts() List~Medication~
        +getAllMedications() List~Medication~
        +findMedicationForCondition(int conditionLevel) Optional~Medication~
        +getAuditLog() List~AuditEntry~
        +getDeniedAuditLog() List~AuditEntry~
        +verifyAuditIntegrity() boolean
    }

    class PharmacyManager {
        -Map~String, Medication~ medications
        -Map~String, Set~String~~ interactions
        -Map~Role, EnumSet~ClearanceLevel~~ permissions
        -Map~String, Integer~ restockDue
        -List~AuditEntry~ audit
        -String GENESIS\$
        +PharmacyManager()
        +PharmacyManager(Path medicationFile, Path contraindicationFile)
        +requestMedication(DispenseRequest request) DispenseResult
        +processRestockTick(int currentTick) void
        +getLowStockAlerts() List~Medication~
        +getAllMedications() List~Medication~
        +findMedicationForCondition(int conditionLevel) Optional~Medication~
        +getAuditLog() List~AuditEntry~
        +getDeniedAuditLog() List~AuditEntry~
        +verifyAuditIntegrity() boolean
        -hash(AuditEntry entry)\$ String
    }

    class Medication {
        -String id
        -String name
        -String dosage
        -ClearanceLevel clearanceLevel
        -int quantity
        -int restockThreshold
        -int restockAmount
        -int cooldownTicks
        -int minConditionLevel
        -int maxConditionLevel
        +deductOne() boolean
        +restock() void
        +isLowStock() boolean
    }

    class PrescriptionRecord {
        -String medicationId
        -String medicationName
        -String dosage
        -String administeredBy
        -Role staffRole
        -int tickAdministered
        -int cooldownUntilTick
        +isOnCooldown(int currentTick) boolean
        +getRemainingCooldown(int currentTick) int
    }

    class AuditEntry {
        -int entryId
        -int tick
        -String staffName
        -Role staffRole
        -String patientName
        -String medicationId
        -String medicationName
        -boolean approved
        -String reason
        -String prevHash
        -String entryHash
    }

    class DispenseRequest {
        -String staffName
        -Role staffRole
        -String patientName
        -int conditionLevel
        -Set~String~ activeMedicationIds
        -String medicationId
        -int tick
    }

    class DispenseResult {
        -boolean approved
        -String failureReason
        -Medication dispensedMedication
        -AuditEntry auditEntry
        +approved(Medication med, AuditEntry entry)\$ DispenseResult
        +denied(String reason, Medication med, AuditEntry entry)\$ DispenseResult
    }

    class Role {
        <<enumeration>>
        NURSE_RESIDENT
        ATTENDING
        CHIEF_PHARMACIST
        +fromSkillLevel(int skillLevel)\$ Role
        +getDisplayName() String
    }

    class ClearanceLevel {
        <<enumeration>>
        OTC
        STANDARD_RX
        RESTRICTED_NARCOTIC
    }

    Main --> SimulationEngine : drives & queries
    Main *-- PharmacyInspectorPane : embeds
    PharmacyInspectorPane --> PharmacyService : inspects
    SimulationEngine --> DatasetLoader : loads CSVs via
    SimulationEngine --> PharmacyService : withdraws & restocks
    SimulationEngine o-- "2" BTree : indexes records
    SimulationEngine o-- "*" Patient : manages triage & state
    SimulationEngine o-- "*" Doctor : schedules shifts & escalates
    BTree *-- "*" BTreeNode : contains
    BTree ..> Patient : stores
    BTree ..> Doctor : stores
    Patient *-- "*" PrescriptionRecord : LinkedList timeline
    Doctor --> Role : clearance tier
    Medication --> ClearanceLevel : restriction tier
    PharmacyService <|.. PharmacyManager : implements
    PharmacyManager *-- "*" Medication : HashMap inventory
    PharmacyManager *-- "*" AuditEntry : SHA-256 hash chain
    PharmacyManager ..> DispenseRequest : processes
    PharmacyManager ..> DispenseResult : returns
```
