package com.stardew.craft.festival;

/** A section of a fixed tabletop arrangement, ordered west to east, then north to south. */
public enum FestivalTableSetting {
    WILLY_CATCH("willy_catch", 9),
    MARNIE_HUSBANDRY("marnie_husbandry", 9),
    PIERRE_HARVEST("pierre_harvest", 9),
    SALAD("salad", 8),
    PUNCH("punch", 8),
    CUP("cup", 1),
    EGGS("eggs", 1),
    ROUND_CLOTH("round_cloth", 1),
    /** Flower Dance buffet (fest 170-270): a 5 x 3 table under the pink cloth. */
    FLOWER_BANQUET("flower_banquet", 15, FestivalTableSetting.PINK_CLOTH),
    /** Luau buffet, first arrangement (fest 322-395): a 10 x 2 table under the yellow cloth. */
    LUAU_BUFFET_A("luau_buffet_a", 20, FestivalTableSetting.YELLOW_CLOTH),
    /** Luau buffet, second arrangement (fest 332-405). */
    LUAU_BUFFET_B("luau_buffet_b", 20, FestivalTableSetting.YELLOW_CLOTH);

    public static final int MINT_CLOTH = 0xFFC3F4D9;
    /** Palette 12 (0xDEA0B3) compensated for the blank cloth's 205 white base. */
    public static final int PINK_CLOTH = 0xFFFFC7DF;
    /** The Luau cloth's warm yellow on the blank cloth's 205 white base. */
    public static final int YELLOW_CLOTH = 0xFFFFD660;
    private final String id;
    private final int sections;
    private final int cloth;

    FestivalTableSetting(String id, int sections) {
        this(id, sections, MINT_CLOTH);
    }

    FestivalTableSetting(String id, int sections, int cloth) {
        this.id = id;
        this.sections = sections;
        this.cloth = cloth;
    }

    public String id() { return id; }
    public int sections() { return sections; }
    /** Tint of the blank cloth under this arrangement. */
    public int cloth() { return cloth; }

    public static FestivalTableSetting find(String id, int section) {
        for (var setting : values()) {
            if (setting.id.equals(id) && section >= 0 && section < setting.sections) return setting;
        }
        return null;
    }
}
