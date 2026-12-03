package com.stardew.craft.client.cutscene;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.gui.common.SdvItemGrabArt;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class SewerSpell implements EventCommand {
    private static final RenderType FIRE = RenderType.entityTranslucentEmissive(SdvItemGrabArt.CURSORS);
    private static final RenderType SEAL = RenderType.entityTranslucentEmissive(
            new ResourceLocation("stardewcraft", "textures/gui/overnight/animations.png"));
    private static SewerSpell active;
    private final boolean promise;
    private final Vec3[] positions;
    private final int[] rows;
    private int start;

    public SewerSpell(boolean promise) {
        this.promise = promise;
        positions = new Vec3[promise ? 40 : 2];
        rows = new int[positions.length];
    }

    @Override public void start(EventPlayer scene) {
        var left = scene.getActor("dwarf");
        var right = scene.getActor("krobus");
        if (left == null || right == null) return;
        start = scene.presentationTick();
        active = this;
        if (!promise) {
            positions[0] = left.position().add(0, .42, .27);
            positions[1] = right.position().add(0, .42, .27);
            return;
        }
        Vec3 center = left.position().lerp(right.position(), .5).add(0, 0, 2);
        var random = RandomSource.create();
        for (int i = 0; i < positions.length; i++) {
            positions[i] = center.add((random.nextDouble() - .5) * 9, .25 + random.nextDouble() * 1.6,
                    (random.nextDouble() - .5) * 9);
            rows[i] = 10 + random.nextInt(2);
        }
    }

    @Override public void tick(EventPlayer scene) {}
    @Override public boolean isComplete() { return true; }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        var spell = active;
        if (spell == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var scene = EventPlayer.get();
        float age = scene.presentationTick() - spell.start + event.getPartialTick();
        if (!scene.isRunning() || !"dwarf_sewer_truce".equals(scene.currentEvent().id()) || age < 0 || age >= (spell.promise ? 56 : 84)) {
            active = null;
            return;
        }
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        var layer = spell.promise ? SEAL : FIRE;
        for (int i = 0; i < spell.positions.length; i++) {
            int frame = spell.promise ? (int)Math.floor((age - i) / 2) : (int)age % 4;
            if (frame < 0 || frame >= 8) continue;
            var pos = spell.positions[i].subtract(event.getCamera().getPosition());
            PoseStack stack = event.getPoseStack();
            stack.pushPose();
            stack.translate(pos.x, pos.y, pos.z);
            stack.mulPose(PortCamera.cameraOrientation(Minecraft.getInstance().getEntityRenderDispatcher()));
            int u = spell.promise ? frame * 64 : 276 + frame * 12;
            int v = spell.promise ? spell.rows[i] * 64 : 1985;
            int w = spell.promise ? 64 : 12, h = spell.promise ? 64 : 11;
            var verts = buffers.getBuffer(layer);
            for (int k = 0; k < 4; k++) {
                int x = k >= 2 ? 1 : 0, y = k == 1 || k == 2 ? 1 : 0;
                PortVertex.of(verts).addVertex(stack.last(), (x - .5F) * (spell.promise ? 1 : .75F), (.5F - y) * (spell.promise ? 1 : .69F), 0)
                        .setColor(255,255,255,spell.promise ? 255 : Math.round(255 * (1 - age / 90)))
                        .setUv((u + x*w)/(spell.promise ? 640F : 704F),(v + y*h)/(spell.promise ? 3328F : 2256F))
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(stack.last(),0,0,1).endVertex();
            }
            stack.popPose();
        }
        buffers.endBatch(layer);
    }
}
