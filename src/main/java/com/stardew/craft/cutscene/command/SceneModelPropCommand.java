package com.stardew.craft.cutscene.command;

import com.google.gson.JsonElement;
import com.mojang.math.Axis;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

/** A standalone baked scene prop, anchored at the centre of its footprint. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public record SceneModelPropCommand(List<ModelResourceLocation> models, int frameTicks, Vec3 feet, float yaw, float scale, String id, int tint) implements EventCommand {
    private static final List<SceneModelPropCommand> ACTIVE = new ArrayList<>();

    public SceneModelPropCommand {
        models = List.copyOf(models);
        if (models.isEmpty() || frameTicks < 1) {
            throw new IllegalArgumentException("A scene prop needs a model and a positive frame duration");
        }
    }

    public SceneModelPropCommand(List<ModelResourceLocation> models, int frameTicks, Vec3 feet, float yaw, float scale) {
        this(models, frameTicks, feet, yaw, scale, null, 0xffffff);
    }

    public SceneModelPropCommand(ModelResourceLocation model, Vec3 feet, float yaw, float scale) {
        this(List.of(model), 1, feet, yaw, scale, null, 0xffffff);
    }

    public SceneModelPropCommand(String model, Vec3 feet, float yaw, float scale) {
        this(new ModelResourceLocation(new ResourceLocation(model), "standalone"), feet, yaw, scale);
    }

    static SceneModelPropCommand fromModel(JsonElement value, int frameTicks, Vec3 feet, float yaw, float scale, String id, int tint) {
        if (!value.isJsonArray()) {
            var model = new ModelResourceLocation(new ResourceLocation(value.getAsString()), "standalone");
            return new SceneModelPropCommand(List.of(model), 1, feet, yaw, scale, id, tint);
        }
        var frames = new ArrayList<ModelResourceLocation>();
        for (var frame : value.getAsJsonArray()) {
            frames.add(new ModelResourceLocation(new ResourceLocation(frame.getAsString()), "standalone"));
        }
        return new SceneModelPropCommand(frames, frameTicks, feet, yaw, scale, id, tint);
    }

    public ModelResourceLocation model() { return com.stardew.craft.port.PortJava.getFirst(models); }

    ModelResourceLocation modelAt(int tick) {
        if (models.size() == 1) return model();
        return models.get(Math.floorMod(tick / frameTicks, models.size()));
    }

    public record Remove(String id) implements EventCommand {
        @Override public void start(EventPlayer player) { ACTIVE.removeIf(prop -> id.equals(prop.id)); }
        @Override public void tick(EventPlayer player) {}
        @Override public boolean isComplete() { return true; }
    }

    @Override public void start(EventPlayer player) { ACTIVE.add(this); }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
    public static void clearAll() {
        ACTIVE.clear();
        com.stardew.craft.client.cutscene.StadiumSpectators.clear();
        ElliottRowboatCommand.clear();
        com.stardew.craft.client.festival.WinterStarParcel.clear();
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (ACTIVE.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var stack = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        var sheet = Sheets.cutoutBlockSheet();
        var camera = event.getCamera().getPosition();
        int tick = EventPlayer.get().presentationTick();
        for (var prop : ACTIVE) {
            var pos = prop.feet;
            // Some props have a centred model origin below the floor supporting the mesh.
            BlockPos lightPos = BlockPos.containing(pos);
            if (mc.level.getBlockState(lightPos).isSolidRender(mc.level, lightPos)) {
                lightPos = lightPos.above();
            }
            stack.pushPose();
            stack.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
            stack.mulPose(Axis.YP.rotationDegrees(prop.yaw));
            stack.scale(prop.scale, prop.scale, prop.scale);
            stack.translate(-.5, 0, -.5);
            mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(sheet), null,
                    mc.getModelManager().getModel(prop.modelAt(tick)),
                    (prop.tint >> 16 & 255) / 255f, (prop.tint >> 8 & 255) / 255f, (prop.tint & 255) / 255f,
                    LevelRenderer.getLightColor(mc.level, lightPos), OverlayTexture.NO_OVERLAY);
            stack.popPose();
        }
        buffers.endBatch(sheet);
    }
}
