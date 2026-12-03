package com.stardew.craft.block.decor;

import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmhouseBedLocations;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.farm.FarmhouseUpgrades;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.BlockEvent;

/** Furniture 2076 shares the single bed artwork and has its own placement and sleep rules. */
@EventBusSubscriber(modid = "stardewcraft")
public final class ChildBedBlock extends BedDecorBlock {
    public ChildBedBlock(Properties properties) {
        super(properties, "stardewcraft:decor/common/bed_1", false);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (level instanceof ServerLevel server && state.getValue(PART) == Part.MAIN && !old.is(this))
            FarmhouseBedLocations.forChildren(server).placed(pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (level instanceof ServerLevel server && state.getValue(PART) == Part.MAIN && !next.is(this))
            FarmhouseBedLocations.forChildren(server).removed(pos);
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context.getPlayer() instanceof ServerPlayer player
                && !mayModify(player,context.getClickedPos(),true)) return null;
        return super.getStateForPlacement(context);
    }

    @SubscribeEvent
    public static void beforeBreak(BlockEvent.BreakEvent event) {
        if (!(event.getState().getBlock() instanceof ChildBedBlock bed) || !(event.getPlayer() instanceof ServerPlayer player)) return;
        var level = player.serverLevel();
        var pillow = bed.sleepAnchor(level,event.getPos(),event.getState());
        if (!mayModify(player,event.getPos(),false)) event.setCanceled(true);
        else if (!level.getEntitiesOfClass(com.stardew.craft.npc.runtime.CribInfant.class,
                new net.minecraft.world.phys.AABB(pillow).inflate(86,20,86), child -> child.reservesChildBed(pillow)).isEmpty()) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("stardewcraft.child_bed.in_use"),true);
            event.setCanceled(true);
        }
    }

    private static boolean mayModify(ServerPlayer player, BlockPos pos, boolean placing) {
        var level = player.serverLevel();
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !FarmhouseInterior.inhabited(level,pos)) return true;
        var farm = FarmhouseInterior.farmAt(level,pos);
        if (farm == null) return false;
        var home = com.stardew.craft.farm.SpouseResidence.interiorAt(level,farm,pos);
        if (home == null) return false;
        var owner = home.cabin() == null ? farm.getOwnerUUID() : BuildingWorldData.get(player.server).cabinResident(home.id());
        if (!player.getUUID().equals(owner)) {
            var couple = owner == null ? null : NpcFriendshipDataManager.get(level).farmers().between(owner,player.getUUID());
            if (couple == null || !couple.married()) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("stardewcraft.child_bed.other_home"),true);
                return false;
            }
        }
        int tier = home.cabin() == null ? FarmhouseUpgrades.get(player.server).tier(home.id()) : home.cabin().tier();
        if (placing && tier < 2) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("stardewcraft.child_bed.needs_upgrade"),true);
            return false;
        }
        return true;
    }
}
