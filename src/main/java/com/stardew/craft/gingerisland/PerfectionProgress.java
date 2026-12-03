package com.stardew.craft.gingerisland;

import com.stardew.craft.data.OriginalCollectionRequirements;
import com.stardew.craft.block.utility.WizardBuildingKind;
import com.stardew.craft.data.VanillaObjectCatalog;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.shop.MonsterSlayerGoalRegistry;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.ToIntFunction;

/** Server-owned report matching the vanilla weights and the highest member per personal entry. */
final class PerfectionProgress {
    private static final int WALNUT_TOTAL = 130;
    private static final int MAX_FARMER_LEVEL = 25;
    private static final Set<String> SOURCE_MONSTER_GOALS = Set.of("Slimes", "Shadows", "Bats", "Skeletons",
            "Insects", "Duggy", "DustSpirits", "Crabs", "Mummies", "Dinos", "Serpents", "FlameSpirits");
    private static final OriginalCollectionRequirements REQUIRED = OriginalCollectionRequirements.INSTANCE;
    private static final List<VanillaObjectCatalog.Entry> SHIPPING = VanillaObjectCatalog.entriesForCollection(0).stream()
            .filter(row -> row.category() != -7 && row.category() != -2).toList();
    private static final List<VanillaObjectCatalog.Entry> FISH = VanillaObjectCatalog.entriesForCollection(1);

    enum Format { PERCENT, COUNT, COMPLETE }

    enum Entry {
        SHIPPING(15, Format.PERCENT), OBELISKS(4, Format.COUNT), GOLD_CLOCK(10, Format.COMPLETE),
        MONSTERS(10, Format.COMPLETE), FRIENDS(11, Format.PERCENT), FARMER(5, Format.COUNT),
        STARDROPS(10, Format.COMPLETE), COOKING(10, Format.PERCENT), CRAFTING(10, Format.PERCENT),
        FISH(10, Format.PERCENT), WALNUTS(5, Format.COUNT);

        final int weight;
        final Format format;

        Entry(int weight, Format format) {
            this.weight = weight;
            this.format = format;
        }

        String key() { return name().toLowerCase(Locale.ROOT); }
    }

    record Row(Entry entry, int value, int target, UUID player) {
        Row {
            value = com.stardew.craft.port.PortJava.clamp(value, 0, target);
        }

        int percent() { return target == 0 ? 0 : value * 100 / target; }
        float contribution() { return target == 0 ? 0 : entry.weight * (value / (float) target); }
        boolean complete() { return target > 0 && value == target; }
    }

    record Report(List<Row> rows) {
        Report { rows = List.copyOf(rows); }

        private float naturalFraction() {
            float total = 0;
            for (var row : rows) total += row.contribution();
            return total / 100f;
        }

        double naturalPercent() { return naturalFraction() * 100f; }

        boolean perfectWith(int waivers) { return naturalFraction() + waivers * .01f >= 1f; }

        int percentShown() { return (int) Math.floor(naturalPercent()); }
    }

    private PerfectionProgress() {}

    static Report read(ServerLevel level, FarmInstance farm, EnumSet<WizardBuildingKind> built, UUID viewer) {
        var players = new LinkedHashSet<UUID>();
        if (viewer != null && farm.isFarmer(viewer)) players.add(viewer);
        players.add(farm.getOwnerUUID());
        players.addAll(farm.getMembers());

        var friendship = NpcFriendshipDataManager.get(level);
        var monsterGoals = MonsterSlayerGoalRegistry.getAllGoals().stream()
                .filter(goal -> SOURCE_MONSTER_GOALS.contains(goal.goalKey())).toList();
        int obelisks = (int) built.stream().filter(kind -> !kind.isJunimoHut() && !kind.isGoldClock()).count();
        int walnuts = GoldenWalnutData.get(level.getServer(), farm.getInstanceId()).found();
        var accounts = new ArrayList<Farmer>();
        for (UUID id : players) {
            var data = PlayerDataManager.get().getData(id);
            if (data != null) accounts.add(new Farmer(id, data));
        }
        return new Report(List.of(
                highest(accounts, Entry.SHIPPING, SHIPPING.size(),
                        f -> count(SHIPPING, f.data().getShippedBasic())),
                new Row(Entry.OBELISKS, obelisks, 4, null),
                new Row(Entry.GOLD_CLOCK, farm.hasGoldClock() || built.contains(WizardBuildingKind.GOLD_CLOCK) ? 1 : 0, 1, null),
                highest(accounts, Entry.MONSTERS, 1, f -> monsterGoals.size() == SOURCE_MONSTER_GOALS.size()
                        && monsterGoals.stream().allMatch(goal -> f.data().getMonsterKills(goal.goalKey()) >= goal.requiredKills()) ? 1 : 0),
                highest(accounts, Entry.FRIENDS, REQUIRED.friends().size(), f -> (int) REQUIRED.friends().entrySet().stream()
                        .filter(required -> friendship.getPointsForNpc(f.id(), required.getKey()) >= required.getValue()).count()),
                highest(accounts, Entry.FARMER, MAX_FARMER_LEVEL, f -> farmerLevel(f.data())),
                highest(accounts, Entry.STARDROPS, 1, f -> foundStardrops(f.data()) ? 1 : 0),
                highest(accounts, Entry.COOKING, REQUIRED.cooking().size(), f -> (int) REQUIRED.cooking().stream()
                        .filter(id -> f.data().isRecipeUnlocked(id) && f.data().getRecipeCraftCount(id) > 0).count()),
                highest(accounts, Entry.CRAFTING, REQUIRED.crafting().size(), f -> (int) REQUIRED.crafting().stream()
                        .filter(id -> f.data().getRecipeCraftCount(id) > 0).count()),
                highest(accounts, Entry.FISH, FISH.size(), f -> count(FISH, f.data().getCaughtFishIds())),
                new Row(Entry.WALNUTS, walnuts, WALNUT_TOTAL, null)
        ));
    }

    private static Row highest(List<Farmer> farmers, Entry entry, int target, ToIntFunction<Farmer> measure) {
        var best = new Row(entry, 0, target, null);
        var shown = best;
        for (var farmer : farmers) {
            var row = new Row(entry, measure.applyAsInt(farmer), target, farmer.id());
            if (row.value() > best.value()) best = row;
            // The source totals use fractions, while the name on percentage lines
            // follows whole-percent ties and starts with the viewer.
            if (entry.format == Format.PERCENT && row.percent() > shown.percent()) shown = row;
        }
        return entry.format == Format.PERCENT ? new Row(entry, best.value(), target, shown.player()) : best;
    }

    private static int count(List<VanillaObjectCatalog.Entry> rows, Set<String> ids) {
        return (int) rows.stream().filter(row -> ids.contains(row.key())
                || ids.stream().anyMatch(id -> VanillaObjectCatalog.matchesItemId(row, id))).count();
    }

    private static int farmerLevel(PlayerStardewData data) {
        int sum = data.getRawSkillLevel(SkillType.FARMING) + data.getRawSkillLevel(SkillType.FISHING)
                + data.getRawSkillLevel(SkillType.FORAGING) + data.getRawSkillLevel(SkillType.MINING)
                + data.getRawSkillLevel(SkillType.COMBAT);
        return sum / 2;
    }

    private static boolean foundStardrops(PlayerStardewData data) {
        return data.getStardropsConsumed() >= 7 || data.hasMailFlag("gotMaxStamina")
                || List.of("CF_Fair", "CF_Fish", "CF_Mines", "CF_Sewer", "museumComplete", "CF_Spouse", "CF_Statue")
                .stream().allMatch(flag -> data.hasMailFlag(flag) || data.hasMailFlagForTomorrow(flag));
    }

    private record Farmer(UUID id, PlayerStardewData data) {}

}
