package com.stardew.craft.block.decor;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Cell zero identifies the original, centred bear. Cells 1–4 are a two-wide seated bear. */
public final class LargeBearBlock extends DesertPrizeFurniture {
    private static final VoxelShape SEATED = Shapes.or(
            box(6,0,0.2,26,8,14.5), box(5.8,4,4,26.2,14,15.95),
            box(1.5,6,5,30.5,13,11.5), box(8,13,4,24,17.5,13.8),
            box(11,14,1.6,21,22,10), box(8.7,20,3.7,23.3,24.6,5));
    private final Map<Direction,Set<CellOffset>> oldOffsets = new EnumMap<>(Direction.class);
    private final Map<Direction,VoxelShape> oldShapes = new EnumMap<>(Direction.class);

    public LargeBearBlock() {
        super(Properties.of().mapColor(MapColor.COLOR_BLUE).sound(SoundType.WOOL).noOcclusion().strength(.3f,.5f),
                "stardewcraft:block/cinema/large_bear/1", 2,2,1, Mount.FLOOR,1.5,0,0.1,30.5,24.6,15.95);
        var original = box(-10,0,0,26,31.3,21);
        for (var facing : Direction.Plane.HORIZONTAL) {
            oldShapes.put(facing,rotateShapeForFacing(original,facing));
            var offsets = new LinkedHashSet<CellOffset>();
            for (int x=-1;x<=1;x++) for (int y=0;y<2;y++) for (int z=0;z<2;z++)
                offsets.add(new CellOffset(x,y,z).rotateY(facing));
            oldOffsets.put(facing,Set.copyOf(offsets));
        }
    }

    @Override protected VoxelShape canonicalShape() { return SEATED; }

    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(CELL,1);
    }

    @Override protected Set<CellOffset> savedOffsets(BlockState state) {
        return state.getValue(CELL)==0 ? oldOffsets.get(state.getValue(FACING)) : super.savedOffsets(state);
    }

    @Override protected boolean matchesSavedExtension(BlockState main, CellOffset offset, BlockState candidate) {
        return super.matchesSavedExtension(main,offset,candidate)
                && candidate.getValue(CELL).equals(extensionState(main,new BlockPos(offset.dx(),offset.dy(),offset.dz())).getValue(CELL));
    }

    @Override protected BlockState extensionState(BlockState main, BlockPos offset) {
        if (main.getValue(CELL)==0) return main.setValue(PART,Part.EXTENSION);
        var local = new CellOffset(offset.getX(),offset.getY(),offset.getZ()).unrotateY(main.getValue(FACING));
        return main.setValue(PART,Part.EXTENSION).setValue(CELL,1+local.dx()+2*local.dy());
    }

    @Override protected @Nullable CellOffset findOffsetForExtension(BlockGetter level,BlockPos pos,BlockState state) {
        int cell=state.getValue(CELL);
        Direction facing=state.getValue(FACING);
        if (cell==0) {
            for (var offset : oldOffsets.get(facing)) {
                var root=level.getBlockState(pos.offset(-offset.dx(),-offset.dy(),-offset.dz()));
                if (root.is(this) && root.getValue(CELL)==0 && root.getValue(PART)==Part.MAIN && root.getValue(FACING)==facing)
                    return offset;
            }
            return null;
        }
        if (cell<2 || cell>4) return null;
        var offset = new CellOffset((cell-1)%2,(cell-1)/2,0).rotateY(facing);
        var root = level.getBlockState(pos.offset(-offset.dx(),-offset.dy(),-offset.dz()));
        return root.is(this) && root.getValue(CELL)==1 && root.getValue(PART)==Part.MAIN && root.getValue(FACING)==facing ? offset : null;
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(CELL)!=0) return super.getShape(state,level,pos,context);
        var shape=oldShapes.get(state.getValue(FACING));
        if (state.getValue(PART)==Part.MAIN) return shape;
        var offset=findOffsetForExtension(level,pos,state);
        return offset==null ? Shapes.empty() : shape.move(-offset.dx(),-offset.dy(),-offset.dz());
    }

    @Override protected boolean canSurvive(BlockState state,LevelReader level,BlockPos pos) {
        if (state.getValue(CELL)==0 && state.getValue(PART)==Part.MAIN) return true;
        if (state.getValue(CELL)==2 && !level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP)) return false;
        return super.canSurvive(state,level,pos);
    }
}
