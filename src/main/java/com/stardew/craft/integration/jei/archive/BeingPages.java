package com.stardew.craft.integration.jei.archive;

import com.google.gson.JsonObject;
import com.stardew.craft.api.v1.npc.StardewNpcProfiles;
import com.stardew.craft.client.ClientArchiveCatalog;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.NpcFriendshipClientCache;
import com.stardew.craft.client.gui.archive.ArchiveKit;
import com.stardew.craft.client.gui.archive.ArchiveTheme;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.npc.runtime.SocialRelationship;
import com.stardew.craft.npc.runtime.VanillaGiftTasteResolver;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.CW;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X0;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X1;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.tr;

/** v5 villager and monster pages: a portrait / our 3D model in the header, then friendship, gifts, stats, drops. */
final class BeingPages {
    private static final ResourceLocation HEART = ArchiveKit.gui("common/social_heart_filled.png");
    private static final ResourceLocation HEART0 = ArchiveKit.gui("common/social_heart_empty.png");
    private static final ResourceLocation TALK = ArchiveKit.gui("common/social_talk_icon.png");
    private static final ResourceLocation GIFT = ArchiveKit.gui("common/social_gift_icon.png");
    private static final ResourceLocation HOUSE = ArchiveKit.gui("common/skills_house_icon.png");
    private static final ResourceLocation COMBAT = ArchiveKit.gui("common/skill_icon_combat.png");
    private static final ResourceLocation COIN = ArchiveKit.gui("common/gold_coin_1_6.png");
    private static final ResourceLocation STAR = ArchiveKit.gui("common/skills_stardrop_icon_1_6.png");

    private BeingPages() {
    }

    static boolean isBeing(ArchivePage page) {
        return page.data() instanceof ArchiveBeings.Villager || page.data() instanceof ArchiveBeings.Monster;
    }

    static void draw(ArchiveKit kit, ArchivePage page) {
        int y = header(kit, page);
        if (page.data() instanceof ArchiveBeings.Villager villager) villager(kit, villager.id(), y);
        else if (page.data() instanceof ArchiveBeings.Monster monster) monster(kit, monster.id(), y);
    }

    // ---- header (v5 header with portrait=True / our model, no seal) -------------------------------------

    private static int header(ArchiveKit kit, ArchivePage page) {
        Component name;
        List<ArchiveKit.Chip> chips = new ArrayList<>();
        if (page.data() instanceof ArchiveBeings.Villager v) {
            name = ArchiveBeings.villagerName(v.id());
            var entry = NpcFriendshipClientCache.findByNpcId(v.id());
            var profile = StardewNpcProfiles.resolve(v.id()).map(d -> d.profile()).orElse(null);
            boolean datable = profile != null && profile.datable();
            if (entry != null && entry.relationship() != null && (datable || entry.relationship() != SocialRelationship.SINGLE)) {
                boolean male = profile == null || profile.gender() == 0;
                boolean love = entry.dating() || entry.married() || entry.relationship() == SocialRelationship.ENGAGED;
                String status = Component.translatable(entry.relationship().label(male)).getString().replaceAll("^[（(\\s]+|[）)\\s]+$", "");
                chips.add(new ArchiveKit.Chip(Component.literal(status), love ? HEART : null, love ? 7 : 0, love ? 6 : 0));
            }
            chips.add(new ArchiveKit.Chip(tr("villager")));
        } else {
            ArchiveBeings.Monster m = (ArchiveBeings.Monster) page.data();
            name = ArchiveBeings.monsterName(m.id());
            chips.add(new ArchiveKit.Chip(tr("monster")));
            ArchiveBeings.MonsterInfo info = ArchiveBeings.monsters().get(m.id());
            if (info != null && info.mine()) chips.add(new ArchiveKit.Chip(tr("area.mines")));
        }
        return plaqueHeader(kit, name, chips, () -> {
            if (page.data() instanceof ArchiveBeings.Villager v) {
                ArchiveBeings.drawFace(kit.g, v.id(), X0 + 5, 12);
            } else {
                // Fitted by hitbox, which is often bigger than the model (bats), so draw a size up and clip to the slot.
                var pose = kit.g.pose();
                org.joml.Matrix4f m = pose.last().pose();
                org.joml.Vector3f a = m.transformPosition(new org.joml.Vector3f(X0 + 4, 11, 0));
                org.joml.Vector3f b = m.transformPosition(new org.joml.Vector3f(X0 + 22, 29, 0));
                kit.g.enableScissor(Math.round(a.x), Math.round(a.y), Math.round(b.x), Math.round(b.y));
                pose.pushPose();
                pose.translate(0, 0, 100);
                ArchiveBeings.drawMonster(kit.g, ((ArchiveBeings.Monster) page.data()).id(), X0 + 13, 27, 17);
                pose.popPose();
                kit.g.disableScissor();
            }
        });
    }

    /**
     * The page header: a plaque with a 20 slot (the face is drawn 16 px inside it at X0+5, 12), the name once at 1x
     * (two lines at most) and the chips under it; {@code sealed} leaves room for the shipped seal at the right.
     */
    static int plaqueHeader(ArchiveKit kit, Component name, List<ArchiveKit.Chip> chips, Runnable face) {
        return plaqueHeader(kit, name, chips, face, false);
    }

    static int plaqueHeader(ArchiveKit kit, Component name, List<ArchiveKit.Chip> chips, Runnable face, boolean sealed) {
        int nx = X0 + 28, room = (sealed ? X1 - 22 : X1 - 4) - nx;
        Component plain = Component.literal(name.getString());
        int nameLines = Math.min(2, Math.max(1, kit.lineCount(plain, room)));
        int chipY = 12 + 10 * nameLines + 1;
        int plaqueBottom = Math.max(34, chipY + (chips.isEmpty() ? 0 : kit.chipsHeight(nx, X1 - 3, chips)) + 4);
        kit.plaque(X0 - 1, 7, CW + 2, plaqueBottom - 7);
        kit.slot(X0 + 3, 10, 20);
        face.run();
        kit.wrap(plain, nx, nameLines == 1 && chips.isEmpty() ? 16 : 12, room, kit.nameColour(name), nameLines, 10);
        if (!chips.isEmpty()) kit.chips(nx, chipY, X1 - 3, chips, kit.theme.sub());
        if (sealed) kit.seal(X1 - 20, 10);
        kit.bottom = Math.max(kit.bottom, plaqueBottom);
        return plaqueBottom + 5;
    }

    // ---- villager (v5 villager) --------------------------------------------------------------------------

    private static void villager(ArchiveKit kit, String id, int y) {
        var entry = NpcFriendshipClientCache.findByNpcId(id);
        int max = entry != null && entry.married() ? 14 : 10;
        int hearts = entry == null ? 0 : Math.min(max, entry.hearts());
        boolean met = entry != null && entry.met();
        y = kit.open(X0, y, CW, HEART, 7, 6, tr("friendship"), met ? Component.literal(hearts + " / " + max) : null);
        if (!met) {
            y = kit.wrap(tr("not_met"), X0 + 4, y, CW - 8, kit.theme.hint(), 2, 10);
            y = kit.close(y + 2);
        } else {
            int perRow = Math.max(5, (CW - 8) / 9);
            int rowsOfHearts = (max + perRow - 1) / perRow;
            for (int i = 0; i < max; i++) {
                kit.icon(i < hearts ? HEART : HEART0, X0 + 4 + (i % perRow) * 9, y + 1 + (i / perRow) * 9, 7, 6);
            }
            Component points = tr("points", entry.points());
            int px = X0 + 4 + Math.min(max, perRow) * 9 + 4;
            if (rowsOfHearts == 1 && px + kit.width(points) <= X1 - 4) {
                kit.text(points, px, y, kit.theme.hint());
                y += 12;
            } else {
                y += rowsOfHearts * 9 + 2;
                kit.text(points, X0 + 4, y, kit.theme.hint());
                y += 12;
            }
            List<Component[]> rows = new ArrayList<>();
            MutableComponent today = Component.empty().append(entry.talkedToday() ? tr("talked") : tr("not_talked"))
                    .append(" · ").append(entry.giftedToday() ? tr("gifted") : tr("not_gifted"));
            rows.add(new Component[]{tr("today"), today});
            if (entry.canReceiveGifts()) rows.add(new Component[]{tr("this_week"), tr("gifts_week", entry.giftsThisWeek(), 2)});
            y = kit.close(kit.rows(X0, y, CW, rows));
        }

        // Basics: birthday (our NPC events data).
        String[] birthday = birthdayOf(id);
        if (birthday != null) {
            List<Component[]> rows = new ArrayList<>();
            rows.add(new Component[]{tr("birthday"), tr("birthday_day", Component.translatable("stardewcraft.season." + birthday[0]), birthday[1])});
            y = kit.open(X0, y, CW, HOUSE, 10, 10, tr("basics"), null);
            int top = y;
            y = kit.rows(X0, y, CW, rows);
            int season = java.util.Arrays.asList(ArchiveTheme.SEASONS).indexOf(birthday[0]);
            if (season >= 0) kit.icon(ArchiveKit.gui(birthday[0] + ".png"), X1 - 16, top, 12, 8);
            y = kit.close(y);
        }

        // Loved and liked gifts from our gift-taste data; unknown ones show as "?" until revealed.
        ClientArchiveCatalog.Snapshot catalog = ClientArchiveCatalog.snapshot();
        if (!catalog.synced()) return;
        List<ItemStack> loved = new ArrayList<>(), liked = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Map<String, Integer>> row : catalog.tastesByItem().entrySet()) {
            Integer taste = row.getValue().get(id);
            if (taste == null || (taste != ClientArchiveCatalog.LOVED && taste != ClientArchiveCatalog.LIKED)) continue;
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(row.getKey()));
            if (stack.isEmpty()) continue;
            (taste == ClientArchiveCatalog.LOVED ? loved : liked).add(stack);
        }
        java.util.Comparator<ItemStack> byName = java.util.Comparator.comparing(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).getPath());
        loved.sort(byName);
        liked.sort(byName);
        int knownCount = 0;
        for (ItemStack s : loved) if (revealed(id, s)) knownCount++;
        y = kit.open(X0, y, CW, GIFT, 14, 12, tr("loved_gifts"), tr("known", knownCount, loved.size()), knownCount < loved.size() || ItemArchiveCategory.spoilers() ? ItemArchiveCategory.spoilers() : null);
        y = giftSlots(kit, id, loved, y);
        y = kit.close(y);
        if (!liked.isEmpty()) {
            int likedKnown = 0;
            for (ItemStack s : liked) if (revealed(id, s)) likedKnown++;
            y = kit.open(X0, y, CW, GIFT, 14, 12, tr("liked_gifts"), tr("known", likedKnown, liked.size()), likedKnown < liked.size() || ItemArchiveCategory.spoilers() ? ItemArchiveCategory.spoilers() : null);
            y = giftSlots(kit, id, liked, y);
            kit.close(y);
        }
    }

    private static int giftSlots(ArchiveKit kit, String npc, List<ItemStack> items, int y) {
        if (items.isEmpty()) {
            kit.text(tr("none"), X0 + 4, y, kit.theme.hint());
            return y + 12;
        }
        int perRow = Math.max(1, (CW - 6) / 20);
        // Known gifts first, so the revealed ones read as a set.
        List<ItemStack> ordered = new ArrayList<>();
        for (ItemStack s : items) if (known(npc, s)) ordered.add(s);
        for (ItemStack s : items) if (!known(npc, s)) ordered.add(s);
        int knownCount = 0;
        for (ItemStack s : items) if (known(npc, s)) knownCount++;
        int unknown = items.size() - knownCount;
        // A long tail of unknown gifts folds into one "?" cell with its count instead of rows of question marks.
        boolean fold = unknown > perRow * 2;
        int cells = fold ? knownCount + 1 : ordered.size();
        for (int i = 0; i < cells; i++) {
            int x = X0 + 4 + (i % perRow) * 20, yy = y + (i / perRow) * 20;
            kit.slot(x, yy, 18);
            if (i < knownCount) kit.item(ordered.get(i), x + 1, yy + 1, 1f);
            else kit.text(Component.literal("?"), x + 7, yy + 5, kit.theme.colour("hi"));
            if (fold && i == knownCount) {
                kit.wrap(tr("unknown_n", unknown), x + 22, yy + 5, X1 - 4 - x - 22, kit.theme.hint(), 1, 10);
            }
        }
        return y + ((cells + perRow - 1) / perRow) * 20;
    }

    private static boolean known(String npc, ItemStack stack) {
        return ItemArchiveCategory.spoilers() || revealed(npc, stack);
    }

    /** Really revealed in play (the "known n / m" count stays honest when spoilers are shown). */
    private static boolean revealed(String npc, ItemStack stack) {
        return ClientPlayerDataCache.hasRevealedGiftTaste(npc, VanillaGiftTasteResolver.objectToken(stack));
    }

    private static String[] birthdayOf(String npcId) {
        try {
            JsonObject root = NpcDataRegistry.clientEvents().get("npc_birthdays");
            if (root == null || !root.has("birthdays")) return null;
            var element = root.getAsJsonObject("birthdays").get(npcId.toLowerCase(Locale.ROOT));
            if (element == null || !element.isJsonObject()) return null;
            JsonObject data = element.getAsJsonObject();
            String season = data.get("season").getAsString().toLowerCase(Locale.ROOT);
            int day = data.get("day").getAsInt();
            if (!java.util.Arrays.asList(ArchiveTheme.SEASONS).contains(season) || day < 1 || day > 28) return null;
            return new String[]{season, String.valueOf(day)};
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ---- monster (v5 monster) ----------------------------------------------------------------------------

    private static void monster(ArchiveKit kit, String id, int y) {
        ArchiveBeings.MonsterInfo info = ArchiveBeings.monsters().get(id);
        if (info == null) return;
        // Stats flow inline like v5 ("生命 24  伤害 5  防御 1  经验 3"), wrapping when a language is wide.
        y = kit.open(X0, y, CW, COMBAT, 10, 10, tr("stats"), null);
        int x = X0 + 4;
        Component[][] stats = {{tr("health"), Component.literal(String.valueOf(info.health()))},
                {tr("damage"), Component.literal(String.valueOf(info.damage()))},
                {tr("defense"), Component.literal(String.valueOf(info.defense()))},
                {tr("experience"), Component.literal(String.valueOf(info.experience()))}};
        for (Component[] stat : stats) {
            int w = kit.width(stat[0]) + 3 + kit.width(stat[1]);
            if (x > X0 + 4 && x + w > X1 - 4) {
                x = X0 + 4;
                y += 12;
            }
            x += kit.text(stat[0], x, y, kit.theme.sub()) + 3;
            x += kit.text(stat[1], x, y, kit.theme.txt()) + 9;
        }
        y = kit.close(y + 12);

        // Drops: our item, name, chance and a small bar (square-root scaled, like v5).
        y = kit.open(X0, y, CW, COIN, 14, 13, tr("drops"), tr("per_kill"));
        y -= 4;
        if (info.drops().isEmpty()) {
            kit.text(tr("none"), X0 + 4, y + 4, kit.theme.hint());
            y += 16;
        }
        for (int i = 0; i < info.drops().size(); i++) {
            ArchiveBeings.Drop drop = info.drops().get(i);
            Component chance = Component.literal(percent(drop.chance()));
            int cw = kit.width(chance);
            int barW = 30, barX = X1 - 4 - cw - 4 - barW;
            boolean withBar = barX - (X0 + 23) >= 40;
            int tx = X0 + 23, tw = (withBar ? barX - 4 : X1 - 4 - cw - 4) - tx;
            Component name = drop.stack().getHoverName();
            int lines = Math.min(2, Math.max(1, kit.lineCount(name, tw)));
            int h = lines == 1 ? 18 : 22;
            if (i % 2 == 1) kit.g.fill(X0 + 1, y - 1, X0 + CW - 1, y + h - 1, kit.theme.colour("strip"));
            int iy = y + (h - 18) / 2;
            kit.item(drop.stack(), X0 + 4, iy, 1f);
            kit.wrap(name, tx, lines == 1 ? iy + 5 : y + 1, tw, kit.theme.txt(), 2, 10);
            if (withBar) kit.bar(barX, iy + 6, barW, (float) Math.sqrt(drop.chance()), kit.theme.colour("acc"));
            kit.rtext(chance, X1 - 4, iy + 5, kit.theme.hint());
            y += h;
        }
        y = kit.close(y + 2);

        // Adventurer's Guild slayer goal.
        ArchiveBeings.SlayerGoal goal = ArchiveBeings.goalOf(info);
        if (goal == null) return;
        Component goalName = goal.nameKey().isEmpty() ? Component.literal(goal.id()) : Component.translatable(goal.nameKey());
        y = kit.open(X0, y, CW, STAR, 11, 11, tr("slayer"), goalName);
        int rx = goal.reward().isEmpty() ? X1 - 4 : X1 - 4 - 18;
        int ty = kit.wrap(tr("slayer_kills", goal.kills()), X0 + 4, y + 4, rx - 4 - X0 - 4, kit.theme.txt(), 3, 10);
        if (!goal.reward().isEmpty()) kit.item(goal.reward(), X1 - 4 - 16, y, 1f);
        kit.close(Math.max(ty, y + 18) + 2);
    }

    static String percent(double chance) {
        if (chance >= 0.995) return "100%";
        if (chance >= 0.1) return Math.round(chance * 100) + "%";
        return String.format(Locale.ROOT, chance >= 0.01 ? "%.1f" : "%.2f", chance * 100).replaceFirst("\\.?0+$", "") + "%";
    }
}
