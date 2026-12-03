package com.stardew.craft.item;

import com.stardew.craft.port.PortItemData;
import com.google.gson.Gson;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.stardew.craft.block.decor.DesertPrizeFurniture;
import com.stardew.craft.gingerisland.GingerIslandBoatItem;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Retains the identity and count of map props already stored in an old inventory. */
public final class LegacyMapFixtureItem extends GingerIslandBoatItem {
    private static final String BLOCK_KEY = "StardewMapBlock";
    private static final String PREFIX = "stardewcraft:";
    private static final Set<String> BLOCK_PATHS = loadBlockPaths();

    public LegacyMapFixtureItem() {
        super(Blocks.AIR, "stardewcraft.type.hidden", -1, new Item.Properties().stacksTo(999));
    }

    public static Set<String> blockPaths() { return BLOCK_PATHS; }

    private static Set<String> loadBlockPaths() {
        try (var stream = LegacyMapFixtureItem.class.getResourceAsStream("/data/stardewcraft/deco/map_only_blocks.json")) {
            if (stream == null) throw new IllegalStateException("Missing map block identities");
            return Set.of(new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), String[].class));
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Cannot load map block identities", e);
        }
    }

    /** Registry aliases alone lose which block an old stack represented. Recover it on disk decode. */
    public static Codec<ItemStack> readOldStacks(Codec<ItemStack> codec) {
        return Codec.of(codec, new Decoder<>() {
            @Override public <T> DataResult<Pair<ItemStack, T>> decode(DynamicOps<T> ops, T input) {
                var original = codec.decode(ops, input);
                var decoded = original.result();
                if (decoded.isPresent() && !(decoded.get().getFirst().getItem() instanceof LegacyMapFixtureItem)) {
                    return original;
                }
                String id = ops.get(input, "id").flatMap(ops::getStringValue).result().orElse("");
                if (!id.startsWith(PREFIX) || !BLOCK_PATHS.contains(id.substring(PREFIX.length()))) return original;
                return codec.decode(ops, ops.set(input, "id", ops.createString(PREFIX + "legacy_map_fixture")))
                        .map(pair -> {
                            restoreOldBlock(pair.getFirst(), id);
                            return pair;
                        });
            }
        });
    }

    /** 1.20.1 inventories load ItemStack NBT directly, independently of its codec. */
    public static void restoreOldBlock(ItemStack stack, String id) {
        if (stack.getItem() instanceof LegacyMapFixtureItem && id.startsWith(PREFIX)
                && BLOCK_PATHS.contains(id.substring(PREFIX.length()))) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(BLOCK_KEY, id));
        }
    }

    private static Block storedBlock(ItemStack stack) {
        var data = PortItemData.getOrDefault(stack, DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        String id = data.copyTag().getString(BLOCK_KEY);
        if (!id.startsWith(PREFIX) || !BLOCK_PATHS.contains(id.substring(PREFIX.length()))) return Blocks.AIR;
        return BuiltInRegistries.BLOCK.get(new ResourceLocation(id));
    }

    @Override public void registerBlocks(Map<Block, Item> blockToItemMap, Item item) {
        // Map blocks have no block item, including when mined or picked.
    }

    @Override public String getDescriptionId() { return "item.stardewcraft.legacy_map_fixture"; }

    @Override public Component getName(ItemStack stack) {
        var block = storedBlock(stack);
        return block == Blocks.AIR ? Component.translatable(getDescriptionId()) : block.getName();
    }

    @Override protected boolean usesBoatPlacement(ItemStack stack) {
        Block block = storedBlock(stack);
        return block instanceof com.stardew.craft.gingerisland.WillyBoatBlock
                || block instanceof com.stardew.craft.gingerisland.GingerIslandRowboatBlock;
    }

    @Override protected Block placementBlock(BlockPlaceContext context) {
        return storedBlock(context.getItemInHand());
    }

    @Override protected String placementMode(BlockPlaceContext context) {
        var block = placementBlock(context);
        var id = BuiltInRegistries.BLOCK.getKey(block).getPath();
        for (var asset : com.stardew.craft.gingerisland.GingerIslandAssets.blocks())
            if (asset.id().equals(id)) return asset.placement_mode();
        return "floor";
    }

    @Override public @Nullable BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        var block = storedBlock(context.getItemInHand());
        if (block == Blocks.AIR) return null;
        if (block instanceof DesertPrizeFurniture furniture) return furniture.wallPlacementContext(context);
        return super.updatePlacementContext(context);
    }

    @Override protected @Nullable BlockState getPlacementState(BlockPlaceContext context) {
        var block = storedBlock(context.getItemInHand());
        var state = block.getStateForPlacement(context);
        return state != null && block.isEnabled(context.getLevel().enabledFeatures()) && canPlace(context, state) ? state : null;
    }
}
