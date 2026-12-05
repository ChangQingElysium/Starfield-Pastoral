package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.world.PlayerAreaEvictionService;
import com.stardew.craft.interior.door.DoorConnection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** The driftwood on the path to IslandSouthEast clears permanently when the resort is built. */
@EventBusSubscriber(modid = "stardewcraft")
public final class SoutheastBeachPassage extends MapDecorStaticBlock {
    private static final BlockPos ROOT = new BlockPos(206, 60, 1903);
    private static final Direction FACING_SHORE = Direction.EAST;
    private static final Vec3 BEACH_EXIT = new Vec3(201.5, 60, 1904.5);
    private static final AABB PASSAGE = new AABB(204, 60, 1903, 207, 62, 1908);
    public static final int COVE_PORTAL_ID = 111;
    private static final BlockPos OUTSIDE_BACKING = new BlockPos(233, 60, 1892);
    private static final BlockPos SHORE_LIGHT = OUTSIDE_BACKING.south().above();
    private static final BlockPos INSIDE_BACKING = new BlockPos(232, 51, 1892);
    // Leave room for the player's body to cross before either solid backing stops it.
    private static final DoorConnection COVE = new DoorConnection(new Vec3(232.56, 61, 1893),
            new Vec3(233.44, 52, 1893), 2, 1, -1, 2, true);
    private static final String GATE = "IslandSouth.southeast_beach";

    public SoutheastBeachPassage() {
        super(Block.Properties.of().strength(-1, 3600000).sound(SoundType.WOOD).noOcclusion()
                .noLootTable().pushReaction(PushReaction.BLOCK), "stardewcraft:block/ginger_island/island_beach_driftwood_pile");
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        if (level.getGameTime() % 20 == 0) CoveMoonlightJellies.updateShore(level);
        boolean updateProp = level.getGameTime() % 20 == 0 && level.isPositionEntityTicking(ROOT);
        boolean updateLight = level.getGameTime() % 20 == 0 && level.isPositionEntityTicking(SHORE_LIGHT);
        if (level.getGameTime() % 20 == 0 && level.isPositionEntityTicking(INSIDE_BACKING)) repairLintel(level);
        if (!updateProp && !updateLight && level.players().stream().noneMatch(p -> nearBeach(p.position()))) return;
        boolean open = IslandParrotWorks.RESORT.completed(level);
        if (updateProp) ModBlocks.SOUTHEAST_DRIFTWOOD.get().reconcile(level, open);
        if (updateLight) updateShoreLight(level, open && PirateCoveParty.isPartyTime(level));
        if (open) return;
        for (var player : level.players()) {
            var pos = player.position();
            if (!nearBeach(pos)) continue;
            boolean inside = lockedFootprint(pos);
            if (inside && player.isFallFlying()) player.stopFallFlying();
            if (inside && player.isPassenger()) player.stopRiding();
            PlayerAreaEvictionService.enforce(player, GATE, inside, BEACH_EXIT, null);
        }
    }

    private static void repairLintel(ServerLevel level) {
        var key = new net.minecraft.resources.ResourceLocation("stardewcraft", "ginger_island/cove_lintel");
        var storage = level.getServer().getCommandStorage();
        if (storage.get(key).getBoolean("installed")) return;
        // The lower two rows are still required by hasBacking.
        for (int dz = 0; dz < 2; dz++) {
            var top = INSIDE_BACKING.south(dz).above(2);
            if (level.getBlockState(top).is(Blocks.BLACK_CONCRETE)
                    && level.getBlockState(top.below()).is(Blocks.BLACK_CONCRETE))
                level.setBlockAndUpdate(top, ModBlocks.MINE_EARTH_WALL.get().defaultBlockState());
        }
        var record = new net.minecraft.nbt.CompoundTag();
        record.putBoolean("installed", true);
        storage.set(key, record);
    }

    private static boolean nearBeach(Vec3 pos) {
        return pos.x >= 196 && pos.x < 278 && pos.z >= 1873 && pos.z < 1938;
    }

    // Cover the receiving shore, offshore approach and underground cove at every height.
    // The narrow strip beside the resort starts at the first occupied driftwood cell.
    static boolean lockedFootprint(Vec3 pos) {
        return (pos.x >= 207 && pos.x < 270 && pos.z >= 1880 && pos.z < 1930)
                || withinCoveFootprint(pos.x, pos.z)
                || (pos.x >= 204 && pos.x < 207 && pos.z >= 1902 && pos.z < 1910);
    }

    /** The playable cavern sits below the same beach biome, including the submerged dock. */
    public static boolean insideCove(BlockPos pos) {
        return withinCoveFootprint(pos.getX(), pos.getZ()) && pos.getY() >= 46 && pos.getY() < 57;
    }

    private static boolean withinCoveFootprint(double x, double z) {
        return x >= 233 && x < 273 && z >= 1885 && z < 1926;
    }

    public static boolean onSoutheastShore(BlockPos pos) {
        return pos.getX() >= 207 && pos.getX() < 270 && pos.getZ() >= 1880 && pos.getZ() < 1930
                && pos.getY() >= 57 && pos.getY() < 79;
    }

    public static DoorConnection covePortal(ServerPlayer player) {
        var level = player.serverLevel();
        if (level.dimension() != ModDimensions.STARDEW_VALLEY
                || !VolcanoPassages.trackedPassage(player, OUTSIDE_BACKING, INSIDE_BACKING)
                || !IslandParrotWorks.RESORT.completed(level)) return null;
        return hasBacking(level, OUTSIDE_BACKING) && hasBacking(level, INSIDE_BACKING) ? COVE : null;
    }

    /** The opening event lands one tile farther out than the ordinary exterior threshold, facing east. */
    @javax.annotation.Nullable
    static Vec3 partyLanding(ServerPlayer player) {
        var level = player.serverLevel();
        Vec3 foot = Vec3.atBottomCenterOf(OUTSIDE_BACKING.west(3)).add(0, 0, .5);
        for (int step = 0; step <= 2; step++) {
            var candidate = foot.add(-step, 0, 0);
            var ground = BlockPos.containing(candidate).below();
            if (level.hasChunkAt(ground) && level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)
                    && level.noCollision(player, player.getBoundingBox().move(candidate.subtract(player.position())))) return candidate;
        }
        return null;
    }

    private static boolean hasBacking(ServerLevel level, BlockPos foot) {
        var corner = level.getBlockState(foot.south().above());
        return level.getBlockState(foot).is(Blocks.BLACK_CONCRETE)
                && level.getBlockState(foot.above()).is(Blocks.BLACK_CONCRETE)
                && level.getBlockState(foot.south()).is(Blocks.BLACK_CONCRETE)
                && (corner.is(Blocks.BLACK_CONCRETE) || foot.equals(OUTSIDE_BACKING) && corner.is(ModBlocks.LIT_COVE_BACKING.get()));
    }

    // The party entrance in IslandSouthEast lights its wooden approach from inside the opening.
    private static void updateShoreLight(ServerLevel level, boolean party) {
        var state = level.getBlockState(SHORE_LIGHT);
        var lit = ModBlocks.LIT_COVE_BACKING.get();
        boolean visible = party && hasBacking(level, OUTSIDE_BACKING) && hasBacking(level, INSIDE_BACKING);
        if (visible && state.is(Blocks.BLACK_CONCRETE)) {
            level.setBlockAndUpdate(SHORE_LIGHT, lit.defaultBlockState());
        } else if (!visible && state.is(lit)) {
            level.setBlockAndUpdate(SHORE_LIGHT, Blocks.BLACK_CONCRETE.defaultBlockState());
        }
    }

    private void reconcile(ServerLevel level, boolean open) {
        var cells = occupiedOffsets(FACING_SHORE);
        // The model straddles two chunks. Wait until the entire assembly can be updated.
        for (var offset : cells) {
            if (!level.hasChunkAt(ROOT.offset(offset.dx(), offset.dy(), offset.dz()))) return;
        }
        var main = defaultBlockState().setValue(FACING, FACING_SHORE);
        if (open) {
            for (var offset : cells) {
                var pos = ROOT.offset(offset.dx(), offset.dy(), offset.dz());
                if (level.getBlockState(pos).is(this))
                    replaceStructureCell(level, pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            return;
        }
        if (!level.getBlockState(ROOT.below()).isFaceSturdy(level, ROOT.below(), Direction.UP)) return;
        boolean incomplete = false;
        for (var offset : cells) {
            var pos = ROOT.offset(offset.dx(), offset.dy(), offset.dz());
            var state = level.getBlockState(pos);
            if (!state.is(this) && !state.isAir()) return;
            if (state.isAir()) incomplete = true;
        }
        if (!incomplete || !level.getEntities((Entity) null, PASSAGE, e -> !e.isSpectator()).isEmpty()) return;
        for (var offset : cells) {
            var pos = ROOT.offset(offset.dx(), offset.dy(), offset.dz());
            if (level.isEmptyBlock(pos)) {
                var state = pos.equals(ROOT) ? main : main.setValue(PART, Part.EXTENSION);
                replaceStructureCell(level, pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }
}
