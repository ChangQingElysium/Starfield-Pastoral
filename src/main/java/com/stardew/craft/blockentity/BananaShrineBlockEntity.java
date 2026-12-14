package com.stardew.craft.blockentity;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.gingerisland.BananaShrineMotion;
import com.stardew.craft.gingerisland.AuthoredEastJungle;
import com.stardew.craft.gingerisland.IslandContext;
import com.stardew.craft.gingerisland.IslandFlameBlock;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.WalnutDebris;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.sound.ModSounds;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Persistent server event; the visual gorilla is a scene actor, not a farm animal or monster. */
public final class BananaShrineBlockEntity extends BlockEntity {
    public static final String REWARD = "BananaShrine";
    private static final int REWARD_COUNT = 3;
    private static final long REWARD_TICK = (long)Math.ceil(BananaShrineMotion.WALNUTS * 20);
    private long started = -1;
    private UUID farm;

    public BananaShrineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BANANA_SHRINE.get(),pos,state);
    }

    private GoldenWalnutData data(ServerLevel world) {
        return farm==null ? GoldenWalnutData.at(world,worldPosition) : GoldenWalnutData.get(world.getServer(),farm);
    }

    public double elapsed(float partialTick) {
        return started<0 || level==null ? -1 : Math.max(0,(level.getGameTime()-started+partialTick)/20D);
    }

    public boolean offer() {
        if(!(level instanceof ServerLevel world) || started>=0) return false;
        farm=IslandContext.farmInstance(world,worldPosition).orElse(null);
        var data=data(world);
        if(!data.beginBananaOffering(world.getGameTime(),world,worldPosition)) return false;
        com.stardew.craft.gingerisland.AuthoredEastJungle.openGorillaPath(world,worldPosition);
        started=world.getGameTime();
        setChanged();world.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3);
        sound(ModSounds.COIN.get());
        return true;
    }

    public void serverTick() {
        if(!(level instanceof ServerLevel world)) return;
        long age=started<0 ? -1 : world.getGameTime()-started;
        if(worldPosition.subtract(com.stardew.craft.gingerisland.IslandInstanceSlots.translation(world,worldPosition))
                .equals(AuthoredEastJungle.OLD_ALTAR) && world.getGameTime()%20==0
                && (started<0 || age>BananaShrineMotion.END*20 && data(world).isCollected(REWARD))
                && AuthoredEastJungle.turnAltar(world,worldPosition)) return;
        if(age==16) sound(ModSounds.FIREBALL.get());
        if(age==40) sound(ModSounds.GORILLA_INTRO.get());
        // Source grunt cue varies pitch by 0..0.465 octaves; align with the approved reward clip.
        if(age==Math.round(BananaShrineMotion.REWARD*20))
            sound(ModSounds.GORILLA_GRUNT.get(),(float)Math.pow(2,world.random.nextFloat()*.465));
        if(age==Math.round(BananaShrineMotion.HANDOFF*20)) sound(ModSounds.MONSTER_SLIME_HIT.get());
        for(int bite=0;bite<5;bite++)
            if(age==Math.round((BananaShrineMotion.EAT+bite*.6)*20)) sound(ModSounds.EAT.get());
        if(age>=28 && age<Math.round(BananaShrineMotion.WALK_END*20) && (age-28)%8==0)
            sound(ModSounds.GRASSY_STEP.get());
        if(age == 16 || age == REWARD_TICK || world.getGameTime()%20 == 0) {
            var data=data(world);
            long sharedAge=data.bananaOfferingStart()<0 ? -1 : world.getGameTime()-data.bananaOfferingStart();
            setTorches(data.isCollected(REWARD) || sharedAge>=16);
            if(sharedAge >= REWARD_TICK && data.isBananaAltar(world,worldPosition)) issueReward(world);
        }
    }

    private void issueReward(ServerLevel world) {
        var data=data(world);
        if (data.bananaOfferingStart() < 0 || data.isCollected(REWARD)) return;
        var drop = sceneOrigin().offset(rotated(new BlockPos(1,1,1)));
        var owner = farm == null ? IslandContext.farmInstance(world, worldPosition) : Optional.of(farm);
        // Preserve each successful spawn across a rejected entity, an unloaded altar or a restart.
        while (data.limitedDrops(REWARD) < REWARD_COUNT) {
            if (!WalnutDebris.tryReward(world, drop, 1, owner)) return;
            data.reserveLimitedDrop(REWARD, REWARD_COUNT);
        }
        data.markCollectedNut(REWARD);
    }

    /** A deliberate removal cannot strand a consumed offering; per-farm issuance remains single-shot. */
    public void finishInterrupted() {
        if(started>=0 && level instanceof ServerLevel world) issueReward(world);
    }

    public BlockPos sceneOrigin() {
        if (level==null || level.dimension()!=com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                && level.dimension()!=com.stardew.craft.gingerisland.IslandInstanceSlots.DIMENSION) return worldPosition;
        var offset=com.stardew.craft.gingerisland.IslandInstanceSlots.translation(level,worldPosition);
        return worldPosition.subtract(offset).equals(AuthoredEastJungle.ALTAR)
                && getBlockState().getValue(MapDecorStaticBlock.FACING)==Direction.SOUTH
                ? AuthoredEastJungle.OLD_ALTAR.offset(offset) : worldPosition;
    }

    public Direction sceneFacing() {
        return sceneOrigin().equals(worldPosition) ? getBlockState().getValue(MapDecorStaticBlock.FACING) : Direction.NORTH;
    }

    private BlockPos rotated(BlockPos offset) {
        Direction facing=sceneFacing();
        return offset.rotate(switch(facing) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        });
    }

    public BlockPos torch(int index) { return sceneOrigin().offset(rotated(new BlockPos(index*2,0,-1))); }

    private void setTorches(boolean lit) {
        var expected=GingerIslandBlocks.get("ginger_island_torch_unlit");
        for(int i=0;i<2;i++) {
            BlockPos pos=torch(i);
            if(!level.hasChunkAt(pos)) continue;
            var state=level.getBlockState(pos);
            if(state.is(expected) && state.getValue(MapDecorStaticBlock.PART)==MapDecorStaticBlock.Part.MAIN
                    && state.getValue(MapDecorStaticBlock.FACING)==sceneFacing())
                ((IslandFlameBlock)expected).setLit(level,pos,lit);
        }
    }

    private void sound(SoundEvent sound) { sound(sound,1F); }
    private void sound(SoundEvent sound,float pitch) { level.playSound(null,worldPosition,sound,SoundSource.BLOCKS,.7F,pitch); }

    @Override protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.saveAdditional(tag);tag.putLong("ShrineStart",started);
        if(farm!=null) tag.putUUID("ShrineFarm",farm);
    }
    @Override public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.load(tag);started=tag.contains("ShrineStart")?tag.getLong("ShrineStart"):-1;
        farm=tag.hasUUID("ShrineFarm")?tag.getUUID("ShrineFarm"):null;
    }
    @Override public CompoundTag getUpdateTag() { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        var tag=new CompoundTag();saveAdditional(tag);return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(8); }
}
