package com.stardew.craft.communitycenter.block;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import javax.annotation.Nullable;
import java.util.LinkedHashSet;
import java.util.Set;

/** One boiler in three conditions; twelve reserved cells share one owner and one drop. */
public final class CommunityBoilerBlock extends MapDecorStaticBlock implements EntityBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 11);
    public static final BooleanProperty LEGACY = BooleanProperty.create("legacy");
    public enum Phase implements net.minecraft.util.StringRepresentable {
        BROKEN, REPAIRED, RUNNING;
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    public static final EnumProperty<Phase> PHASE = EnumProperty.create("phase", Phase.class);
    private static final ThreadLocal<Boolean> MIGRATING = ThreadLocal.withInitial(() -> false);

    public CommunityBoilerBlock(Properties properties) {
        super(properties, "stardewcraft:block/communitycenter/boiler_particles", 4, 0, 0, 28, 45, 22);
        registerDefaultState(defaultBlockState().setValue(CELL, 0).setValue(PHASE, Phase.REPAIRED).setValue(LEGACY,true));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL, PHASE, LEGACY);
    }

    public static BlockPos localOffset(int cell) { return new BlockPos(cell % 2, cell / 4, cell / 2 % 2); }

    public static BlockPos rotateOffset(BlockPos offset, Direction facing) {
        return switch (facing) {
            case EAST -> new BlockPos(-offset.getZ(), offset.getY(), offset.getX());
            case SOUTH -> new BlockPos(-offset.getX(), offset.getY(), -offset.getZ());
            case WEST -> new BlockPos(offset.getZ(), offset.getY(), -offset.getX());
            default -> offset;
        };
    }

    @Override protected Set<CellOffset> localOccupiedOffsets() {
        Set<CellOffset> cells = new LinkedHashSet<>();
        for (int i = 0; i < 12; i++) cells.add(new CellOffset(i % 2, i / 4, i / 2 % 2));
        return cells;
    }

    @Override protected BlockState extensionState(BlockState main, BlockPos offset) {
        Direction facing = main.getValue(FACING);
        Direction inverse = facing == Direction.EAST ? Direction.WEST : facing == Direction.WEST ? Direction.EAST : facing;
        BlockPos local = rotateOffset(offset, inverse);
        return main.setValue(PART, Part.EXTENSION).setValue(CELL, local.getX() + 2 * local.getZ() + 4 * local.getY());
    }

    @Override protected @Nullable CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getValue(LEGACY)) {
            var candidates=legacyCandidates(level,pos,state);
            if(candidates.size()!=1)return null;
            var offset=pos.subtract(candidates.iterator().next());return new CellOffset(offset.getX(),offset.getY(),offset.getZ());
        }
        if (state.getValue(CELL) == 0) return null;
        BlockPos offset = rotateOffset(localOffset(state.getValue(CELL)), state.getValue(FACING));
        BlockState main = level.getBlockState(pos.subtract(offset));
        return main.is(this) && main.getValue(PART) == Part.MAIN && main.getValue(CELL) == 0
                && main.getValue(FACING) == state.getValue(FACING)
                ? new CellOffset(offset.getX(), offset.getY(), offset.getZ()) : null;
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if(state.getValue(LEGACY))return Shapes.join(getShape(state,level,pos,context),Shapes.block(),BooleanOp.AND);
        BlockPos local = localOffset(state.getValue(CELL));
        VoxelShape cell = Shapes.join(canonicalShape().move(-local.getX(), -local.getY(), -local.getZ()), Shapes.block(), BooleanOp.AND);
        return rotateShapeForFacing(cell, state.getValue(FACING));
    }

    @Override protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        for(var target:placementPositions(pos,facing))if(!level.hasChunkAt(target))return false;
        if (!super.canPlaceAtFacing(level, pos, facing, context)) return false;
        BlockState main = defaultBlockState().setValue(FACING, facing).setValue(LEGACY,false);
        for (int i = 0; i < 12; i++) {
            BlockPos offset = rotateOffset(localOffset(i), facing), target = pos.offset(offset);
            if (!level.hasChunkAt(target) || !level.getFluidState(target).isEmpty()
                    || level.getBlockEntity(target) != null) return false;
            if (context.getPlayer() != null && !context.getPlayer().mayUseItemAt(target, context.getClickedFace(), context.getItemInHand())) return false;
            BlockState cell = i == 0 ? main : extensionState(main, offset);
            if (!level.isUnobstructed(cell, target, CollisionContext.empty())) return false;
        }
        return supported(level, pos, facing);
    }

    private static boolean supported(LevelReader level, BlockPos pos, Direction facing) {
        for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
            BlockPos floor = pos.offset(rotateOffset(new BlockPos(x, 0, z), facing)).below();
            if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) return false;
        }
        return true;
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if(MIGRATING.get())return true;
        if(state.getValue(LEGACY))return state.getValue(PART)==Part.MAIN||findMainPos(level,pos,state)!=null;
        BlockPos main = findMainPos(level, pos, state);
        return main != null && supported(level, main, state.getValue(FACING));
    }

    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        if(!state.getValue(LEGACY))return super.getShape(state,level,pos,context);
        var root=findMainPos(level,pos,state);if(root==null)return Shapes.empty();
        boolean broken=state.is(com.stardew.craft.block.ModBlocks.BROKEN_BOILER.get());
        return rotateShapeForFacing(com.stardew.craft.block.shape.ModelVoxelShapeCache.shapeFromModelId(
                "stardewcraft:block/decor/common/"+(broken?"broken_boiler":"boiler_decor")),state.getValue(FACING))
                .move(root.getX()-pos.getX(),root.getY()-pos.getY(),root.getZ()-pos.getZ());
    }
    private Set<BlockPos> legacyCandidates(BlockGetter level,BlockPos pos,BlockState state) {
        Set<BlockPos> roots=new LinkedHashSet<>();
        for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++) {
            var candidate=pos.subtract(rotateOffset(new BlockPos(x,y,z),state.getValue(FACING)));var root=level.getBlockState(candidate);
            if(root.is(this)&&root.getValue(LEGACY)&&root.getValue(PART)==Part.MAIN&&root.getValue(FACING)==state.getValue(FACING))roots.add(candidate);
        }
        return roots;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state=super.getStateForPlacement(context);
        if(state==null)return null;
        Phase phase=Phase.REPAIRED;
        if(context.getLevel() instanceof net.minecraft.server.level.ServerLevel server){
            var owner=CommunityBulletinBoardBlock.owner(server,context.getClickedPos());
            phase=phaseForOwner(server,owner,owner==null?phase:Phase.BROKEN);
        }
        return state.setValue(LEGACY,false).setValue(PHASE,phase);
    }
    public static Phase phaseForOwner(net.minecraft.server.level.ServerLevel level,@Nullable java.util.UUID owner,Phase current) {
        if(owner==null)return current;
        if (com.stardew.craft.communitycenter.cutscene.AreaRestoreCutscene.waitingToRestoreArea(level, owner, 3))
            return current;
        return com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(level).isAreaComplete(owner,3)
                ? current==Phase.BROKEN?Phase.RUNNING:current : Phase.BROKEN;
    }
    public void setPhase(Level level,BlockPos root,BlockState main,Phase phase) {
        for(var cell:placementPositions(root,main.getValue(FACING))) {
            var state=level.getBlockState(cell);
            if(state.is(this)&&!state.getValue(LEGACY)&&root.equals(findMainPos(level,cell,state))&&state.getValue(PHASE)!=phase)level.setBlock(cell,state.setValue(PHASE,phase),3);
        }
    }
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,@Nullable net.minecraft.world.entity.LivingEntity placer,net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level,pos,state,placer,stack);
        if(!level.isClientSide)level.scheduleTick(pos,this,1);
    }
    @Override public void tick(BlockState state,net.minecraft.server.level.ServerLevel level,BlockPos pos,net.minecraft.util.RandomSource random) {
        if(state.getValue(PART)!=Part.MAIN)return;
        if(state.getValue(LEGACY)) { if(!upgradeLegacy(level,pos,state))level.scheduleTick(pos,this,20);return; }
        setPhase(level,pos,state,phaseForOwner(level,CommunityBulletinBoardBlock.owner(level,pos),state.getValue(PHASE)));
        level.scheduleTick(pos,this,20);
    }
    /** Old negative-Y footprints move down one cell; occupied/ambiguous cells are never overwritten. */
    public boolean upgradeLegacy(Level level,BlockPos root,BlockState state) {
        if(!state.getValue(LEGACY))return true;
        var facing=state.getValue(FACING);var old=new LinkedHashSet<BlockPos>();
        for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++) {
            var cell=root.offset(rotateOffset(new BlockPos(x,y,z),facing));if(!level.hasChunkAt(cell))return false;
            var part=level.getBlockState(cell);
            if(!part.is(this)||!part.getValue(LEGACY))continue;
            if(cell.equals(root)||part.getValue(PART)==Part.EXTENSION&&legacyCandidates(level,cell,part).equals(Set.of(root)))old.add(cell);
        }
        var target=root.below();var canonical=(CommunityBoilerBlock)com.stardew.craft.block.ModBlocks.BOILER_DECOR.get();
        var wanted=canonical.placementPositions(target,facing);
        if(!supported(level,target,facing))return false;
        Phase phase=state.is(com.stardew.craft.block.ModBlocks.BROKEN_BOILER.get())?Phase.BROKEN:Phase.REPAIRED;
        if(level instanceof net.minecraft.server.level.ServerLevel server)phase=phaseForOwner(server,CommunityBulletinBoardBlock.owner(server,target),phase);
        var main=canonical.defaultBlockState().setValue(LEGACY,false).setValue(FACING,facing).setValue(PHASE,phase);
        for(int i=0;i<12;i++) {
            var offset=rotateOffset(localOffset(i),facing);var pos=target.offset(offset);
            if(!level.hasChunkAt(pos)||level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos))return false;
            if(!old.contains(pos)&&(!level.isEmptyBlock(pos)||!level.getFluidState(pos).isEmpty()||level.getBlockEntity(pos)!=null))return false;
            if(!level.isUnobstructed(i==0?main:canonical.extensionState(main,offset),pos,CollisionContext.empty()))return false;
        }
        boolean previous=MIGRATING.get();MIGRATING.set(true);
        try {
            // Remove old roots first so no stale BE survives at what becomes an extension.
            for(var cell:old) {level.removeBlockEntity(cell);level.setBlock(cell,Blocks.AIR.defaultBlockState(),2|16);}
            level.setBlock(target,main,2|16);
            for(int i=1;i<12;i++){var offset=rotateOffset(localOffset(i),facing);level.setBlock(target.offset(offset),canonical.extensionState(main,offset),2|16);}
        } finally {MIGRATING.set(previous);}
        for(var cell:old)level.updateNeighborsAt(cell,canonical);
        for(var cell:wanted)level.updateNeighborsAt(cell,canonical);
        level.scheduleTick(target,canonical,1);return true;
    }
    @Override public InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if(!player.getMainHandItem().isEmpty()||!player.mayBuild())return InteractionResult.PASS;
        var root=findMainPos(level,pos,state);if(root==null)return InteractionResult.PASS;
        if(level.isClientSide)return InteractionResult.SUCCESS;
        var server=(net.minecraft.server.level.ServerLevel)level;
        if(server.dimension().equals(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY)
                && com.stardew.craft.interior.PlayerInteriorAllocator.get(server).isInsideWarehouse(root))return InteractionResult.CONSUME;
        if(state.getValue(LEGACY)){upgradeLegacy(level,root,level.getBlockState(root));return InteractionResult.CONSUME;}
        var owner=CommunityBulletinBoardBlock.owner(server,root);
        if(owner!=null&&!com.stardew.craft.communitycenter.state.CommunityCenterOwnership.shares(player.getUUID(),owner))return InteractionResult.CONSUME;
        var current=phaseForOwner(server,owner,level.getBlockState(root).getValue(PHASE));
        var next=player.isShiftKeyDown()&&owner==null?(current==Phase.BROKEN?Phase.REPAIRED:Phase.BROKEN)
                :current==Phase.BROKEN?Phase.BROKEN:current==Phase.RUNNING?Phase.REPAIRED:Phase.RUNNING;
        setPhase(level,root,level.getBlockState(root),next);
        if(next!=current)level.playSound(null,root,next==Phase.RUNNING?SoundEvents.FLINTANDSTEEL_USE:SoundEvents.FIRE_EXTINGUISH,SoundSource.BLOCKS,.55f,1);
        return InteractionResult.CONSUME;
    }
    private net.minecraft.world.item.ItemStack drop(BlockState state) {
        var stack=new net.minecraft.world.item.ItemStack(com.stardew.craft.item.ModItems.BOILER_DECOR.get());
        boolean broken=state.getValue(LEGACY)?state.is(com.stardew.craft.block.ModBlocks.BROKEN_BOILER.get()):state.getValue(PHASE)==Phase.BROKEN;
        if(broken)com.stardew.craft.port.PortItemData.set(stack, com.stardew.craft.port.net.minecraft.core.component.DataComponents.BLOCK_STATE,new com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties(java.util.Map.of("phase","broken")));
        return stack;
    }
    @Override public java.util.List<net.minecraft.world.item.ItemStack> getDrops(BlockState state,net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        return state.getValue(PART)==Part.MAIN?java.util.List.of(drop(state)):java.util.List.of();
    }
    @Override protected net.minecraft.world.item.ItemStack extensionRemovalDrop(Level level,BlockPos root) { return drop(level.getBlockState(root)); }
    @Override public void playerWillDestroy(Level level,BlockPos pos,BlockState state,Player player) {
        if(state.getValue(LEGACY)&&state.getValue(PART)==Part.EXTENSION) {
            var root=findMainPos(level,pos,state);if(root!=null&&!level.isClientSide)level.destroyBlock(root,!player.isCreative());return;
        }
        super.playerWillDestroy(level,pos,state,player);
    }
    @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
        if(MIGRATING.get()){if(!state.is(next.getBlock()))level.removeBlockEntity(pos);return;}
        if(!state.getValue(LEGACY)){super.onRemove(state,level,pos,next,moving);return;}
        if(state.is(next.getBlock()))return;
        if(state.getValue(PART)==Part.EXTENSION) {
            var root=findMainPos(level,pos,state);if(root!=null)level.destroyBlock(root,!dropsSuppressed());return;
        }
        boolean previous=MIGRATING.get();MIGRATING.set(true);
        try {
            for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++) {
                var cell=pos.offset(rotateOffset(new BlockPos(x,y,z),state.getValue(FACING)));if(cell.equals(pos))continue;
                var part=level.getBlockState(cell);
                if(!part.is(this)||!part.getValue(LEGACY)||part.getValue(PART)!=Part.EXTENSION||part.getValue(FACING)!=state.getValue(FACING))continue;
                var candidates=legacyCandidates(level,cell,part);candidates.remove(pos);
                if(candidates.isEmpty())level.removeBlock(cell,false);
            }
        } finally {MIGRATING.set(previous);}
        level.removeBlockEntity(pos);
    }
    @Override public int getLightEmission(BlockState state,BlockGetter level,BlockPos pos) {
        return !state.getValue(LEGACY)&&state.getValue(PHASE)==Phase.RUNNING&&state.getValue(CELL)<2?12:0;
    }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos,BlockState state) {
        return state.getValue(PART)==Part.MAIN?new CommunityBoilerBlockEntity(pos,state):null;
    }
}
