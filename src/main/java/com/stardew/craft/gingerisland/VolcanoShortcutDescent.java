package com.stardew.craft.gingerisland;

import com.stardew.craft.network.payload.DesertBusFadePayload;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.warp.ModTeleport;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** VolcanoDungeon.UseVolcanoShortcut queues fallDown at 200 ms and clubSmash at 900 ms. */
@EventBusSubscriber(modid = "stardewcraft")
public final class VolcanoShortcutDescent {
    private static final BlockPos LANDING = new BlockPos(190, 62, 1791);
    private static final int FALL = 4, WARP = 10, IMPACT = 18;
    private record Jump(ServerLevel level, Vec3 takeoff, BlockPos landing, int start) {}
    private static final Map<ServerPlayer, Jump> jumps = new WeakHashMap<>();

    private VolcanoShortcutDescent() {}

    static boolean active(ServerPlayer player) { return jumps.containsKey(player); }

    static void start(ServerPlayer player) {
        if (active(player) || player.isPassenger()) return;
        var level = player.serverLevel();
        var destination = LANDING.offset(IslandInstanceSlots.translation(level,player.blockPosition()));
        level.getChunkAt(destination);
        if (landing(player, destination).isEmpty()) return;
        jumps.put(player, new Jump(level, player.position(), destination, player.tickCount));
        PacketDistributor.sendToPlayer(player, new WillyDockNetwork.ShortcutControls(true));
        player.setSprinting(false);
        player.setDeltaMovement(Vec3.ZERO);
        player.jumpFromGround();
        player.hurtMarked = true;
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var jump = jumps.get(player);
        if (jump == null) return;
        int age = player.tickCount - jump.start();
        var expected = age <= WARP ? jump.takeoff() : Vec3.atBottomCenterOf(jump.landing());
        if (jump.level() != player.serverLevel() || !player.isAlive() || player.isSpectator()
                || player.isPassenger() || expected.distanceToSqr(player.position()) > 16) {
            if (age > FALL && age <= WARP) fadeIn(player);
            finish(player);
            return;
        }
        if (age == FALL) {
            player.playNotifySound(ModSounds.FALL_DOWN.get(), SoundSource.PLAYERS, 1, 1);
            PacketDistributor.sendToPlayer(player, new DesertBusFadePayload((byte) 0, WARP - FALL));
        } else if (age == WARP) {
            // Someone else may have stepped onto the landing since confirmation.
            var feet = landing(player, jump.landing());
            if (feet.isEmpty()) {
                fadeIn(player);
                finish(player);
                return;
            }
            var at = feet.get();
            ModTeleport.to(player, player.serverLevel(), at.x, at.y, at.z, Direction.EAST.toYRot(), 0);
            player.fallDistance = 0;
            fadeIn(player);
            player.setDeltaMovement(Vec3.ZERO);
            player.hurtMarked = true;
        } else if (age >= IMPACT) {
            player.playNotifySound(ModSounds.CLUB_SMASH.get(), SoundSource.PLAYERS, 1, 1);
            finish(player);
        }
    }

    private static Optional<Vec3> landing(ServerPlayer player, BlockPos destination) {
        var level = player.serverLevel();
        return LeoTreehouseDoor.landing(level, destination, player).filter(at -> {
            var body = player.getDimensions(Pose.STANDING).makeBoundingBox(at);
            // Players can push each other but do not report a solid collision shape.
            return level.getEntitiesOfClass(Player.class, body,
                    other -> other != player && other.isAlive() && !other.isSpectator()).isEmpty();
        });
    }

    private static void fadeIn(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new DesertBusFadePayload((byte) 1, IMPACT - WARP));
    }

    private static void finish(ServerPlayer player) {
        jumps.remove(player);
        PacketDistributor.sendToPlayer(player, new WillyDockNetwork.ShortcutControls(false));
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) jumps.remove(player);
    }
}
