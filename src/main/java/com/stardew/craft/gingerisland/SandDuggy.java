package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.item.tool.ScytheItem;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.sound.ModSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = "stardewcraft")
public final class SandDuggy extends Entity {
    static final List<BlockPos> HOLES = List.of(new BlockPos(94,59,1925), new BlockPos(98,59,1924),
            new BlockPos(102,59,1924), new BlockPos(105,59,1925));
    private static final List<BlockPos> OLD = List.of(new BlockPos(98,59,1925), new BlockPos(100,59,1924), HOLES.get(2));
    private static final ResourceLocation LAYOUT = new ResourceLocation("stardewcraft:sand_duggy_beach");
    private static final UUID ACTOR = UUID.nameUUIDFromBytes("stardewcraft:IslandWest.SandDuggy".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    static final String KEY = "SandDuggy";
    private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(SandDuggy.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(SandDuggy.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(SandDuggy.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> LEAD = SynchedEntityData.defineId(SandDuggy.class, EntityDataSerializers.FLOAT);
    public enum Motion { HIDDEN, RISE, IDLE, DIVE, HIT }

    public SandDuggy(EntityType<? extends SandDuggy> type, Level level) { super(type, level); setNoGravity(true); }
    @Override protected void defineSynchedData() {
        this.entityData.define(INDEX, 0); this.entityData.define(PHASE, 0); this.entityData.define(START, 0L); this.entityData.define(LEAD, 0F);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    public Motion motion() { return Motion.values()[entityData.get(PHASE)]; }
    public BlockPos hole() { return HOLES.get(entityData.get(INDEX)).offset(site()); }
    /** Offset of the island copy this actor belongs to (always ZERO in the valley). */
    private BlockPos site() { return IslandInstanceSlots.translation(level(), blockPosition()); }
    private static boolean island(Level level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }
    private static UUID actor(Level level, BlockPos offset) {
        return level.dimension() != IslandInstanceSlots.DIMENSION ? ACTOR : UUID.nameUUIDFromBytes(("stardewcraft:IslandWest.SandDuggy:instance:" + offset.asLong())
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    public float lead() { return entityData.get(LEAD); }
    public double age(float partial) { return Math.max(0, level().getGameTime() - entityData.get(START) + partial) / 20.; }

    private long escapeSoundAt = -1;
    private BlockPos escapeSoundOrigin;
    public static boolean withinToolReach(Player player, BlockPos firstTile) {
        return Math.abs(player.getBlockX() - firstTile.getX()) <= 1 && Math.abs(player.getBlockZ() - firstTile.getZ()) <= 1
                && Math.abs(player.getY() - (firstTile.getY() + 1)) <= 1.5;
    }

    private void enter(Motion motion) {
        entityData.set(PHASE, motion.ordinal());
        entityData.set(START, level().getGameTime());
    }

    private static Block holeBlock() { return GingerIslandBlocks.get("ginger_sand_duggy_hole"); }
    public static boolean isHole(Level level, BlockPos pos) {
        return island(level) && HOLES.contains(pos.subtract(IslandInstanceSlots.translation(level, pos)))
                && level.getBlockState(pos).is(holeBlock());
    }
    /** Sand within spraying distance of the four holes can receive water without editing terrain. */
    public static boolean isWateringSurface(Level level, BlockPos pos) {
        if (!island(level)) return false;
        var local = pos.subtract(IslandInstanceSlots.translation(level, pos));
        return local.getY() == com.stardew.craft.port.PortJava.getFirst(HOLES).getY()
                && local.getX() >= 88 && local.getX() <= 111 && local.getZ() >= 1918 && local.getZ() <= 1931
                && (level.getBlockState(pos).is(ModBlocks.SAND.get()) || isHole(level, pos));
    }
    private static boolean open(Level level, BlockPos pos) { return isHole(level, pos) && level.isEmptyBlock(pos.above()); }

    /** Only the observed three-hole draft (or an interrupted move of it) is eligible. */
    static void install(ServerLevel level) {
        install(level, BlockPos.ZERO, LAYOUT);
    }

    private static ResourceLocation layout(ServerLevel level, BlockPos offset) {
        if (level.dimension() != IslandInstanceSlots.DIMENSION) return LAYOUT;
        return IslandContext.farmInstance(level, HOLES.get(2).offset(offset)).map(id -> LAYOUT.withSuffix("/" + id)).orElse(null);
    }

    private static void install(ServerLevel level, BlockPos offset, ResourceLocation key) {
        var storage = level.getServer().getCommandStorage();
        if (storage.get(key).getBoolean("Installed")) return;
        var sand = ModBlocks.SAND.get().defaultBlockState();
        var hole = holeBlock().defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.EAST);
        if (!level.getBlockState(HOLES.get(2).offset(offset)).equals(hole)) return;
        var changed = java.util.stream.Stream.concat(OLD.stream(), HOLES.stream()).distinct().map(pos -> pos.offset(offset)).toList();
        var holes = HOLES.stream().map(pos -> pos.offset(offset)).toList();
        for (BlockPos pos : changed) {
            var state = level.getBlockState(pos);
            if ((!state.equals(sand) && !state.equals(hole)) || level.getBlockEntity(pos) != null) return;
        }
        for (BlockPos pos : changed) {
            var target = holes.contains(pos) ? hole : sand;
            if (!level.getBlockState(pos).equals(target) && !level.setBlock(pos, target, Block.UPDATE_ALL)) return;
        }
        CompoundTag done = new CompoundTag();
        done.putBoolean("Installed", true);
        storage.set(key, done);
    }

    private static Optional<UUID> owner(ServerLevel level, BlockPos at) {
        var farm = level.dimension() == IslandInstanceSlots.DIMENSION ? IslandContext.farm(level, at) : IslandParrotWorks.WEST.farm(level);
        return farm.filter(IslandParrotWorks.WEST::completed).map(FarmInstance::getInstanceId);
    }
    public static boolean canUse(ServerPlayer player) {
        return !player.isSpectator() && owner(player.serverLevel(), player.blockPosition())
                .filter(id -> IslandContext.canModify(player, id)).isPresent();
    }

    @SubscribeEvent public static void visit(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
        if (level.dimension() == ModDimensions.STARDEW_VALLEY) {
            visit(level, BlockPos.ZERO);
        } else if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            var seen = new java.util.HashSet<BlockPos>();
            for (var player : level.players()) {
                var offset = IslandInstanceSlots.translation(level, player.blockPosition());
                if (IslandInstanceSlots.get(level.getServer()).owner(player.blockPosition()).isPresent() && seen.add(offset)) visit(level, offset);
            }
        }
    }

    private static void visit(ServerLevel level, BlockPos offset) {
        var first = HOLES.get(0).offset(offset);
        var last = HOLES.get(3).offset(offset);
        if (!level.hasChunkAt(first) || !level.hasChunkAt(last)
                || !level.isPositionEntityTicking(first) || !level.isPositionEntityTicking(last)) return;
        var actor = level.getEntity(actor(level, offset));
        if (actor instanceof SandDuggy duggy && duggy.motion() == Motion.HIT) return;
        if (actor == null && !level.hasNearbyAlivePlayer(100 + offset.getX(), 60 + offset.getY(), 1924 + offset.getZ(), 48)) return;
        var owner = owner(level, first);
        if (owner.isEmpty()) { if (actor != null) actor.discard(); return; }
        var key = layout(level, offset);
        if (key == null) return;
        install(level, offset, key);
        if (!level.getServer().getCommandStorage().get(key).getBoolean("Installed")) return;
        if (GoldenWalnutData.get(level.getServer(), owner.get()).isCollected(KEY)) {
            if (actor != null) actor.discard();
        } else if (actor == null) {
            spawn(level, offset);
        }
    }

    static SandDuggy spawn(ServerLevel level) {
        return spawn(level, BlockPos.ZERO);
    }

    private static SandDuggy spawn(ServerLevel level, BlockPos offset) {
        var actor = ModEntities.SAND_DUGGY.get().create(level);
        if (actor == null) return null;
        actor.setUUID(actor(level, offset));
        actor.moveTo(100.5 + offset.getX(), 60 + offset.getY(), 1924.5 + offset.getZ(), 0, 0);
        return level.addFreshEntity(actor) ? actor : null;
    }

    private static boolean near(BlockPos hole, List<? extends Player> players) {
        return players.stream().anyMatch(p -> !p.isSpectator() && p.isAlive()
                && Math.abs(p.getBlockX() - hole.getX()) <= 2 && Math.abs(p.getBlockZ() - hole.getZ()) <= 2
                && Math.abs(p.getY() - (hole.getY()+1)) <= 3);
    }
    private int choose(List<? extends Player> players) {
        List<Integer> free = new ArrayList<>(4);
        var site = site();
        for (int i=0; i<HOLES.size(); i++) if (open(level(), HOLES.get(i).offset(site))) free.add(i);
        if (free.size() != 1) free.removeIf(i -> near(HOLES.get(i).offset(site), players));
        return free.isEmpty() ? -1 : free.get(random.nextInt(free.size()));
    }
    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level) advance(level.players());
    }
    void advance(List<? extends Player> players) {
        if (escapeSoundAt >= 0 && level().getGameTime() >= escapeSoundAt) {
            level().playSound(null, escapeSoundOrigin, random.nextInt(10) == 0 ? ModSounds.COWBOY_GOPHER.get() : ModSounds.TINY_WHIP.get(),
                    SoundSource.NEUTRAL, 1, 1);
            escapeSoundAt = -1;
        }
        Motion state = motion();
        double age = age(0);
        if (state == Motion.HIT) { if (age >= 5./6) discard(); return; }
        if (state == Motion.DIVE) {
            if (age >= lead() + .30) enter(Motion.HIDDEN);
            return;
        }
        if (state == Motion.HIDDEN) {
            int next = choose(players);
            if (next >= 0) { entityData.set(INDEX, next); enter(Motion.RISE); }
            return;
        }
        if (!open(level(), hole()) || near(hole(), players) && choose(players) != entityData.get(INDEX)) {
            // Rewind the current idle phase before the descent, or reverse a partial rise at its own height.
            entityData.set(LEAD, (float)(state == Motion.IDLE ? age % .30 : -Math.max(0, .30 - age)));
            enter(Motion.DIVE);
            escapeSoundOrigin = hole();
            escapeSoundAt = level().getGameTime() + 4;
        } else if (state == Motion.RISE && age >= .30) enter(Motion.IDLE);
    }

    public static boolean ready(ServerPlayer player, BlockPos pos) {
        return isHole(player.level(), pos)
                && player.serverLevel().getEntity(actor(player.level(), IslandInstanceSlots.translation(player.level(), pos))) instanceof SandDuggy actor
                && actor.motion() == Motion.IDLE && actor.hole().equals(pos) && open(player.level(), pos) && canUse(player);
    }
    public static boolean hit(ServerPlayer player, BlockPos pos) {
        if (!ready(player, pos)) return false;
        var level = player.serverLevel();
        var farm = owner(level, pos);
        var ledger = GoldenWalnutData.get(player.server, farm.orElseThrow());
        if (ledger.isCollected(KEY) || !WalnutDebris.tryReward(level, pos.above(), 1, farm)) return false;
        ledger.markCollectedNut(KEY);
        ((SandDuggy)level.getEntity(actor(level, IslandInstanceSlots.translation(level, pos)))).enter(Motion.HIT);
        level.playSound(null, pos, ModSounds.AXCHOP.get(), SoundSource.NEUTRAL, 1, 1);
        level.playSound(null, pos, ModSounds.ROCK_GOLEM_HIT.get(), SoundSource.NEUTRAL, 1, 1);
        return true;
    }
    @SubscribeEvent public static void strike(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
        var tool = event.getItemStack().getItem();
        if ((tool instanceof DiggerItem || tool instanceof SwordItem || tool instanceof ScytheItem) && withinToolReach(player, event.getPos()) && hit(player, event.getPos()))
            event.setCanceled(true);
    }
}
