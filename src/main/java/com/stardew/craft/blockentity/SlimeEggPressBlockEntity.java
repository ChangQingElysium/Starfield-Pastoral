package com.stardew.craft.blockentity;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.StardewCraft;
import java.util.List;
import com.stardew.craft.block.utility.AbstractTwoBlockUtilityBlock;
import com.stardew.craft.gingerisland.IslandContext;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.weather.ModParticles;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class SlimeEggPressBlockEntity extends TimedProductionBlockEntity implements UtilityMachineInfo {
    public static final int BATCH = 100;
    public static final int MINUTES = 1200;
    public record EggRule(String item, double chance) {}
    public static final List<EggRule> RULES = List.of(
            new EggRule("purple_slime_egg", .05), new EggRule("red_slime_egg", .10),
            new EggRule("blue_slime_egg", .25), new EggRule("green_slime_egg", 1));

    private long effectInterval = -1;

    public SlimeEggPressBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SLIME_EGG_PRESS.get(), pos, state);
    }

    // Machines (BC)158 tests each output in order, stopping at the first success.
    private static String rollEgg(RandomSource random) {
        for (var rule : RULES) {
            if (rule.chance() == 1 || random.nextDouble() < rule.chance()) return rule.item();
        }
        throw new IllegalStateException("Missing guaranteed slime egg");
    }

    public boolean insert(ItemStack stack, Player player, boolean simulate) {
        if (!(level instanceof ServerLevel server) || !input.isEmpty()
                || !stack.is(ModItems.SLIME_ITEM.get()) || stack.getCount() < BATCH) return false;
        if (player instanceof ServerPlayer actor && !IslandContext.canModifyAt(actor, worldPosition)) return false;
        if (simulate) return true;
        var id = new ResourceLocation(StardewCraft.MODID, rollEgg(server.random));
        var egg = new ItemStack(BuiltInRegistries.ITEM.get(id));
        var plan = prepareProduction(stack, egg, MINUTES, player, player == null);
        if (plan.isEmpty()) return false;
        commitProduction(stack, plan.get(), BATCH, player);
        server.playSound(null, worldPosition, ModSounds.MONSTER_SLIME_HIT.get(), SoundSource.BLOCKS, 1, 1);
        server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        effectInterval = getCurrentAbsMinute() / 10;
        bubbles(server);
        tickProduction();
        return true;
    }

    private void bubbles(ServerLevel server) {
        server.sendParticles(ModParticles.SLIME_PRESS_BUBBLE.get(), worldPosition.getX() + .5,
                worldPosition.getY() + 2, worldPosition.getZ() + .5, 0, 0, 0, 0, 0);
    }

    public void tickProduction() {
        if (input.isEmpty()) return;
        boolean done = refreshReady();
        if (ready != done) {
            ready = done;
            setChanged();
            syncToClient();
        }
        long interval = getCurrentAbsMinute() / 10;
        if (!ready && interval != effectInterval && level instanceof ServerLevel server) {
            if (effectInterval >= 0 && server.random.nextFloat() < .33f) bubbles(server);
            effectInterval = interval;
        }
        if (getBlockState().getValue(AbstractTwoBlockUtilityBlock.WORKING) != isWorkingForDisplay())
            AbstractTwoBlockUtilityBlock.updateWorkingState(level, worldPosition, getBlockState(), isWorkingForDisplay());
    }

    @Override public boolean canApplyFairyDust() { return isWorkingForDisplay(); }

    @Override public boolean applyFairyDust() {
        if (!(level instanceof ServerLevel) || !canApplyFairyDust()) return false;
        readyAtAbsMinute = getCurrentAbsMinute();
        tickProduction();
        return ready;
    }

    public ItemStack harvest() { return collectProduction(); }
    @Override public int getAutomationSlotLimit(int slot) { return slot == 0 ? BATCH : 1; }
    @Override public String getUtilityTooltipKey() { return "slime_machine"; }
    @Override public boolean hasRemainingTimeForDisplay() { return isWorkingForDisplay(); }
    @Override public RemainingTime getRemainingTimeForDisplay() { return RemainingTime.fromMinutes(getRemainingAbsMinutes()); }
    @Override public boolean isReadyForDisplay() { return ready; }
    @Override public boolean isWorkingForDisplay() { return !input.isEmpty() && !ready; }
    @Override public ItemStack getDisplayInput() { return input; }
    @Override public ItemStack getDisplayOutput() { return ready ? product : ItemStack.EMPTY; }
    // Object.performToolAction only ejects a harvestable product. In-process inputs are spent.
    @Override public ItemStack getRemovalDrop() { return refreshReady() ? product : ItemStack.EMPTY; }
    @Override public ItemStack getAutomationInput() { return input; }
    @Override public ItemStack getAutomationOutput() { return getDisplayOutput(); }

    @Override public ItemStack insertAutomation(ItemStack stack, boolean simulate) {
        var remainder = stack.copy();
        if (insert(remainder, null, simulate) && simulate) remainder.shrink(BATCH);
        return remainder;
    }

    @Override public ItemStack extractAutomation(int amount, boolean simulate) {
        if (amount < 1 || !ready) return ItemStack.EMPTY;
        return simulate ? product.copy() : harvest();
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public CompoundTag getUpdateTag() { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup(); return saveWithoutMetadata(); }

    @Override protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.saveAdditional(tag);
        if (input.isEmpty()) return;
        tag.put("Input", input.save(new CompoundTag()));
        tag.put("Egg", product.save(new CompoundTag()));
        tag.putLong("Due", readyAtAbsMinute);
        tag.putBoolean("Ready", ready);
    }

    @Override public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.load(tag);
        input = PortItemStacks.parseOptional(registries, tag.getCompound("Input"));
        product = PortItemStacks.parseOptional(registries, tag.getCompound("Egg"));
        readyAtAbsMinute = input.isEmpty() ? -1 : tag.getLong("Due");
        ready = tag.getBoolean("Ready");
    }
}
