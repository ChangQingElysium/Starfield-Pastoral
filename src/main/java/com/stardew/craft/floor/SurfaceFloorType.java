package com.stardew.craft.floor;

import com.stardew.craft.item.ModItems;
import net.minecraft.world.item.Item;

/** Stable save/network IDs. Append new materials; never reorder existing entries. */
public enum SurfaceFloorType {
    WOOD("wood_floor", 4, 4, 47),
    STONE("stone_floor", 4, 4, 47),
    WEATHERED("weathered_floor", 4, 4, 47),
    CRYSTAL("crystal_floor", 4, 3, 47),
    STRAW("straw_floor", 2, 2, 16),
    GRAVEL_PATH("gravel_path", 2, 2, 16),
    WOOD_PATH("wood_path", 2, 2, 16),
    CRYSTAL_PATH("crystal_path", 2, 2, 16),
    COBBLESTONE_PATH("cobblestone_path", 2, 2, 16),
    STEPPING_STONE_PATH("stepping_stone_path", 1, 1, 1),
    BRICK("brick_floor", 3, 3, 47),
    RUSTIC_PLANK("rustic_plank_floor", 4, 4, 16),
    STONE_WALKWAY("stone_walkway_floor", 2, 2, 47),
    EGG_FESTIVAL_QUILT("egg_festival_quilt", 2, 2, 47),
    /** Luau palm-leaf carpet on the beach sand (festival scenery only, no item). */
    LUAU_LEAF_MAT("luau_leaf_mat", 2, 2, 47),
    DESERT_CHAIN_RUG("desert_festival_chain_rug", 1, 1, 15),
    SANDY_RUG("sandy_rug",1,1,9),
    DESERT_RUG("desert_rug",1,1,24),
    SPIRIT_EVE_OVAL("spirit_eve_oval",1,1,8),
    WINTER_STAR_WOVEN_RUG("winter_star_woven_rug", 1, 1, 16);

    public final String id;
    public final int phaseX, phaseZ, masks;

    SurfaceFloorType(String id, int phaseX, int phaseZ, int masks) {
        this.id = id;
        this.phaseX = phaseX;
        this.phaseZ = phaseZ;
        this.masks = masks;
    }

    public boolean isPrizeRug() { return this == SANDY_RUG || this == DESERT_RUG; }

    public boolean hasItem() { return this != EGG_FESTIVAL_QUILT && this != LUAU_LEAF_MAT && this != DESERT_CHAIN_RUG && this != SPIRIT_EVE_OVAL && this != WINTER_STAR_WOVEN_RUG; }

    public Item item() {
        return hasItem() ? ModItems.SURFACE_FLOORS.get(id).get() : net.minecraft.world.item.Items.AIR;
    }

    public int atlasCells() {
        if (this == STEPPING_STONE_PATH) return 16;
        return masks * phaseX * phaseZ + (this == EGG_FESTIVAL_QUILT ? 16 : 0);
    }

    public int atlasIndex(int mask, int phase, int variant) {
        if (this == WINTER_STAR_WOVEN_RUG) return variant;
        if (this == SPIRIT_EVE_OVAL) return Math.floorMod(variant, 8);
        if (isPrizeRug()) return variant;
        if (this == DESERT_CHAIN_RUG) return Math.min(14, variant);
        if (this == STEPPING_STONE_PATH) return variant;
        if (this == EGG_FESTIVAL_QUILT && variant >= 0) return masks * phaseX * phaseZ + variant;
        int row = masks == 47 ? SurfaceFloorConnections.row(mask) : mask & 15;
        return row * phaseX * phaseZ + phase;
    }

    public static SurfaceFloorType byId(String id) {
        for (var type : values()) if (type.id.equals(id)) return type;
        return null;
    }

    public static SurfaceFloorType byNetworkId(int id) {
        return id >= 0 && id < values().length ? values()[id] : null;
    }
}
