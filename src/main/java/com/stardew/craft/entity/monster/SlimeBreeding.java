package com.stardew.craft.entity.monster;

import com.stardew.craft.combat.MonsterStats;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.farm.SlimeHutchRoom;
import com.stardew.craft.farm.SlimeIncubation;
import com.stardew.craft.monster.MonsterFactory;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

/** GreenSlime courtship: 3-tile search, pursuing male/avoiding female, 2-second contact, 2-minute growth. */
public final class SlimeBreeding {
    private final GreenSlimeEntity owner;
    private int readyMs, childhoodMs, contactMs = 2000;
    private UUID partner;
    private boolean avoiding;
    private float adultScale = 1;
    SlimeBreeding(GreenSlimeEntity owner) { this.owner = owner; }
    boolean adult() { return childhoodMs <= 0; }
    void initialize() { readyMs = 1000 + owner.getRandom().nextInt(119000); }
    void adultScale(float scale) { adultScale=scale;owner.growth(scale); }
    void child() { childhoodMs = 120000; owner.growth(Math.max(.2F, adultScale - .4F)); }
    void advanceDay() {
        if (childhoodMs > 0) childhoodMs /= 2;
        if (readyMs > 0) readyMs /= 2;
        owner.growth(Math.max(.2F, adultScale - .4F * childhoodMs / 120000F));
        owner.syncAntenna();
    }

    public static void night(ServerLevel level, SlimeHutchRoom room, int day) {
        var data = BuildingWorldData.get(level.getServer());
        // The outer loop spends one attempt. mateWith also spends one, even if no child fits.
        while (data.hutch(room.id()).matings() > 0) {
            var current = data.hutch(room.id());
            var residents = room.residents(level);
            if (residents.size() > 1 && residents.size() < SlimeHutchRoom.CAPACITY) {
                var first = residents.get(level.random.nextInt(residents.size()));
                if (first.breeding().adult()) {
                    for (int radius = 1; radius < 10; radius++) {
                        var box = new net.minecraft.world.phys.AABB(first.blockPosition()).inflate(radius, 2, radius);
                        var other = residents.stream().filter(s -> !s.position().equals(first.position())
                                && box.intersects(s.getBoundingBox())).findFirst().orElse(null);
                        if (other == null || other.male() == first.male() || !other.breeding().adult()) continue;
                        first.breeding().reproduce(level, other, day);
                        first.breeding().stop();
                        other.breeding().stop();
                        break;
                    }
                }
            }
            data.updateHutchDay(room.id(), current.lastDay(), data.hutch(room.id()).matings() - 1);
        }
    }

    byte signal() {
        if (partner == null) return 0;
        return (byte) (avoiding ? 2 : 1);
    }

    private void clearPartner() {
        partner = null;
        avoiding = false;
        contactMs = 2000;
    }

    private void stop() {
        clearPartner();
        readyMs = 120000;
    }

    // Separation and death break the link without charging the survivor a mating cooldown.
    void separate() {
        var mate = partner();
        clearPartner();
        if (mate != null && owner.getUUID().equals(mate.breeding().partner)) mate.breeding().clearPartner();
    }
    private GreenSlimeEntity partner() {
        return partner != null && owner.level() instanceof ServerLevel level
                && level.getEntity(partner) instanceof GreenSlimeEntity slime && slime.isAlive() ? slime : null;
    }
    boolean tick() {
        if (owner.extraLayers() > 0) return false;
        if (!(owner.level() instanceof ServerLevel level)) return false;
        if (childhoodMs > 0) childhoodMs = Math.max(0, childhoodMs - 50);
        else readyMs -= 50;
        owner.growth(Math.max(.2F, adultScale - .4F * childhoodMs / 120000F));
        owner.syncAntenna();
        var mate = partner();
        if (partner != null && (mate == null || !java.util.Objects.equals(
                SlimeHutchRoom.at(level, owner.blockPosition()), SlimeHutchRoom.at(level, mate.blockPosition())))) {
            separate();
            return false;
        }
        if (mate != null) {
            var other = mate.breeding();
            boolean mutual = owner.getUUID().equals(other.partner);
            if (!avoiding && readyMs <= -35000) {
                if (mutual) other.stop();
                stop();
                return false;
            }
            // A second suitor may attract an avoiding partner. Retire the first suitor
            // when the partner starts pursuing the rival, without cancelling the new pair.
            if (!mutual && !other.avoiding) {
                stop();
                return false;
            }
            if (owner.distanceToSqr(mate) > 36) {
                separate();
                return false;
            }
            var delta = mate.position().subtract(owner.position()).multiply(1, 0, 1);
            // Decorative antenna clearance must not change courtship contact distance.
            double reach = GreenSlimeRules.COLLISION_WIDTH * owner.growth() * owner.getScale() + 4 / 64.0;
            if (!avoiding && owner.distanceToSqr(mate) < reach * reach && owner.hasLineOfSight(mate)) {
                if (mutual && other.avoiding) {
                    other.avoiding = false;
                    other.contactMs = 2000;
                }
                contactMs -= 50;
                if (contactMs <= 0) {
                    var room = SlimeHutchRoom.at(level, owner.blockPosition());
                    if (room != null && !SlimeIncubation.readyForCourtship(level, room)) return true;
                    // A crowd delays contact. Keep the pair together until space opens or time runs out.
                    if (com.stardew.craft.farm.FarmSlimeRange.crowdedOutside(level, owner)) return true;
                    reproduce(level, mate, StardewTimeManager.get().getAbsoluteDay());
                    other.stop();
                    stop();
                }
            } else {
                double speed = (avoiding ? -1 : 1) * 3 * 3 / 64.0;
                boolean x = owner.getRandom().nextDouble() < Math.abs(delta.x) / (Math.abs(delta.x) + Math.abs(delta.z));
                owner.move(MoverType.SELF, new Vec3(x ? Math.signum(delta.x) * speed : 0, 0,
                        x ? 0 : Math.signum(delta.z) * speed));
            }
            owner.phase(GreenSlimeEntity.WALK);
            return true;
        }
        if (readyMs < 0 && childhoodMs == 0 && owner.male()) {
            readyMs = -1;
            for (int i = 0; i < 3; i++) if (owner.getRandom().nextDouble() < .001) {
                var candidates = level.getEntitiesOfClass(GreenSlimeEntity.class, new net.minecraft.world.phys.AABB(owner.position(), owner.position()).inflate(3),
                        other -> other.isAlive() && !other.position().equals(owner.position())
                                && java.util.Objects.equals(SlimeHutchRoom.at(level, owner.blockPosition()),
                                        SlimeHutchRoom.at(level, other.blockPosition()))
                                && com.stardew.craft.gingerisland.IslandTigerGrove.mayMate(owner, other));
                if (!candidates.isEmpty()) {
                    var candidate = com.stardew.craft.port.PortJava.getFirst(candidates);
                    if (candidate.extraLayers() > 0 || candidate.male() || candidate.breeding().readyMs > 0 || !candidate.breeding().adult()) continue;
                    partner = candidate.getUUID();
                    var other = candidate.breeding();
                    other.avoiding = other.partner == null || other.avoiding;
                    other.partner = owner.getUUID();
                    contactMs = 2000;
                    return true;
                }
            }
        }
        return false;
    }
    private void reproduce(ServerLevel level, GreenSlimeEntity mate, int day) {
        var room = SlimeHutchRoom.at(level, owner.blockPosition());
        if (!java.util.Objects.equals(room, SlimeHutchRoom.at(level, mate.blockPosition()))) return;
        if (room != null) {
            var data = BuildingWorldData.get(level.getServer());
            data.updateHutchDay(room.id(), room.lastDay(), room.matings() - 1);
            if (room.matings() <= 0 || room.residents(level).size() >= SlimeHutchRoom.CAPACITY) return;
        }
        var random = StardewDeterministicRandom.createFromDoubles(day,
                level.getSeed() / 10.0, adultScale * 100.0, mate.breeding().adultScale * 100.0, 0);
        int kind = random.nextInt(4), color = 0;
        for (int shift : new int[]{16, 8, 0}) {
            int a = owner.color() >> shift & 255, b = mate.color() >> shift & 255;
            int value;
            if (kind == 1 || kind == 2) value = level.random.nextBoolean() ? Math.max(a, b) : (a + b) / 2;
            else {
                int channel = kind == 0 ? a : b;
                int variation = (int) (channel * .25F);
                // System.Random.Next(0, 0) still advances the stream for nearly black channels.
                value = channel + random.nextInt(Math.max(1, variation * 2)) - variation;
            }
            color |= com.stardew.craft.port.PortJava.clamp(value, 0, 255) << shift;
        }
        var baby = owner.variant().type().create(level);
        if (baby == null) return;
        if (!SlimeIncubation.findSpace(level, room, baby, owner.blockPosition(), 30)) return;
        if (room != null || owner.isPersistenceRequired()) baby.setPersistenceRequired();
        baby.initializeOffspring(owner.monsterState().context().offspring(), color);
        if (owner.variant() != SlimeVariant.TIGER && (color >> 16 & 255) > 100 && (color & 255) > 100 && (color >> 8 & 255) < 50) {
            while (random.nextDouble() < .1) baby.monsterState().addBornDrop(new net.minecraft.resources.ResourceLocation("stardewcraft:iridium_ore"));
            if (random.nextDouble() < .01) baby.monsterState().addBornDrop(new net.minecraft.resources.ResourceLocation("stardewcraft:iridium_bar"));
        }
        var stats = MonsterStats.fromEntity(owner);
        random.nextInt(2); // Source Choose is overwritten, but still consumes a draw.
        int hp = Math.max(1, (int) owner.getHealth() + random.nextInt(9) - 4);
        random.nextInt(2);
        int attack = Math.max(0, (int) stats.getDamage() + random.nextInt(3) - 1);
        random.nextInt(2);
        int resilience = Math.max(0, (int) stats.getResilience() + random.nextInt(3) - 1);
        random.nextInt(2);
        float miss = Math.max(0, stats.getMissChance() + (random.nextInt(3) - 1) / 100F);
        baby.setSourceStats(hp, attack, resilience, miss);
        random.nextInt(2);
        baby.breeding().adultScale = com.stardew.craft.port.PortJava.clamp(adultScale + (random.nextInt(5) - 2) / 100F, .6F, 1.5F);
        baby.startChild();
        double selectedSpeed = (random.nextInt(2) == 0 ? owner : mate).getAttributeValue(Attributes.MOVEMENT_SPEED);
        owner.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(selectedSpeed);
        if (random.nextDouble() < .015) {
            double speed = owner.getAttributeValue(Attributes.MOVEMENT_SPEED) / .25 * 2;
            owner.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(com.stardew.craft.port.PortJava.clamp(speed + random.nextInt(3) - 1, 1, 6) / 2 * .25);
        }
        var away = baby.position().subtract(owner.position()).normalize();
        baby.setDeltaMovement(away.x * .08, .08, away.z * .08);
        if (MonsterFactory.addOffspring(level, baby)) {
            owner.playSound(com.stardew.craft.sound.ModSounds.MONSTER_SLIME_JUMP.get(), 1, 1);
            com.stardew.craft.gingerisland.IslandTigerGrove.offspringAdded(owner, baby, level);
        }
    }
    void save(CompoundTag tag) {
        tag.putInt("SlimeMateReadyMs", readyMs); tag.putInt("SlimeChildhoodMs", childhoodMs);
        tag.putInt("SlimeMateContactMs", contactMs); tag.putFloat("SlimeAdultScale", adultScale);
        tag.putBoolean("SlimeAvoidingMate", avoiding);
        if (partner != null) tag.putUUID("SlimeMate", partner);
    }
    void load(CompoundTag tag) {
        readyMs = tag.getInt("SlimeMateReadyMs"); childhoodMs = tag.getInt("SlimeChildhoodMs");
        contactMs = tag.contains("SlimeMateContactMs") ? tag.getInt("SlimeMateContactMs") : 2000;
        adultScale = tag.contains("SlimeAdultScale") ? tag.getFloat("SlimeAdultScale") : 1;
        avoiding = tag.getBoolean("SlimeAvoidingMate"); partner = tag.hasUUID("SlimeMate") ? tag.getUUID("SlimeMate") : null;
        owner.growth(Math.max(.2F, adultScale - .4F * childhoodMs / 120000F));
    }
}
