package com.stardew.craft.menu;

/**
 * Chest slot coordinates on the original ItemGrabMenu geometry ({@link SdvItemGrabLayout}).
 * The chest grid follows the source capacity rule (36 = 12 x 3, 70 = 14 x 5, 9 = 3 x 3, 1 = 1 x 1);
 * the player's inventory stays nine columns by four rows whatever the chest width.
 * Recovery slots (stone chest migration) start on a new row below a label band.
 */
public record ChestMenuLayout(int columns, int storageSlots, int recoverySlots) {
    public static final int NORMAL_CAPACITY = 36;
    public static final int RECOVERY_LABEL_GAP = 12;
    /** Enricher: original single-slot ItemGrabMenu (capacity 1 -> one row of one). */
    public static final ChestMenuLayout ENRICHER = new ChestMenuLayout(1, 1, 0);
    public static final ChestMenuLayout NORMAL = new ChestMenuLayout(12, NORMAL_CAPACITY, 0);
    /** Reward-only chests use the default 36-tile ItemGrabMenu grid; only the first 27 cells hold slots. */
    public static final ChestMenuLayout REWARD = new ChestMenuLayout(12, 27, 0);
    public static final ChestMenuLayout STONE_RECOVERY = new ChestMenuLayout(12, NORMAL_CAPACITY, 18);

    public static ChestMenuLayout forCapacity(int capacity) {
        if (capacity == NORMAL_CAPACITY) return NORMAL;
        if (capacity == 1) return ENRICHER;
        return new ChestMenuLayout(SdvItemGrabLayout.capacity(capacity).columns(), capacity, 0);
    }

    public int visibleSlots() { return storageSlots + recoverySlots; }
    public int storageRows() { return (storageSlots + columns - 1) / columns; }
    public int recoveryRows() { return (recoverySlots + columns - 1) / columns; }
    public int rows() { return storageRows() + recoveryRows(); }

    public SdvItemGrabLayout geometry() {
        SdvItemGrabLayout grid = SdvItemGrabLayout.grid(columns, rows());
        return recoverySlots > 0 ? grid.withSplit(storageRows(), RECOVERY_LABEL_GAP) : grid;
    }

    /** Grid cell of a container slot: storage fills from the top, recovery starts on its own row. */
    public int cell(int index) {
        return index < storageSlots ? index : storageRows() * columns + index - storageSlots;
    }

    /** Whether a grid cell draws a slot tile (all storage rows, but only real recovery slots). */
    public boolean drawsTile(int cell) {
        int recoveryStart = storageRows() * columns;
        return cell < recoveryStart || cell - recoveryStart < recoverySlots;
    }

    public int imageWidth() { return geometry().width(); }
    public int imageHeight() { return geometry().height(); }
    public int slotX(int index) { return geometry().cellIndexX(cell(index)); }
    public int slotY(int index) { return geometry().cellIndexY(cell(index)); }
    /** Player slot coordinates in menu order (27 backpack slots, then the hotbar). */
    public int playerSlotX(int index) { return geometry().playerSlotX(index); }
    public int playerSlotY(int index) { return geometry().playerSlotY(index); }
}
