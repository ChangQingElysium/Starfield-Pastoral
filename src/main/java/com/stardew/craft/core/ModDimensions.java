package com.stardew.craft.core;

import com.stardew.craft.StardewCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;

/**
 * 维度注册
 */
public class ModDimensions {
    
    // 星露谷维度Key
    @SuppressWarnings("null")
    public static final ResourceKey<Level> STARDEW_VALLEY = ResourceKey.create(
            Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "stardew_valley")
    );
    
    public static final ResourceKey<Level> GINGER_CALDERA = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "volcano_caldera"));
    public static final ResourceKey<Level> LEGACY_CALDERA = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "ginger_caldera"));

    public static boolean isCaldera(ResourceKey<Level> dimension) {
        return GINGER_CALDERA.equals(dimension) || LEGACY_CALDERA.equals(dimension);
    }
    /** Per-farm Ginger Island instances (same key as IslandInstanceSlots.DIMENSION). */
    public static final ResourceKey<Level> GINGER_ISLAND = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "ginger_island"));
    /** Legacy isolated dock interior, kept as a return path for old saves. */
    public static final ResourceKey<Level> LEGACY_WILLY_DOCKS = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "willy_docks"));

    /**
     * Every dimension the farmer lives in under Stardew rules: Stardew HUD, Stardew clock,
     * sleep/pass-out, Stardew health and stamina. Valley, mines, island instances, caldera.
     * Use this instead of hand-written "valley || mine" pairs so new Stardew dimensions
     * are not silently left on vanilla rules.
     */
    public static boolean isStardewWorld(ResourceKey<Level> dimension) {
        return STARDEW_VALLEY.equals(dimension) || ModMiningDimensions.STARDEW_MINING.equals(dimension)
                || GINGER_ISLAND.equals(dimension) || isCaldera(dimension) || LEGACY_WILLY_DOCKS.equals(dimension);
    }

    // 星露谷维度类型Key
    @SuppressWarnings("null")
    public static final ResourceKey<DimensionType> STARDEW_VALLEY_TYPE = ResourceKey.create(
            Registries.DIMENSION_TYPE,
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "stardew_valley")
    );
    
    public static void register() {
        StardewCraft.LOGGER.info("Registering Stardew Valley dimension");
    }
}
