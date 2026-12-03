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
    private static final Map<ServerLevel, Knocks> sounds = new WeakHashMap<>();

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
        var farm = FieldOffice.host(level);
        if (farm.isPresent() && farm.get().isFarmer(player.getUUID()) && open(farm.get()))
            personal.addMailFlagForTomorrow(FLAG, StardewTimeManager.get().getAbsoluteDay());
    }

    private static boolean clearRock(ServerLevel level) {
        var cells = BlockPos.betweenClosed(ROCK.west(), ROCK.above().south());
        var rock = GingerIslandBlocks.get("ginger_professor_boulder");
        for (var cell : cells) {
            var state = level.getBlockState(cell);
            if (!state.is(rock) || state.getValue(MapDecorStaticBlock.FACING) != Direction.SOUTH
                    || (state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN) != cell.equals(ROCK)
                    || level.getBlockEntity(cell) != null) return false;
        }
        MapDecorStaticBlock.runWithDropsSuppressed(() -> {
            for (var cell : cells)
                MapDecorStaticBlock.replaceStructureCell(level, cell.immutable(), Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
        return true;
    }

    public static boolean canPlaceCharge(ServerPlayer player, BlockPos feet, int radius) {
        // Only the southern approach to this specific boulder is a charge placement site.
        if (feet.getY() != ROCK.getY() || feet.getZ() < 1826 || feet.getZ() > 1825 + radius
                || feet.getX() < 155 - radius || feet.getX() > 156 + radius) return false;
        var level = player.serverLevel();
        if (!managed(level, ROCK) || !com.stardew.craft.entity.bomb.BombBlastPattern.circle(radius).stream()
                .anyMatch(tile -> atRock(feet.offset(tile.x(), 0, tile.z())))) return false;
        var work = IslandParrotWorks.DIG_SITE;
        return work.farm(level).filter(work::completed).filter(farm -> !open(farm)
                && IslandContext.canModify(player, farm.getInstanceId())).isPresent();
    }

    public static void blast(ServerLevel level, ServerPlayer player) {
        var work = IslandParrotWorks.DIG_SITE;
        var farm = work.farm(level).filter(work::completed).orElse(null);
        if (farm == null || open(farm) || !IslandContext.canModify(player, farm.getInstanceId())) return;
        var state = level.getBlockState(ROCK);
        if (!clearRock(level)) return;
        var members = new HashSet<>(farm.getMembers());
        members.add(farm.getOwnerUUID());
        for (var member : members)
            PlayerDataManager.getPlayerData(member).addMailFlagForTomorrow(FLAG, StardewTimeManager.get().getAbsoluteDay());
        var storage = level.getServer().getCommandStorage();
        var key = rescueKey(farm);
        var witnesses = storage.get(key).copy();
        for (var viewer : level.players()) {
            if (atEntrance(viewer) && !viewer.isSpectator())
                witnesses.putLong(viewer.getStringUUID(), level.getGameTime() + 20);
        }
        storage.set(key, witnesses);
        sounds.remove(level);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), 156, 63, 1825.4, 12, .6, .5, .3, .22);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, 156, 62.8, 1825.4, 8, .6, .3, .3, .015);
        level.playSound(null, ROCK, ModSounds.PARROT_WORK_COMPLETE.get(), SoundSource.BLOCKS, 1, 1);
    }

    private static boolean atEntrance(ServerPlayer player) {
        return player.getY() >= 60 && ROCK.closerToCenterThan(player.position(), 17);
    }

    private static ResourceLocation rescueKey(FarmInstance farm) {
        return new ResourceLocation("stardewcraft", "professor_rescue/" + farm.getInstanceId());
    }

    private static double farewellOffset(ServerLevel level) {
        // The original exit walks four tiles south; the last two cross the daily dig-site spawns.
        double startZ = 1827.9;
        int steps = 0;
        for (int i = 1; i <= 16; i++) {
            double z = startZ + i * .25;
            var feet = new AABB(156.75, 62.001, z - .3, 157.35, 63.85, z + .3);
            if (level.getBlockCollisions(null, feet).iterator().hasNext()
                    || !level.getBlockCollisions(null, feet.move(0, -.05, 0)).iterator().hasNext()
                    || !level.getFluidState(BlockPos.containing(157.05, 62, z)).isEmpty()) break;
            steps = i;
        }
        return (steps - 16) * .25;
    }

    private static void playRescue(ServerLevel level, FarmInstance farm) {
        var storage = level.getServer().getCommandStorage();
        var key = rescueKey(farm);
        var pending = storage.get(key);
        if (pending.isEmpty()) return;
        for (var viewer : level.players()) {
            String id = viewer.getStringUUID();
            if (!pending.contains(id) || !atEntrance(viewer) || viewer.isSpectator() || !viewer.isAlive()) continue;
            if (EventSeenData.get(level).hasSeen(viewer.getUUID(), RESCUE)) {
                pending = pending.copy();
                pending.remove(id);
                storage.set(key, pending);
            } else if (level.getGameTime() >= pending.getLong(id) && ServerCutsceneTracker.canStartEvent(viewer, RESCUE)) {
                // Keep interrupted sessions available on return. Completed or skipped scenes are recorded by the tracker.
                PacketDistributor.sendToPlayer(viewer, new CutsceneAnchorPayload("professor_farewell", 0, 0, farewellOffset(level)));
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
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !VolcanoPassages.trackedPassage(player, ROCK, INNER)) return null;
        var farm = IslandParrotWorks.DIG_SITE.farm(level).orElse(null);
        if (farm == null || !IslandParrotWorks.DIG_SITE.completed(farm)) return null;
        if (prepare) fitBank(level);
        if (!open(farm)) return null;
        if (prepare && level.getBlockState(ROCK).is(GingerIslandBlocks.get("ginger_professor_boulder"))) clearRock(level);
        for (int dx = -1; dx <= 0; dx++) {
            for (int dy = 0; dy < 2; dy++) {
                var exterior = ROCK.offset(dx, dy, 0);
                if (!level.isEmptyBlock(exterior) || !level.getBlockState(exterior.north()).is(Blocks.BLACK_STAINED_GLASS)
                        || !level.getBlockState(INNER.offset(dx + 1, dy, 1)).is(Blocks.BLACK_CONCRETE)) return null;
            }
        }
        return DOOR;
    }

    private static boolean managed(ServerLevel level, BlockPos pos) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY && atRock(pos)
                && level.getBlockState(pos).is(GingerIslandBlocks.get("ginger_professor_boulder"));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hit(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !managed(p.serverLevel(), event.getPos())) return;
        event.setCanceled(true);
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START
                || !com.stardew.craft.inventory.InventoryOrganizeService.isTool(p.getMainHandItem())
                || !IslandParrotWorks.DIG_SITE.completed(p.serverLevel())) return;
        var level = p.serverLevel();
        var sequence = sounds.computeIfAbsent(level, ignored -> new Knocks());
        sequence.remaining = 0;
        sequence.tool = true;
        sequence.reply = level.getGameTime() + 24;
        hammer(level);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void protect(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && managed(level, event.getPos())) event.setCanceled(true);
    }

    private static void hammer(ServerLevel level) {
        level.playSound(null, ROCK, ModSounds.HAMMER.get(), SoundSource.BLOCKS, 1, 1);
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        if (!level.hasChunkAt(ROCK) || level.players().stream().noneMatch(ProfessorCave::atEntrance)) {
            sounds.remove(level);
            return;
        }
        if (!managed(level, ROCK)) {
            sounds.remove(level);
            if (level.getGameTime() % 5 == 0)
                IslandParrotWorks.DIG_SITE.farm(level).filter(ProfessorCave::open).ifPresent(farm -> playRescue(level, farm));
            return;
        }
        if (!IslandParrotWorks.DIG_SITE.completed(level)) {
            sounds.remove(level);
            return;
        }
        var seq = sounds.computeIfAbsent(level, ignored -> new Knocks());
        long now = level.getGameTime();
        if (seq.reply != 0 && now >= seq.reply) {
            int line = level.random.nextInt(4) + (seq.tool ? 4 : 0);
            for (var viewer : level.players())
                if (viewer.getY() >= 60 && ROCK.closerToCenterThan(viewer.position(), 17))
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
        hammer(level);
        seq.next = now + 10;
        if (--seq.remaining == 0 && level.random.nextBoolean()) {
            seq.tool = false;
            seq.reply = now + 20;
        }
    }
}
