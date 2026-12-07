package com.stardew.craft.integration.jei.archive;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.gui.archive.ArchiveKit;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.resources.ResourceLocation;

import java.util.EnumMap;
import java.util.Map;

/**
 * One JEI tab per kind of archive page, so the archive reads like JEI: "制作" and the other ways of getting an item
 * answer R, "用途" and gifting answer U, and the pages about the thing itself answer both.
 */
public enum ArchiveTab {
    OVERVIEW("item_archive", "junimo_note_icon.png", 15, 14, true, true, ArchivePage.Kind.OVERVIEW),
    MAKING("archive_making", "common/game_menu_tab_4.png", 16, 16, false, true, ArchivePage.Kind.MAKING),
    GROWING("archive_growing", "common/skill_icon_farming.png", 10, 10, false, true, ArchivePage.Kind.GROWING),
    FISH("archive_fish", "common/skill_icon_fishing.png", 10, 10, false, true, ArchivePage.Kind.FISH),
    COOKING("archive_cooking", "common/skills_house_icon.png", 10, 10, false, true, ArchivePage.Kind.COOKING),
    MINERAL("archive_mineral", "common/skill_icon_mining.png", 10, 10, false, true, ArchivePage.Kind.MINERAL),
    USES("archive_uses", "common/skills_stardrop_icon_1_6.png", 12, 14, true, false, ArchivePage.Kind.USES),
    GIFTS("archive_gifts", "common/social_gift_icon.png", 14, 12, true, false, ArchivePage.Kind.GIFTS),
    MACHINE("archive_machine", "item:keg", 16, 16, true, true, ArchivePage.Kind.MACHINE),
    WEAPON("archive_weapon", "common/skill_icon_combat.png", 10, 10, true, true, ArchivePage.Kind.WEAPON),
    FURNITURE("archive_furniture", "common/catalogue_tab_seats.png", 16, 16, true, true, ArchivePage.Kind.FURNITURE),
    GEODE("archive_geode", "item:geode", 16, 16, true, true, ArchivePage.Kind.GEODE),
    POND("archive_pond", "item:fish_pond_manager", 16, 16, true, true, ArchivePage.Kind.POND),
    SHOP("archive_shop", "common/gold_coin_1_6.png", 14, 13, true, true, ArchivePage.Kind.SHOP),
    LOCATION("archive_location", "common/skill_icon_foraging.png", 10, 10, false, true, ArchivePage.Kind.LOCATION),
    VILLAGER("archive_villager", "common/social_heart_filled.png", 7, 6, true, true, ArchivePage.Kind.VILLAGER),
    MONSTER("archive_monster", "item:bat_wing", 16, 16, true, true, ArchivePage.Kind.MONSTER);

    private static final Map<ArchivePage.Kind, ArchiveTab> BY_KIND = new EnumMap<>(ArchivePage.Kind.class);

    static {
        for (ArchiveTab tab : values()) BY_KIND.put(tab.kind, tab);
    }

    public final RecipeType<ArchivePage> type;
    public final ResourceLocation icon;
    /** An item drawn as the tab icon instead of a sprite (our machine, our monster drop), or null. */
    public final ResourceLocation iconItem;
    public final int iconW, iconH;
    /** Shown when the player asks for this item's uses (U) / how to get it (R). */
    public final boolean uses, sources;
    private final ArchivePage.Kind kind;

    ArchiveTab(String path, String icon, int iconW, int iconH, boolean uses, boolean sources, ArchivePage.Kind kind) {
        this.type = RecipeType.create(StardewCraft.MODID, path, ArchivePage.class);
        this.iconItem = icon.startsWith("item:") ? ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, icon.substring(5)) : null;
        this.icon = iconItem != null ? null : ArchiveKit.gui(icon);
        this.iconW = iconW;
        this.iconH = iconH;
        this.uses = uses;
        this.sources = sources;
        this.kind = kind;
    }

    public static ArchiveTab of(ArchivePage page) {
        return BY_KIND.getOrDefault(page.kind(), OVERVIEW);
    }

    public String key() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
