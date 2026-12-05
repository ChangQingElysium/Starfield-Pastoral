package com.stardew.craft.entity.passive;

import com.stardew.craft.api.v1.world.StardewRegion;
import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The bird crosses above the canopy at the same ground speed for every observer. */
public final class NightOwl extends Mob implements AnimatedModel {
    static final double DX = .05 * 50 / 64, DZ = .2 * 50 / 64;
    private OutdoorHabitat habitat;
    private StardewRegion.Box map;
    private BlockPos anchor;

    public NightOwl(EntityType<? extends NightOwl> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        setInvulnerable(true);
        noPhysics = true;
    }

    void enter(OutdoorHabitat habitat, StardewRegion.Box map, BlockPos observer, int x) {
        this.habitat = habitat;
        this.map = map;
        this.anchor = observer.immutable();
        int z = map.min().getZ() - 2;
        setPos(x + .5, skyHeight(x, z), z + .5);
        float yaw = (float) Math.toDegrees(Math.atan2(-DX, DZ));
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    BlockPos mapAnchor() { return anchor; }

    private int skyHeight(int x, int z) {
        return level().getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 5;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world)) return;
        double x = getX() + DX, z = getZ() + DZ;
        if (map == null || x >= map.max().getX() + 1 || z >= map.max().getZ() + 1
                || !world.isPositionEntityTicking(BlockPos.containing(x, getY(), z))
                || tickCount % 10 == 0 && world.players().stream().noneMatch(p -> !p.isSpectator() && p.isAlive()
                        && habitat.equals(OutdoorHabitat.at(world, p.blockPosition())))) {
            discard();
            return;
        }
        // Look ahead so branches and roofs remain below the flight path.
        int aheadX = (int)Math.floor(x + DX * 32), aheadZ = (int)Math.floor(z + DZ * 32);
        double target = skyHeight((int)Math.floor(x), (int)Math.floor(z));
        if (world.hasChunkAt(new BlockPos(aheadX, getBlockY(), aheadZ))) target = Math.max(target, skyHeight(aheadX, aheadZ));
        setPos(x, Math.max(target - 4, getY() + com.stardew.craft.port.PortJava.clamp(target - getY(), -.08, .22)), z);
        setYBodyRot(getYRot());
    }

    @Override public ModelAnimation modelAnimation(boolean moving, float partialTick) {
        return ModelAnimation.loop("flap").withTime((level().getGameTime() + partialTick) / 20.);
    }
    @Override public void travel(Vec3 input) {}
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeLeashed(net.minecraft.world.entity.player.Player player) { return false; }
}
