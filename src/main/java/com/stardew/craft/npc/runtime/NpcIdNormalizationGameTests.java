package com.stardew.craft.npc.runtime;

import com.stardew.craft.blockentity.FriendshipDoorBlockEntity;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.npc.NpcIds;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.npc.data.NpcModelOwnership;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Refactor guard (docs/refactor-roadmap-2026-12.md, step 1a). The reference functions below are verbatim
 * copies of the per-class helpers that {@link NpcIds} replaced; every caller must keep its old answer.
 */
@GameTestHolder("stardewcraft_npc_runtime")
@PrefixGameTestTemplate(false)
public final class NpcIdNormalizationGameTests {
    private NpcIdNormalizationGameTests() {
    }

    // VanillaGiftTasteResolver, ShopInteractionBindings, FriendshipDoorBlockEntity, StardewNpcProfileScreen,
    // FestivalNpcActorRuntime and the private canonical() of six festival services.
    private static String oldNullAsEmpty(String npcId) {
        return npcId == null ? "" : npcId.trim().toLowerCase(Locale.ROOT);
    }

    // NpcRoutePlanner.canonicalNpcId (minus its cache) and StardewGameMenuScreen.normalizeNpcId.
    private static String oldBlankAsEmpty(String npcId) {
        if (npcId == null || npcId.isBlank()) {
            return "";
        }
        return npcId.trim().toLowerCase(Locale.ROOT);
    }

    // CombatRescueCutsceneCoordinator.normalizeOptionalNpcId.
    private static String oldCombatRescueOptional(String npcId) {
        if (npcId == null || npcId.isBlank()) {
            return null;
        }
        String normalized = npcId.trim().toLowerCase(Locale.ROOT);
        if (!normalized.matches("[a-z0-9_.:-]+")) {
            return null;
        }
        return normalized;
    }

    // NpcModelOwnership.normalize.
    private static String oldModelOwnership(String id) {
        String value = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        return value.startsWith("stardewcraft:") ? value.substring(13) : value;
    }

    // EventActorEntity.normalizeNpcId.
    private static String oldEventActor(String id) {
        String normalized = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        String ownNamespace = "stardewcraft" + ":";
        if (normalized.startsWith(ownNamespace)) {
            normalized = normalized.substring(ownNamespace.length());
        }
        return normalized.matches("[a-z0-9_./-]+") ? normalized : "";
    }

    private static List<String> corpus() {
        Set<String> ids = new LinkedHashSet<>(NpcDataRegistry.capabilities().keySet());
        ids.addAll(NpcModelOwnership.nativeIds());
        ids.addAll(List.of("abigail", "lewis", "leo", "governor", "linus", "mister_qi", "dwarf"));
        List<String> inputs = new ArrayList<>();
        inputs.add(null);
        inputs.addAll(List.of("", " ", "\t", " ", "   ", " abigail", "İsa", "STRASSE", "ẞ",
                "stardewcraft:", "minecraft:villager", "Stardewcraft:Sam", "sam!", "sam/../x", "a b"));
        for (String id : ids) {
            String upper = id.toUpperCase(Locale.ROOT);
            inputs.addAll(List.of(id, upper, " " + id + " ", "\t" + upper + "\n", "stardewcraft:" + id,
                    " STARDEWCRAFT:" + upper, "minecraft:" + id, id + " ", " " + id));
        }
        return inputs;
    }

    private static void expectSame(GameTestHelper helper, String name, List<String> inputs,
                                   Function<String, String> before, Function<String, String> after) {
        for (String input : inputs) {
            String expected = before.apply(input);
            String actual = after.apply(input);
            helper.assertTrue(Objects.equals(expected, actual),
                    name + " changed for [" + input + "]: " + expected + " -> " + actual);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_npc_runtime", template = "ring_utilities")
    public static void sharedNpcIdHelpersKeepEveryCallersOldAnswer(GameTestHelper helper) throws Exception {
        List<String> inputs = corpus();
        helper.assertTrue(inputs.size() > 100, "NPC registry was empty; the corpus would prove nothing");

        expectSame(helper, "canonical", inputs, NpcIdNormalizationGameTests::oldNullAsEmpty, NpcIds::canonical);
        expectSame(helper, "canonicalOrEmptyIfBlank", inputs,
                NpcIdNormalizationGameTests::oldBlankAsEmpty, NpcIds::canonicalOrEmptyIfBlank);
        expectSame(helper, "NpcRoutePlanner.canonicalNpcId", inputs,
                NpcIdNormalizationGameTests::oldBlankAsEmpty, NpcRoutePlanner::canonicalNpcId);
        expectSame(helper, "canonicalOrNullIfBlank", inputs,
                input -> input == null || input.isBlank() ? null : oldBlankAsEmpty(input), NpcIds::canonicalOrNullIfBlank);
        expectSame(helper, "withoutModNamespace", inputs,
                NpcIdNormalizationGameTests::oldModelOwnership, NpcIds::withoutModNamespace);
        expectSame(helper, "EventActorEntity.normalizeNpcId", inputs,
                NpcIdNormalizationGameTests::oldEventActor, EventActorEntity::normalizeNpcId);

        Method rescue = com.stardew.craft.cutscene.server.CombatRescueCutsceneCoordinator.class
                .getDeclaredMethod("normalizeOptionalNpcId", String.class);
        rescue.setAccessible(true);
        expectSame(helper, "CombatRescue.normalizeOptionalNpcId", inputs,
                NpcIdNormalizationGameTests::oldCombatRescueOptional, input -> {
                    try {
                        return (String) rescue.invoke(null, input);
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                });

        List<String> nonNull = inputs.stream().filter(Objects::nonNull).toList();
        Set<String> doorExpected = new LinkedHashSet<>();
        for (String input : nonNull) {
            String value = oldNullAsEmpty(input);
            if (!value.isBlank()) doorExpected.add(value);
        }
        helper.assertTrue(List.copyOf(doorExpected).equals(FriendshipDoorBlockEntity.normalizeNpcIds(nonNull)),
                "FriendshipDoorBlockEntity.normalizeNpcIds changed");
        helper.succeed();
    }
}
