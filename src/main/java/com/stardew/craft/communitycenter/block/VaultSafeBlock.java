package com.stardew.craft.communitycenter.block;

import com.stardew.craft.port.PortItemData;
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

/**
 * One safe (CC reset art, 2026-11-30): 4 wide x 2 deep x 3 tall. Twenty-four body cells and twelve temporary
 * door-clearance cells share one owner and one drop. The open door swings 45 degrees about its left hinge, so its
 * cells run diagonally two rows out in front of the right-hand half (local -z is the front).
 */
public final class VaultSafeBlock extends MapDecorStaticBlock implements EntityBlock {
    public static final int BODY = 24, DOOR = 12;
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, BODY + DOOR - 1);
    public static final BooleanProperty LEGACY = BooleanProperty.create("legacy");
    public enum Phase implements net.minecraft.util.StringRepresentable {
        BROKEN, CLOSED, OPEN;
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    public static final EnumProperty<Phase> PHASE = EnumProperty.create("phase", Phase.class);
    /** Door columns (local x, z), each three cells tall, along the 45-degree swing from the hinge at x = 3. */
    private static final int[][] DOOR_XZ = {{3, -1}, {2, -1}, {2, -2}, {1, -2}};
    private static final ThreadLocal<Boolean> MIGRATING = ThreadLocal.withInitial(() -> false);

    public VaultSafeBlock(Properties properties) {
        super(properties, "stardewcraft:block/communitycenter/vault_safe_particles", 2, 0, 1, 62, 40, 32);
        registerDefaultState(defaultBlockState().setValue(CELL, 0).setValue(PHASE, Phase.CLOSED).setValue(LEGACY,true));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL, PHASE, LEGACY);
    }

    public static BlockPos localOffset(int cell) {
        if (cell < BODY) return new BlockPos(cell % 4, cell / 8, cell / 4 % 2);
        int k = cell - BODY; return new BlockPos(DOOR_XZ[k / 3][0], k % 3, DOOR_XZ[k / 3][1]);
    }
    private static int cellAt(BlockPos local) {
        if (local.getZ() >= 0) return local.getX() + 4 * local.getZ() + 8 * local.getY();
        for (int k = 0; k < DOOR_XZ.length; k++)
            if (DOOR_XZ[k][0] == local.getX() && DOOR_XZ[k][1] == local.getZ()) return BODY + 3 * k + local.getY();
        throw new IllegalArgumentException("not a safe cell: " + local);
    }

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
        for (int i = 0; i < BODY; i++) { var o = localOffset(i); cells.add(new CellOffset(o.getX(), o.getY(), o.getZ())); }
        return cells;
    }

    @Override protected BlockState extensionState(BlockState main, BlockPos offset) {
        Direction facing = main.getValue(FACING);
        Direction inverse = facing == Direction.EAST ? Direction.WEST : facing == Direction.WEST ? Direction.EAST : facing;
        BlockPos local = rotateOffset(offset, inverse);
        return main.setValue(PART, Part.EXTENSION).setValue(CELL, cellAt(local));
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
        return Shapes.join(getShape(state,level,pos,context),Shapes.block(),BooleanOp.AND);
    }

    @Override protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        for(var target:placementPositions(pos,facing))if(!level.hasChunkAt(target))return false;
        if (!super.canPlaceAtFacing(level, pos, facing, context)) return false;
        BlockState main = defaultBlockState().setValue(FACING, facing).setValue(LEGACY,false);
        for (int i = 0; i < BODY; i++) {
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
        for (int x = 0; x < 4; x++) for (int z = 0; z < 2; z++) {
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
        if(!state.getValue(LEGACY)) {
            var offset=localOffset(state.getValue(CELL));
            return rotateShapeForFacing(shape(state.getValue(PHASE)).move(-offset.getX(),-offset.getY(),-offset.getZ()),state.getValue(FACING));
        }
        var root=findMainPos(level,pos,state);if(root==null)return Shapes.empty();
        boolean broken=state.is(com.stardew.craft.block.ModBlocks.BROKEN_SAFE_BOX.get());
        return rotateShapeForFacing(com.stardew.craft.block.shape.ModelVoxelShapeCache.shapeFromModelId(
                "stardewcraft:block/decor/common/"+(broken?"broken_safe_box":"safe_box")),state.getValue(FACING))
                .move(root.getX()-pos.getX(),root.getY()-pos.getY(),root.getZ()-pos.getZ());
    }
    private Set<BlockPos> legacyCandidates(BlockGetter level,BlockPos pos,BlockState state) {
        Set<BlockPos> roots=new LinkedHashSet<>();
        for(int x=-1;x<=1;x++)for(int y=0;y<=1;y++)for(int z=-1;z<=0;z++) {
            var candidate=pos.subtract(rotateOffset(new BlockPos(x,y,z),state.getValue(FACING)));var root=level.getBlockState(candidate);
            if(root.is(this)&&root.getValue(LEGACY)&&root.getValue(PART)==Part.MAIN&&root.getValue(FACING)==state.getValue(FACING))roots.add(candidate);
        }
        return roots;
    }
    private static VoxelShape shape(Phase phase) {
        return switch(phase) {
            case CLOSED, BROKEN -> box(2,0,1,62,40,32);
            // body behind the open frame, then the swung door as three steps along its diagonal
            case OPEN -> Shapes.or(box(2,0,2,62,40,32),box(44,5,-10,57,35,3),box(31,5,-22,47,35,-8),box(18,5,-32,35,35,-19));
        };
    }
    public Set<BlockPos> placementPositions(BlockPos root,Direction facing,Phase phase) {
        var result=new LinkedHashSet<>(super.placementPositions(root,facing));
        if(phase==Phase.OPEN)for(int i=BODY;i<BODY+DOOR;i++)result.add(root.offset(rotateOffset(localOffset(i),facing)));
        return result;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state=super.getStateForPlacement(context);if(state==null)return null;
        var phase=Phase.CLOSED;
        if(context.getLevel() instanceof net.minecraft.server.level.ServerLevel server)phase=phaseForOwner(server,CommunityBulletinBoardBlock.owner(server,context.getClickedPos()),phase);
        return state.setValue(LEGACY,false).setValue(PHASE,phase);
    }
    public static Phase phaseForOwner(net.minecraft.server.level.ServerLevel level,@Nullable java.util.UUID owner,Phase current) {
        if(owner==null)return current;
        if (com.stardew.craft.communitycenter.cutscene.AreaRestoreCutscene.waitingToRestoreArea(level, owner, 4))
            return current;
        return com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(level).isAreaComplete(owner,4)?current==Phase.BROKEN?Phase.CLOSED:current:Phase.BROKEN;
    }
    public boolean setPhase(Level level,BlockPos root,BlockState main,Phase phase) {
        if(main.getValue(LEGACY))return false;
        Phase before=main.getValue(PHASE);if(before==phase)return true;
        if(phase==Phase.OPEN) {
            for(int i=BODY;i<BODY+DOOR;i++) {
                var offset=rotateOffset(localOffset(i),main.getValue(FACING));var pos=root.offset(offset);
                if(!level.hasChunkAt(pos)||level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos)||!level.isEmptyBlock(pos)||!level.getFluidState(pos).isEmpty()||level.getBlockEntity(pos)!=null)return false;
                if(!level.isUnobstructed(null,Shapes.block().move(pos.getX(),pos.getY(),pos.getZ())))return false;
            }
            // Create door reservations before exposing the open state. Never replace even soft decorations.
            for(int i=BODY;i<BODY+DOOR;i++){var offset=rotateOffset(localOffset(i),main.getValue(FACING));level.setBlock(root.offset(offset),extensionState(main.setValue(PHASE,phase),offset),2|16);}
        }
        for(var pos:super.placementPositions(root,main.getValue(FACING))) {
            var state=level.getBlockState(pos);if(state.is(this)&&root.equals(findMainPos(level,pos,state)))level.setBlock(pos,state.setValue(PHASE,phase),2|16);
        }
        if(before==Phase.OPEN) {
            boolean previous=MIGRATING.get();MIGRATING.set(true);
            try {clearDoorCells(level,root,main);} finally {MIGRATING.set(previous);}
        }
        for(var pos:placementPositions(root,main.getValue(FACING),Phase.OPEN))level.updateNeighborsAt(pos,this);
        level.playSound(null,root,phase==Phase.OPEN?SoundEvents.IRON_DOOR_OPEN:SoundEvents.IRON_DOOR_CLOSE,SoundSource.BLOCKS,.5f,1);
        return true;
    }
    private void clearDoorCells(Level level,BlockPos root,BlockState main) {
        for(int i=BODY;i<BODY+DOOR;i++) {
            var pos=root.offset(rotateOffset(localOffset(i),main.getValue(FACING)));var state=level.getBlockState(pos);
            if(state.is(this)&&!state.getValue(LEGACY)&&state.getValue(PART)==Part.EXTENSION&&state.getValue(CELL)==i&&state.getValue(FACING)==main.getValue(FACING))level.removeBlock(pos,false);
        }
    }
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,@Nullable net.minecraft.world.entity.LivingEntity placer,net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level,pos,state,placer,stack);if(!level.isClientSide)level.scheduleTick(pos,this,1);
    }
    @Override public void tick(BlockState state,net.minecraft.server.level.ServerLevel level,BlockPos pos,net.minecraft.util.RandomSource random) {
        if(state.getValue(PART)!=Part.MAIN)return;
        if(state.getValue(LEGACY)){if(!upgradeLegacy(level,pos,state))level.scheduleTick(pos,this,20);return;}
        var next=phaseForOwner(level,CommunityBulletinBoardBlock.owner(level,pos),state.getValue(PHASE));
        if(level.getBlockEntity(pos) instanceof VaultSafeBlockEntity safe&&safe.openers()==0&&next==Phase.OPEN)next=Phase.CLOSED;
        setPhase(level,pos,state,next);level.scheduleTick(pos,this,20);
    }
    /** Canonical anchor (-1,0,-1): the old 3x2x2 reservation becomes the left three columns of the 4x2x3 safe. */
    public boolean upgradeLegacy(Level level,BlockPos root,BlockState state) {
        if(!state.getValue(LEGACY))return true;
        var facing=state.getValue(FACING);var old=new LinkedHashSet<BlockPos>();
        for(int x=-1;x<=1;x++)for(int y=0;y<=1;y++)for(int z=-1;z<=0;z++) {
            var cell=root.offset(rotateOffset(new BlockPos(x,y,z),facing));if(!level.hasChunkAt(cell))return false;
            var part=level.getBlockState(cell);
            if(part.is(this)&&part.getValue(LEGACY)&&(cell.equals(root)||part.getValue(PART)==Part.EXTENSION&&legacyCandidates(level,cell,part).equals(Set.of(root))))old.add(cell);
        }
        var target=root.offset(rotateOffset(new BlockPos(-1,0,-1),facing));var canonical=(VaultSafeBlock)com.stardew.craft.block.ModBlocks.SAFE_BOX.get();
        if(!supported(level,target,facing))return false;
        Phase phase=state.is(com.stardew.craft.block.ModBlocks.BROKEN_SAFE_BOX.get())?Phase.BROKEN:Phase.CLOSED;
        if(level instanceof net.minecraft.server.level.ServerLevel server)phase=phaseForOwner(server,CommunityBulletinBoardBlock.owner(server,target),phase);
        var main=canonical.defaultBlockState().setValue(LEGACY,false).setValue(FACING,facing).setValue(PHASE,phase);
        for(int i=0;i<BODY;i++) {
            var offset=rotateOffset(localOffset(i),facing);var pos=target.offset(offset);
            if(!level.hasChunkAt(pos)||level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos))return false;
            if(!old.contains(pos)&&(!level.isEmptyBlock(pos)||!level.getFluidState(pos).isEmpty()||level.getBlockEntity(pos)!=null))return false;
            if(!level.isUnobstructed(i==0?main:canonical.extensionState(main,offset),pos,CollisionContext.empty()))return false;
        }
        var saved=level.getBlockEntity(root) instanceof VaultSafeBlockEntity safe?safe.saveWithoutMetadata():null;
        boolean previous=MIGRATING.get();MIGRATING.set(true);
        try {
            for(var pos:old){level.removeBlockEntity(pos);level.setBlock(pos,Blocks.AIR.defaultBlockState(),2|16);}
            level.setBlock(target,main,2|16);
            for(int i=1;i<BODY;i++){var offset=rotateOffset(localOffset(i),facing);level.setBlock(target.offset(offset),canonical.extensionState(main,offset),2|16);}
            if(saved!=null&&level.getBlockEntity(target) instanceof VaultSafeBlockEntity safe)safe.load(saved);
        } finally {MIGRATING.set(previous);}
        for(var pos:old)level.updateNeighborsAt(pos,canonical);
        for(var pos:canonical.placementPositions(target,facing))level.updateNeighborsAt(pos,canonical);
        level.scheduleTick(target,canonical,1);return true;
    }
    @Override public InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if(!player.mayBuild())return InteractionResult.PASS;
        var root=findMainPos(level,pos,state);if(root==null)return InteractionResult.PASS;
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(state.getValue(LEGACY)){upgradeLegacy(level,root,level.getBlockState(root));return InteractionResult.CONSUME;}
        var server=(net.minecraft.server.level.ServerLevel)level;var owner=CommunityBulletinBoardBlock.owner(server,root);
        if(owner!=null&&!com.stardew.craft.communitycenter.state.CommunityCenterOwnership.shares(player.getUUID(),owner))return InteractionResult.CONSUME;
        if(!(level.getBlockEntity(root) instanceof VaultSafeBlockEntity safe))return InteractionResult.CONSUME;
        var main=level.getBlockState(root);var phase=phaseForOwner(server,owner,main.getValue(PHASE));setPhase(level,root,main,phase);main=level.getBlockState(root);
        if(player.isShiftKeyDown()&&player.getMainHandItem().isEmpty()&&owner==null&&safe.openers()==0) {
            setPhase(level,root,main,phase==Phase.BROKEN?Phase.CLOSED:Phase.BROKEN);return InteractionResult.CONSUME;
        }
        if(phase!=Phase.BROKEN&&!setPhase(level,root,main,Phase.OPEN)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("block.stardewcraft.safe_box.blocked"),true);return InteractionResult.CONSUME;
        }
        player.openMenu(safe);return InteractionResult.CONSUME;
    }
    private net.minecraft.world.item.ItemStack pack(VaultSafeBlockEntity safe,BlockState state) {
        var stack=new net.minecraft.world.item.ItemStack(com.stardew.craft.item.ModItems.SAFE_BOX.get());
        if(!safe.isEmpty()) {var data=safe.saveWithoutMetadata();data.putString("id","stardewcraft:vault_safe");PortItemData.set(stack, com.stardew.craft.port.net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA,com.stardew.craft.port.net.minecraft.world.item.component.CustomData.of(data));}
        boolean broken=state.getValue(LEGACY)?state.is(com.stardew.craft.block.ModBlocks.BROKEN_SAFE_BOX.get()):state.getValue(PHASE)==Phase.BROKEN;
        if(broken)com.stardew.craft.port.PortItemData.set(stack, com.stardew.craft.port.net.minecraft.core.component.DataComponents.BLOCK_STATE,new com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties(java.util.Map.of("phase","broken")));
        return stack;
    }
    @Override public java.util.List<net.minecraft.world.item.ItemStack> getDrops(BlockState state,net.minecraft.world.level.storage.loot.LootParams.Builder params){return java.util.List.of();}
    @Override protected net.minecraft.world.item.ItemStack extensionRemovalDrop(Level level,BlockPos root){return net.minecraft.world.item.ItemStack.EMPTY;}
    @Override public void playerWillDestroy(Level level,BlockPos pos,BlockState state,Player player) {
        var root=findMainPos(level,pos,state);
        if(root!=null&&level.getBlockEntity(root) instanceof VaultSafeBlockEntity safe)safe.discardEmptyOnRemoval=player.isCreative();
        if(state.getValue(LEGACY)&&state.getValue(PART)==Part.EXTENSION){if(root!=null&&!level.isClientSide)level.destroyBlock(root,!player.isCreative());return;}
        super.playerWillDestroy(level,pos,state,player);
    }
    @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
        if(MIGRATING.get()){if(!state.is(next.getBlock()))level.removeBlockEntity(pos);return;}
        if(state.is(next.getBlock()))return;
        if(!level.isClientSide&&!dropsSuppressed()&&level.getBlockEntity(pos) instanceof VaultSafeBlockEntity safe) {
            if(!safe.discardEmptyOnRemoval||!safe.isEmpty()){var stack=pack(safe,state);safe.clearContent();Block.popResource(level,pos,stack);}
        }
        if(!state.getValue(LEGACY)) {
            if(state.getValue(PART)==Part.MAIN){boolean previous=MIGRATING.get();MIGRATING.set(true);try{clearDoorCells(level,pos,state);}finally{MIGRATING.set(previous);}}
            super.onRemove(state,level,pos,next,moving);return;
        }
        if(state.getValue(PART)==Part.EXTENSION){var root=findMainPos(level,pos,state);if(root!=null)level.destroyBlock(root,!dropsSuppressed());return;}
        boolean previous=MIGRATING.get();MIGRATING.set(true);
        try {
            for(int x=-1;x<=1;x++)for(int y=0;y<=1;y++)for(int z=-1;z<=0;z++) {
                var cell=pos.offset(rotateOffset(new BlockPos(x,y,z),state.getValue(FACING)));if(cell.equals(pos))continue;var part=level.getBlockState(cell);
                if(!part.is(this)||!part.getValue(LEGACY)||part.getValue(PART)!=Part.EXTENSION||part.getValue(FACING)!=state.getValue(FACING))continue;
                var candidates=legacyCandidates(level,cell,part);candidates.remove(pos);if(candidates.isEmpty())level.removeBlock(cell,false);
            }
        } finally {MIGRATING.set(previous);}
        level.removeBlockEntity(pos);
    }
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.ENTITYBLOCK_ANIMATED;}
    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos,BlockState state){return state.getValue(PART)==Part.MAIN?new VaultSafeBlockEntity(pos,state):null;}
}
