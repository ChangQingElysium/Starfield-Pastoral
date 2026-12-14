package com.stardew.craft.integration.jei.archive;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.item.StardewItemDataApi;
import com.stardew.craft.client.ClientJeiCatalog;
import com.stardew.craft.client.ClientMuseumDonationCache;
import com.stardew.craft.client.gui.FurnitureCatalogueScreen;
import com.stardew.craft.client.gui.archive.ArchiveKit;
import com.stardew.craft.combat.StardewWeaponCriticalRules;
import com.stardew.craft.combat.WeaponStats;
import com.stardew.craft.core.ModTags;
import com.stardew.craft.integration.jei.FishingInfoCategory;
import com.stardew.craft.item.weapon.IStardewWeapon;
import com.stardew.craft.item.weapon.WeaponData;
import com.stardew.craft.item.weapon.WeaponRegistry;
import com.stardew.craft.item.weapon.WeaponSkillData;
import com.stardew.craft.item.weapon.WeaponTooltipBuilder;
import com.stardew.craft.mining.MineMonsterNames;
import com.stardew.craft.mining.MineStoneMining;
import com.stardew.craft.monster.MonsterSourceLoot;
import com.stardew.craft.museum.MuseumDonationItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.CW;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X0;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X1;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.tr;

/**
 * v5 mineral / weapon / furniture pages. Sources come from our own data: the mine-node manifest rolled through
 * {@link MineStoneMining}, our monster definitions, artifact-spot tables, mine-chest rewards and the synced geodes.
 */
final class CollectionPages {
    private static final ResourceLocation MINE = ArchiveKit.gui("common/skill_icon_mining.png");
    private static final ResourceLocation COMBAT = ArchiveKit.gui("common/skill_icon_combat.png");
    private static final ResourceLocation MASTERY = ArchiveKit.gui("common/mastery_icon_1_6.png");
    private static final ResourceLocation STAR = ArchiveKit.gui("common/skills_stardrop_icon_1_6.png");
    private static final ResourceLocation HOUSE = ArchiveKit.gui("common/skills_house_icon.png");
    private static final ResourceLocation SEATS = ArchiveKit.gui("common/catalogue_tab_seats.png");

    /** Mine areas, in display order, with the floor used to roll the node there. */
    private enum Area {
        EARTH(30), FROST(70), LAVA(100), MINES(50), SKULL(150), QUARRY(77377), VOLCANO(100), ISLAND(100), FARM(30);
        final int floor;

        Area(int floor) {
            this.floor = floor;
        }
    }

    record NodeSource(ItemStack node, Set<Area> areas, float chance) {}

    record Drop(String monster, double chance) {}

    private static Map<Item, List<NodeSource>> nodes = Map.of();
    private static Map<Item, List<Drop>> monsterDrops = Map.of();
    private static Map<Item, Set<String>> spots = Map.of();
    private static Map<Item, List<Integer>> chests = Map.of();
    private static List<Item> minerals = List.of();
    private static List<Item> artifacts = List.of();
    private static int maxDamage = 1;

    private CollectionPages() {
    }

    static void prepare() {
        try {
            nodes = rollNodes();
        } catch (RuntimeException e) {
            StardewCraft.LOGGER.warn("Archive: mine node sources unavailable", e);
        }
        try {
            monsterDrops = readMonsters();
        } catch (RuntimeException e) {
            StardewCraft.LOGGER.warn("Archive: monster drops unavailable", e);
        }
        Map<Item, Set<String>> spot = new HashMap<>();
        for (String file : List.of("vanilla", "ginger_island")) {
            JsonObject json = json("/data/stardewcraft/artifact_spots/" + file + ".json");
            if (json == null) continue;
            for (var location : json.entrySet()) {
                if (!location.getValue().isJsonArray()) continue;
                for (JsonElement element : location.getValue().getAsJsonArray()) {
                    if (!element.isJsonObject() || !element.getAsJsonObject().has("ItemId")
                            || element.getAsJsonObject().get("ItemId").isJsonNull()) continue;
                    String raw = element.getAsJsonObject().get("ItemId").getAsString();
                    String id = raw.substring(raw.lastIndexOf(' ') + 1);
                    ItemStack stack = sourceItem(id);
                    if (!stack.isEmpty()) spot.computeIfAbsent(stack.getItem(), k -> new LinkedHashSet<>()).add(location.getKey());
                }
            }
        }
        spots = spot;
        Map<Item, List<Integer>> chest = new HashMap<>();
        JsonElement rewards = jsonElement("/data/stardewcraft/mine_chest/rewards.json");
        if (rewards != null && rewards.isJsonArray()) {
            for (JsonElement element : rewards.getAsJsonArray()) {
                try {
                    JsonObject entry = element.getAsJsonObject();
                    JsonObject data = entry.getAsJsonObject("reward").getAsJsonObject("data");
                    if (data == null || !data.has("item")) continue;
                    Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(data.get("item").getAsString()));
                    chest.computeIfAbsent(item, k -> new ArrayList<>()).add(entry.get("floor").getAsInt());
                } catch (RuntimeException ignored) {
                    // A reward kind without a single item has no archive row.
                }
            }
        }
        chests = chest;
        List<Item> mineral = new ArrayList<>(), artifact = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (!StardewCraft.MODID.equals(BuiltInRegistries.ITEM.getKey(item).getNamespace())) continue;
            ItemStack stack = new ItemStack(item);
            if (stack.isEmpty() || stack.is(ModTags.Items.HIDDEN)) continue;
            if (MuseumDonationItems.isMineral(stack)) mineral.add(item);
            else if (MuseumDonationItems.isArtifact(stack)) artifact.add(item);
        }
        minerals = mineral;
        artifacts = artifact;
        int max = 1;
        for (WeaponData data : WeaponRegistry.getAll()) max = Math.max(max, data.getDamageMax());
        maxDamage = max;
    }

    static void addPages(ItemStack stack, List<ArchivePage> pages) {
        Item item = stack.getItem();
        if (item instanceof IStardewWeapon weapon && weapon.getWeaponData() != null) {
            pages.add(new ArchivePage(stack, ArchivePage.Kind.WEAPON, null, weapon.getWeaponData(), 0, 1));
            return;
        }
        if (MuseumDonationItems.isDonatable(stack) || nodes.containsKey(item) || monsterDrops.containsKey(item) || spots.containsKey(item)) {
            pages.add(new ArchivePage(stack, ArchivePage.Kind.MINERAL, null));
        }
        if (isFurniture(stack)) pages.add(new ArchivePage(stack, ArchivePage.Kind.FURNITURE, null));
    }

    /** Header chips: weapon level (v5 "13 级"; the kind comes from the type chip), furniture catalogue group (v5 "椅子"). */
    static void chips(ArchivePage page, List<Object[]> out) {
        Item item = page.subject().getItem();
        if (item instanceof IStardewWeapon weapon && weapon.getWeaponData() != null) {
            WeaponData data = weapon.getWeaponData();
            if (data.getLevel() > 0) out.add(new Object[]{tr("weapon_level", data.getLevel()), null, 0, 0});
        }
        if (isFurniture(page.subject())) {
            String group = furnitureGroup(item);
            if (group != null) out.add(new Object[]{tr("furn." + group), null, 0, 0});
        }
    }

    static void draw(ArchiveKit kit, ArchivePage page, int y) {
        switch (page.kind()) {
            case MINERAL -> mineral(kit, page, y);
            case WEAPON -> weapon(kit, page, y);
            case FURNITURE -> furniture(kit, page, y);
            default -> UsagePages.draw(kit, page, y);
        }
    }

    // ---- mineral (v5 mineral: where to find it, museum) -------------------------------------------------

    private static void mineral(ArchiveKit kit, ArchivePage page, int y) {
        ItemStack stack = page.subject();
        Item item = stack.getItem();
        y = kit.open(X0, y, CW, MINE, 10, 10, tr("where_found"), null);
        y -= 4;
        int row = 0;
        // Mine nodes, merged when several stones share the same areas ("6 种石头").
        Map<Set<Area>, List<NodeSource>> byAreas = new LinkedHashMap<>();
        for (NodeSource node : nodes.getOrDefault(item, List.of())) byAreas.computeIfAbsent(node.areas(), k -> new ArrayList<>()).add(node);
        for (var group : byAreas.entrySet()) {
            List<ItemStack> icons = group.getValue().stream().map(NodeSource::node).toList();
            MutableComponent text = Component.empty();
            text.append(icons.size() == 1 ? icons.get(0).getHoverName() : tr("node_kinds", icons.size()));
            text.append(" · ").append(areas(group.getKey()));
            float chance = 0;
            for (NodeSource node : group.getValue()) chance = Math.max(chance, node.chance());
            y = sourceRow(kit, y, row++, icons, null, text, percent(chance));
        }
        // Geodes (synced from the server's geode tables).
        List<ItemStack> geodes = new ArrayList<>();
        Set<Item> seen = new java.util.HashSet<>();
        for (var entry : ClientJeiCatalog.geodes()) {
            if (entry.output().is(item) && seen.add(entry.geode().getItem())) geodes.add(entry.geode().copyWithCount(1));
        }
        if (!geodes.isEmpty()) {
            MutableComponent text = Component.empty();
            for (int i = 0; i < geodes.size(); i++) {
                if (i > 0) text.append(" · ");
                text.append(geodes.get(i).getHoverName());
            }
            y = sourceRow(kit, y, row++, geodes, null, text, null);
        }
        // Monsters.
        List<Drop> drops = new ArrayList<>(monsterDrops.getOrDefault(item, List.of()));
        drops.sort((a, b) -> Double.compare(b.chance(), a.chance()));
        for (int i = 0; i < drops.size(); i++) {
            if (i == 5 && drops.size() > 6) {
                MutableComponent rest = Component.empty();
                for (int j = 5; j < drops.size(); j++) {
                    if (j > 5) rest.append(" · ");
                    rest.append(monsterName(drops.get(j).monster()));
                }
                y = sourceRow(kit, y, row++, List.of(), COMBAT, rest, null);
                break;
            }
            Drop drop = drops.get(i);
            y = sourceRow(kit, y, row++, List.of(), COMBAT, tr("drop_from", monsterName(drop.monster())), percent((float) drop.chance()));
        }
        // Artifact spots.
        Set<String> places = spots.get(item);
        if (places != null) {
            MutableComponent text = Component.empty();
            int k = 0;
            for (String place : places) {
                if (k++ > 0) text.append(" · ");
                text.append("Default".equals(place) ? Component.translatable("stardewcraft.jei.location.any") : FishingInfoCategory.location(place));
            }
            ItemStack spot = spotIcon();
            y = sourceRow(kit, y, row++, spot.isEmpty() ? List.of() : List.of(spot), spot.isEmpty() ? MINE : null,
                    Component.empty().append(tr("artifact_spot")).append(" · ").append(text), null);
        }
        if (row == 0) {
            y = kit.wrap(tr("where_shop"), X0 + 4, y + 4, CW - 8, kit.theme.hint(), 3, 10);
        }
        y = kit.close(y + 2);

        // Museum.
        if (!MuseumDonationItems.isDonatable(stack)) return;
        boolean mineral = MuseumDonationItems.isMineral(stack);
        boolean synced = ClientMuseumDonationCache.isSynced();
        boolean donated = synced && ClientMuseumDonationCache.isDonated(BuiltInRegistries.ITEM.getKey(item).toString());
        y = kit.open(X0, y, CW, HOUSE, 10, 10, tr("museum"), donated ? tr("donated") : null);
        kit.check(X0 + 4, y - 1, donated);
        y = kit.wrap(donated ? tr("donated_long") : tr("not_donated"), X0 + 17, y, X1 - 4 - X0 - 17,
                donated ? kit.theme.sub() : kit.theme.txt(), 2, 10) + 2;
        List<Item> group = mineral ? minerals : artifacts;
        int have = 0;
        if (synced) for (Item other : group) if (ClientMuseumDonationCache.isDonated(BuiltInRegistries.ITEM.getKey(other).toString())) have++;
        Component label = tr(mineral ? "mineral_collection" : "artifact_collection");
        Component count = Component.literal(have + "/" + group.size());
        int lw = kit.width(label), cw = kit.width(count);
        int barX = X0 + 4 + lw + 4, barW = X1 - 4 - cw - 4 - barX;
        if (barW >= 24) {
            kit.text(label, X0 + 4, y, kit.theme.sub());
            kit.bar(barX, y + 2, barW, group.isEmpty() ? 0 : have / (float) group.size(), kit.theme.colour("acc"));
            kit.rtext(count, X1 - 4, y, kit.theme.hint());
            y += 12;
        } else {
            kit.text(label, X0 + 4, y, kit.theme.sub());
            kit.bar(X0 + 4, y + 12, X1 - 8 - cw - 4 - X0, group.isEmpty() ? 0 : have / (float) group.size(), kit.theme.colour("acc"));
            kit.rtext(count, X1 - 4, y + 10, kit.theme.hint());
            y += 22;
        }
        kit.close(y);
    }

    /** One v5 list row: 18 px item (or a small icon), wrapping text, chance on the right. */
    private static int sourceRow(ArchiveKit kit, int y, int row, List<ItemStack> icons, ResourceLocation icon, Component text, Component right) {
        int rw = right == null ? 0 : kit.width(right) + 4;
        int tx = X0 + 23, tw = X1 - 4 - rw - tx;
        int lines = Math.min(4, Math.max(1, kit.lineCount(text, tw)));
        int h = Math.max(18, 8 + 10 * lines);
        if (row % 2 == 1) kit.g.fill(X0 + 1, y - 1, X0 + CW - 1, y + h - 1, kit.theme.colour("strip"));
        int iy = y + (h - 18) / 2;
        if (!icons.isEmpty()) kit.itemCycle(icons, X0 + 4, iy);
        else if (icon != null) kit.icon(icon, X0 + 7, iy + 4, 10, 10);
        kit.wrap(text, tx, y + (h - 10 * lines) / 2 + 1, tw, kit.theme.txt(), lines, 10);
        if (right != null) kit.rtext(right, X1 - 4, iy + 5, kit.theme.hint());
        return y + h;
    }

    private static Component areas(Set<Area> areas) {
        MutableComponent out = Component.empty();
        int k = 0;
        for (Area area : areas) {
            if (k++ > 0) out.append(" · ");
            out.append(tr("area." + area.name().toLowerCase(Locale.ROOT)));
        }
        return out;
    }

    private static Component percent(float chance) {
        if (chance <= 0 || chance >= 0.995f) return null;
        if (chance >= 0.1f) return Component.literal(Math.round(chance * 100) + "%");
        String text = String.format(Locale.ROOT, chance >= 0.01f ? "%.1f" : "%.2f", chance * 100).replaceFirst("\\.?0+$", "");
        return Component.literal(text + "%");
    }

    private static Component monsterName(String id) {
        return ArchiveBeings.monsterName(id);
    }

    private static ItemStack spotIcon() {
        Item spot = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "artifact_spot"));
        return spot == net.minecraft.world.item.Items.AIR ? ItemStack.EMPTY : new ItemStack(spot);
    }

    // ---- weapon (v5 weapon: stat bars, skills, how to get it) -------------------------------------------

    private static void weapon(ArchiveKit kit, ArchivePage page, int y) {
        // A fresh stack carries no stats; the item's default instance has them written (WeaponItemSupport).
        ItemStack stack = page.subject().getItem().getDefaultInstance();
        WeaponData data = (WeaponData) page.data();
        WeaponStats stats = WeaponStats.fromItemStack(stack);
        y = kit.open(X0, y, CW, COMBAT, 10, 10, tr("stats"), null);
        List<WeaponTooltipBuilder.Stat> all = new WeaponTooltipBuilder(stack, data, false).cardStats();
        List<Component> labels = new ArrayList<>();
        for (WeaponTooltipBuilder.Stat stat : all) labels.add(stat.label());
        int lab = 14 + kit.labelColumn(labels);
        int valueW = 0;
        for (WeaponTooltipBuilder.Stat stat : all) valueW = Math.max(valueW, kit.width(stat.value()));
        int barX = X0 + 4 + lab, barW = Math.min(64, X1 - 4 - valueW - 4 - barX);
        float speed = (stats.getSpeed() + 8) / 16f;
        float[] bars = {stats.getMaxDamage() / maxDamage, speed, Math.min(1f, StardewWeaponCriticalRules.displayedChance(stats) / 0.1f)};
        int[] colours = {0xFFD8402C, 0xFF4A8AD8, 0xFFE8B020};
        for (int i = 0; i < all.size(); i++) {
            WeaponTooltipBuilder.Stat stat = all.get(i);
            kit.band(X0, y, CW, i, 12);
            ResourceLocation icon = statIcon(stat.icon());
            if (icon != null) kit.icon(icon, X0 + 3, y - 1, 12, 12, 10, 10);
            kit.text(stat.label(), X0 + 16, y, kit.theme.sub());
            if (i < 3 && barW >= 20) {
                kit.bar(barX, y + 2, barW, bars[i], colours[i]);
                kit.text(stat.value(), barX + barW + 4, y, kit.theme.txt());
            } else {
                kit.text(stat.value(), barX, y, kit.theme.txt());
            }
            y += 12;
        }
        y = kit.close(y);

        // Skills: our skill icon, name, cooldown, one-line summary.
        List<WeaponSkillData> skills = new ArrayList<>();
        if (data.getSkill1() != null) skills.add(data.getSkill1());
        if (data.getSkill2() != null) skills.add(data.getSkill2());
        if (!skills.isEmpty()) {
            y = kit.open(X0, y, CW, MASTERY, 11, 11, tr("skills"), null);
            for (int i = 0; i < skills.size(); i++) {
                WeaponSkillData skill = skills.get(i);
                if (i > 0) {
                    kit.rule(X0 + 4, y - 3, CW - 8);
                    y += 2;
                }
                int top = y;
                kit.slot(X0 + 4, y, 26);
                ResourceLocation icon = ArchiveKit.gui("weapon_skill/" + data.getId() + "_" + (i + 1) + ".png");
                if (Minecraft.getInstance().getResourceManager().getResource(icon).isPresent()) kit.icon(icon, X0 + 6, y + 2, 64, 64, 22, 22);
                Component right = skill.isPassive() ? Component.translatable("stardewcraft.weapon.tooltip.passive_label")
                        : skill.getCooldown() > 0 ? tr("cooldown", skill.getCooldown()) : null;
                int rw = right == null ? 0 : kit.width(right) + 4;
                int nx = X0 + 34;
                int ny = kit.wrap(Component.translatable(skill.getNameKey()), nx, y + 2, X1 - 4 - rw - nx, kit.theme.txt(), 2, 10);
                if (right != null) kit.rtext(right, X1 - 4, y + 2, kit.theme.hint());
                MutableComponent line = Component.empty();
                List<Component> summary = WeaponTooltipBuilder.skillParagraphs(skill, false);
                for (int k = 0; k < summary.size(); k++) {
                    if (k > 0) line.append(" ");
                    line.append(summary.get(k));
                }
                if (!skill.isPassive() && skill.getDamagePercent() > 0) {
                    line.append(summary.isEmpty() ? "" : " · ").append(Component.translatable("stardewcraft.weapon.tooltip.skill_damage", skill.getDamagePercent()));
                }
                ny = kit.wrap(line, nx, ny + 1, X1 - 4 - nx, kit.theme.sub(), 6, 10);
                y = Math.max(top + 30, ny + 4);
            }
            y = kit.close(y - 2);
        }

        // How to get it besides the shops on the overview: mine chests, monster drops.
        Item item = stack.getItem();
        List<Integer> floors = chests.getOrDefault(item, List.of());
        List<Drop> drops = monsterDrops.getOrDefault(item, List.of());
        if (floors.isEmpty() && drops.isEmpty()) return;
        y = kit.open(X0, y, CW, STAR, 11, 11, tr("obtain"), null);
        y -= 4;
        int row = 0;
        for (int floor : floors) y = sourceRow(kit, y, row++, List.of(), MINE, tr("mine_chest", floor), null);
        for (Drop drop : drops) y = sourceRow(kit, y, row++, List.of(), COMBAT, tr("drop_from", monsterName(drop.monster())), percent((float) drop.chance()));
        kit.close(y + 2);
    }

    private static ResourceLocation statIcon(String glyph) {
        String name = switch (glyph) {
            case com.stardew.craft.item.weapon.WeaponIcons.ICON_DAMAGE -> "icon_damage";
            case com.stardew.craft.item.weapon.WeaponIcons.ICON_SPEED -> "icon_speed";
            case com.stardew.craft.item.weapon.WeaponIcons.ICON_CRIT_CHANCE -> "icon_crit_chance";
            case com.stardew.craft.item.weapon.WeaponIcons.ICON_CRIT_POWER -> "icon_crit_power";
            case com.stardew.craft.item.weapon.WeaponIcons.ICON_DEFENSE -> "icon_defense";
            case com.stardew.craft.item.weapon.WeaponIcons.ICON_WEIGHT -> "icon_weight";
            default -> null;
        };
        return name == null ? null : ArchiveKit.gui("weapon_skill/" + name + ".png");
    }

    // ---- furniture (v5 furniture: the four facings, footprint) ------------------------------------------

    private static boolean isFurniture(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem)) return false;
        String type = StardewItemDataApi.getTypeKey(stack);
        return switch (type) {
            case "stardewcraft.type.furniture", "stardewcraft.type.furniture_painting", "stardewcraft.type.furniture_accessory",
                 "stardewcraft.type.special_furniture", "stardewcraft.type.carpet", "stardewcraft.type.festival_decoration" -> true;
            default -> false;
        };
    }

    private static String furnitureGroup(Item item) {
        var tab = FurnitureCatalogueScreen.groupOf(BuiltInRegistries.ITEM.getKey(item).toString());
        return tab == null ? null : tab.name().toLowerCase(Locale.ROOT);
    }

    private static void furniture(ArchiveKit kit, ArchivePage page, int y) {
        ItemStack stack = page.subject();
        BlockState base = ((BlockItem) stack.getItem()).getBlock().defaultBlockState();
        List<BlockState> facings = new ArrayList<>();
        DirectionProperty facing = null;
        for (Property<?> property : base.getProperties()) {
            if (property instanceof DirectionProperty direction && property.getName().equals("facing")) facing = direction;
        }
        if (facing != null) {
            for (Direction dir : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
                if (facing.getPossibleValues().contains(dir)) facings.add(base.setValue(facing, dir));
            }
        }
        if (facings.isEmpty()) facings.add(base);
        boolean seat = "seats".equals(furnitureGroup(stack.getItem()));
        Component right = facings.size() > 1
                ? seat ? tr("seat_facings", facings.size()) : tr("facings", facings.size())
                : seat ? tr("seat") : null;
        y = kit.open(X0, y, CW, SEATS, 16, 16, tr("placing_furn"), right);
        float top = 0, bottom = 0;
        for (BlockState state : facings) {
            float[] b = ArchiveKit.blockBounds(state);
            top = Math.min(top, b[0]);
            bottom = Math.max(bottom, b[1]);
        }
        float cell = (CW - 8) / (float) facings.size();
        float scale = Math.min(Math.min(22f, cell * 0.55f), 40f / Math.max(0.01f, bottom - top));
        int h = Math.round((bottom - top) * scale);
        for (int i = 0; i < facings.size(); i++) {
            float cx = X0 + 4 + cell * i + cell / 2;
            kit.block(facings.get(i), cx, y + 2 - top * scale, scale);
            if (facings.size() > 1) {
                kit.ctext(tr("dir." + facings.get(i).getValue(facing).getName()), Math.round(cx), y + h + 5, kit.theme.sub());
            }
        }
        y = kit.close(y + h + (facings.size() > 1 ? 16 : 6));

        // Footprint and light.
        List<Component[]> rows = new ArrayList<>();
        rows.add(new Component[]{tr("furn_size"), ArchiveKit.upperPart(base) != null ? tr("size_two_tall") : tr("size_one")});
        int light = base.getLightEmission();
        if (light > 0) rows.add(new Component[]{tr("light"), tr("light_level", light)});
        y = kit.open(X0, y, CW, HOUSE, 10, 10, tr("footprint"), null);
        kit.close(kit.rows(X0, y, CW, rows));
    }

    // ---- sources -----------------------------------------------------------------------------------------

    private static Map<Item, List<NodeSource>> rollNodes() {
        JsonObject manifest = json("/data/stardewcraft/mine_node_sources/ordinary_stones.json");
        Map<Item, List<NodeSource>> out = new HashMap<>();
        if (manifest == null) return out;
        RandomSource random = RandomSource.create(4242L);
        for (JsonElement element : manifest.getAsJsonArray("entries")) {
            JsonObject entry = element.getAsJsonObject();
            if (entry.has("implemented") && !entry.get("implemented").getAsBoolean()) continue;
            String sourceId = entry.get("source_id").getAsString();
            Item nodeItem = BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry.get("item").getAsString()));
            if (nodeItem == net.minecraft.world.item.Items.AIR) continue;
            Set<Area> areas = new java.util.TreeSet<>();
            for (JsonElement context : entry.getAsJsonArray("contexts")) areas.addAll(areasOf(context.getAsJsonObject().get("area").getAsString()));
            if (areas.isEmpty()) continue;
            // Roll the node in each area it appears in; a drop's chance is the best area's.
            Map<Item, Set<Area>> where = new HashMap<>();
            Map<Item, Float> chance = new HashMap<>();
            for (Area area : areas) {
                Map<Item, Integer> hits = new HashMap<>();
                int rolls = 240;
                try {
                    for (int i = 0; i < rolls; i++) {
                        var context = new MineStoneMining.Context(sourceId, area.floor, 0, 0, 0, false, false, false, false, false, false, 0, 0, false);
                        Set<Item> once = new java.util.HashSet<>();
                        for (ItemStack drop : MineStoneMining.roll(context, random).drops()) once.add(drop.getItem());
                        for (Item drop : once) hits.merge(drop, 1, Integer::sum);
                    }
                } catch (RuntimeException e) {
                    continue;
                }
                for (var hit : hits.entrySet()) {
                    where.computeIfAbsent(hit.getKey(), k -> new java.util.TreeSet<>()).add(area);
                    chance.merge(hit.getKey(), hit.getValue() / (float) rolls, Math::max);
                }
            }
            for (var drop : where.entrySet()) {
                out.computeIfAbsent(drop.getKey(), k -> new ArrayList<>())
                        .add(new NodeSource(new ItemStack(nodeItem), drop.getValue(), chance.get(drop.getKey())));
            }
        }
        return out;
    }

    private static Set<Area> areasOf(String raw) {
        String s = raw.toLowerCase(Locale.ROOT);
        Set<Area> out = new java.util.TreeSet<>();
        if (s.contains("volcano")) out.add(Area.VOLCANO);
        if (s.contains("island")) out.add(Area.ISLAND);
        if (s.contains("skull")) out.add(Area.SKULL);
        if (s.contains("quarry") && !s.contains("farm")) out.add(Area.QUARRY);
        if (s.contains("farm")) out.add(Area.FARM);
        if (s.contains("frost")) out.add(Area.FROST);
        if (s.contains("lava")) out.add(Area.LAVA);
        if (s.contains("earth")) out.add(Area.EARTH);
        if (out.isEmpty() && s.contains("mine")) out.add(Area.MINES);
        return out;
    }

    private static Map<Item, List<Drop>> readMonsters() {
        Map<Item, List<Drop>> out = new HashMap<>();
        for (ArchiveBeings.MonsterInfo info : ArchiveBeings.monsters().values()) {
            Map<Item, Double> best = new LinkedHashMap<>();
            for (ArchiveBeings.Drop drop : info.drops()) best.merge(drop.stack().getItem(), drop.chance(), Math::max);
            for (var drop : best.entrySet()) out.computeIfAbsent(drop.getKey(), k -> new ArrayList<>()).add(new Drop(info.id(), drop.getValue()));
        }
        return out;
    }

    private static ItemStack sourceItem(String id) {
        try {
            return MonsterSourceLoot.item(id, 1);
        } catch (RuntimeException e) {
            return ItemStack.EMPTY;
        }
    }

    private static JsonObject json(String path) {
        JsonElement element = jsonElement(path);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    private static JsonElement jsonElement(String path) {
        try (InputStream stream = CollectionPages.class.getResourceAsStream(path)) {
            if (stream == null) return null;
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (Exception e) {
            StardewCraft.LOGGER.warn("Archive: cannot read {}", path, e);
            return null;
        }
    }
}
