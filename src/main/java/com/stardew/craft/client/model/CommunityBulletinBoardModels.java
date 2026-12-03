package com.stardew.craft.client.model;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stardew.craft.StardewCraft;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ModelEvent;

/** Native Java parts, baked by Minecraft just like the existing playground assemblies. */
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CommunityBulletinBoardModels {
    public record Part(double x, double y, double z, List<BakedQuad> quads) {}
    private static volatile Map<String, List<Part>> assemblies = Map.of();
    private CommunityBulletinBoardModels() {}
    public static List<Part> parts(String name) { return assemblies.getOrDefault(name, List.of()); }
    private static JsonObject description() {
        var path = new ResourceLocation(StardewCraft.MODID, "communitycenter/bulletin_board.json");
        try (var reader = new InputStreamReader(Minecraft.getInstance().getResourceManager().getResourceOrThrow(path).open(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) { throw new IllegalStateException("Cannot load community bulletin board parts", e); }
    }
    private static ModelResourceLocation id(String path) { return new ModelResourceLocation(new ResourceLocation(path), "standalone"); }
    @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) {
        Set<ModelResourceLocation> models = new HashSet<>();
        for (var entry : description().entrySet()) for (var part : entry.getValue().getAsJsonArray())
            models.add(id(part.getAsJsonObject().get("model").getAsString()));
        models.forEach(event::register);
    }
    @SubscribeEvent public static void bake(ModelEvent.ModifyBakingResult event) {
        var result = new HashMap<String, List<Part>>();
        for (var entry : description().entrySet()) {
            var parts = new ArrayList<Part>();
            for (var value : entry.getValue().getAsJsonArray()) {
                var part = value.getAsJsonObject();
                var model = Objects.requireNonNull(event.getModels().get(id(part.get("model").getAsString())));
                var offset = part.getAsJsonArray("offset");
                parts.add(new Part(offset.get(0).getAsDouble(), offset.get(1).getAsDouble(), offset.get(2).getAsDouble(),
                        List.copyOf(model.getQuads(null, null, RandomSource.create(0)))));
            }
            result.put(entry.getKey(), List.copyOf(parts));
        }
        assemblies = Map.copyOf(result);
    }
}
