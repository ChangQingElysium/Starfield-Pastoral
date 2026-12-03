package com.stardew.craft.blockentity;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.block.FertilizerType;
import com.stardew.craft.block.utility.SprinklerBlock;
import com.stardew.craft.item.FertilizerItem;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.menu.WoodenChestMenu;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class EnricherBlockEntity extends BlockEntity implements MenuProvider {
    private UUID viewer;
    private final SimpleContainer hopper = new SimpleContainer(1) {
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return fertilizer(stack) != null; }
        @Override public void setChanged() { super.setChanged(); EnricherBlockEntity.this.setChanged(); }
        @Override public boolean stillValid(Player player) {
            return !isRemoved() && getBlockState().getValue(SprinklerBlock.ENRICHER)
                    && Container.stillValidBlockEntity(EnricherBlockEntity.this, player);
        }
        @Override public void startOpen(Player player) { viewer = player.getUUID(); }
        @Override public void stopOpen(Player player) {
            if (player.getUUID().equals(viewer)) viewer = null;
        }
    };

    public EnricherBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ENRICHER.get(), pos, state);
    }

    public static FertilizerType fertilizer(ItemStack stack) {
        if (stack.getItem() instanceof FertilizerItem item) return item.fertilizerType();
        return stack.is(ModItems.TREE_FERTILIZER.get()) ? FertilizerType.TREE_FERTILIZER : null;
    }

    public boolean inUse() {
        if (viewer == null || !(level instanceof ServerLevel server)) return false;
        var player = server.getServer().getPlayerList().getPlayer(viewer);
        return player != null && player.containerMenu instanceof WoodenChestMenu menu && menu.uses(hopper);
    }

    public ItemStack contents() { return hopper.getItem(0); }
    public void consumeOne() { hopper.removeItem(0, 1); }
    public void emptyIntoWorld(ServerLevel level) {
        if (inUse()) level.getServer().getPlayerList().getPlayer(viewer).closeContainer();
        var stack = hopper.removeItemNoUpdate(0);
        if (!stack.isEmpty()) net.minecraft.world.level.block.Block.popResource(level, worldPosition, stack);
        setChanged();
    }

    @Override public Component getDisplayName() { return ModItems.ENRICHER.get().getDescription(); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return inUse() ? null : WoodenChestMenu.enricher(id, inventory, hopper);
    }
    @Override protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.saveAdditional(tag);
        if (!contents().isEmpty()) tag.put("Fertilizer", com.stardew.craft.port.PortItemStacks.save(contents(), registries));
    }
    @Override public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.load(tag);
        hopper.setItem(0, PortItemStacks.parseOptional(registries, tag.getCompound("Fertilizer")));
    }
}
