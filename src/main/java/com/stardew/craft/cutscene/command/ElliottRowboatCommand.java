package com.stardew.craft.cutscene.command;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import com.stardew.craft.cutscene.runtime.EventScreenFade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public record ElliottRowboatCommand(String action, Vec3 position) implements EventCommand {
    private static final ModelResourceLocation HULL = part("hull");
    private static final ModelResourceLocation PORT = part("oar_port");
    private static final ModelResourceLocation STARBOARD = part("oar_starboard");
    private static Vec3 boat;
    private static boolean atSea, rowing, trembling;

    private static ModelResourceLocation part(String name) {
        return new ModelResourceLocation(new ResourceLocation("stardewcraft", "event/elliott/rowboat_" + name), "standalone");
    }

    @Override public void start(EventPlayer scene) {
        Mob elliott = scene.getActor("elliott");
        Mob farmer = scene.getActor("fake_player");
        switch (action) {
            case "moor" -> { clear(); boat = position; }
            case "row" -> {
                boat = position;
                atSea = rowing = true;
                seat(elliott, 0, 14.5 / 16, 180);
                seat(farmer, 0, -3.5 / 16, 0);
                if (farmer instanceof EventPlayerActorEntity actor) actor.sitInDiningChair();
                pose(scene, "boat_row", true);
            }
            case "hold" -> { rowing = false; pose(scene, "boat_hold", false); }
            case "kiss" -> {
                EventScreenFade.flashWhite(5);
                seat(elliott, .31, -3.5 / 16, 90);
                seat(farmer, -.31, -3.5 / 16, -90);
                pose(scene, "boat_kiss", false);
                var level = Minecraft.getInstance().level;
                if (level != null && boat != null) level.addParticle(net.minecraft.core.particles.ParticleTypes.HEART,
                        boat.x, boat.y + 1.65, boat.z - 3.5 / 16, 0, 0, 0);
            }
            case "tremble" -> trembling = true;
            case "settle" -> trembling = false;
            case "recoil" -> {
                seat(elliott, .44, -3.5 / 16, 90);
                seat(farmer, -.38, -3.5 / 16, -90);
                pose(scene, "boat_recoil", false);
            }
            case "clear" -> clear();
        }
    }

    private static void pose(EventPlayer scene, String name, boolean loop) {
        new AnimateCommand("elliott", name, loop).start(scene);
    }

    private static void seat(Mob actor, double dx, double dz, float yaw) {
        if (actor == null || boat == null) return;
        actor.moveTo(boat.x + dx, boat.y, boat.z + dz, yaw, 0);
        actor.xo = actor.getX(); actor.yo = actor.getY(); actor.zo = actor.getZ();
        actor.setYHeadRot(yaw); actor.setYBodyRot(yaw);
        actor.yRotO = actor.yBodyRotO = actor.yHeadRotO = yaw;
    }

    @Override public void tick(EventPlayer scene) {}
    @Override public boolean isComplete() { return true; }
    public static void clear() { boat = null; atSea = rowing = trembling = false; }
    public static boolean trembling(EventPlayerActorEntity actor) {
        return trembling && EventPlayer.get().getActor("fake_player") == actor;
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (boat == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var stack = event.getPoseStack();
        var camera = event.getCamera().getPosition();
        int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(boat.add(0, 1, 0)));
        stack.pushPose();
        stack.translate(boat.x - camera.x, boat.y - camera.y, boat.z - camera.z);
        draw(stack, HULL, light);
        if (atSea) {
            var scene = EventPlayer.get();
            float partial = event.getPartialTick();
            double phase = rowing && scene.getActor("elliott") instanceof EventActorEntity actor
                    ? (scene.presentationTick() - actor.presentationStart + partial) * Math.PI / 25 : 0;
            for (int side = -1; side <= 1; side += 2) {
                stack.pushPose();
                stack.translate(side * 14 / 16.0, 12 / 16.0, 13 / 16.0);
                stack.mulPose(Axis.YP.rotationDegrees((float) (-side * (15 + 15 * Math.sin(phase)))));
                stack.mulPose(Axis.ZP.rotationDegrees((float) (-side * (12 + 8 * Math.cos(phase)))));
                draw(stack, side > 0 ? STARBOARD : PORT, light);
                stack.popPose();
            }
        }
        var buffers = mc.renderBuffers().bufferSource();
        buffers.endBatch(Sheets.cutoutBlockSheet());
        // Like a vanilla boat, write cabin depth before the translucent water pass.
        // The bow and stern narrow independently of the straight span between the benches.
        var mask = buffers.getBuffer(RenderType.waterMask());
        var matrix = stack.last().pose();
        maskStrip(mask, matrix, -24, .75f, -10, 11.5f);
        maskStrip(mask, matrix, -10, 11.5f, 16, 11.5f);
        maskStrip(mask, matrix, 16, 11.5f, 25, 4);
        buffers.endBatch(RenderType.waterMask());
        stack.popPose();
    }

    private static void maskStrip(com.mojang.blaze3d.vertex.VertexConsumer vertices, org.joml.Matrix4f matrix,
                                  int start, float startWidth, int end, float endWidth) {
        float surface = 6 / 16f;
        PortVertex.of(vertices).addVertex(matrix, -startWidth / 16, surface, start / 16f).endVertex();
        PortVertex.of(vertices).addVertex(matrix, -endWidth / 16, surface, end / 16f).endVertex();
        PortVertex.of(vertices).addVertex(matrix, endWidth / 16, surface, end / 16f).endVertex();
        PortVertex.of(vertices).addVertex(matrix, startWidth / 16, surface, start / 16f).endVertex();
    }

    private static void draw(PoseStack stack, ModelResourceLocation model, int light) {
        var mc = Minecraft.getInstance();
        stack.pushPose();
        stack.scale(2, 2, 2);
        stack.translate(-.5, 0, -.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(),
                mc.renderBuffers().bufferSource().getBuffer(Sheets.cutoutBlockSheet()), null,
                mc.getModelManager().getModel(model), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
