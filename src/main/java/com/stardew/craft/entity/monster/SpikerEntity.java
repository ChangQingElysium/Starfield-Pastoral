package com.stardew.craft.entity.monster;

import com.stardew.craft.monster.*;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Spiker.cs fixes the sprite facing and changes only its rail direction on impact. */
public final class SpikerEntity extends StardewMonsterEntity {
    private Direction heading = Direction.EAST;
    private int delay;
    private boolean sliding;

    public SpikerEntity(EntityType<? extends SpikerEntity> type, Level level) {
        super(type, level);
    }
    public void setHeading(Direction direction) { heading = direction; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 5).add(Attributes.ATTACK_DAMAGE, 15)
                .add(Attributes.MOVEMENT_SPEED, 0).add(com.stardew.craft.port.PortAttributes.STEP_HEIGHT.get(), .25);
    }
    @Override protected ResourceLocation definitionId() { return new ResourceLocation("stardewcraft:spiker"); }
    @Override protected void configureSpawn(MonsterDefinition definition, MonsterSpawnContext context) {
        var stats = MonsterStatResolver.base(definition, context, random);
        setInitialHealth(stats.initialHealth());
        replaceCombatStats(stats.combat());
    }
    @Override protected void registerGoals() {}
    @Override public boolean isPushable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }

    private boolean inLane(Player player) {
        int x = player.getBlockX() - getBlockX();
        int z = player.getBlockZ() - getBlockZ();
        return Math.abs(heading.getStepZ() * x - heading.getStepX() * z) <= 1
                && (player.getX()-getX())*heading.getStepX() + (player.getZ()-getZ())*heading.getStepZ() > 0;
    }
    @Override protected void customServerAiStep() {
        var level = (ServerLevel)level();
        if (!initialized()) initialize(MonsterSpawnContext.capture(level, MonsterSpawnContext.Source.WORLD, 1));
        if (!sliding && --delay <= 0) {
            delay = 5;
            sliding = level.players().stream().anyMatch(p -> p.isAlive() && !p.isSpectator() && !p.isCreative()
                    && sharesVolcanoRoom(p) && inLane(p));
            if (sliding) playSound(ModSounds.CLANK.get(), 1, 1.2F);
        }
        if (sliding) {
            var step = Vec3.atLowerCornerOf(heading.getNormal()).scale(14./64);
            for (int i = 0; i < 3 && sliding; i++) {
                move(MoverType.SELF, step);
                if (horizontalCollision) {
                    heading = heading.getOpposite();
                    delay = 15;
                    sliding = false;
                    playSound(ModSounds.HAMMER.get(), 1, 1);
                }
            }
        }
        startAction(sliding ? 1 : 0, false);
        for (var farmer : level.players()) {
            if (farmer.isAlive() && !farmer.isSpectator() && !farmer.isCreative() && sharesVolcanoRoom(farmer)
                    && getBoundingBox().intersects(farmer.getBoundingBox())) {
                var damage = MonsterDamageSource.contact(this);
                farmer.hurt(damage, damage.baseDamage());
            }
        }
    }
    @Override public void travel(Vec3 input) {
        move(MoverType.SELF, new Vec3(0, -.25, 0));
        setDeltaMovement(Vec3.ZERO);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("RailDirection", heading.get2DDataValue());
        tag.putBoolean("Sliding", sliding);
        tag.putInt("RailDelay", delay);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("RailDirection")) heading = Direction.from2DDataValue(tag.getInt("RailDirection"));
        sliding = tag.getBoolean("Sliding");
        delay = tag.getInt("RailDelay");
    }
}
