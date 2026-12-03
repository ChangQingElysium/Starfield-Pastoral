package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.greenhouse.GreenhouseRepair;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** Both front window bays are absent on the ruins and receive the same glazing as the finished prefab. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class GreenhouseRepairArt {
    private static final int[] BAYS = {2, 11};
    private static final int[] COLORS = {0x7dbd4a, 0xf4cd54, 0xeb94ad, 0x63b4dc};

    private GreenhouseRepairArt() {}

    private static String sceneId() {
        var event = EventPlayer.get().currentEvent();
        return event == null ? "" : event.id();
    }

    private static float ease(float tick, int start, int end) {
        float t = Mth.clamp((tick - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static Vec3 panel(Vec3 anchor, int bay, float time, boolean joja) {
        float upright = ease(time, 19, 64);
        float up = ease(time, 54, 104);
        float fit = ease(time, 96, 124);
        return anchor.add(bay, 1.25 + upright * .51 + up * 1.24,
                (joja ? 14.4 : 14.1) - 1.4 * upright - (joja ? 2 : 1.7) * fit);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        String id = sceneId();
        if (!GreenhouseRepair.isScene(id)) return;
        var mc = Minecraft.getInstance();
        var anchor = CutsceneAnchorRegistry.get(GreenhouseRepair.ANCHOR);
        if (anchor == null || mc.level == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        boolean joja = GreenhouseRepair.JOJA.equals(id);
        float tick = EventPlayer.get().presentationTick() + event.getPartialTick();
        var camera = event.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        for (int i = 0; i < BAYS.length; i++) {
            int bay = BAYS[i];
            float time = tick - i * 7;
            Vec3 center = panel(anchor, bay, time, joja);
            BlockPos glassCell = BlockPos.containing(anchor.add(bay, 3, 11));
            if (!mc.level.getBlockState(glassCell).is(Blocks.LIGHT_BLUE_STAINED_GLASS)) {
                pose.pushPose();
                pose.translate(center.x, center.y, center.z);
                pose.mulPose(Axis.XP.rotationDegrees(68 * (1 - ease(time, 17, 64))));
                drawPanel(pose, buffers);
                pose.popPose();
            }
            if (joja) {
                float lift = .77F * (1 - ease(time, 92, 119));
                float work = Math.max(0, Math.min(1.13F, (time - 117) / 20));
                double onPlatform = ease(time, 63, 105);
                double steppingDown = ease(time, 152, 180);
                Vec3 station = anchor.add(bay + 1.5, 1 + onPlatform - steppingDown,
                        14.9 - 2.47 * ease(time, 17, 104) + 1.3 * steppingDown);
                MountainWorksite.drawGreenhouseWorker(pose, buffers, station,
                        lift > 0 ? time / 20 : work, lift,
                        Math.sin(ease(time, 17, 104) * Math.PI));
                MountainWorksite.drawStone(pose, buffers, Blocks.SCAFFOLDING.defaultBlockState(),
                        anchor.x + bay + 1.5, anchor.y + 1, anchor.z + 12.43, 0, 1, 1, 1);
                for (double x : new double[]{.34, 1.66}) {
                    MountainWorksite.drawStone(pose, buffers, Blocks.STRIPPED_OAK_WOOD.defaultBlockState(),
                            anchor.x + bay + x, anchor.y + 1, anchor.z + 15.7, 0, .17F, .43F, 1.35F);
                }
            }
        }
        if (joja) MountainWorksite.drawStone(pose, buffers, Blocks.LANTERN.defaultBlockState(),
                anchor.x + 6, anchor.y + 1, anchor.z + 14.8, 0, 1, 1, 1);
        pose.popPose();
        buffers.endBatch(RenderType.translucent());
    }

    private static void drawPanel(PoseStack pose, MultiBufferSource buffers) {
        var renderer = Minecraft.getInstance().getBlockRenderer();
        var glass = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
        var consumer = buffers.getBuffer(RenderType.translucent());
        pose.pushPose();
        pose.translate(0, 0, .38);
        pose.scale(2, 3, .24F);
        renderer.getModelRenderer().renderModel(pose.last(), consumer, glass, renderer.getBlockModel(glass),
                1, 1, 1, LightTexture.pack(9, 15), OverlayTexture.NO_OVERLAY);
        pose.popPose();
        var wood = Blocks.STRIPPED_OAK_WOOD.defaultBlockState();
        for (double x : new double[]{0, 2})
            MountainWorksite.drawStone(pose, buffers, wood, x, 0, .5, 0, .13F, 3, .23F);
        for (double y : new double[]{0, 1.5, 2.89})
            MountainWorksite.drawStone(pose, buffers, wood, 1, y, .5, 0, 2.08F, .11F, .23F);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        String id = sceneId();
        if (!GreenhouseRepair.isScene(id)) return;
        var anchor = CutsceneAnchorRegistry.get(GreenhouseRepair.ANCHOR);
        var level = Minecraft.getInstance().level;
        if (anchor == null || level == null || level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        int tick = EventPlayer.get().presentationTick();
        for (int i = 0; i < BAYS.length; i++) {
            int bay = BAYS[i];
            int time = tick - i * 7;
            Vec3 fixed = anchor.add(bay + 1, 3, 11.7);
            if (GreenhouseRepair.JUNIMO.equals(id)) {
                for (int j = 0; j < 2; j++) {
                    double dx = j == 0 ? -.37 : 2.36;
                    MinecartRepairArt.moveHelper("gh_helper_" + i + "_" + j, COLORS[i * 2 + j],
                            anchor.add(bay + dx, 1, 16.1), anchor.add(bay + dx, 1, 12.5),
                            tick, i * 7 + j * 5, fixed);
                }
                if (time > 19 && time < 133 && time % 4 == 0) {
                    Vec3 part = panel(anchor, bay, time, false);
                    level.addParticle(ParticleTypes.END_ROD, part.x + level.random.nextDouble() * 2,
                            part.y + level.random.nextDouble() * 2.8, part.z + .67, 0, .026, 0);
                }
                if (time == 43 || time == 124) MountainWorksite.sound(ModSounds.JUNIMO_MEEP1.get(), fixed, .65F);
            } else if (time == 129) {
                MountainWorksite.sound(ModSounds.HAMMER.get(), fixed, .73F);
            }
        }
        if (tick == GreenhouseRepair.INSTALL_TICK)
            MountainWorksite.sound(ModSounds.WOODY_HIT.get(), anchor.add(7, 4, 11), .65F);
    }
}
