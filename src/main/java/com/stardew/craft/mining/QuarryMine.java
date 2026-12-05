package com.stardew.craft.mining;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.mine.MineExitBlock;
import com.stardew.craft.communitycenter.quarry.QuarryBridge;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.network.payload.OpenMineExitDialogPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** MineShaft 77377 occupies a fixed valley footprint, outside the numbered mine wings. */
public final class QuarryMine extends SavedData {
    public static final BlockPos DOWN = new BlockPos(153,75,-140);
    static final BlockPos UP = new BlockPos(153,71,-158);
    static final BlockPos ENTRY = UP.south();
    static final List<BlockPos> ROCKS = List.of(new BlockPos(172,71,-216), new BlockPos(161,71,-241));
    static final String VISITED = "VisitedQuarryMine";
    private int day = Integer.MIN_VALUE;
    private boolean installed;
    private final QuarryStones stones=new QuarryStones();
    private boolean populated;
    private int clearanceVersion;

    int clearanceVersion() { return clearanceVersion; }
    void markClearanceUpdated() { clearanceVersion=2; setDirty(); }

    static QuarryMine get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(QuarryMine::new,QuarryMine::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(QuarryMine::new,QuarryMine::load)),"stardew_quarry_mine");
    }

    boolean installed() { return installed; }

    void finishInstallation() {
        installed=true;
        clearanceVersion=2;
        day=Integer.MIN_VALUE;
        setDirty();
    }

    static QuarryMine load(CompoundTag tag, HolderLookup.Provider provider) {
        var data = new QuarryMine();
        data.clearanceVersion=tag.getBoolean("raisedEntrance") ? 1 : tag.getInt("clearanceVersion");
        data.populated=tag.getBoolean("populated");
        data.stones.load(tag,provider);
        data.installed=tag.getBoolean("installed");
        if (tag.contains("day")) data.day = tag.getInt("day");
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        stones.save(tag);
        tag.putBoolean("populated",populated);
        tag.putBoolean("installed",installed);
        tag.putInt("clearanceVersion",clearanceVersion);
        tag.putInt("day",day);
        return tag;
    }

    public static boolean valley(Level level) {
        return level.dimension().equals(ModDimensions.STARDEW_VALLEY);
    }

    public static boolean exit(Level level, BlockPos pos) {
        if (!valley(level) || pos.getX()!=UP.getX() || pos.getZ()!=UP.getZ()) return false;
        int tier = pos.getY()-UP.getY();
        if (tier<0 || tier>3) return false;
        var state = level.getBlockState(pos);
        return state.is(ModBlocks.MINE_EXIT.get()) && state.getValue(MineExitBlock.TIER)==tier;
    }

    private static boolean nearExit(ServerPlayer player) {
        for (int i=0;i<4;i++) {
            var pos = UP.above(i);
            if (pos.closerToCenterThan(player.position(),6) && exit(player.level(),pos)) return true;
        }
        return false;
    }

    public static void askToLeave(ServerPlayer player) {
        if (nearExit(player)) PacketDistributor.sendToPlayer(player,new OpenMineExitDialogPayload(77377));
    }

    public static void leave(ServerPlayer player) {
        if (nearExit(player)) travel(player,QuarryReaper.RETURN,0);
    }

    static boolean travel(ServerPlayer player, BlockPos pos, float yaw) {
        var level = player.serverLevel();
        if (!level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP)) return false;
        var shape = level.getBlockState(pos).getCollisionShape(level,pos);
        double rise = shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
        Vec3 target = Vec3.atBottomCenterOf(pos).add(0,rise,0);
        if (rise>=1 || !level.noCollision(player,player.getBoundingBox().move(target.subtract(player.position())))) return false;
        player.stopUsingItem();
        player.teleportTo(level,target.x,target.y,target.z,yaw,0);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance=0;
        player.hurtMarked=true;
        return true;
    }

    public static void enter(ServerPlayer player) {
        var level = player.serverLevel();
        if (!valley(level) || !DOWN.closerToCenterThan(player.position(),6)
                || !level.getBlockState(DOWN).is(ModBlocks.MINE_LADDER.get())
                || !QuarryBridge.open(player) || !exit(level,UP)) return;
        int today = StardewTimeManager.get().getAbsoluteDay();
        var mine = get(level);
        if (!travel(player,ENTRY,180)) return;
        mine.ensurePopulation(level);
        var farm = PlayerDataManager.getPlayerData(CommunityCenterOwnership.key(player.getUUID()));
        if (!farm.hasMailFlag(VISITED) && !farm.hasMailFlagForTomorrow(VISITED))
            farm.addMailFlagForTomorrow(VISITED,today);
    }

    void ensurePopulation(ServerLevel level) {
        int today=StardewTimeManager.get().getAbsoluteDay();
        boolean fresh=day!=today;
        if (fresh) prepare(level,today);
        if (populated) return;
        // Upgrade an already visited day without bringing its defeated monsters back.
        QuarryPopulation.populate(level,today,stones,fresh);
        populated=true;
        setDirty();
    }

    public static boolean node(ServerLevel level,BlockPos pos) {
        return QuarryMineGround.contains(level,pos.below())
                && level.getBlockState(pos).getBlock() instanceof com.stardew.craft.block.mine.MineStoneBlock
                && get(level).stones.owns(level,pos);
    }

    public static boolean canMine(ServerPlayer player,BlockPos pos) {
        return node(player.serverLevel(),pos) && QuarryBridge.open(player);
    }

    public static boolean canClear(ServerPlayer player,BlockPos pos) {
        return pos.getY()>=70 && pos.getY()<=72 && QuarryMineGround.contains(player.level(),pos.atY(70))
                && QuarryMineGround.inside(player.level(),player.blockPosition()) && QuarryBridge.open(player);
    }

    public static void restoreSurface(ServerLevel level,BlockPos pos) {
        var mine=get(level);
        if (mine.stones.removed(level,pos)) mine.setDirty();
    }

    // The original keeps this particular floor even after the last farmer leaves.
    void prepare(ServerLevel level, int today) {
        if (!valley(level) || day==today) return;
        stones.clear(level);
        populated=false;
        QuarryMineGround.resetSoil(level);
        for (var anchor : ROCKS) placeRock(level,anchor);
        day=today;
        setDirty();
    }

    static void placeRock(ServerLevel level, BlockPos anchor) {
        var block = ModBlocks.MINE_ROCK_CLUMP_148.get();
        var state = block.defaultBlockState().setValue(MapDecorStaticBlock.FACING,Direction.NORTH);
        var cells = block.placementPositions(anchor,Direction.NORTH);
        for (var pos : cells) {
            if (!level.isEmptyBlock(pos)) return;
            if (pos.getY()==anchor.getY() && !level.getBlockState(pos.below()).is(ModBlocks.MINE_QUARRY_FLOOR.get())) return;
        }
        if (!state.canSurvive(level,anchor) || !level.setBlock(anchor,state,2)) return;
        if (!block.placeExtensions(level,anchor,state))
            MapDecorStaticBlock.runWithDropsSuppressed(()->level.removeBlock(anchor,false));
    }

    public static boolean mineRock(Level level,BlockPos pos) {
        if (fixedRock(level,pos)) return true;
        if (!(level instanceof ServerLevel server) || !valley(level) || pos.getY()<71 || pos.getY()>72) return false;
        var state=level.getBlockState(pos);
        if (!(state.getBlock() instanceof com.stardew.craft.block.mine.MineRockClumpBlock block)) return false;
        var main=block.findMainPos(level,pos,state);
        return main!=null && get(server).stones.owns(server,main);
    }

    public static boolean fixedRock(Level level, BlockPos pos) {
        if (!valley(level)) return false;
        for (var root : ROCKS) {
            int dx=pos.getX()-root.getX(), dy=pos.getY()-root.getY(), dz=pos.getZ()-root.getZ();
            if (dx<0 || dx>1 || dy<0 || dy>1 || dz<0 || dz>1) continue;
            var state = level.getBlockState(pos);
            var block = ModBlocks.MINE_ROCK_CLUMP_148.get();
            return state.is(block) && root.equals(block.findMainPos(level,pos,state));
        }
        return false;
    }
}
