package com.stardew.craft.client.cutscene;

import com.mojang.math.Axis;
import com.stardew.craft.client.npcnative.NativeNpcAssets;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Original tiled spectators share geometry and poses, without ticking a mob per seat. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class StadiumSpectators {
    private record Seat(String model, Vec3 feet, BlockPos light, AABB bounds, int phase) {}
    private record Rig(NativeNpcModel model, NativeNpcPose[] poses) {
        static Rig forAsset(String id) {
            var model = java.util.Objects.requireNonNull(NativeNpcAssets.model(id), id);
            var poses = new NativeNpcPose[4];
            for (int i = 0; i < poses.length; i++) poses[i] = new NativeNpcPose(model);
            return new Rig(model, poses);
        }
    }
    private static final List<Seat> SEATS = new ArrayList<>();
    private static final Map<String, Rig> RIGS = new HashMap<>();
    private static final NativeNpcPoseRenderer RENDERER = new NativeNpcPoseRenderer();

    private StadiumSpectators() {}

    public static void add(String model, Vec3 feet, boolean synchronizedAnimation) {
        RIGS.computeIfAbsent(model, Rig::forAsset);
        var light = BlockPos.containing(feet).above();
        int phase = synchronizedAnimation ? 0 : Math.floorMod(light.hashCode(), 4);
        SEATS.add(new Seat(model, feet, light, new AABB(feet.x - .55, feet.y, feet.z - .55,
                feet.x + .55, feet.y + 2.2, feet.z + .55), phase));
    }

    public static void clear() {
        SEATS.clear();
        RIGS.clear();
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || SEATS.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var buffers = mc.renderBuffers().bufferSource();
        var camera = event.getCamera().getPosition();
        var stack = event.getPoseStack();
        double seconds = (EventPlayer.get().presentationTick() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) / 20.0;
        for (var entry : RIGS.entrySet()) {
            var rig = entry.getValue();
            if (rig.model != NativeNpcAssets.model(entry.getKey())) {
                rig = Rig.forAsset(entry.getKey());
                entry.setValue(rig);
            }
            for (int i = 0; i < rig.poses.length; i++) {
                rig.poses[i].reset();
                rig.poses[i].apply("stadium_watch", seconds + i * .6);
            }
        }
        for (var seat : SEATS) {
            var rig = RIGS.get(seat.model);
            if (rig == null || !event.getFrustum().isVisible(seat.bounds)) continue;
            stack.pushPose();
            stack.translate(seat.feet.x - camera.x, seat.feet.y - camera.y, seat.feet.z - camera.z);
            stack.mulPose(Axis.YP.rotationDegrees(180));
            stack.scale(1 / 16f, 1 / 16f, 1 / 16f);
            RENDERER.renderGeometry(stack, buffers, LevelRenderer.getLightColor(mc.level, seat.light),
                    rig.model, rig.poses[seat.phase]);
            stack.popPose();
        }
    }
}
