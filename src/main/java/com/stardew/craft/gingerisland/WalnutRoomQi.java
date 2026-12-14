package com.stardew.craft.gingerisland;

import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** The island copy of Mister Qi faces the monitors independently of his casino counterpart. */
@EventBusSubscriber(modid = "stardewcraft")
public final class WalnutRoomQi extends EventActorEntity {
    public static final String INTRO = "ginger_qi_walnut_room_intro";
    private static final BlockPos STAND = new BlockPos(83, 53, 1865);

    public WalnutRoomQi(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        setNpcId("mister_qi");
    }

    private static boolean inRoom(ServerPlayer player) {
        return QiWalnutRoom.inRoom(player.level(), player.blockPosition());
    }

    @SubscribeEvent
    public static void visit(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !QiWalnutRoom.island(level)
                || level.getGameTime() % 5 != 0) return;
        if (level.dimension() == ModDimensions.STARDEW_VALLEY) {
            visit(level, BlockPos.ZERO, level.players().stream().filter(WalnutRoomQi::inRoom).toList());
            return;
        }
        // Island instances: one Qi per visited copy of the room, placed with that site's offset.
        var sites = new java.util.LinkedHashMap<BlockPos, java.util.List<ServerPlayer>>();
        for (var player : level.players()) if (inRoom(player))
            sites.computeIfAbsent(IslandInstanceSlots.translation(level, player.blockPosition()), k -> new java.util.ArrayList<>()).add(player);
        sites.forEach((offset, visitors) -> visit(level, offset, visitors));
    }

    private static void visit(ServerLevel level, BlockPos offset, java.util.List<ServerPlayer> visitors) {
        var STAND = WalnutRoomQi.STAND.offset(offset);
        if (!level.isPositionEntityTicking(STAND)) return;
        if (visitors.isEmpty() || QiWalnutRoom.closedReason(level, STAND) != null) return;
        var residents = level.getEntitiesOfClass(WalnutRoomQi.class, new AABB(STAND).inflate(2));
        if (residents.isEmpty()) {
            var qi = ModEntities.WALNUT_ROOM_QI.get().create(level);
            if (qi == null) return;
            qi.moveTo(STAND.getX() + .5, STAND.getY(), STAND.getZ() + .5, 180, 0);
            qi.setYBodyRot(180);
            qi.setYHeadRot(180);
            if (!level.noCollision(qi) || !level.addFreshEntity(qi)) return;
        }
        for (var visitor : visitors) {
            if (visitor.isAlive() && !visitor.isSpectator() && visitor.getZ() - offset.getZ() < QiWalnutRoom.INSIDE_DOOR.getZ()
                    && !EventSeenData.get(level).hasSeen(visitor.getUUID(), INTRO)
                    && ServerCutsceneTracker.canStartEvent(visitor, INTRO)) {
                // The intro is anchored at ginger_island_origin, the offset of this copy of the room.
                PacketDistributor.sendToPlayer(visitor, new com.stardew.craft.cutscene.network.CutsceneAnchorPayload(
                        "ginger_island_origin", offset.getX(), offset.getY(), offset.getZ()));
                ServerCutsceneTracker.startEvent(visitor, INTRO);
            }
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer visitor && inRoom(visitor)
                && EventSeenData.get(visitor.serverLevel()).hasSeen(visitor.getUUID(), INTRO)
                && QiWalnutRoom.closedReason(visitor.serverLevel(), visitor.blockPosition()) == null) {
            int weekday = Math.floorMod(StardewTimeManager.get().getCurrentDay() - 1, 7);
            PacketDistributor.sendToPlayer(visitor, new OpenNpcDialogueScreenPayload("mister_qi",
                    "stardewcraft.qi.walnut_room.day." + weekday, 0));
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
