package com.stardew.craft.menu;

import com.google.gson.Gson;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.inventory.InventoryTrashPolicy;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@GameTestHolder("stardewcraft_utility_facing")
@PrefixGameTestTemplate(false)
public final class TailoringCatalogGameTests {
    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = "ring_utilities")
    public static void registeredIngredientsSewTheEntireOrderedCatalog(GameTestHelper h) throws Exception {
        List<TailoringRecipes.Recipe> recipes;
        try (var reader = new InputStreamReader(Objects.requireNonNull(TailoringCatalogGameTests.class
                .getResourceAsStream("/data/stardewcraft/tailoring/recipes.json")), StandardCharsets.UTF_8)) {
            recipes = List.of(new Gson().fromJson(reader, TailoringRecipes.Recipe[].class));
        }
        var farmer = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "CatalogTailor"));
        var feedByTag = java.util.Map.of(List.of("item_cloth"), ModItems.CLOTH.toStack(),
                List.of("item_lucky_purple_shorts"), ModItems.LUCKY_PURPLE_SHORTS.toStack());
        var spools = new HashMap<TailoringRecipes.Recipe, ItemStack>();
        for (String namespace : List.of("stardewcraft", "minecraft")) {
            for (var id : BuiltInRegistries.ITEM.keySet()) {
                if (!id.getNamespace().equals(namespace)) continue;
                var spool = BuiltInRegistries.ITEM.get(id).getDefaultInstance();
                if (spool.isEmpty() || !InventoryTrashPolicy.canTrash(spool)) continue;
                var spoolTags = TailoringRecipes.tags(spool);
                for (var row : recipes) {
                    if (spools.containsKey(row) || !spoolTags.containsAll(row.SecondItemTags())) continue;
                    var feed = feedByTag.get(row.FirstItemTags());
                    if (row.equals(TailoringRecipes.match(feed, spool))) spools.put(row, spool);
                }
            }
        }
        var missing = new ArrayList<String>();
        record Sewing(TailoringMenu menu, TailoringRecipes.Recipe row, List<String> outputs) {}
        var started = new ArrayList<Sewing>();
        var data = PlayerDataManager.getPlayerData(farmer);
        for (var row : recipes) {
            var spool = spools.get(row);
            if (spool == null) {
                // All eight original flowers hit an earlier specific or seasonal row. Preserve the
                // generic dress fallback for additional flowers without changing the crocus shirt.
                if (!row.SecondItemTags().equals(List.of("flower_item")) || !"(P)2".equals(row.CraftedItemId())) {
                    missing.add((recipes.indexOf(row) + 1) + " " + row.SecondItemTags());
                }
                continue;
            }
            for (int sex = 0; sex <= 1; sex++) {
                data.setProfile("CatalogTailor", "Catalog", sex);
                var menu = new TailoringMenu(1, farmer.getInventory());
                var feed = feedByTag.get(row.FirstItemTags()).copy();
                h.assertTrue(menu.acceptsIngredient(0, feed), "Feed rejected for " + row);
                menu.getSlot(0).set(feed);
                h.assertTrue(menu.acceptsIngredient(1, spool), "Spool rejected for " + row);
                menu.getSlot(1).set(spool.copyWithCount(1));
                var outputs = row.outputs(sex == 1);
                h.assertTrue(menu.validRecipe() && outputs.stream().allMatch(id -> TailoringRecipes.result(id) != null),
                        "Unresolved candidate for " + row);
                h.assertTrue(menu.clickMenuButton(farmer, 0), "Could not start " + row);
                started.add(new Sewing(menu, row, outputs));
            }
        }
        h.assertTrue(missing.isEmpty(), "No matching physical material for rows " + missing);
        h.runAfterDelay(TailoringMenu.SEW_TICKS, () -> {
            for (var sewing : started) {
                var menu = sewing.menu();
                menu.broadcastChanges();
                var product = menu.getCarried();
                h.assertTrue(sewing.outputs().stream().anyMatch(id -> product.is(TailoringRecipes.result(id)) && data.hasMailFlag("tailored_" + id))
                        && menu.getSlot(0).getItem().isEmpty() && menu.getSlot(1).getItem().isEmpty() == sewing.row().SpendRightItem(),
                        "Wrong product, consumption or personal record for " + sewing.row());
                menu.setCarried(ItemStack.EMPTY);
                menu.getSlot(1).set(ItemStack.EMPTY);
                menu.removed(farmer);
            }
            h.succeed();
        });
    }
}
