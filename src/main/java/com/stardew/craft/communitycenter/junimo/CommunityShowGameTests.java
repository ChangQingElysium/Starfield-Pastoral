package com.stardew.craft.communitycenter.junimo;

import com.stardew.craft.communitycenter.cutscene.AreaRestoreCutscene;
import com.stardew.craft.communitycenter.restore.CCAreaRegistry;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.communitycenter.state.RoomRestoration;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.junimo.JunimoEntity;
import com.stardew.craft.interior.PlayerInteriorAllocator;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.Objects;
import java.util.UUID;

@GameTestHolder("stardewcraft_cc_show")
@PrefixGameTestTemplate(false)
public final class CommunityShowGameTests {
    @GameTest(templateNamespace = "stardewcraft_cc_show", template = "ring_utilities")
    public static void noticeRequiresEveryRoom(GameTestHelper h) {
        var flags = new HashSet<String>();
        for (int i = 0; i < 6; i++) flags.add(CCStoryFlags.areaFlag(i));
        h.assertTrue(CCStoryFlags.finishedCommunityCenter(flags::contains), "missing restored notice");
        for (int i = 0; i < 6; i++) {
            String flag = CCStoryFlags.areaFlag(i);
            flags.remove(flag);
            h.assertTrue(!CCStoryFlags.finishedCommunityCenter(flags::contains), "early notice without " + flag);
            flags.add(flag);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_cc_show", template = "ring_utilities")
    public static void helperPalette(GameTestHelper h) {
        var random = RandomSource.create(7391);
        var colors = new HashSet<Integer>();
        int white = 0;
        for (int i = 0; i < 200000; i++) {
            int color = JunimoSpawner.helperColor(random);
            colors.add(color);
            if (color == 0xffffff) white++;
        }
        h.assertTrue(colors.size() == 17 && white > 0 && white < 60, "repair palette or nested white roll");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_cc_show", template = "ring_utilities", timeoutTicks = 1500)
    public static void repairAndCarry(GameTestHelper h) {
        var level = Objects.requireNonNull(h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY));
        h.assertTrue(!com.stardew.craft.time.StardewTimePauseService.shouldPauseLevel(level),
                "Run this isolated suite with -PnpcHeadlessScheduleTest=true so the empty valley ticks");
        var owner = UUID.randomUUID();
        var origin = PlayerInteriorAllocator.get(level).ensureCCLoaded(level, owner);
        int area = 1;
        var note = CCAreaRegistry.getArea(area).noteWorldPos(origin);
        JunimoSpawner.spawnIdleJunimos(level, owner, origin);
        var resident = JunimoSpawner.resident(level, origin, area);
        h.assertTrue(resident != null, "missing crafts room resident");
        resident.retreat();
        h.assertTrue(!resident.isPickable(), "hidden resident intercepts clicks");
        var actor = JunimoSpawner.spawnBundleCarrier(level, note, area, 2, origin);
        h.assertTrue(actor == resident && actor.isHolding(), "delivery replaced the resident");
        h.assertTrue(actor == JunimoSpawner.spawnBundleCarrier(level, note, area, 3, origin), "duplicate delivery");
        CommunityCenterSavedData.get().markAreaComplete(owner, area);
        RoomRestoration.queue(owner, area, 2);
        AreaRestoreCutscene.start(level, area, owner);
        for (int i = 0; i < 20; i++) AreaRestoreCutscene.tick();
        var hall = JunimoSpawner.hall(origin);
        h.assertTrue(level.getEntitiesOfClass(JunimoEntity.class, hall).size() == 1, "premature arrivals");
        for (int i = 0; i < 60; i++) AreaRestoreCutscene.tick();
        var helpers = level.getEntitiesOfClass(JunimoEntity.class, hall, j -> j != actor);
        h.assertTrue(!helpers.isEmpty() && helpers.stream().allMatch(j -> j.getAlpha() == 1 && !j.isPickable()), "repair arrivals");
        for (int i = 0; i < 170; i++) AreaRestoreCutscene.tick();
        h.assertTrue(RoomRestoration.needsRepair(owner, area), "room changed before message ended");
        AreaRestoreCutscene.tick();
        h.assertTrue(!RoomRestoration.needsRepair(owner, area) && helpers.stream().allMatch(JunimoEntity::isRemoved), "repair transition");
        var position = actor.position();
        for (int i = 0; i < 20; i++) AreaRestoreCutscene.tick();
        h.assertTrue(actor.getTags().contains("cc_star_1") && actor.position().equals(position), "delivery handoff jumped");
        var ordinary = JunimoSpawner.spawnBundleCarrier(level,
                CCAreaRegistry.getArea(5).noteWorldPos(origin), 5, 4, origin);
        h.assertTrue(ordinary != null && ordinary.isHolding(), "ordinary handoff");
        h.runAfterDelay(1350, () -> h.fail("delivery stalled at " + actor.position().subtract(origin.getCenter())
                + " and " + ordinary.position().subtract(origin.getCenter()) + ", ticks " + actor.tickCount));
        boolean[] fetched = {false};
        h.onEachTick(() -> {
            if (!fetched[0] && actor.getHoldingType() == JunimoEntity.HOLDING_STAR) {
                fetched[0] = true;
                com.stardew.craft.StardewCraft.LOGGER.info("[CC-SHOW] Fetched star after {} actor ticks", actor.tickCount);
            }
            if (!RoomRestoration.pending(owner) && !ordinary.isHolding()) {
                h.assertTrue(ordinary.isAlive() && ordinary.getTags().contains("cc_idle_5"), "ordinary resident lost");
                h.assertTrue(level.getBlockEntity(origin.offset(34, 1, 8)) instanceof
                        com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity plaque
                        && plaque.getNumberOfStars() == 1, "wrong fireplace count");
                h.assertTrue(fetched[0] && actor.isAlive() && !actor.isHolding(), "star skipped or resident lost");
                com.stardew.craft.StardewCraft.LOGGER.info("[CC-SHOW] Both deliveries complete after {} actor ticks", actor.tickCount);
                h.succeed();
            }
        });
    }
}
