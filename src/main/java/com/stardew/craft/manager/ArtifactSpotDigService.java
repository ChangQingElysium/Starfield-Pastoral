package com.stardew.craft.manager;

import com.stardew.craft.gingerisland.NorthExcavation;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.nature.SurfaceArtifactSpotBlock;
import com.stardew.craft.book.BookAcquisitionService;
import com.stardew.craft.core.FarmAreaResolver;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.item.tool.HoeItem;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import java.util.ArrayList;
import java.util.List;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.gingerisland.IslandClimate;
import com.stardew.craft.gingerisland.IslandContext;
import com.stardew.craft.gingerisland.IslandFarmField;
import com.stardew.craft.gingerisland.IslandWeather;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class ArtifactSpotDigService {
    private ArtifactSpotDigService() {}
    public static boolean isSpot(BlockState state) {
        return state.getBlock() instanceof SurfaceArtifactSpotBlock;
    }
    public static BlockPos target(Level level, BlockPos hit) {
        if (isSpot(level.getBlockState(hit))) return hit;
        return level.getBlockState(hit.above()).getBlock() instanceof SurfaceArtifactSpotBlock ? hit.above() : hit;
    }
    public static boolean allowed(ServerPlayer player, BlockPos pos) {
        if (player.isCreative()) return true;
        if ((player.level().dimension()==com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                || player.level().dimension()==com.stardew.craft.gingerisland.IslandInstanceSlots.DIMENSION)
                && NorthExcavation.ground(pos.subtract(com.stardew.craft.gingerisland.IslandInstanceSlots.translation(player.level(),pos))))
            return NorthExcavation.canHarvest(player);
        if (IslandClimate.contains(player.level().dimension(), pos)
                || IslandContext.isBound(player.level(), pos)) {
            return IslandWeather.host(player.serverLevel(), pos)
                    .map(id -> IslandContext.canModify(player, id)).orElse(false);
        }
        return !FarmAreaResolver.isInAnyFarm(player.level(), pos)
                || FarmAreaProtectionEvents.canModifyAt(player, pos);
    }
    public static boolean canDig(ServerPlayer player, BlockPos pos) {
        // Item placement can restore the block after useOn returns, but cannot take back loot or XP.
        ServerLevel level = player.serverLevel();
        return !player.isSpectator() && !level.captureBlockSnapshots && !level.restoringBlockSnapshots
                && allowed(player, pos);
    }
    public static boolean dig(ServerLevel level, BlockPos pos, ServerPlayer player, ItemStack tool) {
        BlockState state = level.getBlockState(pos);
        if (level != player.serverLevel() || !isSpot(state) || !canDig(player, pos)
                || !level.removeBlock(pos, false) || isSpot(level.getBlockState(pos))) return false;
        BlockPos ground = pos.below();
        var random = ArtifactDropService.digRandom(level, ground, true);
        List<ItemStack> drops = new ArrayList<>();
        BookAcquisitionService.recordArtifactSpotDugAndMaybeAddDefenseBook(player, drops, random);
        if (state.getBlock() instanceof SurfaceArtifactSpotBlock marker && marker.isSeedSpot()) {
            var time = StardewTimeManager.get();
            drops.add(ArtifactDropService.rollSeedDrop(time.getCurrentSeason(), time.getCurrentDay(),
                    ArtifactDropService.averageDailyLuck(player), random));
        } else drops.addAll(ArtifactDropService.rollDrops(level, ground, player, tool));
        if (IslandFarmField.soil(level, ground)
                && IslandFarmField.canCultivate(player, ground)
                && level.getBlockState(ground).is(ModBlocks.DIRT.get())) {
            level.setBlockAndUpdate(ground, ModBlocks.FARMLAND.get().defaultBlockState());
            CropGrowthManager.get(level).trackPublicTilledChunk(level, ground);
        }
        for (ItemStack drop : drops) if (!drop.isEmpty()) Block.popResource(level, pos, drop);
        PlayerStardewDataAPI.addExperience(player, SkillType.FORAGING, 15);
        level.playSound(null, pos, com.stardew.craft.sound.ModSounds.HOE_HIT.get(), SoundSource.BLOCKS, 1, 1);
        level.levelEvent(2001, pos, Block.getId(state));
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHoeUse(PlayerInteractEvent.RightClickBlock event) {
        ItemStack tool = event.getItemStack();
        if (tool.getItem() instanceof HoeItem || !tool.canPerformAction(ToolActions.HOE_TILL)
                || event.getUseItem() == net.minecraftforge.eventbus.api.Event.Result.DENY || event.getEntity().isSpectator()) return;
        BlockPos pos = target(event.getLevel(), event.getPos());
        if (!isSpot(event.getLevel().getBlockState(pos))) return;
        if (event.getEntity() instanceof ServerPlayer player && dig(player.serverLevel(), pos, player, tool))
            tool.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(event.getHand())); // PORT(1.20.1): 1.21 hurtAndBreak(amount, entity, slot) breaks via onEquippedItemBroken(slot)
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }
}
