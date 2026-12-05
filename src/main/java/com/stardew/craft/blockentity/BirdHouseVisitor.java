package com.stardew.craft.blockentity;

import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.block.decor.BirdHouseBlock;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.entity.passive.GroundBirdEntity;
import com.stardew.craft.gingerisland.IslandClimate;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Ephemeral ambient wildlife. Only the furniture finish is part of the saved item. */
public final class BirdHouseVisitor extends BlockEntity {
    public static final int FLIGHT_TICKS = 36;
    private boolean occupiedArea;
    private int frame;
    private long takeoff = -1;
    private int flightDirection = 1;

    public BirdHouseVisitor(BlockPos pos, BlockState state) { super(ModBlockEntities.BIRD_HOUSE.get(), pos, state); }
    public void justPlaced() { occupiedArea = true; }
    public int frame() { return frame; }
    public long takeoff() { return takeoff; }
    public int flightDirection() { return flightDirection; }

    public void tick() {
        if (!(level instanceof ServerLevel world)) return;
        long now = world.getGameTime();
        if ((now + worldPosition.asLong()) % (frame == 0 ? 20 : 4) != 0) return;
        var location = StardewLocations.find(world, worldPosition);
        var nearby = world.getNearestPlayer(worldPosition.getX()+.5, worldPosition.getY()+1, worldPosition.getZ()+.5, 32,
                p -> p instanceof ServerPlayer && p.isAlive() && !p.isSpectator()
                        && location.equals(StardewLocations.find(world, p.blockPosition())));
        boolean inArea = nearby != null;
        if (inArea && !occupiedArea && frame == 0) tryArrival(world, (ServerPlayer) nearby);
        occupiedArea = inArea;
        if (frame == 0) return;
        if (!inArea || (takeoff >= 0 && now - takeoff >= FLIGHT_TICKS)) {
            frame = 0;
            takeoff = -1;
            sync(world);
        } else if (takeoff < 0) {
            var intruders = world.getEntitiesOfClass(LivingEntity.class, new AABB(worldPosition).inflate(4),
                    e -> (e instanceof ServerPlayer || e instanceof StardewNpcEntity) && e.isAlive() && !e.isSpectator()
                            && worldPosition.closerToCenterThan(e.position(), 4));
            if (!intruders.isEmpty()) {
                flightDirection = com.stardew.craft.port.PortJava.getFirst(intruders).getX() > worldPosition.getX()+.5 ? -1 : 1;
                takeoff = now;
                if (world.random.nextFloat() < .85F) world.playSound(null, worldPosition.above(2), ModSounds.SPRING_BIRDS.get(), SoundSource.AMBIENT, .65F, 1);
                sync(world);
            }
        }
    }

    private void tryArrival(ServerLevel world, ServerPlayer player) {
        var time = StardewTimeManager.get();
        int season = time.getCurrentSeason();
        int dusk = IslandClimate.contains(world.dimension(), worldPosition) ? 18 : season == 2 ? 17 : season == 3 ? 15 : 18;
        if (time.getHour() >= dusk || !BirdHouseBlock.outdoors(world, worldPosition)
                || WeatherManager.isRaining(world, worldPosition) || world.isRainingAt(worldPosition.above(3))) return;
        int clock = time.getHour()*100 + time.getMinute()/10*10;
        var roll = StardewDeterministicRandom.createFromDoubles(time.getAbsoluteDay(), world.getSeed()/2L,
                worldPosition.getX()*74797f, worldPosition.getZ()*77f, clock*99);
        if (roll.nextDouble() >= .06) return;
        frame = GroundBirdEntity.Variant.forFarm(world, player, season).birdHouseFrame();
        if (roll.nextDouble() < PlayerStardewDataAPI.getStat(player,"childrenTurnedToDoves") * .08) frame = 175;
        takeoff = -1;
        flightDirection = world.random.nextBoolean() ? 1 : -1;
        sync(world);
    }

    private void sync(ServerLevel world) {
        world.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override public CompoundTag getUpdateTag() { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        var tag = new CompoundTag();
        tag.putInt("Bird", frame);
        tag.putLong("Takeoff", takeoff);
        tag.putInt("FlightDirection", flightDirection);
        return tag;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        super.load(tag);
        frame = tag.getInt("Bird");
        takeoff = tag.contains("Takeoff") ? tag.getLong("Takeoff") : -1;
        flightDirection = tag.getInt("FlightDirection");
    }
}
