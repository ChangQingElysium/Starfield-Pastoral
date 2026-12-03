package com.stardew.craft.gingerisland;

import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.secretnote.SecretNoteRegistry;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;

/** IslandHut.ShowNutHint in source insertion order. Counted rewards need not have a spoken clue. */
final class HutNutHints {
    record Hint(String name, int count) {}
    record Progress(boolean bridge, boolean west, boolean house, boolean resort, boolean openedCave,
                    boolean readJournal, boolean metGourmand, boolean openedCoconut, boolean helpedBirdie) {}
    record Survey(List<Hint> hints, int missing) {}
    static final Hint QUIET = new Hint("", 0);

    private HutNutHints() {}

    static Hint today(ServerLevel level, UUID id) {
        var server = level.getServer();
        var farm = FarmInstanceRegistry.get(server).getFarmByInstanceId(id);
        if (farm == null) return QUIET;
        var owner = PlayerDataManager.getPlayerData(farm.getOwnerUUID());
        var members = farm.getAllFarmers().stream().map(PlayerDataManager::getPlayerData).toList();
        var journal = SecretNoteRegistry.byVanillaNumber(1001);
        var progress = new Progress(flag(owner,"Island_UpgradeBridge"), flag(owner,"Island_Turtle"),
                flag(owner,"Island_UpgradeHouse"), flag(owner,"Island_Resort"),
                members.stream().anyMatch(m -> flag(m,"islandNorthCaveOpened")),
                journal != null && members.stream().anyMatch(m -> m.hasSeenSecretNote(journal.toString())),
                members.stream().anyMatch(m -> flag(m,"talkedToGourmand")),
                GoldenWalnutData.firstCoconutOpened(server, java.util.Optional.of(id)), flag(owner,"gotBirdieReward"));
        var data = GoldenWalnutData.get(server, id);
        return select(data, progress, server.overworld().getSeed(), StardewTimeManager.get().getAbsoluteDay() - 1);
    }

    private static boolean flag(PlayerStardewData farmer, String key) {
        return farmer.hasMailFlag(key) || farmer.hasMailFlagForTomorrow(key);
    }

    static Hint select(GoldenWalnutData data, Progress progress, long seed, int day) {
        var hints = survey(data, progress).hints();
        var saved = data.parrotHint(day);
        if (saved.isEmpty() && !hints.isEmpty()) {
            var rng = StardewDeterministicRandom.createFromDoubles(seed, day * 642d, 0, 0, 0);
            var choice = hints.get(rng.nextInt(hints.size()));
            data.rememberParrotHint(day, choice.name);
            return choice;
        }
        return hints.stream().filter(h -> h.name.equals(saved)).findFirst().orElse(QUIET);
    }

    private static int missing(GoldenWalnutData data, String... keys) {
        int remaining = 0;
        for (var key : keys) if (!data.isCollected(key)) remaining++;
        return remaining;
    }

    private static int quota(GoldenWalnutData data, String key, int max) {
        return Math.max(0, max - data.limitedDrops(key));
    }

    static Survey survey(GoldenWalnutData data, Progress p) {
        var hints = new ArrayList<Hint>();
        int north = missing(data,"Bush_IslandNorth_13_33","Bush_IslandNorth_5_30");
        if (north > 0) hints.add(new Hint("VolcanoLava",0));
        int dig = missing(data,"Buried_IslandNorth_19_39");
        if (dig > 0 && p.bridge) hints.add(new Hint("BuriedArch",0));
        north += missing(data,"Bush_IslandNorth_4_42","Bush_IslandNorth_45_38","Bush_IslandNorth_47_40");
        int museum = missing(data,"IslandLeftPlantRestored","IslandRightPlantRestored","IslandBatRestored","IslandFrogRestored")
                + 6 * missing(data,"IslandCenterSkeletonRestored") + 3 * missing(data,"IslandSnakeRestored");
        if (museum > 0 && p.openedCave) hints.add(new Hint("Arch",0));
        int otherDig = missing(data,"Buried_IslandNorth_19_13","Buried_IslandNorth_57_79","Buried_IslandNorth_54_21",
                "Buried_IslandNorth_42_77","Buried_IslandNorth_62_54","Buried_IslandNorth_26_81");
        dig += otherDig;
        if (otherDig > 0) hints.add(new Hint("NorthBuried",dig));
        north += dig + missing(data,"Bush_IslandNorth_20_26","Bush_IslandNorth_9_84","Bush_IslandNorth_56_27","Bush_IslandSouth_31_5");
        if (north > 0) hints.add(new Hint("NorthHidden",north));
        int tree = missing(data,"TreeNut");
        if (tree > 0) hints.add(new Hint("HutTree",0));
        int tiger = quota(data,"TigerSlimeNut",1);
        if (tiger > 0 && p.west) hints.add(new Hint("TigerSlime",0));
        int westDig = missing(data,"Buried_IslandWest_21_81","Buried_IslandWest_62_76","Buried_IslandWest_39_24",
                "Buried_IslandWest_88_14","Buried_IslandWest_43_74","Buried_IslandWest_30_75");
        if (westDig > 0) hints.add(new Hint("WestBuried",westDig));
        int mussels = 5 - data.musselDrops();
        if (mussels > 0 && p.west) hints.add(new Hint("MusselStone",mussels));
        int crops = quota(data,"IslandFarming",5);
        if (crops > 0 && p.house) hints.add(new Hint("IslandFarming",crops));
        int west = 3 * missing(data,"IslandWestCavePuzzle") + missing(data,"SandDuggy") + tiger + westDig
                + missing(data,"Bush_IslandWest_104_3","Bush_IslandWest_31_24","Bush_IslandWest_38_56","Bush_IslandWest_75_29",
                "Bush_IslandWest_64_30","Bush_IslandWest_54_18","Bush_IslandWest_25_30","Bush_IslandWest_15_3");
        if (west > 0 && p.west) hints.add(new Hint("WestHidden",west));
        int fish = quota(data,"IslandFishing",5);
        if (fish > 0) hints.add(new Hint("IslandFishing",fish));
        int chests = quota(data,"VolcanoNormalChest",1) + quota(data,"VolcanoRareChest",1);
        if (chests > 0) hints.add(new Hint("VolcanoTreasure",chests));
        int barrels = quota(data,"VolcanoBarrel",5);
        if (barrels > 0) hints.add(new Hint("VolcanoBarrel",barrels));
        int stones = data.remainingVolcanoMiningNuts();
        if (stones > 0) hints.add(new Hint("VolcanoMining",stones));
        int monsters = quota(data,"VolcanoMonsterDrop",5);
        if (monsters > 0) hints.add(new Hint("VolcanoMonsters",monsters));
        int journals = quota(data,"Island_N_BuriedTreasureNut",1) + quota(data,"Island_W_BuriedTreasureNut",1)
                + quota(data,"Island_W_BuriedTreasureNut2",1) + 5 * missing(data,"Mermaid") + missing(data,"TreeNutShot");
        if (journals > 0 && p.readJournal) hints.add(new Hint("Journal",journals));
        int southeast = missing(data,"Buried_IslandSouthEastCave_36_26","Buried_IslandSouthEast_25_17");
        if (southeast > 0 && p.resort) hints.add(new Hint("SouthEastBuried",southeast));
        int pool = missing(data,"StardropPool");
        if (pool > 0 && p.resort) hints.add(new Hint("StardropPool",0));
        int summit = missing(data,"Bush_Caldera_28_36","Bush_Caldera_9_34");
        if (summit > 0) hints.add(new Hint("Caldera",0));
        int frogs = 5 * missing(data,"IslandGourmand1","IslandGourmand2","IslandGourmand3");
        if (frogs > 0 && p.metGourmand) hints.add(new Hint("Gourmand",0));
        int shrine = 5 * missing(data,"IslandShrinePuzzle");
        if (shrine > 0) hints.add(new Hint("IslandShrine",0));
        if (!p.openedCoconut) hints.add(new Hint("GoldenCoconut",0));
        int silent = missing(data,"Bush_CaptainRoom_2_4","Bush_IslandEast_17_37","Bush_IslandShrine_23_34")
                + 3 * missing(data,"BananaShrine") + quota(data,"Darts",3) + (p.helpedBirdie ? 0 : 5);
        return new Survey(List.copyOf(hints), museum + north + tree + west + mussels + crops + fish + chests + barrels
                + stones + monsters + journals + southeast + pool + summit + frogs + shrine + silent + (p.openedCoconut ? 0 : 1));
    }
}
