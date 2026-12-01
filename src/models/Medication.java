package models;

public class Medication implements Comparable<Medication> {
    private final String id;
    private final String name;
    private final String dosage;
    private final ClearanceLevel clearanceLevel;
    private int quantity;
    private final int restockThreshold;
    private final int restockAmount;
    private final int cooldownTicks;
    private final int minConditionLevel;
    private final int maxConditionLevel;

    public Medication(
            String id,
            String name,
            String dosage,
            ClearanceLevel clearanceLevel,
            int quantity,
            int restockThreshold,
            int restockAmount,
            int cooldownTicks,
            int minConditionLevel,
            int maxConditionLevel) {
        this.id = id;
        this.name = name;
        this.dosage = dosage;
        this.clearanceLevel = clearanceLevel;
        this.quantity = quantity;
        this.restockThreshold = restockThreshold;
        this.restockAmount = restockAmount;
        this.cooldownTicks = cooldownTicks;
        this.minConditionLevel = minConditionLevel;
        this.maxConditionLevel = maxConditionLevel;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDosage() { return dosage; }
    public ClearanceLevel getClearanceLevel() { return clearanceLevel; }
    public int getQuantity() { return quantity; }
    public int getRestockThreshold() { return restockThreshold; }
    public int getRestockAmount() { return restockAmount; }
    public int getCooldownTicks() { return cooldownTicks; }
    public int getMinConditionLevel() { return minConditionLevel; }
    public int getMaxConditionLevel() { return maxConditionLevel; }

    public boolean isLowStock() {
        return quantity <= restockThreshold;
    }

    public boolean isOutOfStock() {
        return quantity <= 0;
    }

    public boolean deductOne() {
        if (quantity <= 0) return false;
        quantity--;
        return true;
    }

    public void restock() {
        quantity += restockAmount;
    }

    /** Orders lowest stock first for PriorityQueue<Medication> restock alerts. */
    @Override
    public int compareTo(Medication other) {
        return Integer.compare(this.quantity, other.quantity);
    }

    @Override
    public String toString() {
        return String.format("%s (%s) [%s] - Qty: %d", name, dosage, clearanceLevel.name(), quantity);
    }
}