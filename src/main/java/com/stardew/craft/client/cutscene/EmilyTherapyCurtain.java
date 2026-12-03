package com.stardew.craft.client.cutscene;

import com.google.gson.JsonParser;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class EmilyTherapyCurtain {
    private static final ResourceLocation MODEL = new ResourceLocation(
            StardewCraft.MODID, "event/emily_therapy/curtain_closed");
    private static final Vec3 ORIGIN = new Vec3(54.65, 50 + 15 / 16.0, 22.45);
    private static final int TRAVEL_TICKS = 7;
    private record Part(boolean cloth, boolean tab, boolean left, float centerX, List<BakedQuad> quads) {}
    private static List<Part> parts = List.of();
    private static int started;
    private static double from, target;

    private EmilyTherapyCurtain() {}

    public static void setOpen(boolean open, boolean initial) {
        int now = EventPlayer.get().presentationTick();
        from = initial ? (open ? 1 : 0) : openness(now);
        started = now;
        target = open ? 1 : 0;
    }

    private static double openness(double tick) {
        return Mth.lerp(Mth.smoothstep(com.stardew.craft.port.PortJava.clamp((tick-started)/TRAVEL_TICKS,0,1)), from, target);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        var player = EventPlayer.get();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || !player.isRunning()
                || !"emily_eight_hearts_clothing_therapy".equals(player.currentEvent().id())) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        double amount = openness(player.presentationTick()+event.getPartialTick());
        var pose = event.getPoseStack();
        var offset = ORIGIN.subtract(event.getCamera().getPosition());
        var buffers = mc.renderBuffers().bufferSource();
        var consumer = buffers.getBuffer(Sheets.cutoutBlockSheet());
        int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(ORIGIN).above());
        pose.pushPose();
        pose.translate(offset.x, offset.y, offset.z);
        // Each eleven-pixel drop gathers to two pixels at its outside post.
        float width = (float)(1 - amount * 9 / 11);
        for (var part : parts) {
            pose.pushPose();
            double edge = part.left ? -3 : 19;
            if (part.cloth) {
                double z = part.left ? 7.5 : 8.5;
                pose.translate(edge/16, 0, (z + amount*(7.5-z))/16);
                pose.scale(width, 1, (float)(1+2*amount));
                pose.translate(-edge/16, 0, -z/16);
            } else if (part.tab) {
                // The loops slide along the rail without changing their own width.
                pose.translate((1-width)*(edge-part.centerX)/16, 0, 0);
            }
            for (var quad : part.quads) {
                float shade = mc.level.getShade(quad.getDirection(),quad.isShade());
                PortVertex.putBulkData(consumer, pose.last(),quad,shade,shade,shade,1,light,OverlayTexture.NO_OVERLAY);
            }
            pose.popPose();
        }
        pose.popPose();
        buffers.endBatch(Sheets.cutoutBlockSheet());
    }

    @EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Models {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) {
            event.register(new ModelResourceLocation(MODEL, "standalone"));
        }

        @SubscribeEvent public static void bake(ModelEvent.ModifyBakingResult event) {
            var path = MODEL.withPath(p -> "models/" + p + ".json");
            try (var reader = Minecraft.getInstance().getResourceManager().getResourceOrThrow(path).openAsReader()) {
                var json = JsonParser.parseReader(reader).getAsJsonObject();
                var model = BlockModel.fromStream(new StringReader(json.toString()));
                var names = json.getAsJsonArray("elements");
                var result = new ArrayList<Part>();
                for (int i = 0; i < model.getElements().size(); i++) {
                    var element = model.getElements().get(i);
                    String name = names.get(i).getAsJsonObject().get("name").getAsString();
                    var quads = new ArrayList<BakedQuad>();
                    for (var entry : element.faces.entrySet()) {
                        var face = entry.getValue();
                        var sprite = model.getMaterial(face.texture).sprite();
                        quads.add(BlockModel.bakeFace(element,face,sprite,entry.getKey(),BlockModelRotation.X0_Y0,MODEL));
                    }
                    float x = (element.from.x + element.to.x) * .5F;
                    result.add(new Part(name.endsWith(" drop"),name.startsWith("tab "),x < 8,x,List.copyOf(quads)));
                }
                parts = List.copyOf(result);
            } catch (IOException ex) {
                throw new IllegalStateException("Cannot load clothing therapy curtain",ex);
            }
        }
    }
}
