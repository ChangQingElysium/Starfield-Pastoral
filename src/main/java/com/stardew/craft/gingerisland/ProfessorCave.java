package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.network.CutsceneAnchorPayload;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.interior.door.DoorConnection;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import java.util.HashSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "stardewcraft")
public final class ProfessorCave {
    public static final int PORTAL_ID = 113;
    public static final BlockPos ROCK = new BlockPos(156, 62, 1824);
    private static final BlockPos INNER = new BlockPos(155, 50, 1825);
    private static final DoorConnection DOOR = new DoorConnection(new Vec3(156, 63, 1824.52),
            new Vec3(156, 51, 1825.48), 2, -1, 1, 2);
    static final String RESCUE = "ginger_professor_rescue";
    private static final String FLAG = "islandNorthCaveOpened";
    // Keyed by the island copy's offset, so each instance site keeps its own knocking.
    private static final Map<ServerLevel, Map<BlockPos, Knocks>> sounds = new WeakHashMap<>();

    private static final BlockPos BANK = new BlockPos(153, 61, 1823);
    private static final ResourceLocation BANK_BEFORE = new ResourceLocation("stardewcraft", "ginger_island/professor_bank_before");
    private static final ResourceLocation BANK_FITTED = new ResourceLocation("stardewcraft", "ginger_island/professor_bank_fitted");
    private static final Map<ServerLevel, Long> bankCheck = new WeakHashMap<>();

    private static final class Knocks {
        int remaining;
        boolean tool;
        long next;
        long reply;
    }

    private ProfessorCave() {}

    public static boolean atRock(BlockPos pos) {
        return pos.getX() >= 155 && pos.getX() <= 156 && pos.getZ() >= 1824 && pos.getZ() <= 1825
                && pos.getY() >= 62 && pos.getY() <= 63;
    }

    static boolean indoors(BlockPos pos) {
        return pos.getX() >= 147 && pos.getX() <= 161 && pos.getZ() >= 1815 && pos.getZ() <= 1825
                && pos.getY() >= 50 && pos.getY() <= 54;
    }

    private static boolean island(net.minecraft.world.level.Level level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }

    private static BlockPos offset(net.minecraft.world.level.Level level, BlockPos at) {
        return IslandInstanceSlots.translation(level, at);
    }

    /** {@link #atRock(BlockPos)} for a real position in either island dimension. */
    public static boolean atRock(net.minecraft.world.level.Level level, BlockPos pos) {
        return island(level) && atRock(pos.subtract(offset(level, pos)));
    }

    /** {@link #indoors(BlockPos)} for a real position in either island dimension. */
    static boolean indoors(net.minecraft.world.level.Level level, BlockPos pos) {
        return island(level) && indoors(pos.subtract(offset(level, pos)));
    }

    /** The farm owning the dig site of the island copy at this offset. */
    private static java.util.Optional<FarmInstance> digFarm(ServerLevel level, BlockPos offset) {
        return level.dimension() == IslandInstanceSlots.DIMENSION
                ? IslandParrotWorks.DIG_SITE.farmAt(level, ROCK.offset(offset)) : IslandParrotWorks.DIG_SITE.farm(level);
    }

    private static Map<BlockPos, Knocks> knocks(ServerLevel level) {
        return sounds.computeIfAbsent(level, ignored -> new java.util.HashMap<>());
    }

    static boolean open(FarmInstance farm) {
        var owner = PlayerDataManager.getPlayerData(farm.getOwnerUUID());
        return owner.hasMailFlag(FLAG) || owner.hasMailFlagForTomorrow(FLAG);
    }

    @SubscribeEvent
    public static void revisitNorth(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0
                || !player.isAlive() || player.isSpectator()) return;
        var level = player.serverLevel();
        if (!"IslandNorth".equals(IslandClimate.authoredCoast(level, player.blockPosition()))) return;
        var personal = PlayerDataManager.getPlayerData(player);
        if (personal.hasMailFlag(FLAG) || personal.hasMailFlagForTomorrow(FLAG)) return;
        // IslandNorth.resetLocalState gives a returning farmer the shared cave opening.
        // Only witnesses of the blast are scheduled for the rescue scene.
        var farm = FieldOffice.host(level, player.blockPosition());
        if (farm.isPresent() && farm.get().isFarmer(player.getUUID()) && open(farm.get()))
            personal.addMailFlagForTomorrow(FLAG, StardewTimeManager.get().getAbsoluteDay());
    }

    private static boolean clearRock(ServerLevel level, BlockPos offset) {
        var rockAt = ROCK.offset(offset);
        var cells = BlockPos.betweenClosed(rockAt.west(), rockAt.above().south());
        var rock = GingerIslandBlocks.get("ginger_professor_boulder");
        for (var cell : cells) {
            var state = level.getBlockState(cell);
            if (!state.is(rock) || state.getValue(MapDecorStaticBlock.FACING) != Direction.SOUTH
                    || (state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN) != cell.equals(rockAt)
                    || level.getBlockEntity(cell) != null) return false;
        }
        MapDecorStaticBlock.runWithDropsSuppressed(() -> {
            for (var cell : cells)
                MapDecorStaticBlock.replaceStructureCell(level, cell.immutable(), Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
        return true;
    }

    public static boolean canPlaceCharge(ServerPlayer player, BlockPos placed, int radius) {
        var level = player.serverLevel();
        var offset = offset(level, placed);
        var feet = placed.subtract(offset);
        // Only the southern approach to this specific boulder is a charge placement site.
        if (feet.getY() != ROCK.getY() || feet.getZ() < 1826 || feet.getZ() > 1825 + radius
                || feet.getX() < 155 - radius || feet.getX() > 156 + radius) return false;
        if (!managed(level, ROCK.offset(offset)) || !com.stardew.craft.entity.bomb.BombBlastPattern.circle(radius).stream()
                .anyMatch(tile -> atRock(feet.offset(tile.x(), 0, tile.z())))) return false;
        var work = IslandParrotWorks.DIG_SITE;
        return digFarm(level, offset).filter(work::completed).filter(farm -> !open(farm)
                && IslandContext.canModify(player, farm.getInstanceId())).isPresent();
    }

    public static void blast(ServerLevel level, ServerPlayer player) {
        var work = IslandParrotWorks.DIG_SITE;
        // The charge is placed on this site's southern approach, so its placer names the copy.
        var offset = offset(level, player.blockPosition());
        var rockAt = ROCK.offset(offset);
        var farm = digFarm(level, offset).filter(work::completed).orElse(null);
        if (farm == null || open(farm) || !IslandContext.canModify(player, farm.getInstanceId())) return;
        var state = level.getBlockState(rockAt);
        if (!clearRock(level, offset)) return;
        var members = new HashSet<>(farm.getMembers());
        members.add(farm.getOwnerUUID());
        for (var member : members)
            PlayerDataManager.getPlayerData(member).addMailFlagForTomorrow(FLAG, StardewTimeManager.get().getAbsoluteDay());
        var storage = level.getServer().getCommandStorage();
        var key = rescueKey(farm);
        var witnesses = storage.get(key).copy();
        for (var viewer : level.players()) {
            if (atEntrance(viewer, offset) && !viewer.isSpectator())
                witnesses.putLong(viewer.getStringUUID(), level.getGameTime() + 20);
        }
        storage.set(key, witnesses);
        knocks(level).remove(offset);
        double ox = offset.getX(), oz = offset.getZ();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), 156 + ox, 63, 1825.4 + oz, 12, .6, .5, .3, .22);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, 156 + ox, 62.8, 1825.4 + oz, 8, .6, .3, .3, .015);
        level.playSound(null, rockAt, ModSounds.PARROT_WORK_COMPLETE.get(), SoundSource.BLOCKS, 1, 1);
    }

    private static boolean atEntrance(ServerPlayer player, BlockPos offset) {
        return player.getY() >= 60 && ROCK.offset(offset).closerToCenterThan(player.position(), 17);
    }

    private static ResourceLocation rescueKey(FarmInstance farm) {
        return new ResourceLocation("stardewcraft", "professor_rescue/" + farm.getInstanceId());
    }

    private static double farewellOffset(ServerLevel level, BlockPos offset) {
        // The original exit walks four tiles south; the last two cross the daily dig-site spawns.
        double startZ = 1827.9;
        int steps = 0;
        for (int i = 1; i <= 16; i++) {
            double z = startZ + i * .25;
            var feet = new AABB(156.75, 62.001, z - .3, 157.35, 63.85, z + .3).move(offset.getX(), offset.getY(), offset.getZ());
            if (level.getBlockCollisions(null, feet).iterator().hasNext()
                    || !level.getBlockCollisions(null, feet.move(0, -.05, 0)).iterator().hasNext()
                    || !level.getFluidState(BlockPos.containing(157.05, 62, z).offset(offset)).isEmpty()) break;
            steps = i;
        }
        return (steps - 16) * .25;
    }

    private static void playRescue(ServerLevel level, FarmInstance farm, BlockPos offset) {
        var storage = level.getServer().getCommandStorage();
        var key = rescueKey(farm);
        var pending = storage.get(key);
        if (pending.isEmpty()) return;
        for (var viewer : level.players()) {
            String id = viewer.getStringUUID();
            if (!pending.contains(id) || !atEntrance(viewer, offset) || viewer.isSpectator() || !viewer.isAlive()) continue;
            if (EventSeenData.get(level).hasSeen(viewer.getUUID(), RESCUE)) {
                pending = pending.copy();
                pending.remove(id);
                storage.set(key, pending);
            } else if (level.getGameTime() >= pending.getLong(id) && ServerCutsceneTracker.canStartEvent(viewer, RESCUE)) {
                // Keep interrupted sessions available on return. Completed or skipped scenes are recorded by the tracker.
                // Commands are relative to the island copy's origin (zero on the authored copy).
                // The farewell walk carries the same origin plus its blocked-path shortening.
                PacketDistributor.sendToPlayer(viewer, new CutsceneAnchorPayload("ginger_island_origin",
                        offset.getX(), offset.getY(), offset.getZ()));
                PacketDistributor.sendToPlayer(viewer, new CutsceneAnchorPayload("professor_farewell",
                        offset.getX(), offset.getY(), offset.getZ() + farewellOffset(level, offset)));
                if (ServerCutsceneTracker.startEvent(viewer, RESCUE)) {
                    pending = pending.copy();
                    pending.putLong(id, level.getGameTime() + 60);
                    storage.set(key, pending);
                }
            }
        }
    }

    private static void fitBank(ServerLevel level) {
        long now = level.getGameTime();
        if (now < bankCheck.getOrDefault(level, 0L)) return;
        bankCheck.put(level, now + 200);
        var storage = level.getServer().getCommandStorage();
        if (storage.get(BANK_FITTED).getInt("revision") < 1) {
            var original = level.getStructureManager().get(BANK_BEFORE);
            var improved = level.getStructureManager().get(BANK_FITTED);
            if (original.isEmpty() || improved.isEmpty()) return;
            var before = ResortRestoration.states(level, original.get());
            var after = ResortRestoration.states(level, improved.get());
            if (before.isEmpty() || !before.keySet().equals(after.keySet())) return;
            for (var entry : before.entrySet()) {
                var pos = BANK.offset(entry.getKey());
                if (!level.hasChunkAt(pos) || level.getBlockEntity(pos) != null) return;
                var actual = level.getBlockState(pos);
                var next = after.get(entry.getKey());
                if (actual == next) continue;
                if (actual != entry.getValue() || actual.isAir() && !level.isUnobstructed(null,
                        next.getCollisionShape(level, pos).move(pos.getX(), pos.getY(), pos.getZ()))) return;
            }
            after.forEach((offset, state) -> level.setBlock(BANK.offset(offset), state,
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
            var saved = storage.get(BANK_FITTED).copy();
            saved.putInt("revision", 1);
            storage.set(BANK_FITTED, saved);
        }
        bankCheck.put(level, Long.MAX_VALUE);
    }

    public static DoorConnection portal(ServerPlayer player, boolean prepare) {
        var level = player.serverLevel();
        var offset = offset(level, player.blockPosition());
        var rockAt = ROCK.offset(offset);
        var inner = INNER.offset(offset);
        if (!island(level) || !VolcanoPassages.trackedPassage(player, rockAt, inner)) return null;
        var farm = digFarm(level, offset).orElse(null);
        if (farm == null || !IslandParrotWorks.DIG_SITE.completed(farm)) return null;
        // The bank refit applies to the authored copy only.
        if (prepare && level.dimension() == ModDimensions.STARDEW_VALLEY) fitBank(level);
        if (!open(farm)) return null;
        if (prepare && level.getBlockState(rockAt).is(GingerIslandBlocks.get("ginger_professor_boulder"))) clearRock(level, offset);
        for (int dx = -1; dx <= 0; dx++) {
            for (int dy = 0; dy < 2; dy++) {
                var exterior = rockAt.offset(dx, dy, 0);
                if (!level.isEmptyBlock(exterior) || !level.getBlockState(exterior.north()).is(Blocks.BLACK_STAINED_GLASS)
                        || !level.getBlockState(inner.offset(dx + 1, dy, 1)).is(Blocks.BLACK_CONCRETE)) return null;
            }
        }
        if (offset.equals(BlockPos.ZERO)) return DOOR;
        var delta = Vec3.atLowerCornerOf(offset);
        return new DoorConnection(DOOR.outside().add(delta), DOOR.inside().add(delta), DOOR.width(),
                DOOR.outsideSign(), DOOR.insideSign(), DOOR.height(), DOOR.eastWest(), DOOR.turns());
    }

    private static boolean managed(ServerLevel level, BlockPos pos) {
        return atRock(level, pos)
                && level.getBlockState(pos).is(GingerIslandBlocks.get("ginger_professor_boulder"));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hit(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !managed(p.serverLevel(), event.getPos())) return;
        event.setCanceled(true);
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START
                || !com.stardew.craft.inventory.InventoryOrganizeService.isTool(p.getMainHandItem())
                || !IslandParrotWorks.DIG_SITE.completedAt(p.serverLevel(), event.getPos())) return;
        var level = p.serverLevel();
        var offset = offset(level, event.getPos());
        var sequence = knocks(level).computeIfAbsent(offset, ignored -> new Knocks());
        sequence.remaining = 0;
        sequence.tool = true;
        sequence.reply = level.getGameTime() + 24;
        hammer(level, offset);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void protect(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && managed(level, event.getPos())) event.setCanceled(true);
    }

    private static void hammer(ServerLevel level, BlockPos offset) {
        level.playSound(null, ROCK.offset(offset), ModSounds.HAMMER.get(), SoundSource.BLOCKS, 1, 1);
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (level.dimension() == ModDimensions.STARDEW_VALLEY) {
            tick(level, BlockPos.ZERO);
            return;
        }
        if (level.dimension() != IslandInstanceSlots.DIMENSION) return;
        var sites = IslandInstanceSlots.get(level.getServer());
        var visited = new HashSet<BlockPos>();
        for (var player : level.players()) {
            var at = player.blockPosition();
            var offset = offset(level, at);
            // Slot 0 has a zero offset, so ownership (not the offset) identifies a site.
            if (sites.owner(at).isEmpty() || !atEntrance(player, offset) || !visited.add(offset)) continue;
            tick(level, offset);
        }
        var active = sounds.get(level);
        if (active != null) active.keySet().retainAll(visited);
    }

    private static void tick(ServerLevel level, BlockPos offset) {
        var rockAt = ROCK.offset(offset);
        if (!level.hasChunkAt(rockAt) || level.players().stream().noneMatch(viewer -> atEntrance(viewer, offset))) {
            knocks(level).remove(offset);
            return;
        }
        if (!managed(level, rockAt)) {
            knocks(level).remove(offset);
            if (level.getGameTime() % 5 == 0)
                digFarm(level, offset).filter(ProfessorCave::open).ifPresent(farm -> playRescue(level, farm, offset));
            return;
        }
        if (!digFarm(level, offset).map(IslandParrotWorks.DIG_SITE::completed).orElse(false)) {
            knocks(level).remove(offset);
            return;
        }
        var seq = knocks(level).computeIfAbsent(offset, ignored -> new Knocks());
        long now = level.getGameTime();
        if (seq.reply != 0 && now >= seq.reply) {
            int line = level.random.nextInt(4) + (seq.tool ? 4 : 0);
            for (var viewer : level.players())
                if (viewer.getY() >= 60 && rockAt.closerToCenterThan(viewer.position(), 17))
                    PacketDistributor.sendToPlayer(viewer, new WillyDockNetwork.CaveLine(line));
            seq.reply = 0;
            seq.next = now + 50;
        }
        if (seq.reply != 0 || now < seq.next) return;
        if (seq.remaining == 0) {
            // Three source updates at 60 Hz per Minecraft tick.
            if (level.random.nextFloat() >= .005988f) return;
            seq.remaining = 3 + level.random.nextInt(3);
        }
        hammer(level, offset);
        seq.next = now + 10;
        if (--seq.remaining == 0 && level.random.nextBoolean()) {
            seq.tool = false;
            seq.reply = now + 20;
        }
    }
}
