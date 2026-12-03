package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventCameraController;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** Event 13 temporarily returns movement and interaction to the farmer, first for the sand tile, then for Haley. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class HaleyBraceletSearch implements EventCommand {
    private static final ModelResourceLocation MODEL = new ModelResourceLocation(
            new ResourceLocation(StardewCraft.MODID, "event/haley/lost_bracelet"), "standalone");
    private static HaleyBraceletSearch active;
    private final Vec3 location;
    private Mob haley;
    private boolean found;
    private boolean delivered;

    public HaleyBraceletSearch(Vec3 location) {
        this.location = location;
    }

    @Override public void start(EventPlayer scene) {
        haley = scene.getActor("haley");
        if (haley == null) throw new IllegalStateException("Missing Haley for bracelet search");
        found = false;
        delivered = false;
        active = this;
        EventCameraController.release();
        scene.setPlayerFrozen(false);
    }

    @Override public void tick(EventPlayer scene) {}
    @Override public boolean isComplete() { return delivered; }

    public static void clear() { active = null; }

    @SubscribeEvent public static void use(InputEvent.InteractionKeyMappingTriggered event) {
        var search = active;
        if (search == null || !event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null) return;
        var target = search.found ? search.haley.getBoundingBox().inflate(.12) :
                new AABB(BlockPos.containing(search.location)).setMaxY(search.location.y+.36);
        var eye = mc.player.getEyePosition();
        var end = eye.add(mc.player.getLookAngle().scale(mc.player.getBlockReach()));
        var hit = target.clip(eye,end);
        if (hit.isEmpty()) return;
        var obstruction = mc.level.clip(new ClipContext(eye, hit.get(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, mc.player));
        if (obstruction.getType() != HitResult.Type.MISS && eye.distanceToSqr(obstruction.getLocation())+.001 <
                eye.distanceToSqr(hit.get())) return;
        event.setCanceled(true);
        event.setSwingHand(true);
        if (!search.found) {
            search.found = true;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.COIN.get(),1));
        } else {
            search.delivered = true;
            EventPlayer.get().setPlayerFrozen(true);
            active = null;
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        var search = active;
        if (search == null || search.found || event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        var stack = event.getPoseStack();
        var at = search.location.subtract(event.getCamera().getPosition());
        var buffers = mc.renderBuffers().bufferSource();
        int light = LevelRenderer.getLightColor(search.haley.level(), BlockPos.containing(search.location));
        stack.pushPose();
        stack.translate(at.x,at.y,at.z);
        stack.mulPose(Axis.YP.rotationDegrees(-26));
        draw(stack,.45f,mc,buffers,light);
        stack.popPose();
        buffers.endBatch(Sheets.cutoutBlockSheet());
    }

    public static void wearOnWrist(com.stardew.craft.client.npcnative.NativeNpcPose pose, float yaw, float ground,
                                   PoseStack stack, net.minecraft.client.renderer.MultiBufferSource buffers, int light) {
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180-yaw));
        var wrist = pose.boneMatrix("forearm_left").transformPosition(new org.joml.Vector3f(5.5f,13.5f,0));
        stack.translate(wrist.x/16,(wrist.y+ground)/16,wrist.z/16);
        var orientation=pose.boneMatrix("forearm_left").getUnnormalizedRotation(new org.joml.Quaternionf());
        stack.mulPose(orientation);
        draw(stack,.26f,Minecraft.getInstance(),buffers,light);
        stack.popPose();
    }

    private static void draw(PoseStack stack, float scale, Minecraft mc,
                             net.minecraft.client.renderer.MultiBufferSource buffers, int light) {
        stack.scale(scale,scale,scale);
        stack.translate(-.5,0,-.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(),buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null,mc.getModelManager().getModel(MODEL),1,1,1,light,OverlayTexture.NO_OVERLAY);
    }
}
