package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.entity.seat.SofaSeatEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/** A purchased piece has one owner cell. Its individually lit model sections turn and break together. */
public class DesertPrizeFurniture extends MapDecorStaticBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 9);
    public enum Mount { FLOOR, WALL, CHAIR }
    private final int width, height, depth;
    private final Mount mount;

    public DesertPrizeFurniture(String model, int width, int height, int depth, Mount mount, SoundType sound,
                                double x, double y, double z, double X, double Y, double Z) {
        this(Properties.of().noOcclusion().strength(.6F).sound(sound), model, width, height, depth, mount, x,y,z,X,Y,Z);
    }

    public DesertPrizeFurniture(Properties properties, String model, int width, int height, int depth, Mount mount,
                                    double x,double y,double z,double X,double Y,double Z) {
        super(properties, model.contains(":") ? model : "stardewcraft:block/festival/" + model, x,y,z,X,Y,Z);
        this.width=width;
        this.height=height;
        this.depth=depth;
        this.mount=mount;
        registerDefaultState(defaultBlockState().setValue(CELL,0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL);
    }

    @Override protected BlockState extensionState(BlockState main, BlockPos offset) {
        var cell = new CellOffset(offset.getX(),offset.getY(),offset.getZ()).unrotateY(main.getValue(FACING));
        return super.extensionState(main,offset).setValue(CELL, cell.dx()+width*(cell.dz()+depth*cell.dy()));
    }

    @Override protected @Nullable CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        int cell=state.getValue(CELL);
        if (cell==0 || cell>=width*height*depth) return null;
        var offset=new CellOffset(cell%width,cell/(width*depth),cell/width%depth).rotateY(state.getValue(FACING));
        var root=level.getBlockState(pos.offset(-offset.dx(),-offset.dy(),-offset.dz()));
        return root.is(this) && root.getValue(PART)==Part.MAIN && root.getValue(FACING)==state.getValue(FACING) ? offset : null;
    }

    protected static VoxelShape chairShape() {
        return net.minecraft.world.phys.shapes.Shapes.or(
                box(1, 0, 1, 15, 9, 15), box(1, 9, 12, 15, 24, 15));
    }

    @Override protected VoxelShape canonicalShape() {
        if (mount == Mount.CHAIR) return chairShape();
        return super.canonicalShape();
    }

    private boolean supported(LevelReader level, BlockPos pos, Direction facing) {
        for (int x=0;x<width;x++) {
            BlockPos column=pos.relative(facing.getClockWise(),x);
            if (mount==Mount.WALL) {
                for (int y=0;y<height;y++) {
                    var backing=column.above(y).relative(facing.getOpposite());
                    if (!level.getBlockState(backing).isFaceSturdy(level,backing,facing)) return false;
                }
            } else for (int z=0;z<depth;z++) {
                var foot=column.relative(facing.getOpposite(),z).below();
                if (!level.getBlockState(foot).isFaceSturdy(level,foot,Direction.UP)) return false;
            }
        }
        return true;
    }

    @Override protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        for (BlockPos cell:placementPositions(pos,facing)) {
            if (!level.hasChunkAt(cell) || !level.getFluidState(cell).isEmpty() || level.getBlockEntity(cell)!=null) return false;
        }
        return supported(level,pos,facing) && super.canPlaceAtFacing(level,pos,facing,context);
    }

    /** Keep the clicked wall cell inside the picture, including clicks near an edge. */
    public @Nullable BlockPlaceContext wallPlacementContext(BlockPlaceContext context) {
        if (mount != Mount.WALL) return context;
        Direction facing = context.getClickedFace();
        if (!facing.getAxis().isHorizontal()) return null;
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                BlockPos root = clicked.relative(facing.getCounterClockWise(), x).below(y);
                BlockPlaceContext candidate = root.equals(clicked) ? context : BlockPlaceContext.at(context, root, facing);
                if (candidate.getClickedPos().equals(root) && candidate.canPlace()
                        && !level.isOutsideBuildHeight(root) && level.getWorldBorder().isWithinBounds(root)
                        && canPlaceAtFacing(level, root, facing, candidate)) return candidate;
            }
        }
        return null;
    }

    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        if (mount!=Mount.WALL) return super.getStateForPlacement(context);
        var facing=context.getClickedFace();
        if (!facing.getAxis().isHorizontal() || !canPlaceAtFacing(context.getLevel(),context.getClickedPos(),facing,context)) return null;
        return defaultBlockState().setValue(FACING,facing);
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(PART)==Part.MAIN) return supported(level,pos,state.getValue(FACING));
        if (mount == Mount.WALL) {
            Direction facing = state.getValue(FACING);
            BlockPos backing = pos.relative(facing.getOpposite());
            if (!level.getBlockState(backing).isFaceSturdy(level, backing, facing)) return false;
        }
        return super.canSurvive(state,level,pos);
    }

    public boolean isChair() { return mount == Mount.CHAIR; }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!isChair()) return super.useWithoutItem(state,level,pos,player,hit);
        if (player.isShiftKeyDown() || player.isPassenger()) return InteractionResult.PASS;
        var root = findMainPos(level,pos,state);
        if (root == null) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            if (SofaSeatEntity.occupied(server,root)) return InteractionResult.CONSUME;
            double offset = 9.0 / 16 - com.stardew.craft.entity.seat.AnimatedDecorSeat.HIPS_FROM_FEET + PortEntities.PLAYER_VEHICLE_ATTACHMENT.y;
            var seat = SofaSeatEntity.getOrCreate(server,root,offset);
            if (seat == null || !player.startRiding(seat,false)) return InteractionResult.PASS;
            seat.positionRider(player);
            float yaw = state.getValue(FACING).toYRot();
            player.setYRot(yaw);
            player.setYHeadRot(yaw);
            player.setYBodyRot(yaw);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (mount==Mount.CHAIR && state.getValue(PART)==Part.MAIN && !next.is(this) && level instanceof ServerLevel server)
            SofaSeatEntity.removeForPos(server,pos);
        super.onRemove(state,level,pos,next,moving);
    }

    public static final class ModelWorkbench extends DesertPrizeFurniture {
        private static final VoxelShape SHAPE = net.minecraft.world.phys.shapes.Shapes.or(
                box(0,14,0,48,16,32), box(4,5,2,44,7,15), box(4,7,13,44,14,15),
                box(1,0,1,4,14,4), box(44,0,1,47,14,4),
                box(1,0,28,4,14,31), box(44,0,28,47,14,31),
                box(1,10,4,4,14,28), box(44,10,4,47,14,28), box(4,10,28,44,14,31));

        public ModelWorkbench() {
            super("stardewcraft:block/farmhouse/harvey_model_workbench/0",3,1,2,
                    Mount.FLOOR,SoundType.WOOD,0,0,0,48,16,32);
        }

        // Map furniture returns the entire outline from each occupied cell. Face-sturdiness
        // checks compare against a unit face, so give them only this cell's part of the desk.
        @Override public VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
            return net.minecraft.world.phys.shapes.Shapes.join(
                    getShape(state,level,pos,net.minecraft.world.phys.shapes.CollisionContext.empty()),
                    net.minecraft.world.phys.shapes.Shapes.block(),net.minecraft.world.phys.shapes.BooleanOp.AND);
        }

        @Override protected VoxelShape canonicalShape() { return SHAPE; }
    }

    public static final class LongPalm extends DesertPrizeFurniture {
        private static final VoxelShape SHAPE = net.minecraft.world.phys.shapes.Shapes.or(
                box(1.5, 0, 1.5, 14.5, 6, 14.5), box(5.5, 6, 5.5, 10.5, 55, 10.5),
                box(3, 55, 3, 13, 63, 13));

        public LongPalm() {
            super(Properties.of().noOcclusion().strength(.6F).sound(SoundType.DECORATED_POT)
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),
                    "stardewcraft:block/cinema/long_palm/0", 1, 4, 1, Mount.FLOOR, 1.5, 0, 1.5, 14.5, 63, 14.5);
        }

        @Override protected VoxelShape canonicalShape() { return SHAPE; }
    }

    /** Zero is off. The four fire frames advance once for the entire hearth. */
    public static final class Light extends DesertPrizeFurniture {
        public static final IntegerProperty FLAME=IntegerProperty.create("flame",0,4);
        private final boolean fireplace;

        public Light(String model, boolean fireplace) {
            this(model, fireplace, SoundType.COPPER, .8F, fireplace ? 80 : 32);
        }

        public Light(String model, boolean fireplace, SoundType sound, float hardness, int modelHeight) {
            super(Properties.of().noOcclusion().strength(hardness).sound(sound)
                    .lightLevel(s -> s.getValue(FLAME)>0 && s.getValue(CELL)<(fireplace?2:3) ? 13 : 0),
                    model,fireplace?2:1,com.stardew.craft.port.PortJava.ceilDiv(modelHeight,16),1,Mount.FLOOR,
                    fireplace?0:3,0,fireplace?1:3,fireplace?32:13,modelHeight,fireplace?16:13);
            this.fireplace=fireplace;
            registerDefaultState(defaultBlockState().setValue(FLAME,0));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(FLAME);
        }

        @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            if (fireplace && state.getValue(CELL)==1 && !level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP))
                return false;
            return super.canSurvive(state,level,pos);
        }

        private void setFlame(ServerLevel level,BlockPos main,BlockState root,int phase) {
            for (var pos:placementPositions(main,root.getValue(FACING))) {
                var state=level.getBlockState(pos);
                if (state.is(this) && (pos.equals(main) || main.equals(findMainPos(level,pos,state))))
                    level.setBlock(pos,state.setValue(FLAME,phase),Block.UPDATE_CLIENTS);
            }
            if (fireplace && phase>0) level.scheduleTick(main,this,2);
        }

        @Override public InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
            if (state.getValue(PART)!=Part.MAIN) return super.useWithoutItem(state,level,pos,player,hit);
            if (level instanceof ServerLevel server) {
                setFlame(server,pos,state,state.getValue(FLAME)==0?1:0);
                if (fireplace) server.playSound(null, pos, com.stardew.craft.sound.ModSounds.FIREBALL.get(),
                        net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (fireplace && state.getValue(CELL) == 0 && state.getValue(FLAME) > 0)
                com.stardew.craft.client.sound.FireplaceSound.hear(pos);
        }

        @Override public void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {
            int phase=state.getValue(FLAME);
            if (fireplace && phase>0 && state.getValue(PART)==Part.MAIN) setFlame(level,pos,state,phase%4+1);
        }
    }
}
