package com.stardew.craft.menu;

import com.stardew.craft.aquarium.AquariumRules;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class AquariumMenu extends AbstractContainerMenu {
    private final Container contents;
    private final int capacity;
    private final int size;
    public int lowerPanelOffset() { return size == AquariumRules.JUNGLE_SIZE ? 18 : size == AquariumRules.SANCTUARY_SIZE || size == AquariumRules.DELUXE_SIZE ? (capacity - 3) * 27 : 0; }
    public int groundCapacity() { return AquariumRules.groundCapacity(contents); }
    public static AquariumMenu jungle(int id, Inventory inventory) {
        return new AquariumMenu(ModMenuTypes.JUNGLE_FISH_TANK.get(), id, inventory, new SimpleContainer(AquariumRules.JUNGLE_SIZE));
    }
    public int capacity() { return capacity; }
    public AquariumMenu(int id, Inventory inventory) { this(id, inventory, new SimpleContainer(AquariumRules.SIZE)); }
    public AquariumMenu(int id, Inventory inventory, Container contents) {
        this(ModMenuTypes.AQUARIUM.get(), id, inventory, contents);
    }
    public static AquariumMenu sanctuary(int id, Inventory inventory) {
        return new AquariumMenu(ModMenuTypes.AQUATIC_SANCTUARY.get(), id, inventory, new SimpleContainer(AquariumRules.SANCTUARY_SIZE));
    }
    public static AquariumMenu small(int id, Inventory inventory) {
        return new AquariumMenu(ModMenuTypes.SMALL_FISH_TANK.get(), id, inventory, new SimpleContainer(AquariumRules.SMALL_SIZE));
    }
    public static AquariumMenu deluxe(int id, Inventory inventory) {
        return new AquariumMenu(ModMenuTypes.DELUXE_FISH_TANK.get(), id, inventory, new SimpleContainer(AquariumRules.DELUXE_SIZE));
    }
    public static AquariumMenu community(int id, Inventory inventory) {
        return new AquariumMenu(ModMenuTypes.COMMUNITY_AQUARIUM.get(), id, inventory, new SimpleContainer(AquariumRules.COMMUNITY_SIZE));
    }
    public AquariumMenu(net.minecraft.world.inventory.MenuType<?> type, int id, Inventory inventory, Container contents) {
        super(type, id);
        this.contents = contents;
        capacity = AquariumRules.capacity(contents);
        int hats = capacity + groundCapacity();
        int decorations = hats + groundCapacity();
        size = capacity == 1 ? AquariumRules.SMALL_SIZE : decorations + 14;
        checkContainerSize(contents, size);
        for (int i = 0; i < size; i++) {
            final int index = i;
            int x = i < decorations ? 12 + i * 18 + (i < capacity ? 0 : i < hats ? 4 : 8) : lowerPanelOffset() + 34 + ((i - decorations) % 7) * 18;
            int y = i < decorations ? 35 : 77 + ((i - decorations) / 7) * 18;
            if (capacity == 1) {
                x = 16 + (i % 2) * 90;
                y = 35 + (i / 2) * 42;
            }
            addSlot(new Slot(contents, i, x, y) {
                @Override public boolean mayPlace(ItemStack stack) { return contents.canPlaceItem(index, stack) && AquariumRules.canPlace(contents, index, stack); }
                @Override public int getMaxStackSize() { return 1; }
                @Override public void onTake(Player player, ItemStack stack) {
                    super.onTake(player, stack);
                    if (!player.level().isClientSide) player.level().playSound(null, player.blockPosition(),
                            ModSounds.PULL_ITEM_FROM_WATER.get(), SoundSource.BLOCKS, .4f, 1);
                }
            });
        }
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(inventory, col + row * 9 + 9, lowerPanelOffset() + 16 + col * 18, 145 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, lowerPanelOffset() + 16 + col * 18, 203));
    }
    @Override public boolean stillValid(Player player) { return contents.stillValid(player); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        if (!(index < size ? moveItemStackTo(stack, size, slots.size(), true)
                : moveItemStackTo(stack, 0, size, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack);
        return before;
    }
}
