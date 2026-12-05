package com.stardew.craft.communitycenter.block;

import com.stardew.craft.aquarium.AquariumRules;
import com.stardew.craft.blockentity.AquariumBlockEntity;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.menu.AquariumMenu;
import com.stardew.craft.menu.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.stardew.craft.fishpond.service.FishPondQualifiedItemService;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Separate capacity/type, shared lossless aquarium persistence and insertion rules. */
public final class CommunityFishTankBlockEntity extends AquariumBlockEntity {
    private boolean stocked;

    boolean stocked() { return stocked; }

    void stockOnce() {
        if (stocked) return;
        // Never change an existing player's selection during migration.
        if (isEmpty()) {
            for (String id : java.util.List.of("(O)143", "(O)145", "(O)721"))
                insert(FishPondQualifiedItemService.createItemStack(id, 1));
        }
        stocked = true;
        setChanged();
    }

    @Override protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        super.saveAdditional(tag);
        if (stocked) tag.putBoolean("CommunityStocked", true);
    }

    @Override public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        super.load(tag);
        stocked = tag.getBoolean("CommunityStocked");
    }

    public CommunityFishTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COMMUNITY_FISH_TANK.get(), pos, state, AquariumRules.COMMUNITY_SIZE);
    }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) {
        return getBlockState().getValue(CommunityFishTankBlock.REPAIRED) && super.canPlaceItem(slot, stack);
    }
    @Override public void setItem(int slot, ItemStack stack) {
        if (stack.isEmpty() || canPlaceItem(slot, stack)) super.setItem(slot, stack.isEmpty() ? stack : stack.copyWithCount(1));
    }
    @Override public boolean stillValid(Player player) {
        if (!super.stillValid(player)) return false;
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            var owner = CommunityBulletinBoardBlock.owner(server, worldPosition);
            return owner == null || com.stardew.craft.communitycenter.state.CommunityCenterOwnership.shares(player.getUUID(), owner);
        }
        return true;
    }
    @Override public Component getDisplayName() { return Component.translatable("block.stardewcraft.community_fish_tank"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new AquariumMenu(ModMenuTypes.COMMUNITY_AQUARIUM.get(), id, inventory, this);
    }
}
