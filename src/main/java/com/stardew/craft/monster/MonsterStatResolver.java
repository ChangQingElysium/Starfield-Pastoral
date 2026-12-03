package com.stardew.craft.monster;

import com.stardew.craft.combat.MonsterStats;
import net.minecraft.util.RandomSource;

/** Monster.parseMonsterInfo's progression pass; species modifiers are applied afterwards. */
public final class MonsterStatResolver {
    private MonsterStatResolver() {}
    public record Resolved(int initialHealth, MonsterStats combat) {}
    public static Resolved base(MonsterDefinition definition, MonsterSpawnContext context, RandomSource random) {
        int health = definition.health(), damage = definition.damage(), resilience = definition.resilience();
        float miss = definition.missChance();
        if (definition.mineMonster() && context.bottomReached()) {
            resilience += resilience / 2;
            miss = Math.min(1, miss * 2);
            health += random.nextInt(health);
            damage += damage / 2 > 0 ? random.nextInt(damage / 2) : 0;
        }
        return new Resolved(health, MonsterStats.builder().damage(damage).resilience(resilience)
                .missChance(miss).experience(definition.experience()).build());
    }

    /** Monster.BuffForAdditionalDifficulty, after a species applies its constructor modifiers. */
    public static Resolved dangerous(int health, MonsterStats stats, int difficulty) {
        if (difficulty <= 0) return new Resolved(health, stats);
        int damage = towardMinimum((int)(stats.getDamage() * (1 + difficulty * .25F)), 20 * difficulty);
        // Non-attacking monsters retain zero contact damage.
        if (stats.getDamage() == 0) damage = 0;
        int boostedHealth = towardMinimum((int)(health * (1 + difficulty * .5F)), 200 + 300 * difficulty);
        return new Resolved(boostedHealth, MonsterStats.builder().damage(damage)
                .resilience(stats.getResilience() * (1 + difficulty)).missChance(stats.getMissChance())
                .experience(stats.getExperience()).isDangerous(true).build());
    }

    private static int towardMinimum(int value, int target) {
        return value < target ? value + (target - value) / 2 : value;
    }
}
