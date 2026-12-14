package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.gingerisland.GingerIslandStateDecorBlock.Gem;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = "stardewcraft")
public final class GemBird extends Entity {
    // Source daily shuffle order differs from the order used to assign gem types.
    enum Coast {
        SOUTH(new BlockPos(170, 60, 1896), 1), NORTH(new BlockPos(168, 62, 1856), 0),
        WEST(new BlockPos(123, 60, 1890), 3), EAST(new BlockPos(225, 63, 1857), 2);
        final BlockPos feet;
        final int gemIndex;
        Coast(BlockPos feet, int gemIndex) { this.feet = feet; this.gemIndex = gemIndex; }
    }

    public enum Motion { IDLE, LOOK_BACK, PREEN, FLY }
    private static final EntityDataAccessor<Integer> GEM = SynchedEntityData.defineId(GemBird.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(GemBird.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(GemBird.class, EntityDataSerializers.LONG);
    private final static UUID ACTOR = UUID.fromString("bc279625-14c7-4ff1-b5c7-f77996b4062e");
    private UUID farm;
    private int day;
    private long nextMove;

    public GemBird(EntityType<? extends GemBird> type, Level level) {
        super(type, level);
        setInvulnerable(true);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData() {
        this.entityData.define(GEM, Gem.EMERALD.ordinal());
        this.entityData.define(ACTION, Motion.IDLE.ordinal());
        this.entityData.define(START, 0L);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    public Gem gem() { return Gem.values()[entityData.get(GEM)]; }
    public Motion motion() { return Motion.values()[entityData.get(ACTION)]; }
    public double age(float partial) { return Math.max(0, (level().getGameTime() - entityData.get(START) + partial) / 20d); }

    static Coast coast(long seed, int index) {
        var order = Coast.values();
        var rng = StardewDeterministicRandom.createFromDoubles(seed, 0, 0, 0, 0);
        for (int i = order.length - 1; i > 0; i--) {
            int other = rng.nextInt(i + 1);
            var side = order[i];
            order[i] = order[other];
            order[other] = side;
        }
        return order[index];
    }

    /** The authored copy keeps its original actor; each instance site gets its own. */
    private static UUID actor(ServerLevel level, BlockPos offset) {
        return level.dimension() != IslandInstanceSlots.DIMENSION ? ACTOR : UUID.nameUUIDFromBytes(("stardewcraft:gem_bird:instance:" + offset.asLong())
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @SubscribeEvent public static void visit(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0 || level.players().isEmpty()) return;
        if (level.dimension() == ModDimensions.STARDEW_VALLEY) {
            visit(level, BlockPos.ZERO, WillyDockLanding.recordedOwner(level));
        } else if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            var seen = new java.util.HashSet<BlockPos>();
            for (var player : level.players()) {
                var offset = IslandInstanceSlots.translation(level, player.blockPosition());
                if (IslandInstanceSlots.get(level.getServer()).owner(player.blockPosition()).isEmpty() || !seen.add(offset)) continue;
                visit(level, offset, IslandContext.farmInstance(level, WillyDockLanding.FEET.offset(offset)));
            }
        }
    }

    private static void visit(ServerLevel level, BlockPos offset, java.util.Optional<UUID> host) {
        if (host.isEmpty()) return;
        int day = StardewTimeManager.get().getAbsoluteDay();
        int index = IslandWeather.birdIndex(level, host.get(), day);
        var actor = actor(level, offset);
        if (index < 0 || level.getEntity(actor) != null) return;
        long seed = level.getServer().overworld().getSeed();
        var side = coast(seed, index);
        var feet = side.feet.offset(offset);
        if (!level.hasChunkAt(feet) || !level.isPositionEntityTicking(feet) || !level.hasNearbyAlivePlayer(feet.getX()+.5, feet.getY(), feet.getZ()+.5, 64)
                || !IslandWeather.host(level, feet).equals(host)) return;
        boolean westOpen = level.dimension() != IslandInstanceSlots.DIMENSION ? IslandParrotWorks.WEST.completed(level)
                : IslandContext.farm(level, feet).map(IslandParrotWorks.WEST::completed).orElse(false);
        if (side == Coast.WEST && !westOpen
                || side == Coast.NORTH && !NorthTurtlePassage.open(GoldenWalnutData.get(level.getServer(), host.get()), level.getGameTime())) return;
        var bird = ModEntities.GEM_BIRD.get().create(level);
        if (bird == null) return;
        bird.setUUID(actor);
        bird.farm = host.get();
        bird.day = day;
        bird.entityData.set(GEM, GemBirdShrine.combination(seed)[side.gemIndex].ordinal());
        bird.setMotion(Motion.IDLE);
        for (var spot : BlockPos.spiralAround(feet, 2, net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.SOUTH)) {
            bird.moveTo(spot.getX()+.5, spot.getY(), spot.getZ()+.5, 0, 0);
            if (level.getBlockState(spot.below()).isFaceSturdy(level, spot.below(), net.minecraft.core.Direction.UP)
                    && level.getFluidState(spot).isEmpty() && level.noCollision(bird)) {
                level.addFreshEntity(bird);
                return;
            }
        }
    }

    private void setMotion(Motion motion) {
        entityData.set(ACTION, motion.ordinal());
        entityData.set(START, level().getGameTime());
        nextMove = level().getGameTime() + switch (motion) {
            case IDLE -> 20 + random.nextInt(41);
            case LOOK_BACK -> 51;
            case PREEN -> 57;
            case FLY -> 0;
        };
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world)) return;
        if (day != StardewTimeManager.get().getAbsoluteDay() || farm == null) { discard(); return; }
        if (motion() == Motion.FLY) {
            double seconds = age(0);
            if (seconds >= 6) discard();
            else if (seconds >= .8 && seconds < 3 && (world.getGameTime() - entityData.get(START)) % 11 == 0)
                world.playSound(null, getX() - seconds * 2.8, getY() + seconds * 3.75, getZ(), ModSounds.CROW_FLAP.get(), SoundSource.AMBIENT, .65F, 1);
            return;
        }
        for (var player : world.players()) {
            if (player.isSpectator() || !player.isAlive() || Math.abs(player.getX()-getX()) > 2 || Math.abs(player.getZ()-getZ()) > 2
                    || Math.abs(player.getY()-getY()) > 3 || !IslandContext.canModify(player, farm)) continue;
            var gem = BuiltInRegistries.ITEM.get(new ResourceLocation("stardewcraft", gem().getSerializedName()));
            var drop = new ItemEntity(world, getX(), getY()+.25, getZ(), new ItemStack(gem));
            drop.setDefaultPickUpDelay();
            if (world.addFreshEntity(drop)) {
                IslandWeather.startledBird(world, farm, day);
                setMotion(Motion.FLY);
                world.playSound(null, blockPosition(), ModSounds.PARROT_SQUAWK.get(), SoundSource.AMBIENT, .8F, 1);
            }
            return;
        }
        if (world.getGameTime() >= nextMove)
            setMotion(motion() != Motion.IDLE ? Motion.IDLE : random.nextFloat() < .75F ? Motion.LOOK_BACK : Motion.PREEN);
    }
}
