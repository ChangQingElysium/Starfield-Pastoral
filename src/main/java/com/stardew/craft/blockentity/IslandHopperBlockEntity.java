package com.stardew.craft.blockentity;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.menu.ChestMenuLayout;
import com.stardew.craft.menu.WoodenChestMenu;
import com.stardew.craft.sound.ModSounds;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class IslandHopperBlockEntity extends BlockEntity implements MenuProvider {
    private UUID viewer;
    private boolean removing;
    private boolean opening;
    private long changedAt;
    private float fromAngle;
    private final SimpleContainer bin = new SimpleContainer(ChestMenuLayout.NORMAL_CAPACITY) {
        @Override public void setChanged() { super.setChanged(); IslandHopperBlockEntity.this.setChanged(); }
        @Override public boolean stillValid(Player player) {
            return !removing && !isRemoved() && Container.stillValidBlockEntity(IslandHopperBlockEntity.this, player);
        }
        @Override public void startOpen(Player player) {
            viewer = player.getUUID();
            moveLid(true);
        }
        @Override public void stopOpen(Player player) {
            if (!player.getUUID().equals(viewer)) return;
            viewer = null;
            if (!removing && !isRemoved() && player instanceof ServerPlayer serverPlayer) {
                moveLid(false);
                feed(serverPlayer);
            }
        }
    };

    public IslandHopperBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.ISLAND_HOPPER.get(), pos, state); }

    public boolean inUse() {
        if (viewer == null || !(level instanceof ServerLevel server)) return false;
        var visitor = server.getServer().getPlayerList().getPlayer(viewer);
        return visitor != null && visitor.containerMenu instanceof WoodenChestMenu menu && menu.uses(bin);
    }

    private boolean feed(ServerPlayer player) {
        if (!(level instanceof ServerLevel server) || removing || inUse()) return false;
        BlockPos target = worldPosition.relative(getBlockState().getValue(MapDecorStaticBlock.FACING));
        if (!server.hasChunkAt(target)) return false;
        var machine = server.getBlockEntity(target);
        if (!(machine instanceof TimedProductionBlockEntity || machine instanceof CaskBlockEntity || machine instanceof CrabPotBlockEntity)
                || !(machine instanceof UtilityAutomationAccess input)
                || !input.getAutomationInput().isEmpty() || !input.getAutomationOutput().isEmpty()) return false;
        if (machine instanceof CrabPotBlockEntity pot && !pot.canAccess(player.getUUID())) return false;
        for (int slot = 0; slot < bin.getContainerSize(); slot++) {
            ItemStack stack = bin.getItem(slot);
            if (stack.isEmpty()) continue;
            ItemStack left = input.insertFromIslandHopper(stack, bin, player);
            if (left.getCount() < stack.getCount()) {
                if (machine instanceof CrabPotBlockEntity pot) pot.setOwnerIfAbsent(player.getUUID());
                bin.setItem(slot, left);
                return true;
            }
        }
        return false;
    }

    /** Called on the server thread after validating the full recipe and all supplementary inputs. */
    static void consume(Container bin, net.minecraft.world.item.Item item, int count) {
        for (int slot = 0; slot < bin.getContainerSize() && count > 0; slot++) {
            if (bin.getItem(slot).is(item)) count -= bin.removeItem(slot, count).getCount();
        }
    }

    private static IslandHopperBlockEntity behind(ServerLevel level, BlockPos machine, Direction facing) {
        var pos = machine.relative(facing.getOpposite());
        if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof IslandHopperBlockEntity hopper
                && hopper.getBlockState().getValue(MapDecorStaticBlock.FACING) == facing) return hopper;
        return null;
    }

    static boolean shouldKeepOutput(ServerLevel level, BlockPos machine, ServerPlayer player) {
        if (player.isCreative() || !(level.getBlockEntity(machine) instanceof UtilityAutomationAccess access)) return false;
        var output = access.getAutomationOutput();
        if (output.isEmpty()) return false;
        var inventory = player.getInventory();
        int remaining = output.getCount();
        var offhand = player.getOffhandItem();
        if (ItemStack.isSameItemSameTags(output, offhand)) remaining -= offhand.getMaxStackSize() - offhand.getCount();
        for (ItemStack slot : inventory.items) {
            if (slot.isEmpty()) remaining -= Math.min(inventory.getMaxStackSize(), output.getMaxStackSize());
            else if (ItemStack.isSameItemSameTags(output, slot)) remaining -= Math.min(inventory.getMaxStackSize(), slot.getMaxStackSize()) - slot.getCount();
            if (remaining <= 0) return false;
        }
        for (Direction facing : Direction.Plane.HORIZONTAL) if (behind(level, machine, facing) != null) return true;
        return false;
    }

    public static void afterHarvest(ServerLevel level, BlockPos machine, ServerPlayer player) {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var hopper = behind(level, machine, facing);
            if (hopper != null && hopper.feed(player)) return;
        }
    }

    public void spill(ServerLevel server) {
        removing = true;
        if (inUse()) server.getServer().getPlayerList().getPlayer(viewer).closeContainer();
        Containers.dropContents(server, worldPosition, bin);
        bin.clearContent();
    }

    public float lidAngle(float partialTick) {
        if (level == null) return 0;
        float t = net.minecraft.util.Mth.clamp((level.getGameTime() - changedAt + partialTick) / (opening ? 4f : 3.2f), 0, 1);
        return net.minecraft.util.Mth.lerp(t*t*(3-2*t), fromAngle, opening ? 22.5f : 0f);
    }

    private void moveLid(boolean open) {
        if (!(level instanceof ServerLevel server)) return;
        fromAngle = lidAngle(0);
        changedAt = server.getGameTime();
        opening = open;
        var state = getBlockState();
        setLidAnimated(server, true);
        server.sendBlockUpdated(worldPosition, state, getBlockState(), 2);
        server.playSound(null, worldPosition, open ? ModSounds.OPEN_CHEST.get() : ModSounds.DOOR_CREAK_REVERSE.get(), SoundSource.BLOCKS, .7f, 1f);
        if (!open) server.scheduleTick(worldPosition, state.getBlock(), 4);
    }

    // TwoCellDecorModels bakes the geometry in each occupied cell with that cell's own state.
    private void setLidAnimated(ServerLevel server, boolean animated) {
        var lower = getBlockState();
        server.setBlock(worldPosition, lower.setValue(BlockStateProperties.OPEN, animated), 3);
        var topPos = worldPosition.above();
        var upper = server.getBlockState(topPos);
        if (upper.is(lower.getBlock()) && upper.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.EXTENSION)
            server.setBlock(topPos, upper.setValue(BlockStateProperties.OPEN, animated), 3);
    }

    public void finishClosing() {
        if (level instanceof ServerLevel server && !inUse() && getBlockState().getValue(BlockStateProperties.OPEN)) {
            if (lidAngle(0) > 0 && !opening) server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
            else setLidAnimated(server, false);
        }
    }

    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server && getBlockState().getValue(BlockStateProperties.OPEN))
            server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
    }
    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return inUse() ? null : WoodenChestMenu.hopper(id, inventory, bin);
    }
    @Override protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, com.stardew.craft.port.PortItemStacks.items(bin));
    }
    @Override public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.load(tag);
        if (tag.contains("Items")) {
            bin.clearContent();
            ContainerHelper.loadAllItems(tag, com.stardew.craft.port.PortItemStacks.items(bin));
        }
        opening = tag.getBoolean("Opening");
        changedAt = tag.getLong("LidTime");
        fromAngle = tag.getFloat("LidStart");
    }
    @Override public CompoundTag getUpdateTag() { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        var tag = new CompoundTag();
        tag.putBoolean("Opening", opening);
        tag.putLong("LidTime", changedAt);
        tag.putFloat("LidStart", fromAngle);
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
