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
    WINTER_STAR_WOVEN_RUG("winter_star_woven_rug", 1, 1, 16),
    RETRO_RUG("retro_rug", 3, 2),
    RETRO_SQUARE_RUG("retro_square_rug", 2, 2),
    RETRO_MAT("retro_mat", 2, 1),
    LARGE_RETRO_RUG("large_retro_rug", 4, 3),
    SQUARE_JUNIMO_RUG("square_junimo_rug", 2, 2),
    JUNIMO_RUG("junimo_rug", 4, 3),
    JUNIMO_MAT("junimo_mat", 3, 2),
    CIRCULAR_JUNIMO_RUG("circular_junimo_rug", 3, 3),
    SMALL_JUNIMO_MAT("small_junimo_mat", 2, 1),
    LARGE_JOJA_RUG("large_joja_rug", 5, 3),
    SMALL_JOJA_RUG("small_joja_rug", 2, 1),
    SQUARE_JOJA_RUG("square_joja_rug", 2, 2),
    JOJA_RUG("joja_rug", 3, 2),
    RUNE_RUG("rune_rug", 2, 2),
    SWIRL_RUG("swirl_rug", 3, 2),
    STARRY_MOON_RUG("starry_moon_rug", 5, 3),
    PATCHWORK_RUG("patchwork_rug", 3, 2);

    public final String id;
    public final int phaseX, phaseZ, masks;

    public final int rugWidth, rugDepth;

    // Rug variants are grouped by finish, then clockwise quarter turn, then row-major cell.
    SurfaceFloorType(String id, int width, int depth) {
        this.id = id;
        phaseX = phaseZ = 1;
        rugWidth = width;
        rugDepth = depth;
        masks = width * depth * 4 * (1 + com.stardew.craft.block.utility.WoodenChestColorPalette.size());
    }

    SurfaceFloorType(String id, int phaseX, int phaseZ, int masks) {
        this.id = id;
        this.phaseX = phaseX;
        this.phaseZ = phaseZ;
        this.masks = masks;
        rugWidth = rugDepth = 0;
    }

    public boolean paintableRug() { return rugWidth > 0; }
    public boolean wholeRug() { return paintableRug() || isPrizeRug(); }

    int rugCells() {
        if (this == SANDY_RUG) return 9;
        if (this == DESERT_RUG) return 12;
        return rugWidth * rugDepth;
    }

    int placedWidth(int variant) {
        if (this == SANDY_RUG) return 3;
        if (this == DESERT_RUG) return variant < 12 ? 4 : 3;
        return (variant / rugCells() & 1) == 0 ? rugWidth : rugDepth;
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
        if (wholeRug()) return variant;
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
