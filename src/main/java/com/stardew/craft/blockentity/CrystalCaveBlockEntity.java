package com.stardew.craft.blockentity;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.gingerisland.CrystalCavePuzzle;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.GingerIslandStateDecorBlock;
import com.stardew.craft.gingerisland.IslandContext;
import com.stardew.craft.gingerisland.IslandFlameBlock;
import com.stardew.craft.gingerisland.WalnutDebris;
import com.stardew.craft.gingerisland.WestCrystalCave;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.sound.ModSounds;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** One fixed source-cell layout, rotated with its statue; no proximity-based random crystal assignment. */
public final class CrystalCaveBlockEntity extends BlockEntity implements CrystalCavePuzzle.Effects {
    public static final String REWARD="IslandWestCavePuzzle";
    public static final int[] COLORS={0xDC00FF,0x00FF00,0xFF3264,0x00C8FF,0xFFB400};
    private static final int[] PITCHES={0,700,1200,1400,1600};
    private static final int[][] CRYSTALS={{-3,3},{-2,5},{0,6},{2,5},{3,3}};
    private final CrystalCavePuzzle puzzle=new CrystalCavePuzzle();
    private UUID farm;
    public CrystalCaveBlockEntity(BlockPos pos,BlockState state) { super(ModBlockEntities.CRYSTAL_CAVE.get(),pos,state); }
    public CrystalCavePuzzle puzzle() { return puzzle; }
    private GoldenWalnutData data() {
        var server=(ServerLevel)level;
        return farm==null?GoldenWalnutData.at(server,worldPosition):GoldenWalnutData.get(server.getServer(),farm);
    }
    private BlockPos sourceOffset(int dx,int dz) {
        // Source screen-left is the statue's right when it faces north; south is the unrotated TMX view.
        var offset=new BlockPos(-dx,0,-dz);
        return worldPosition.offset(offset.rotate(switch(getBlockState().getValue(MapDecorStaticBlock.FACING)) {
            case EAST -> Rotation.CLOCKWISE_90;case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;default -> Rotation.NONE;
        }));
    }
    public BlockPos crystal(int index) {
        return WestCrystalCave.isStatue(level, worldPosition) ? WestCrystalCave.crystal(worldPosition, index)
                : sourceOffset(CRYSTALS[index][0], CRYSTALS[index][1]);
    }
    public BlockPos brazier(int index) {
        return WestCrystalCave.isStatue(level, worldPosition) ? WestCrystalCave.brazier(worldPosition, index)
                : sourceOffset(index == 0 ? -1 : 1, 0);
    }
    public void detach() {
        for(int i=0;i<5;i++) {
            var pos=crystal(i);
            if(level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof MusicCrystalBlockEntity crystal) crystal.detach(worldPosition);
        }
    }
    public boolean ready() {
        if(!(level instanceof ServerLevel)) return false;
        var owner=IslandContext.farmInstance(level,worldPosition);
        for(int i=0;i<5;i++) {
            var pos=crystal(i);
            if(!level.hasChunkAt(pos) || !IslandContext.farmInstance(level,pos).equals(owner)
                    || !(level.getBlockEntity(pos) instanceof MusicCrystalBlockEntity)) return false;
        }
        for(int i=0;i<2;i++) {
            var pos=brazier(i);
            if(!level.hasChunkAt(pos) || !IslandContext.farmInstance(level,pos).equals(owner)) return false;
            var state=level.getBlockState(pos);
            if(!state.is(GingerIslandBlocks.get("ginger_crystal_cave_brazier"))
                    || state.getValue(MapDecorStaticBlock.PART)!=MapDecorStaticBlock.Part.MAIN) return false;
        }
        for(int i=0;i<5;i++) if(!((MusicCrystalBlockEntity)level.getBlockEntity(crystal(i))).bind(worldPosition,i)) return false;
        return true;
    }
    public boolean start() {
        if(!(level instanceof ServerLevel server) || (WestCrystalCave.isStatue(server, worldPosition)
                && !WestCrystalCave.open(server, worldPosition))) return false;
        refreshOwner();
        if(data().isCollected(REWARD) || !ready()) return false;
        puzzle.restoreFailures(data().crystalCaveFailures());
        if(!puzzle.start(level.getGameTime()*50D)) return false;
        farm=IslandContext.farmInstance(level,worldPosition).orElse(null);
        sound(worldPosition,ModSounds.OPENBOX.get(),1);visuals();return true;
    }
    public boolean enter(int index) {
        if(!(level instanceof ServerLevel server) || (WestCrystalCave.isStatue(server, worldPosition)
                && !WestCrystalCave.open(server, worldPosition))) return false;
        refreshOwner();
        return index>=0 && index<5 && ready()
                && puzzle.enter(index,level.getGameTime()*50D,this);
    }
    private void refreshOwner() {
        UUID owner=IslandContext.farmInstance(level,worldPosition).orElse(null);
        if(!java.util.Objects.equals(farm,owner)) { puzzle.reset();farm=owner; }
    }
    public void serverTick() {
        if(!(level instanceof ServerLevel server)) return;
        if(server.getGameTime()%20==0) {
            refreshOwner();
            if (WestCrystalCave.isStatue(server, worldPosition)) {
                if (farm == null) return;
                WestCrystalCave.fitWalls(server, worldPosition);
            }
            if(data().isCollected(REWARD)) {
                puzzle.restoreCompleted();
                deliverPrize(server);
            }
            else if(puzzle.phase()==CrystalCavePuzzle.Phase.COMPLETE) puzzle.reset();
            if(puzzle.running() && (!ready() || server.players().stream().noneMatch(p->!p.isSpectator()
                    && (!WestCrystalCave.isStatue(server, worldPosition) || WestCrystalCave.inside(server, p.blockPosition()))
                    && p.distanceToSqr(worldPosition.getX()+.5,worldPosition.getY(),worldPosition.getZ()+.5)<144))) puzzle.reset();
            if(!puzzle.running()) ready();
            visuals();
        }
        if(puzzle.running()) puzzle.tick(server.getGameTime()*50D,bound->server.random.nextInt(bound),this);
    }
    private void visuals() {
        boolean complete=data().isCollected(REWARD), active=complete||puzzle.running();
        var block=(MapDecorStaticBlock)getBlockState().getBlock();
        var facing=getBlockState().getValue(MapDecorStaticBlock.FACING);
        for(var pos:block.placementPositions(worldPosition,facing)) {
            if(!level.hasChunkAt(pos)) continue;
            var state=level.getBlockState(pos);
            if(state.is(block) && state.getValue(MapDecorStaticBlock.FACING)==facing
                    && state.getValue(GingerIslandStateDecorBlock.ACTIVE)!=active)
                level.setBlock(pos,state.setValue(GingerIslandStateDecorBlock.ACTIVE,active),3);
        }
        for(int i=0;i<2;i++) {
            var pos=brazier(i);if(!level.hasChunkAt(pos))continue;
            var state=level.getBlockState(pos);
            if(state.is(GingerIslandBlocks.get("ginger_crystal_cave_brazier"))
                    && state.getValue(MapDecorStaticBlock.PART)==MapDecorStaticBlock.Part.MAIN)
                ((IslandFlameBlock)state.getBlock()).setLit(level,pos,complete);
        }
    }
    @Override public void note(int index) {
        var pos=crystal(index);
        if(level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof MusicCrystalBlockEntity crystal) {
            crystal.activate();sound(pos,ModSounds.CRYSTAL.get(),(float)Math.pow(2,-1+PITCHES[index]/1200D));
        }
    }
    @Override public void failed() {
        var data=data();data.recordCrystalCaveFailure();puzzle.restoreFailures(data.crystalCaveFailures());
        sound(worldPosition,ModSounds.CANCEL.get(),1);visuals();
    }
    @Override public void roundPassed(boolean last) { sound(worldPosition,last?ModSounds.DISCOVER_MINERAL.get():ModSounds.NEW_ARTIFACT.get(),1); }
    @Override public void completed() {
        var server=(ServerLevel)level;
        if(!java.util.Objects.equals(farm,IslandContext.farmInstance(level,worldPosition).orElse(null))) {
            refreshOwner();visuals();return;
        }
        if(data().finishCrystalCave()) {
            deliverPrize(server);
            sound(worldPosition,ModSounds.FIREBALL.get(),1);
            for(int i=0;i<2;i++) { var pos=brazier(i);server.sendParticles(ParticleTypes.SMOKE,pos.getX()+.5,pos.getY()+2,pos.getZ()+.5,8,.15,.1,.15,.01); }
        }
        visuals();
    }
    private void deliverPrize(ServerLevel server) {
        data().deliverCrystalNuts(i -> WalnutDebris.tryReward(server, sourceOffset(i - 1, 1).above(2), 1,
                Optional.ofNullable(farm)));
    }
    private void sound(BlockPos pos,SoundEvent event,float pitch) { level.playSound(null,pos,event,SoundSource.BLOCKS,.8F,pitch); }
}
