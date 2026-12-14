package com.stardew.craft.client.gingerisland;

import com.stardew.craft.client.render.CutsceneTextAboveHeadRenderer;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.ProfessorCave;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class ProfessorCaveBubble {
    private static ClientLevel scene;
    private static Component line;
    private static long end;
    // The rock of the viewer's island copy; the translation is zero outside the instance dimension.
    private static net.minecraft.core.BlockPos offset = net.minecraft.core.BlockPos.ZERO;

    public static void show(int index) {
        scene = Minecraft.getInstance().level;
        if (scene == null || index < 0 || index >= 8) return;
        var player = Minecraft.getInstance().player;
        offset = player == null ? net.minecraft.core.BlockPos.ZERO
                : com.stardew.craft.gingerisland.IslandInstanceSlots.translation(scene, player.blockPosition());
        line = Component.translatable("ginger.north.cave." + (index < 4 ? "help." : "tool.") + (index % 4));
        end = scene.getGameTime() + 40;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (scene == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (scene != mc.level || scene.getGameTime() >= end
                || !scene.getBlockState(ProfessorCave.ROCK.offset(offset)).is(GingerIslandBlocks.get("ginger_professor_boulder"))) {
            scene = null;
            return;
        }
        var camera = event.getCamera();
        var eye = camera.getPosition();
        var pose = event.getPoseStack();
        var buffer = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(156 + offset.getX() - eye.x, 64.25 + offset.getY() - eye.y, 1825.85 + offset.getZ() - eye.z);
        pose.mulPose(camera.rotation());
        pose.scale(.0125f, -.0125f, .0125f);
        CutsceneTextAboveHeadRenderer.renderBubble(pose, buffer, line, Math.min(1, (end - scene.getGameTime()) / 5f));
        pose.popPose();
        buffer.endBatch();
    }

    private ProfessorCaveBubble() {}
}
