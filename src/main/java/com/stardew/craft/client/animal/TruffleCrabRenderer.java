package com.stardew.craft.client.animal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.model.nativebb.BlockbenchAssets;
import com.stardew.craft.client.model.nativebb.BlockbenchFrame;
import com.stardew.craft.client.model.nativebb.BlockbenchPlayback;
import com.stardew.craft.entity.monster.RockCrabEntity;
import com.stardew.craft.model.ModelAnimation;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** The shell shares the loose truffle's fixed world orientation, scale, lighting and shadow. */
public final class TruffleCrabRenderer extends EntityRenderer<RockCrabEntity> {
    private static final ResourceLocation MODEL = asset("geo/entity/animal/truffle_crab.geo.json");
    private static final ResourceLocation CLIPS = asset("animations/entity/animal/truffle_crab.animation.json");
    private static final ResourceLocation TEXTURE = asset("textures/entity/animal/truffle_crab.png");
    private final WeakHashMap<RockCrabEntity, BlockbenchPlayback> playback = new WeakHashMap<>();

    public TruffleCrabRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .1F;
    }

    private static ResourceLocation asset(String path) {
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, path);
    }

    @Override public ResourceLocation getTextureLocation(RockCrabEntity crab) { return TEXTURE; }

    private static ModelAnimation motion(RockCrabEntity crab, float partial) {
        if (crab.deathTime > 0) return ModelAnimation.at("defeat", (crab.deathTime + partial) / 20.);
        if (!crab.shellGone()) {
            double hit = crab.shellHitTime(partial);
            return hit < .2 ? ModelAnimation.at("blocked", hit) : ModelAnimation.loop("disguise");
        }
        if (crab.hurtTime > 5) return ModelAnimation.at("hurt", (10 - crab.hurtTime + partial) / 20.);
        double exposed = crab.animationTime(partial);
        if (exposed < .35) return ModelAnimation.at("emerge", exposed);
        double movement = crab.moveTime(partial);
        if (movement < .1) return ModelAnimation.at(crab.moving() ? "start" : "stop", movement);
        return ModelAnimation.loop(crab.moving() ? "escape" : "alert");
    }

    @Override public void render(RockCrabEntity crab, float yaw, float partial, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        if (crab.isInvisible()) return;
        var model = BlockbenchAssets.get(MODEL, CLIPS);
        var clock = playback.compute(crab, (key, old) -> old != null && old.model() == model
                ? old : new BlockbenchPlayback(model));
        var frame = new BlockbenchFrame(model, clock.sample(motion(crab, partial), (crab.tickCount + partial) / 20., 2));
        var material = RenderType.entityCutoutNoCull(TEXTURE);
        stack.pushPose();
        stack.scale(1F / 16, 1F / 16, 1F / 16);
        frame.render(stack, buffers, new BlockbenchFrame.Material() {
            @Override public RenderType type(int bone) { return material; }
            @Override public int light(int bone) { return light; }
        }, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        stack.popPose();
        super.render(crab, yaw, partial, stack, buffers, light);
    }
}
