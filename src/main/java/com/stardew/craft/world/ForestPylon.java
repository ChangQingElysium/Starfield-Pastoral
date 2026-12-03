package com.stardew.craft.world;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class ForestPylon {
    public static final BlockPos BASE = WizardIllusions.ALTAR.east(4);
    public static final String ACTIVE = "hasActivatedForestPylon";
    public static final String EVENT = "wizard_forest_pylon";
    private static final String PRIZE = "stardewcraft_forest_pylon_prize_pending";

    private ForestPylon() {}

    @SubscribeEvent
    public static void inspect(PlayerInteractEvent.RightClickBlock event) {
        var level = event.getLevel();
        var pos = event.getPos();
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || event.getEntity().isSpectator()) return;
        var block = ModBlocks.WIZARD_FOREST_PYLON.get();
        var state = level.getBlockState(pos);
        if (!state.is(block) || !BASE.equals(block.findMainPos(level, pos, state))) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer farmer)) return;
        var data = PlayerDataManager.getPlayerData(farmer);
        var offering = farmer.getMainHandItem();
        if (!offering.is(ModItems.FAR_AWAY_STONE.get())) {
            ObjectDialogueService.show(farmer, "stardewcraft.forest_pylon." + (data.hasMailFlag(ACTIVE) ? "active" : "idle"));
            return;
        }
        if (data.hasMailFlag(PRIZE) || !ServerCutsceneTracker.startEvent(farmer, EVENT)) return;
        offering.shrink(1);
        data.addMailFlag(ACTIVE);
        data.addMailFlag(PRIZE);
        PlayerDataManager.get().setDirty();
        PlayerDataEventHandler.syncPlayerData(farmer, data);
        level.playSound(null, pos, ModSounds.OPENBOX.get(), SoundSource.BLOCKS, 1, 1);
    }

    public static void giveSword(ServerPlayer farmer) {
        var data = PlayerDataManager.getPlayerData(farmer);
        if (!data.hasMailFlag(PRIZE)) return;
        data.removeMailFlag(PRIZE);
        var prize = ModItems.MEOWMERE.get().getDefaultInstance();
        if (!farmer.getInventory().add(prize)) farmer.drop(prize, false);
        PlayerDataManager.get().setDirty();
    }

    @SubscribeEvent
    public static void recoverPrize(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer farmer && farmer.tickCount % 20 == 0 && !ServerCutsceneTracker.isActive(farmer.getUUID())) {
            giveSword(farmer);
        }
    }
}
