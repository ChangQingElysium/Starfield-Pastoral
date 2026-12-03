package com.stardew.craft.monster;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.enchantment.StardewEnchantments;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import java.util.ArrayList;
import java.util.List;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor;

/** Bat(77377) extra drop selection. Called independently for Burglar's second roll. */
final class HauntedSkullLoot {
    private static final String[] CLOTHES = {"baggy_pants", "skull_shirt", "skeleton_shirt",
            "dark_highlight_shirt", "dark_bandana_shirt", "relaxed_fit_pants"};

    private HauntedSkullLoot() {}

    static List<ItemStack> roll(ServerLevel level, ServerPlayer player, boolean winter, RandomSource random) {
        var loot = new ArrayList<ItemStack>();
        if (random.nextDouble() < .1429) {
            switch (random.nextInt(11)) {
                case 0 -> {
                    int choice = random.nextInt(CLOTHES.length);
                    // Some qualified clothing identities still need actual wearable assets.
                    var clothes = MonsterSourceLoot.item("stardewcraft:" + CLOTHES[choice], 1);
                    if (!clothes.isEmpty() && (choice == 0 || choice == 5)) {
                        PortItemData.set(clothes, DataComponents.DYED_COLOR, new DyedItemColor(0x696969, true));
                    }
                    if (!clothes.isEmpty()) loot.add(clothes);
                }
                case 1 -> {
                    var sword = new ItemStack(ModItems.DARK_SWORD.get());
                    sword.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                            .getOrThrow(StardewEnchantments.VAMPIRIC).value(), 1);
                    loot.add(sword);
                }
                case 2 -> add(loot, "288");
                case 3 -> loot.add(new ItemStack(ModItems.RUBY_RING.get()));
                case 4 -> loot.add(new ItemStack(ModItems.AQUAMARINE_RING.get()));
                case 5 -> {
                    do { add(loot, "768"); add(loot, "769"); } while (random.nextDouble() < .33);
                }
                case 6 -> add(loot, "581");
                case 7 -> add(loot, "582");
                case 8 -> add(loot, "725");
                case 9 -> add(loot, "86");
                case 10 -> add(loot, vaultCompleted(level, player) ? "275" : "749");
            }
            return loot;
        }
        if (random.nextDouble() < .25 && winter) {
            do { add(loot, "273"); } while (random.nextDouble() < .4);
        }
        if (random.nextDouble() < .01) {
            add(loot, random.nextBoolean() ? "stardewcraft:cursed_mannequin_male" : "stardewcraft:cursed_mannequin_female");
        }
        if (random.nextDouble() < .001502) add(loot, "279");
        return loot;
    }

    private static boolean vaultCompleted(ServerLevel level, ServerPlayer player) {
        if (player == null) return false;
        var farm = FarmInstanceRegistry.get(level.getServer()).getFarmForPlayer(player.getUUID());
        var master = farm == null ? player.getUUID() : farm.getOwnerUUID();
        return PlayerDataManager.getPlayerData(master).hasMailFlag(CCStoryFlags.CC_VAULT);
    }

    private static void add(List<ItemStack> loot, String item) {
        var stack = MonsterSourceLoot.item(item, 1);
        if (!stack.isEmpty()) loot.add(stack);
    }
}
