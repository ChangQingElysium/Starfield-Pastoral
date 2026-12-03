package com.stardew.craft.menu;

/**
 * Stardew {@code ItemGrabMenu} / {@code MenuWithInventory} / {@code InventoryMenu} geometry on the
 * design canvas (1 unit = 1 source sprite pixel = 4 original screen pixels). Coordinates are local
 * to the menu image: (0, 0) is the top-left of the upper dialogue box (or of the reserved top
 * space when there is no container grid). Shared by server menus (slot hit targets) and screens.
 *
 * <p>Source values: menu width 800 + 2 * borderWidth = 220 units, slot tiles 64px = 16 units,
 * row pitch 64 + 4px = 17 units, upper box = grid inset by borderWidth + spaceToClearSideBorder
 * (14 units) and spaceToClearTopBorder + borderWidth - 64px (17 units). The player inventory keeps
 * Minecraft's 9 x 4 semantics: three backpack rows plus the hotbar separated by the original
 * toolbar gap (12px = 3 units), which makes the lower box one row (20 units) taller than 72.
 */
public record SdvItemGrabLayout(int columns, int rows, int splitRow, int splitGap, int topSpace) {
    public static final int SLOT = 16;
    public static final int ROW_STEP = 17;
    public static final int HOTBAR_GAP = 3;
    public static final int MENU_WIDTH = 220;
    public static final int INVENTORY_BOX_HEIGHT = 92;
    public static final int BOX_GAP = 4;
    public static final int GRID_INSET_X = 14;
    public static final int GRID_INSET_Y = 17;
    public static final int INVENTORY_COLUMNS = 9;
    public static final int INVENTORY_ROWS = 4;
    private static final int NO_SPLIT = Integer.MAX_VALUE;

    /** Original rule from ItemGrabMenu: 5 rows from 70 slots, 1 row below 9, otherwise 3. */
    public static SdvItemGrabLayout capacity(int capacity) {
        int rows = capacity >= 70 ? 5 : capacity < 9 ? 1 : 3;
        return grid(Math.max(1, (capacity + rows - 1) / rows), rows);
    }

    public static SdvItemGrabLayout grid(int columns, int rows) {
        return new SdvItemGrabLayout(Math.max(1, columns), Math.max(1, rows), NO_SPLIT, 0, 0);
    }

    /** Only the player inventory (shipping bin, gift selection); {@code topSpace} is reserved above it. */
    public static SdvItemGrabLayout inventoryOnly(int topSpace) {
        return new SdvItemGrabLayout(0, 0, NO_SPLIT, 0, Math.max(0, topSpace));
    }

    /** Inserts {@code gap} units above grid row {@code row} (used for our recovery slots label). */
    public SdvItemGrabLayout withSplit(int row, int gap) {
        return new SdvItemGrabLayout(columns, rows, row, gap, topSpace);
    }

    public boolean hasContainer() { return columns > 0 && rows > 0; }
    public boolean hasSplit() { return hasContainer() && splitRow < rows; }
    public int cells() { return columns * rows; }

    public int boxWidth() { return hasContainer() ? columns * SLOT + GRID_INSET_X * 2 : 0; }
    public int boxHeight() { return hasContainer() ? rows * SLOT + 32 + (hasSplit() ? splitGap : 0) : 0; }
    public int width() { return Math.max(MENU_WIDTH, boxWidth()); }
    public int height() { return inventoryBoxY() + INVENTORY_BOX_HEIGHT; }

    public int boxX() { return (width() - boxWidth()) / 2; }
    public int boxY() { return 0; }
    public int gridX() { return boxX() + GRID_INSET_X; }
    public int gridY() { return GRID_INSET_Y; }
    public int cellX(int column) { return gridX() + column * SLOT; }
    public int cellY(int row) { return gridY() + row * ROW_STEP + (row >= splitRow ? splitGap : 0); }
    public int cellIndexX(int cell) { return cellX(cell % columns); }
    public int cellIndexY(int cell) { return cellY(cell / columns); }
    /** Top of the inserted split band; only meaningful when {@link #hasSplit()}. */
    public int splitY() { return cellY(Math.min(splitRow, rows)) - splitGap; }

    public int inventoryBoxX() { return (width() - MENU_WIDTH) / 2; }
    public int inventoryBoxY() { return hasContainer() ? boxHeight() + BOX_GAP : topSpace; }
    public int inventoryCellX(int column) { return inventoryBoxX() + 38 + column * SLOT; }
    public int inventoryCellY(int row) {
        return inventoryBoxY() + 11 + row * ROW_STEP + (row >= INVENTORY_ROWS - 1 ? HOTBAR_GAP : 0);
    }
    /** Menu order used by every container here: 27 backpack slots (inventory 9..35), then 9 hotbar slots. */
    public int playerSlotX(int index) { return inventoryCellX(index < 27 ? index % 9 : index - 27); }
    public int playerSlotY(int index) { return inventoryCellY(index < 27 ? index / 9 : INVENTORY_ROWS - 1); }

    /** Right rail: x = grid right + 2 * borderWidth; buttons stack upward from the organize slot. */
    public int sideX() { return hasContainer() ? boxX() + boxWidth() + 6 : inventoryBoxX() + MENU_WIDTH + 6; }
    public int sideY(int index, int count) {
        int base = hasContainer() ? boxHeight() - 22 : inventoryBoxY() - 22;
        return base - index * (count >= 4 ? 18 : 20);
    }
    public int trashX() { return Math.max(inventoryBoxX() + MENU_WIDTH + 6, sideX()); }
    public int trashY() { return inventoryBoxY() + 32; }
    public int okX() { return trashX(); }
    public int okY() { return inventoryBoxY() + 66; }

    /** DiscreteColorPicker: x = menu x, y = menu y - 64 - 2 * borderWidth (18 units above the upper box). */
    public int pickerX() { return inventoryBoxX() + 5; }
    public int pickerY() { return boxY() - 18; }
}
