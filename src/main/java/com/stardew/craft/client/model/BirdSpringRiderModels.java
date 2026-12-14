package com.stardew.craft.client.model;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.decor.BirdSpringRiderBlock.Finish;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ModelEvent;

/** Native Java cuboids; seasonal materials and runtime transforms remain independent. */
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BirdSpringRiderModels {
    private static final String[] SEASONS = {"spring", "summer", "fall", "winter"};
    private static volatile List<List<Part>> assemblies = List.of();
    private BirdSpringRiderModels() {}
    public record Part(double x, double y, double z, double flex, List<List<BakedQuad>> finishes) {
        public List<BakedQuad> quads(Finish finish) { return finishes.get(finish.ordinal()); }
    }
    public static List<Part> parts(int season) {
        return assemblies.isEmpty() ? List.of() : assemblies.get(season);
    }
    private static JsonObject description() {
        var id = new ResourceLocation(StardewCraft.MODID, "playground/bird_spring_rider.json");
        try (var reader = new InputStreamReader(Minecraft.getInstance().getResourceManager().getResourceOrThrow(id).open(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) { throw new IllegalStateException("Cannot load bird spring rider", e); }
    }
    private static ModelResourceLocation id(String season, String part) {
        return new ModelResourceLocation(new ResourceLocation(StardewCraft.MODID,
                "block/bird_spring_rider/" + season + "/" + part), "standalone");
    }
    private static String paintSuffix(Finish finish) {
        return finish == Finish.PURPLE ? "" : "_" + finish.name().toLowerCase(Locale.ROOT);
    }
    @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) {
        for (String season : SEASONS) for (var entry : description().getAsJsonArray("parts"))
            event.register(id(season, entry.getAsJsonObject().get("part").getAsString()));
        // PORT(1.20.1): ModifyBakingResult has no texture getter; each paint rides on a cube model.
        for (String atlas : new String[] {"bird_spring", "bird_winter"}) for (var finish : Finish.values())
            event.register(id("paint", atlas + paintSuffix(finish)));
    }
    @SubscribeEvent public static void bake(ModelEvent.ModifyBakingResult event) {
        var result = new ArrayList<List<Part>>();
        for (String season : SEASONS) {
            var parts = new ArrayList<Part>();
            List<TextureAtlasSprite> paints = new ArrayList<>();
            String atlas = season.equals("winter") ? "bird_winter" : "bird_spring";
            for (var finish : Finish.values()) {
                paints.add(Objects.requireNonNull(event.getModels().get(id("paint", atlas + paintSuffix(finish))))
                        .getParticleIcon());
            }
            for (var entry : description().getAsJsonArray("parts")) {
                var p = entry.getAsJsonObject(); var offset = p.getAsJsonArray("offset");
                var model = Objects.requireNonNull(event.getModels().get(id(season, p.get("part").getAsString())));
                var original = List.copyOf(model.getQuads(null, null, RandomSource.create(0)));
                var finishes = new ArrayList<List<BakedQuad>>();
                finishes.add(original);
                for (int i = 1; i < paints.size(); i++) {
                    var sprite = paints.get(i);
                    finishes.add(original.stream().map(quad -> paintedQuad(quad, sprite)).toList());
                }
                parts.add(new Part(offset.get(0).getAsDouble(), offset.get(1).getAsDouble(), offset.get(2).getAsDouble(),
                        p.get("flex").getAsDouble(), List.copyOf(finishes)));
            }
            result.add(List.copyOf(parts));
        }
        assemblies = List.copyOf(result);
    }

    private static BakedQuad paintedQuad(BakedQuad source, TextureAtlasSprite paint) {
        TextureAtlasSprite original = source.getSprite();
        int[] vertices = source.getVertices().clone();
        int stride = vertices.length / 4;
        for (int vertex = 0; vertex < 4; vertex++) {
            int uv = vertex * stride + 4;
            float u = original.getUOffset(Float.intBitsToFloat(vertices[uv]));
            float v = original.getVOffset(Float.intBitsToFloat(vertices[uv + 1]));
            vertices[uv] = Float.floatToRawIntBits(paint.getU(u));
            vertices[uv + 1] = Float.floatToRawIntBits(paint.getV(v));
        }
        return new BakedQuad(vertices, source.getTintIndex(), source.getDirection(), paint,
                source.isShade(), source.hasAmbientOcclusion());
    }
}
