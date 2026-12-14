package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Scene-only versions leave player furniture and the water below the mooring alone. */
public final class PiratePartyFurnishing extends MapDecorStaticBlock {
    private final List<BlockPos> anchors;
    private final Direction facing;
    private final String furnishing;
    private final String model;
    private enum Support { FLOOR, WALL, WATER }
    private final Support support;
    private final BoatCellCollision hull;
    private final Map<BlockPos, Set<BlockPos>> footprints = new HashMap<>();

    public static PiratePartyFurnishing rug() {
        return new PiratePartyFurnishing("pirate_purple_rug", SoundType.WOOL, Direction.NORTH, Support.FLOOR, new BlockPos(260, 51, 1891));
    }

    public static PiratePartyFurnishing skiff() {
        return new PiratePartyFurnishing("pirate_cove_rowboat", SoundType.WOOD, Direction.SOUTH, Support.WATER, new BlockPos(259, 50, 1913));
    }

    public static PiratePartyFurnishing narrowBarrel() {
        return new PiratePartyFurnishing("pirate_barrel_dark", SoundType.WOOD, Direction.NORTH, Support.FLOOR,
                new BlockPos(262, 51, 1896));
    }

    public static PiratePartyFurnishing wideCask() {
        // Retain this registry ID for old saves. Its party prop now uses the ordinary decorative barrel.
        return new PiratePartyFurnishing("barrel", "stardewcraft:decor/common/barrel_5", SoundType.WOOD, Direction.NORTH, Support.FLOOR,
                new BlockPos(263, 51, 1896));
    }

    public static PiratePartyFurnishing cannon() {
        return new PiratePartyFurnishing("pirate_cannon", SoundType.WOOD, Direction.NORTH, Support.FLOOR,
                new BlockPos(245, 51, 1892), new BlockPos(255, 50, 1905), new BlockPos(254, 50, 1907));
    }

    public static PiratePartyFurnishing flag() {
        return new PiratePartyFurnishing("pirate_skull_flag", SoundType.WOOL, Direction.SOUTH, Support.WALL, new BlockPos(255, 52, 1893));
    }

    public static PiratePartyFurnishing bar() {
        return new PiratePartyFurnishing("pirate_bar_assembly", SoundType.WOOD, Direction.WEST, Support.FLOOR, new BlockPos(266, 51, 1895));
    }

    private PiratePartyFurnishing(String furnishing, SoundType sound, Direction facing, Support support, BlockPos... anchors) {
        this(furnishing, "stardewcraft:block/ginger_island/" + furnishing + (support == Support.WATER ? "_afloat" : ""), sound, facing, support, anchors);
    }

    private PiratePartyFurnishing(String furnishing, String model, SoundType sound, Direction facing, Support support, BlockPos... anchors) {
        super(Properties.of().noOcclusion().sound(sound)
                        .strength(-1, 3600000).noLootTable().pushReaction(PushReaction.BLOCK),
                model);
        this.furnishing = furnishing;
        this.anchors = List.of(anchors);
        this.facing = facing;
        this.support = support;
        hull = support == Support.WATER ? new BoatCellCollision() : null;
        this.model = model;
    }

    @Override public String getDescriptionId() { return furnishing.equals("barrel") ? ModBlocks.BARREL.get().getDescriptionId() : "block.stardewcraft.ginger_" + furnishing; }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (hull == null) return super.getCollisionShape(state, level, pos, context);
        return hull.shape(this, state, level, pos, ignored -> model, () -> getShape(state, level, pos, context));
    }

    void updateRoom(ServerLevel level, boolean party) {
        updateRoom(level, BlockPos.ZERO, party);
    }

    /** {@code offset} is the island copy's translation from the authored coordinates. */
    void updateRoom(ServerLevel level, BlockPos offset, boolean party) {
        for (var authored : anchors) {
            var anchor = authored.offset(offset);
            if (level.hasChunkAt(anchor) && level.isPositionEntityTicking(anchor)) updateSite(level, authored, offset, party);
        }
    }

    private void updateSite(ServerLevel level, BlockPos authored, BlockPos offset, boolean party) {
        var anchor = authored.offset(offset);
        var cached = footprints.computeIfAbsent(authored, pos -> placementPositions(pos, facing));
        Set<BlockPos> footprint = offset.equals(BlockPos.ZERO) ? cached
                : cached.stream().map(pos -> pos.offset(offset)).collect(java.util.stream.Collectors.toSet());
        var main = defaultBlockState().setValue(FACING, facing);
        var extension = main.setValue(PART, Part.EXTENSION);
        boolean display = party;
        for (var pos : footprint) {
            if (!level.isPositionEntityTicking(pos)) return;
            if (!display) continue;
            var state = level.getBlockState(pos);
            display = (state.isAir() || state.is(this)) && hasSupport(level, pos, footprint);
        }
        for (var pos : footprint) {
            var current = level.getBlockState(pos);
            var next = display ? (pos.equals(anchor) ? main : extension) : Blocks.AIR.defaultBlockState();
            if (current != next && (display || current.is(this))) {
                // All reserved cells occupy air between parties. Shape updates mid-batch would retire an unconnected extension.
                replaceStructureCell(level, pos, next, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    private boolean hasSupport(ServerLevel level, BlockPos pos, Set<BlockPos> footprint) {
        var face = support == Support.WALL ? facing : Direction.UP;
        var backing = pos.relative(face.getOpposite());
        if (footprint.contains(backing)) return true;
        var state = level.getBlockState(backing);
        if (support == Support.WATER) {
            return (state.is(Blocks.WATER) || state.is(ModBlocks.COVE_WRECK.get())) && level.getFluidState(backing).isSource();
        }
        return state.isFaceSturdy(level, backing, face);
    }
}
