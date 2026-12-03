package com.stardew.craft.world.mapping;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/** Shared source identities. Schematic geometry and block-state properties remain authored in MC space. */
public final class SourceTileMappings {
    private static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath("stardewcraft", "source_tiles/catalog.json");
    private final Map<String, JsonObject> definitions = new HashMap<>();
    private final Map<String, String> blocks = new HashMap<>();
    private final List<Site> sites = new ArrayList<>();

    public record Site(String overlay, String schematic, String year, BlockPos offset, BlockState require, BlockState state) {}

    private SourceTileMappings(Reader reader) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        if (root.get("version").getAsInt() != 1) throw new IllegalArgumentException("Unsupported source tile catalog");
        root.getAsJsonObject("objects").entrySet().forEach(e -> definitions.put(e.getKey(), e.getValue().getAsJsonObject()));
        if (root.has("generated_objects")) {
            root.getAsJsonObject("generated_objects").entrySet().forEach(e -> {
                if (definitions.putIfAbsent(e.getKey(), e.getValue().getAsJsonObject()) != null)
                    throw new IllegalArgumentException("Duplicate source identity " + e.getKey());
            });
        }
        definitions.entrySet().forEach(entry -> {
            JsonObject object = entry.getValue();
            JsonObject target = object.getAsJsonObject("target");
            if (!target.has("block")) return;
            String block = target.get(target.has("state") ? "state" : "block").getAsString();
            blocks.put(entry.getKey(), block);
            if (!object.has("instances")) return;
            for (JsonElement element : object.getAsJsonArray("instances")) {
                JsonObject site = element.getAsJsonObject();
                var xyz = site.getAsJsonArray("offset");
                if (xyz.size() != 3) throw new IllegalArgumentException("Invalid source site " + entry.getKey());
                var offset = new BlockPos(xyz.get(0).getAsInt(), xyz.get(1).getAsInt(), xyz.get(2).getAsInt());
                StringJoiner props = new StringJoiner(",", "[", "]").setEmptyValue("");
                site.getAsJsonObject("properties").entrySet().forEach(p -> props.add(p.getKey() + "=" + p.getValue().getAsString()));
                String year = site.get("year").getAsString();
                if (!List.of("odd", "even", "both").contains(year)) throw new IllegalArgumentException("Invalid site year " + year);
                sites.add(new Site(site.get("overlay").getAsString(), site.get("schematic").getAsString(),
                        year, offset, strictState(site.get("require").getAsString()), strictState(block + props)));
            }
        });
    }

    public static SourceTileMappings load(ResourceProvider manager) throws IOException {
        if (manager != null) {
            try (var reader = manager.openAsReader(FILE)) { return new SourceTileMappings(reader); }
        }
        var stream = SourceTileMappings.class.getResourceAsStream("/data/" + FILE.getNamespace() + "/" + FILE.getPath());
        if (stream == null) throw new IOException("Missing " + FILE);
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) { return new SourceTileMappings(reader); }
    }

    /** Shared by consumers of visual components, source patterns, actor markers and ecology profiles. */
    public java.util.Optional<JsonObject> definition(String object) {
        return java.util.Optional.ofNullable(definitions.get(object)).map(JsonObject::deepCopy);
    }

    public BlockState resolve(String object, String properties) {
        String block = blocks.get(object);
        if (block == null) throw new IllegalArgumentException("No placeable target for source object " + object);
        return strictState(block + properties);
    }

    public List<Site> sites(String overlay, String path, int year) {
        return sites.stream().filter(site -> site.overlay().equals(overlay)
                && path.equals("data/stardewcraft/structures/festivals/" + site.schematic() + ".schem")
                && (site.year().equals("both") || site.year().equals(year % 2 == 0 ? "even" : "odd"))).toList();
    }

    private static BlockState strictState(String state) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), state, false).blockState();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) {
            throw new IllegalArgumentException("Invalid mapped block state " + state, ex);
        }
    }
}
