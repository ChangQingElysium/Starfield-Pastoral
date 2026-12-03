package com.stardew.craft.client.devtools.guiproof;

import com.stardew.craft.block.decor.FurnitureCatalogueBlock;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.NpcFriendshipClientCache;
import com.stardew.craft.client.gingerisland.OfficeDonationScreen;
import com.stardew.craft.client.gui.BobberStyleScreen;
import com.stardew.craft.client.gui.CookingPotScreen;
import com.stardew.craft.client.gui.DecorationSelectionScreen;
import com.stardew.craft.client.gui.DesertFestivalRaceSingleBetScreen;
import com.stardew.craft.client.gui.DesertFestivalRaceWatchScreen;
import com.stardew.craft.client.gui.DesertFestivalShadyGuyScreen;
import com.stardew.craft.client.gui.FurnitureCatalogueScreen;
import com.stardew.craft.client.gui.SofaColorSelectionScreen;
import com.stardew.craft.client.gui.arcade.RailArcadeScreen;
import com.stardew.craft.client.gui.menu.StardewNpcProfileScreen;
import com.stardew.craft.client.gui.specialorder.ClientSpecialOrderBoardData;
import com.stardew.craft.client.gui.specialorder.SpecialOrdersBoardScreen;
import com.stardew.craft.deco.DecorationStyle;
import com.stardew.craft.deco.DecorationStyleRegistry;
import com.stardew.craft.deco.DecorationType;
import com.stardew.craft.fishing.network.BobberMenuPayload;
import com.stardew.craft.gingerisland.OfficeDonations;
import com.stardew.craft.menu.CookingPotMenu;
import com.stardew.craft.minigame.rail.RailArcade;
import com.stardew.craft.minigame.rail.RailRun;
import com.stardew.craft.network.payload.DesertFestivalRaceSnapshot;
import com.stardew.craft.network.payload.OpenDecorationScreenPayload;
import com.stardew.craft.shop.ShopItemEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 07_adopt_*: the remaining adopt-original screens and keep-screen fixes (adopt-rest/preview.py). */
@OnlyIn(Dist.CLIENT)
final class GuiProofAdoptScreens {
    /** Never a real arcade seat / board token, so the LEAVE / KEEP packets these screens send are ignored server-side. */
    private static final long FAKE_SEAT = Long.MIN_VALUE + 0x5D;

    private GuiProofAdoptScreens() { }

    static void register(GuiProofRegistry r) {
        r.manual("adopt_emote_wheel", "EmoteWheelScreen",
                "closes itself on the first tick unless the emote-wheel key is physically held (EmoteWheelClient reads "
                        + "GLFW key state) and sends EmoteUsePayload for the hovered emote on release; hold the key and press F2");

        r.add("adopt_decoration_wallpaper", "DecorationSelectionScreen", GuiProofAdoptScreens::decoration);

        r.add("adopt_sofa_color", "SofaColorSelectionScreen",
                () -> new SofaColorSelectionScreen(dyeableTarget(), 7));

        r.add("adopt_cooking_pot", "CookingPotScreen", () -> new CookingPotScreen(
                new CookingPotMenu(GuiProofKit.CONTAINER_ID, GuiProofKit.inventory()), GuiProofKit.inventory(),
                Component.translatable("stardewcraft.cooking.title")));


        r.add("adopt_race_single_bet", "DesertFestivalRaceSingleBetScreen",
                () -> new DesertFestivalRaceSingleBetScreen(raceSnapshot("PRE_RACE", "")));

        // Skip the three intro pages (each is a "continue" answer) straight to the sabotage question.
        r.add("adopt_shady_guy", "DesertFestivalShadyGuyScreen",
                () -> new DesertFestivalShadyGuyScreen(raceSnapshot("PRE_RACE", "")))
                .then(1, screen -> {
                    GuiProofKit.set(screen, "introPage", 3);
                    GuiProofKit.call(screen, "relayout");
                });

        r.add("adopt_desert_race_watch", "DesertFestivalRaceWatchScreen",
                () -> new DesertFestivalRaceWatchScreen(raceSnapshot("GO", "Race_Go")));

        r.add("adopt_rail_arcade_menu", "RailArcadeScreen", () -> railArcade(1260));

        // A run as RailArcade.sync(RUN) starts it, without the START packet: endless mode, real-time simulation.
        r.add("adopt_rail_arcade_play", "RailArcadeScreen", () -> railArcade(1260))
                .then(1, screen -> {
                    GuiProofKit.set(screen, "runId", 1L);
                    GuiProofKit.set(screen, "simulation", new RailRun(20261126L, RailRun.Mode.ENDLESS));
                    GuiProofKit.set(screen, "lastNanos", System.nanoTime());
                    GuiProofKit.set(screen, "remainder", 0D);
                    GuiProofKit.set(screen, "view", railView("PLAY"));
                })
                .settle(30);

        // 31 of 40 styles unlocked (fishSpecies 60), style 5 selected; token is random, so removed()'s packet is ignored.
        r.add("adopt_bobber_style", "BobberStyleScreen",
                () -> new BobberStyleScreen(new BobberMenuPayload(GuiProofKit.SAMPLE_UUID, 4, 60, true)));

        r.add("adopt_furniture_catalogue_tabs", "FurnitureCatalogueScreen", () -> {
            List<ShopItemEntry> items = FurnitureCatalogueBlock.buildCatalogueItems();
            return new FurnitureCatalogueScreen(items, ClientPlayerDataCache.getMoney());
        });

        r.add("adopt_npc_profile_letterbg", "StardewNpcProfileScreen", () -> {
            var abigail = new NpcFriendshipClientCache.Entry("abigail", true, true, 1250, 5, 1, false, true, 1, false, 0, false, com.stardew.craft.npc.runtime.SocialRelationship.SINGLE);
            var sam = new NpcFriendshipClientCache.Entry("sam", true, true, 600, 2, 0, false, false, 2, false, 0, false, com.stardew.craft.npc.runtime.SocialRelationship.SINGLE);
            return new StardewNpcProfileScreen(null, abigail, List.of(abigail, sam));
        });

        CompoundTag[] savedBoard = new CompoundTag[1];
        r.add("adopt_special_orders_qi", "SpecialOrdersBoardScreen", () -> new SpecialOrdersBoardScreen(qiBoardData()))
                .before(() -> {
                    savedBoard[0] = ClientSpecialOrderBoardData.snapshot();
                    ClientSpecialOrderBoardData.replace(qiBoardData());
                })
                .after(() -> {
                    if (savedBoard[0] != null) ClientSpecialOrderBoardData.replace(savedBoard[0]);
                    savedBoard[0] = null;
                });

        // Donation page, no bones donated yet. KEEP packets every 20 ticks carry a random token and are ignored.
        r.add("adopt_office_donation", "OfficeDonationScreen", () -> construct(OfficeDonationScreen.class,
                new OfficeDonations.Panel(GuiProofKit.SAMPLE_UUID_2, OfficeDonations.DONATE, 0, List.of())));
    }

    // ---- decoration ----------------------------------------------------------------------------------------------

    private static Screen decoration() {
        List<OpenDecorationScreenPayload.DecorationOption> options = new ArrayList<>();
        List<DecorationStyle> styles = DecorationStyleRegistry.getStyles(DecorationType.WALLPAPER);
        for (int i = 0; i < styles.size(); i++) {
            DecorationStyle s = styles.get(i);
            boolean unlocked = i != 41 && i != 42 && i != 57;
            options.add(new OpenDecorationScreenPayload.DecorationOption(s.id(), s.texture().toString(), s.texWidth(),
                    s.texHeight(), s.sourceX(), s.sourceY(), s.sourceWidth(), s.sourceHeight(), unlocked,
                    s.unlockHintKey(), s.sortOrder()));
        }
        options.sort(Comparator.comparing((OpenDecorationScreenPayload.DecorationOption o) -> !o.unlocked())
                .thenComparingInt(OpenDecorationScreenPayload.DecorationOption::sortOrder));
        String current = styles.size() > 5 ? styles.get(5).id() : DecorationStyleRegistry.getDefaultStyleId(DecorationType.WALLPAPER);
        return new DecorationSelectionScreen(new OpenDecorationScreenPayload(DecorationType.WALLPAPER.name(),
                BlockPos.ZERO, current, options, -1));
    }

    // ---- sofa ----------------------------------------------------------------------------------------------------

    /**
     * The colour picker previews the block at its target position. Uses the block under the crosshair, else the
     * nearest block with a "color" property (sofa / furniture) within 8 blocks, else the player's feet.
     */
    private static BlockPos dyeableTarget() {
        Minecraft mc = Minecraft.getInstance();
        HitResult hit = mc.hitResult;
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) return block.getBlockPos();
        BlockPos origin = mc.player.blockPosition();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-8, -3, -8), origin.offset(8, 3, 8))) {
            var state = mc.level.getBlockState(pos);
            boolean colored = state.getProperties().stream()
                    .anyMatch(p -> p instanceof IntegerProperty && p.getName().equals("color"));
            if (!colored) continue;
            double d = pos.distSqr(origin);
            if (d < bestDist) {
                bestDist = d;
                best = pos.immutable();
            }
        }
        return best != null ? best : origin;
    }

    // ---- desert festival race --------------------------------------------------------------------------------------

    /** Three racers (the server's RACER_COUNT) at the start line, as DesertFestivalRaceService places them. */
    private static DesertFestivalRaceSnapshot raceSnapshot(String state, String announce) {
        List<DesertFestivalRaceSnapshot.RacerEntry> racers = new ArrayList<>();
        int[] indices = {0, 2, 4};
        for (int i = 0; i < indices.length; i++) {
            float x = 44.5F * 64F - (state.equals("GO") ? i * 40F : 0F);
            float y = (37.5F - i) * 64F;
            racers.add(new DesertFestivalRaceSnapshot.RacerEntry(indices[i], x, y, 3, i % 2 == 0, false, false,
                    false, 0F, state.equals("GO") ? 0.1F * (i + 1) : 0F, 0));
        }
        return new DesertFestivalRaceSnapshot(state, 0, 1000, 12, -1, -1, -1, -1, 0, false, true, announce,
                racers, List.of());
    }

    // ---- rail arcade ----------------------------------------------------------------------------------------------

    private static Screen railArcade(int best) {
        return construct(RailArcadeScreen.class,
                new RailArcade.State(FAKE_SEAT, 0L, RailArcade.Phase.OPEN, RailRun.Mode.ENDLESS, 0L, 0, best));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object railView(String name) {
        try {
            Class<?> view = Class.forName(RailArcadeScreen.class.getName() + "$View");
            return Enum.valueOf((Class) view, name);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("guiproof: RailArcadeScreen.View not found", e);
        }
    }

    // ---- special orders (Qi board) ----------------------------------------------------------------------------------

    private static CompoundTag qiBoardData() {
        CompoundTag qi = new CompoundTag();
        qi.putInt("Balance", 42);
        qi.putBoolean("AcceptedThisRefresh", false);
        ListTag available = new ListTag();
        available.add(qiOrder("QiChallenge_crop", "ginger.qi.crop", 7, 10));
        available.add(qiOrder("QiChallenge_danger_in_the_deep", "ginger.qi.danger_in_the_deep", 7, 20));
        qi.put("Available", available);
        qi.put("Active", new ListTag());
        CompoundTag root = new CompoundTag();
        root.putBoolean("OpenQiBoard", true);
        root.putBoolean("Unlocked", true);
        root.put("QiBoard", qi);
        return root;
    }

    private static CompoundTag qiOrder(String id, String key, int daysLeft, int gems) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Id", id);
        tag.putString("Requester", "Qi");
        tag.putString("TitleKey", key + ".title");
        tag.putString("TextKey", key + ".description");
        tag.putInt("DaysLeft", daysLeft);
        tag.putBoolean("Accepted", false);
        tag.putBoolean("Complete", false);
        tag.putBoolean("Failed", false);
        tag.putBoolean("RewardClaimed", true);
        tag.put("RandomValues", new CompoundTag());
        tag.put("Objectives", new ListTag());
        tag.putInt("RewardMoney", 0);
        tag.putInt("QiGems", gems);
        return tag;
    }

    // ---- reflection for private (payload-only) constructors -------------------------------------------------------

    private static Screen construct(Class<? extends Screen> type, Object arg) {
        try {
            for (Constructor<?> c : type.getDeclaredConstructors()) {
                if (c.getParameterCount() == 1 && c.getParameterTypes()[0].isInstance(arg)) {
                    c.setAccessible(true);
                    return (Screen) c.newInstance(arg);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("guiproof: cannot construct " + type.getSimpleName(), e);
        }
        throw new IllegalStateException("guiproof: no " + type.getSimpleName() + "(" + arg.getClass().getSimpleName() + ")");
    }
}
