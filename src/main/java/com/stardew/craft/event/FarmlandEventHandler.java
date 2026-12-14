package com.stardew.craft.event;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.enchantment.StardewEnchantments;
import com.stardew.craft.greenhouse.GreenhouseManager;
import com.stardew.craft.interior.PlayerInteriorAllocator;
import com.stardew.craft.manager.FertilizerManager;
import com.stardew.craft.network.payload.HudHintPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.SkillType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public class FarmlandEventHandler {

    /** HoeDirt.performToolAction: picking an empty bed removes cultivation and its fertilizer. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onGreenhousePickaxe(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START
                || event.getUseBlock() == net.minecraftforge.eventbus.api.Event.Result.DENY || event.getUseItem() == net.minecraftforge.eventbus.api.Event.Result.DENY
                || !player.isAlive() || player.isSpectator() || !player.mayBuild()) return;
        var level = player.serverLevel();
        var pos = event.getPos();
        var tool = player.getMainHandItem();
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !tool.canPerformAction(ToolActions.PICKAXE_DIG)
                || !PlayerInteriorAllocator.isGreenhouseBedSurface(pos) || !PortEntities.canInteractWithBlock(player, pos, 0)
                || !GreenhouseManager.isInGreenhouseInterior(level, pos)) return;
        var soil = level.getBlockState(pos);
        if (!soil.is(ModBlocks.FARMLAND.get()) || !level.isEmptyBlock(pos.above())) return;

        // Keep the protected bed intact. Only the same soil transition as hoeing, in reverse, is allowed.
        event.setCanceled(true);
        if (!level.mayInteract(player, pos) || !FarmAreaProtectionEvents.canModifyGreenhouseAt(player, level, pos)) return;
        float cost = player.isCreative() || StardewEnchantments.has(tool, StardewEnchantments.EFFICIENT)
                ? 0 : Math.max(0, 2 - 0.1F * PlayerStardewDataAPI.getSkillLevel(player, SkillType.MINING));
        if (!PlayerStardewDataAPI.canConsumeEnergy(player, cost)) {
            HudHintPayload.send(player, "stardewcraft.message.player.exhausted");
            return;
        }
        var dirt = ModBlocks.DIRT.get().defaultBlockState();
        if (!level.setBlockAndUpdate(pos, dirt)) return;
        FertilizerManager.get(level).removeFertilizer(level, pos);
        if (cost > 0) PlayerStardewDataAPI.consumeEnergy(player, cost);
        Block.pushEntitiesUp(soil, dirt, level, pos);
        level.levelEvent(2001, pos, Block.getId(soil));
    }

    /**
     * 防止星露谷维度的耕地被踩坏
     */
    @SubscribeEvent
    public static void onFarmlandTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        
        // 检查维度是否为星露谷
        if (event.getLevel() instanceof net.minecraft.world.level.Level level 
                && level.dimension() == ModDimensions.STARDEW_VALLEY) {
            event.setCanceled(true);
        }
    }

}
