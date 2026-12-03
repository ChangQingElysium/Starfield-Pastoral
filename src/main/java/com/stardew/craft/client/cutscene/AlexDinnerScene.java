package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

/** Both plates have one owner at a time, first Emily's palms and then the tabletop. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class AlexDinnerScene {
    public enum Phase { CARRY, SERVE, DOG }
    private static UUID diner;
    private static Phase phase;
    private static final ModelResourceLocation SALAD = model("block/cooking/salad");
    private static final ModelResourceLocation STEAK = model("event/alex/steak_dinner");
    private static ModelResourceLocation model(String path) {
        return new ModelResourceLocation(new ResourceLocation(StardewCraft.MODID, path), "standalone");
    }

    public record Cue(Phase next) implements EventCommand {
        @Override public void start(EventPlayer story) {
            var alex = story.getActor("alex");
            diner = alex == null ? null : alex.getUUID();
            phase = next;
        }
        @Override public void tick(EventPlayer story) {}
        @Override public boolean isComplete() { return true; }
    }

    private static boolean active() {
        var story = EventPlayer.get();
        if (diner == null || !story.isRunning()) return false;
        var alex = story.getActor("alex");
        return alex != null && diner.equals(alex.getUUID());
    }

    public static boolean dogAtWindow() { return phase == Phase.DOG && active(); }

    public static boolean carrying(EventActorEntity emily) {
        return phase == Phase.CARRY && active() && emily == EventPlayer.get().getActor("emily");
    }

    public static void hold(NativeNpcPose pose) {
        pose.addRotation("arm_left", 24, 0, 9);
        pose.addRotation("arm_right", 24, 0, -9);
        pose.addRotation("forearm_left", 53, 0, 0);
        pose.addRotation("forearm_right", 56, 0, 0);
    }
    public static void platesInHands(NativeNpcPose pose, float yaw, float offsetY, PoseStack stack,
                                    MultiBufferSource buffers, int light) {
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        for (boolean left : new boolean[]{true, false}) {
            var hand = new Vector3f(left ? 5.6f : -5.6f, 12.55f, -.7f);
            pose.boneMatrix(left ? "forearm_left" : "forearm_right").transformPosition(hand);
            draw(left ? SALAD : STEAK, stack, buffers, light,
                    (hand.x + (left ? 1.45 : -1.45)) / 16, (offsetY + hand.y + .8) / 16, (hand.z - 1.15) / 16);
        }
        stack.popPose();
    }
    @SubscribeEvent public static void tabletop(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || phase == Phase.CARRY || !active()) return;
        var mc = Minecraft.getInstance();
        var buffers = mc.renderBuffers().bufferSource();
        var stack = event.getPoseStack();
        Vec3 camera = event.getCamera().getPosition();
        stack.pushPose();
        stack.translate(-camera.x, -camera.y, -camera.z);
        int light = LevelRenderer.getLightColor(mc.level, new BlockPos(22, 37, 0));
        draw(SALAD, stack, buffers, light, 21.45, 37.002, .46);
        draw(STEAK, stack, buffers, light, 22.55, 37.002, .46);
        stack.popPose();
        buffers.endBatch(Sheets.cutoutBlockSheet());
    }
    private static void draw(ModelResourceLocation id, PoseStack stack, MultiBufferSource buffers,
                             int light, double x, double y, double z) {
        var mc = Minecraft.getInstance();
        stack.pushPose();
        stack.translate(x, y, z);
        stack.scale(.69f, .69f, .69f);
        stack.translate(-.5, 0, -.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(id), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
    @EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) {
            event.register(SALAD);
            event.register(STEAK);
        }
    }
}
