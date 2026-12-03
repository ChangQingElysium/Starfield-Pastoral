package com.stardew.craft.mining;

import java.util.Set;
import net.minecraft.network.chat.Component;

/** Stable mine-monster identities and their client-resolved display names. */
public final class MineMonsterNames {
    private static final String TRANSLATION_PREFIX =
            "entity.stardewcraft.mine_monster.";

    public static final Set<String> ALL_IDS = Set.of(
            "green_slime", "tiger_slime",
            "frost_jelly",
            "sludge",
            "prismatic_slime",
            "bat",
            "frost_bat",
            "lava_bat",
            "magma_sprite", "magma_sparker",
            "iridium_bat",
            "haunted_skull",
            "rock_crab",
            "truffle_crab",
            "lava_crab",
            "iridium_crab", "false_magma_cap", "stick_bug",
            "duggy", "magma_duggy",
            "dust_sprite",
            "grub",
            "bug",
            "armored_bug",
            "fly",
            "ghost",
            "carbon_ghost",
            "putrid_ghost",
            "skeleton",
            "skeleton_mage",
            "rock_golem",
            "wilderness_golem",
            "iridium_golem",
            "metal_head", "hot_head", "lava_lurk", "dwarvish_sentry", "spiker",
            "shadow_brute",
            "shadow_sniper",
            "shadow_shaman",
            "squid_kid", "blue_squid", "leaper",
            "mummy",
            "serpent",
            "royal_serpent",
            "pepper_rex",
            "big_slime",
            "mutant_grub",
            "mutant_fly"
    );


    private MineMonsterNames() {
    }

    public static String translationKey(String monsterId) {
        if (!ALL_IDS.contains(monsterId)) {
            throw new IllegalArgumentException(
                    "Unknown mine monster id: " + monsterId);
        }
        return TRANSLATION_PREFIX + monsterId;
    }

    public static Component displayName(String monsterId) {
        return Component.translatable(translationKey(monsterId));
    }

}
