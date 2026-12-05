package com.stardew.craft.mining;

/** Presentation rules of the selected MineShaft room, independent of Minecraft light propagation. */
public record MineAtmosphere(int floor, boolean dark, boolean dangerous, boolean quarry) {
    public MineAtmosphere(int floor,boolean dark,boolean dangerous) { this(floor,dark,dangerous,false); }
    public enum Fog {
        NONE(0), BLACK(0x111019), FOREST(0x0050FF),
        GREEN(0x00BF00), KHAKI(0xF0E68C), CYAN(0x00BFBF), AMBER(0xFF9600),
        FROST(0x0000BF), LAVA(0x800000), DESERT(0x8A2BE2);

        public final int rgb;

        Fog(int rgb) { this.rgb = rgb; }
    }

    static boolean loadedDark(OrdinaryMineLayout layout, int floor, int difficulty) {
        if (difficulty > 0 && floor % 40 >= 30) return true;
        if (floor > 120) {
            int map = layout.metadata.has("source_layout_number") ? layout.metadata.get("source_layout_number").getAsInt() : -1;
            return map % 40 >= 30 || map == 45;
        }
        if (layout.metadata.has("building_theme")) return layout.metadata.get("building_theme").getAsString().endsWith("_dark");
        return floor < 120 && floor % 40 >= 30;
    }

    static boolean isDarkArea(int floor, boolean loadedDark) {
        return floor > 0 && (floor < 40 || floor >= 80) && (loadedDark || floor % 40 > 30);
    }

    static MineAtmosphere forRoom(OrdinaryMineLayout layout, int floor, int difficulty) {
        return new MineAtmosphere(floor, isDarkArea(floor, loadedDark(layout, floor, difficulty)), difficulty > 0);
    }

    public Fog ambientFog() {
        if (quarry) return Fog.NONE;
        if (dark && (floor <= 10 || floor >= 30 && floor < 40)) return Fog.BLACK;
        return dangerous && floor >= 50 && floor < 80 ? Fog.FOREST : Fog.NONE;
    }

    public Fog swarmFog() {
        if (floor > 120) return Fog.DESERT;
        if (floor >= 80) return Fog.LAVA;
        if (floor >= 40) return Fog.FROST;
        if (dangerous) return dark ? Fog.AMBER : Fog.CYAN;
        return dark ? Fog.KHAKI : Fog.GREEN;
    }

    public boolean jungleAmbience() {
        return !quarry && dangerous && floor >= 40 && floor < 70;
    }

    public boolean offersMusic(int elapsedTicks) {
        return !dark && floor != 77377 && (floor == 2 || floor > 2 && floor % 5 != 0 && elapsedTicks > 3_000);
    }
}
