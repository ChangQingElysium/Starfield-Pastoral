package com.stardew.craft.client.devtools.guiproof;

import com.stardew.craft.Config;
import com.stardew.craft.block.utility.ChestVariant;
import com.stardew.craft.building.runtime.BuildingBounds;
import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.client.building.BuildingObstaclesScreen;
import com.stardew.craft.client.building.BuildingPreviewControlsScreen;
import com.stardew.craft.client.building.BuildingRoutesScreen;
import com.stardew.craft.client.gui.CarpenterMenuScreen;
import com.stardew.craft.client.gui.DesertFestivalRaceHubScreen;
import com.stardew.craft.client.gui.DesertFestivalRaceRoomListScreen;
import com.stardew.craft.client.gui.DesertFestivalRaceRoomScreen;
import com.stardew.craft.client.gui.FarmAdminScreen;
import com.stardew.craft.client.gui.FarmEntryScreen;
import com.stardew.craft.client.gui.SdvConfirmScreen;
import com.stardew.craft.client.gui.WoodenChestScreen;
import com.stardew.craft.client.gui.auction.AuctionBidScreen;
import com.stardew.craft.client.gui.auction.AuctionCreateScreen;
import com.stardew.craft.client.gui.auction.AuctionJoinListScreen;
import com.stardew.craft.client.gui.menu.StardewGameMenuScreen;
import com.stardew.craft.client.gui.overnight.PassOutSummaryScreen;
import com.stardew.craft.client.hud.StardewHudLayoutEditorScreen;
import com.stardew.craft.menu.StardewGameMenu;
import com.stardew.craft.menu.WoodenChestMenu;
import com.stardew.craft.network.payload.DesertFestivalRaceSnapshot;
import com.stardew.craft.network.payload.FarmAdminSyncPayload;
import com.stardew.craft.network.payload.FarmListSyncPayload;
import com.stardew.craft.network.payload.OpenAuctionBidPayload;
import com.stardew.craft.network.payload.OpenAuctionJoinListPayload.AuctionSummary;
import com.stardew.craft.network.payload.OpenBuildingRoutesPayload;
import com.stardew.craft.network.payload.OpenCarpenterMenuPayload;
import com.stardew.craft.network.payload.PassOutPayload;
import com.stardew.craft.player.PassOutService;
import com.stardew.craft.shop.CarpenterBlueprint;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Gallery groups 08–13: auction, desert race rooms, farm admin / entry, building routes / obstacles / preview
 * controls, game-menu leaderboard, HUD editor, item tooltip and the pass-out item list. Sample data follows
 * {@code assets-src/gui/rework-2026-11/redo-original-parts/preview.py} and {@code hud-tooltips/preview.py}.
 */
@OnlyIn(Dist.CLIENT)
final class GuiProofRedoScreens {
    private static final UUID FARM_ALEX = UUID.fromString("3f2a91c0-0000-4000-8000-000000000001");
    private static final UUID FARM_EMILY = UUID.fromString("3f2a91c0-0000-4000-8000-000000000002");
    private static final UUID FARM_SAM = UUID.fromString("3f2a91c0-0000-4000-8000-000000000003");
    private static final UUID FARM_LEAH = UUID.fromString("3f2a91c0-0000-4000-8000-000000000004");

    private GuiProofRedoScreens() { }

    static void register(GuiProofRegistry r) {
        // ---- 08 auction ------------------------------------------------------------------------------------
        r.add("auction_bid", "AuctionBidScreen", () -> new AuctionBidScreen(new OpenAuctionBidPayload(
                "Pierre's Spring Auction", 0, 4, GuiProofKit.stack("gold_bar", 5), "Robin", "Abigail",
                1250, 1300, 95, true)));
        // Today is spring 9, spring 14 (offset 5) is booked; page 1 is the wide calendar + time booking step.
        r.add("auction_create_schedule", "AuctionCreateScreen", () -> new AuctionCreateScreen(9, 600, 1 << 4))
                .then(1, s -> {
                    GuiProofKit.set(s, "dayOffset", 3);
                    GuiProofKit.set(s, "startMinute", 570);
                    GuiProofKit.set(s, "page", 1);
                    GuiProofKit.call(s, "rebuild");
                });
        r.add("auction_join_list", "AuctionJoinListScreen", () -> new AuctionJoinListScreen(List.of(
                new AuctionSummary(GuiProofKit.SAMPLE_UUID, "Pierre's Spring Auction", "Pierre", 12, 570, 4),
                new AuctionSummary(GuiProofKit.SAMPLE_UUID_2, "Robin's Lumber Sale", "Robin", 19, 780, 2))));

        // ---- 09 desert festival race -----------------------------------------------------------------------
        r.add("race_hub", "DesertFestivalRaceHubScreen", () -> new DesertFestivalRaceHubScreen(raceSnapshot()));
        r.add("race_room_list", "DesertFestivalRaceRoomListScreen", () -> new DesertFestivalRaceRoomListScreen(raceSnapshot()));
        r.add("race_room", "DesertFestivalRaceRoomScreen (host view)",
                        () -> new DesertFestivalRaceRoomScreen(raceSnapshot(), "R1"))
                .then(1, s -> {
                    GuiProofKit.set(s, "selectedRacer", 2);
                    GuiProofKit.set(s, "betAmount", 3);
                    GuiProofKit.call(s, "relayout");
                });

        // ---- 10 farm admin / entry -------------------------------------------------------------------------
        r.add("farm_admin", "FarmAdminScreen", () -> new FarmAdminScreen(adminFarms()))
                .then(1, s -> {
                    GuiProofKit.set(s, "selected", FARM_EMILY);
                    GuiProofKit.call(s, "relayout");
                });
        // Built directly with a no-op confirm action: the real one would send a delete request.
        r.add("farm_admin_delete_confirm", "SdvConfirmScreen (FarmAdminScreen)", () -> new SdvConfirmScreen(
                new FarmAdminScreen(adminFarms()), Component.translatable("stardewcraft.farm.admin.delete"),
                List.of(Component.translatable("stardewcraft.farm.admin.delete_confirm", "Emily", "Riverside")),
                null, true, () -> { }));
        r.add("overnight_levelup", "LevelUpMenuScreen", () -> new com.stardew.craft.client.gui.overnight.LevelUpMenuScreen(
                new com.stardew.craft.network.overnight.OvernightSettlementPayload.LevelUpData(0, 3), List.of())).settle(40);
        r.add("overnight_levelup_profession", "LevelUpMenuScreen", () -> new com.stardew.craft.client.gui.overnight.LevelUpMenuScreen(
                new com.stardew.craft.network.overnight.OvernightSettlementPayload.LevelUpData(0, 5), List.of())).settle(40);
        r.add("overnight_shipping", "ShippingMenuScreen", () -> new com.stardew.craft.client.gui.overnight.ShippingMenuScreen(List.of(
                new com.stardew.craft.network.overnight.OvernightSettlementPayload.ShippedItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WHEAT, 24), 0, 25),
                new com.stardew.craft.network.overnight.OvernightSettlementPayload.ShippedItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CARROT, 12), 0, 35),
                new com.stardew.craft.network.overnight.OvernightSettlementPayload.ShippedItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EGG, 6), 1, 50),
                new com.stardew.craft.network.overnight.OvernightSettlementPayload.ShippedItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COD, 3), 2, 75),
                new com.stardew.craft.network.overnight.OvernightSettlementPayload.ShippedItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COPPER_INGOT, 5), 3, 60)),
                new com.stardew.craft.network.overnight.OvernightSettlementPayload.OvernightContext(12, 0, 1, 13, 0, 1, "sunny", false, false, 0), List.of())).settle(100);
        r.add("farm_setup", "FarmSelectionScreen", () -> new com.stardew.craft.client.gui.FarmSelectionScreen());
        r.add("profile_setup", "SdvProfileScreen", () -> new com.stardew.craft.client.gui.SdvProfileScreen());
        r.add("wizard_profile", "SdvProfileScreen", () -> new com.stardew.craft.client.gui.SdvProfileScreen(java.util.UUID.randomUUID()));
        r.add("farm_join_select", "FarmJoinSelectScreen", () -> new com.stardew.craft.client.gui.FarmJoinSelectScreen(List.of(
                new FarmListSyncPayload.FarmEntry(FARM_ALEX, "Alex", "Sunny Acres", "standard", 2, true),
                new FarmListSyncPayload.FarmEntry(FARM_EMILY, "Emily", "Riverside", "riverland", 2, false))));
        r.add("farm_entry", "FarmEntryScreen", () -> new FarmEntryScreen(List.of(
                        new FarmListSyncPayload.FarmEntry(FARM_ALEX, "Alex", "Sunny Acres", "standard", 2, true),
                        new FarmListSyncPayload.FarmEntry(FARM_EMILY, "Emily", "Riverside", "riverland", 2, false),
                        new FarmListSyncPayload.FarmEntry(FARM_SAM, "Sam", "Pinewood", "forest", 1, false),
                        new FarmListSyncPayload.FarmEntry(FARM_LEAH, "Leah", "Hilltop", "standard", 0, false)),
                        "farm_entry_south"))
                .then(1, s -> {
                    GuiProofKit.set(GuiProofKit.get(s, "model"), "selected", FARM_EMILY);
                    GuiProofKit.call(s, "relayout");
                });

        // ---- 11 buildings ----------------------------------------------------------------------------------
        r.add("building_routes", "BuildingRoutesScreen", () -> {
            CarpenterBlueprint coop = new CarpenterBlueprint("stardewcraft:coop", "stardewcraft.robin.blueprint.coop.name",
                    "stardewcraft.robin.blueprint.coop.desc", 4000,
                    List.of(new CarpenterBlueprint.MaterialEntry("stardewcraft:wood_normal", 300),
                            new CarpenterBlueprint.MaterialEntry("stardewcraft:stone", 100)),
                    "stardewcraft:coop_manager", false, 0, false);
            CarpenterMenuScreen catalog = new CarpenterMenuScreen(
                    new OpenCarpenterMenuPayload("stardewcraft:robin", 4820, List.of(coop), 1L, false));
            return new BuildingRoutesScreen(new OpenBuildingRoutesPayload(4820, 4000, 6, 3, 4000,
                    Component.literal("300 × Wood\n100 × Stone"), 1L, new ResourceLocation("stardewcraft:coop")),
                    catalog, coop);
        });
        r.add("building_obstacles", "BuildingObstaclesScreen", () -> new BuildingObstaclesScreen(obstacles()));
        r.add("building_preview_controls", "BuildingPreviewControlsScreen (shows the main-hand item)",
                () -> new BuildingPreviewControlsScreen(InteractionHand.MAIN_HAND));

        // ---- 12 game menu / HUD editor ---------------------------------------------------------------------
        r.add("menu_leaderboard", "StardewGameMenuScreen (leaderboard)", () -> {
                    var inv = GuiProofKit.inventory();
                    return new StardewGameMenuScreen(new StardewGameMenu(GuiProofKit.CONTAINER_ID, inv), inv,
                            Component.translatable("stardewcraft.game_menu.title"));
                })
                .then(2, s -> {
                    int size = (Integer) GuiProofKit.call(s, "tabSize");
                    int x = (Integer) GuiProofKit.call(s, "tabX", 8) + size / 2;
                    int y = (Integer) GuiProofKit.call(s, "tabY") + size / 2;
                    GuiProofKit.click(s, x, y);
                })
                .then(4, s -> {
                    // Same as the options page's leaderboard button: switch page and send the read-only request.
                    GuiProofKit.set(s, "currentOptionsPage", 1);
                    GuiProofKit.set(s, "leaderboardScroll", 0);
                    GuiProofKit.set(s, "leaderboardLastMetricVisible", -1);
                    GuiProofKit.call(s, "requestLeaderboard");
                })
                .settle(30);
        r.add("menu_hud_editor_toolbar", "StardewHudLayoutEditorScreen", () -> new StardewHudLayoutEditorScreen(null))
                .then(1, s -> GuiProofKit.set(s, "selected", Config.HudElement.MAIN));

        // ---- 13 HUD / tooltips -----------------------------------------------------------------------------
        // A client-only wooden chest holding the two tooltip items; the hover mouse sits on the Parsnip Soup.
        r.add("hud_item_tooltip", "SdvTooltipEvents (food tooltip over a client-only chest)", () -> {
                    var inv = GuiProofKit.inventory();
                    WoodenChestMenu menu = WoodenChestMenu.variantClient(GuiProofKit.CONTAINER_ID, inv, ChestVariant.WOOD);
                    GuiProofKit.data(menu, 1, 2 | 4);
                    GuiProofKit.fill(menu, 0, List.of(GuiProofKit.stack("parsnip_soup", 1),
                            GuiProofKit.stack("iridium_sprinkler", 1)));
                    return new WoodenChestScreen(menu, inv, Component.translatable("block.stardewcraft.wooden_chest"));
                })
                .then(2, s -> hoverSlot(s, 0));
        r.manual("hud_messages", "SkillExperienceHud / StardewHudMessageManager / InteractionHintHud",
                "HUD overlays, not a Screen: trigger a level-up, an item pickup and an interaction hint in game and "
                        + "capture with F2 (the runner hides the HUD while shooting).");
        r.add("hud_passout_itemlist", "PassOutSummaryScreen", () -> new PassOutSummaryScreen(new PassOutPayload(
                PassOutService.PassOutType.COMBAT_MINE, 200, List.of(
                        GuiProofKit.stack("copper_ore", 12), GuiProofKit.stack("amethyst", 1),
                        GuiProofKit.stack("parsnip_soup", 1)))));
    }

    private static void hoverSlot(Screen screen, int slotIndex) {
        if (!(screen instanceof WoodenChestScreen chest)) return;
        var slot = chest.getMenu().getSlot(slotIndex);
        int left = (Integer) GuiProofKit.get(chest, "leftPos");
        int top = (Integer) GuiProofKit.get(chest, "topPos");
        GuiProofKit.hover(left + slot.x + 8, top + slot.y + 8);
    }

    private static DesertFestivalRaceSnapshot raceSnapshot() {
        List<DesertFestivalRaceSnapshot.RacerEntry> racers = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            racers.add(new DesertFestivalRaceSnapshot.RacerEntry(i, 0, 0, 0, false, false, false, false, 0, 0, 0));
        }
        int[] pools = {8, 0, 12, 4, 10};
        int[] payouts = {4, 0, 3, 8, 3};
        List<DesertFestivalRaceSnapshot.OddsEntry> odds = new ArrayList<>();
        for (int i = 0; i < 5; i++) odds.add(new DesertFestivalRaceSnapshot.OddsEntry(i, pools[i], payouts[i]));
        List<DesertFestivalRaceSnapshot.RoomEntry> rooms = List.of(
                new DesertFestivalRaceSnapshot.RoomEntry("R1", "Abigail", true, true, false, -1, 34, 3, 4, 5, 0, false, odds),
                new DesertFestivalRaceSnapshot.RoomEntry("R2", "Sam", false, false, false, -1, 120, 6, -1, 0, 0, false, List.of()),
                new DesertFestivalRaceSnapshot.RoomEntry("R3", "Haley", false, true, false, -1, 0, 0, -1, 0, 0, false, List.of()),
                new DesertFestivalRaceSnapshot.RoomEntry("R4", "Alex", false, true, false, -1, 12, 1, -1, 0, 0, false, List.of()),
                new DesertFestivalRaceSnapshot.RoomEntry("R5", "Emily", false, true, false, -1, 4, 1, -1, 0, 0, false, List.of()));
        return new DesertFestivalRaceSnapshot("PRE_RACE", 0, 900, 12, -1, -1, 2, -1, 0, false, true, "",
                racers, rooms);
    }

    private static List<FarmAdminSyncPayload.FarmEntry> adminFarms() {
        BlockPos origin = new BlockPos(120, 64, -32);
        return List.of(
                new FarmAdminSyncPayload.FarmEntry(FARM_ALEX, "Alex", "Sunny Acres", 0, origin, "standard", true, 12, 0, 2),
                new FarmAdminSyncPayload.FarmEntry(FARM_EMILY, "Emily", "Riverside", 1, origin, "riverland", true, 12, 0, 1),
                new FarmAdminSyncPayload.FarmEntry(FARM_SAM, "Sam", "Pinewood", 2, origin, "forest", false, 3, 1, 1),
                new FarmAdminSyncPayload.FarmEntry(FARM_LEAH, "Leah", "Hilltop", 3, origin, "standard", true, 20, 2, 3));
    }

    private static CompoundTag obstacles() {
        BuildingRecord coop = new BuildingRecord(GuiProofKit.SAMPLE_UUID, FARM_ALEX, 0,
                new ResourceLocation("stardewcraft:coop"), BuildingRecord.Mode.PREFAB,
                new ResourceLocation("minecraft:overworld"), new BlockPos(100, 64, -20), new BlockPos(101, 64, -19),
                Direction.SOUTH, new BuildingBounds(new BlockPos(96, 63, -24), new BlockPos(108, 72, -12)),
                BuildingRecord.Phase.READY, 1, BuildingRecord.Residence.VALID, 1L, "");
        ListTag rows = new ListTag();
        rows.add(obstacle("minecraft:stone", 102, 64, -18, 3));
        rows.add(obstacle("minecraft:oak_log", 104, 64, -16, 1));
        rows.add(obstacle("minecraft:grass_block", 99, 63, -20, 7));
        CompoundTag data = new CompoundTag();
        data.put("Building", coop.save());
        data.put("Obstacles", rows);
        return data;
    }

    private static CompoundTag obstacle(String block, int x, int y, int z, int count) {
        CompoundTag row = new CompoundTag();
        row.putString("Block", block);
        row.putInt("X", x);
        row.putInt("Y", y);
        row.putInt("Z", z);
        row.putInt("Count", count);
        return row;
    }
}
