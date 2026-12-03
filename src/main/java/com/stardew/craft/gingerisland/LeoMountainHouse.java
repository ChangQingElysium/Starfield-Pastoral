package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.DaylightWindow;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.mining.StructureLoader;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.templates.MaterialTemplateBlock;
import com.stardew.craft.templates.TemplateBlockEntity;
import com.stardew.craft.templates.TemplateContent;
import com.stardew.craft.templates.TemplateShape;
import com.stardew.craft.tree.WildTrees;
import com.stardew.craft.tree.prefab.PrefabTreeRegistry;
import com.stardew.craft.tree.prefab.PrefabTrees;
import java.util.LinkedHashMap;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid="stardewcraft")
public final class LeoMountainHouse {
    static final BlockPos ROOT = new BlockPos(35,85,-157);
    public static final BlockPos DOOR = ROOT.south();
    static final BlockPos ROOM = new BlockPos(31,70,-168);
    public static final BlockPos PERCH = ROOM.offset(2,1,6);
    public static final BlockPos INSIDE = ROOM.offset(4,1,10);
    // Source order from GameLocation.resetLocalState("LeoTreeHouse"). One clip unit per sprite frame.
    public record Roost(BlockPos block, int ticksPerFrame, float yaw, String clip) {}
    public static final java.util.List<Roost> ROOSTS = java.util.List.of(
            new Roost(ROOM.offset(6,2,2), 14, 111, "settle"),
            new Roost(ROOM.offset(2,3,2), 6, -112, "stretch"),
            new Roost(ROOM.offset(5,3,1), 16, 99, "settle"));
    private static final ResourceLocation SITE = new ResourceLocation("stardewcraft","leo_mountain_home");
    private static final ResourceLocation INTERIOR = new ResourceLocation("stardewcraft","ginger_island/leo_mountain_room");
    private static final int UPDATE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private LeoMountainHouse() {}

    private static int stage(ServerLevel level) {
        return level.getServer().getCommandStorage().get(SITE).getInt("Stage");
    }

    private static void record(ServerLevel level, int stage) {
        var storage = level.getServer().getCommandStorage();
        var saved = storage.get(SITE).copy();
        saved.putInt("Stage",stage);
        storage.set(SITE,saved);
    }

    public static boolean landmark(ServerLevel level, BlockPos root) {
        return ROOT.equals(root) && level.dimension() == ModDimensions.STARDEW_VALLEY && stage(level) > 0;
    }

    public static boolean accessible(ServerPlayer player) {
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY || stage(player.serverLevel()) != 2) return false;
        var farm = com.stardew.craft.farm.FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        if (farm == null) return false;
        var owner=PlayerDataManager.getPlayerData(farm.getOwnerUUID());
        return owner.hasMailFlag("leoMoved") || owner.isQueuedMailFlagDue("leoMoved",com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay());
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 40 != 0
                || !level.isPositionEntityTicking(ROOT) || !level.hasChunksAt(ROOT.offset(-6,-15,-13),ROOT.offset(6,14,6))) return;
        int state = stage(level);
        // A resident may leave for work while the players wait at the desert bus.
        // Build the unlocked home in its loaded chunk before his first indoor walk.
        if (level.players().stream().noneMatch(p -> ROOT.closerToCenterThan(p.position(),48))
                && (state == 2 || !LeoMainlandArrival.hasMovedIn(level))) return;
        if (state == 0 && plant(level)) state = 1;
        if (state == 1 && LeoMainlandArrival.hasMovedIn(level) && !waitingForFilm(level)) build(level);
        if (state == 2) {
            installRoosts(level);
            int light = DaylightWindow.dark(level,INSIDE) ? 5 : 13;
            for (int z : new int[]{3,6}) {
                var pos = ROOM.offset(4,4,z);
                var s = level.getBlockState(pos);
                if (s.is(Blocks.LIGHT) && s.getValue(LightBlock.LEVEL) != light)
                    level.setBlock(pos,s.setValue(LightBlock.LEVEL,light),Block.UPDATE_CLIENTS);
            }
        }
    }

    private static Block roostPole() {
        return TemplateContent.TEMPLATE_BLOCKS.get(TemplateShape.HORIZONTAL_POLE).get();
    }

    public static boolean supportsBird(BlockState state) {
        return state.is(roostPole()) && state.getValue(MaterialTemplateBlock.FACING).getAxis() == Direction.Axis.Z;
    }

    private static void installRoosts(ServerLevel level) {
        var storage = level.getServer().getCommandStorage();
        var data = storage.get(SITE);
        if (data.getBoolean("BirdRoosts")) return;
        var pole = roostPole().defaultBlockState().setValue(MaterialTemplateBlock.FACING, Direction.NORTH);
        var wood = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        for (var roost : ROOSTS) {
            var pos = roost.block();
            if (!level.isEmptyBlock(pos) || level.getBlockEntity(pos) != null
                    || !level.getBlockState(pos.north()).is(Blocks.STRIPPED_SPRUCE_WOOD)
                    || !level.setBlock(pos, pole, Block.UPDATE_ALL)) continue;
            if (level.getBlockEntity(pos) instanceof TemplateBlockEntity beam) beam.setMaterial(wood);
            // The original room narrows at the crown. Recess its underside over the two high perches.
            if (pos.getY() != ROOM.getY()+3) continue;
            var roof = pos.above();
            var timber = level.getBlockState(roof);
            var originalAxis = pos.getX() == ROOM.getX()+2 ? Direction.Axis.Z : Direction.Axis.X;
            if (!timber.is(Blocks.STRIPPED_OAK_WOOD) || timber.getValue(RotatedPillarBlock.AXIS) != originalAxis
                    || level.getBlockEntity(roof) != null) continue;
            var upperSlab = TemplateContent.TEMPLATE_BLOCKS.get(TemplateShape.SLAB).get().defaultBlockState()
                    .setValue(MaterialTemplateBlock.FLIPPED, true);
            if (level.setBlock(roof, upperSlab, Block.UPDATE_ALL) && level.getBlockEntity(roof) instanceof TemplateBlockEntity soffit)
                soffit.setMaterial(timber);
        }
        var updated = data.copy();
        updated.putBoolean("BirdRoosts", true);
        storage.set(SITE, updated);
    }

    static boolean prepare(ServerLevel level) {
        return level.dimension()==ModDimensions.STARDEW_VALLEY && (stage(level) > 0 || plant(level));
    }

    private static boolean waitingForFilm(ServerLevel level) {
        return level.players().stream().anyMatch(player -> {
            var pending = com.stardew.craft.network.overnight.OvernightSettlementTracker.peekPendingSettlement(player);
            return pending != null && pending.context().treehouse();
        });
    }

    private static boolean plant(ServerLevel level) {
        if (!level.getBlockState(ROOT.below()).is(ModBlocks.DARK_GRASS_BLOCK.get())
                || !level.getBlockState(DOOR.below()).is(ModBlocks.DARK_GRASS_BLOCK.get())) return false;
        var tree = StructureLoader.readStructureNbtBlocks(PrefabTrees.structurePath(1,2));
        if (tree == null) return false;
        var anchor = tree.states().stream().filter(b -> WildTrees.OAK.isModernRoot(b.state())).findFirst().orElseThrow();
        var cells = new LinkedHashMap<BlockPos,BlockState>();
        for (var b : tree.states()) {
            var pos = ROOT.offset(new BlockPos(b.dx()-anchor.dx(),b.dy()-anchor.dy(),b.dz()-anchor.dz()).rotate(Rotation.CLOCKWISE_90));
            var state = b.state().rotate(Rotation.CLOCKWISE_90);
            if (state.hasProperty(BlockStateProperties.PERSISTENT)) state = state.setValue(BlockStateProperties.PERSISTENT,true);
            cells.put(pos,state);
        }
        var members = Set.copyOf(cells.keySet());
        // The hollow bole surrounds the prefab's central root. Keep the crown and all its connected members.
        var bark = WildTrees.OAK.modernLog().get().defaultBlockState();
        for (int dx : new int[]{-1,1}) {
            cells.put(ROOT.offset(dx,0,0),bark);
            cells.put(ROOT.offset(dx,1,0),bark);
            cells.put(DOOR.offset(dx,0,0),bark);
            cells.put(DOOR.offset(dx,1,0),ModBlocks.NEW_TREE_BUILDING_BLOCKS.get("oak_log_stairs").get().defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH));
        }
        cells.put(DOOR,bark);
        cells.put(DOOR.above(),bark);
        cells.putIfAbsent(DOOR.above(2),bark);
        cells.putIfAbsent(DOOR.west().above(2),ModBlocks.NEW_TREE_BUILDING_BLOCKS.get("oak_log_slab").get().defaultBlockState());
        if (cells.keySet().stream().anyMatch(pos -> !level.getBlockState(pos).isAir() || level.getBlockEntity(pos)!=null)) return false;
        cells.forEach((pos,state) -> level.setBlock(pos,state,UPDATE));
        for (var pos : cells.keySet()) level.getChunkSource().blockChanged(pos);
        PrefabTreeRegistry.get(level).register(ROOT,"oak",2,members);
        record(level,1);
        return true;
    }

    @SubscribeEvent public static void guardRoom(com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().dimension()!=ModDimensions.STARDEW_VALLEY) return;
        var pos=player.blockPosition();
        if (pos.getX()<31 || pos.getX()>39 || pos.getZ()<-168 || pos.getZ()>-158 || pos.getY()<71 || pos.getY()>75) return;
        if (stage(player.serverLevel())==2 && !accessible(player))
            com.stardew.craft.warp.ModTeleport.to(player,player.serverLevel(),DOOR.south(2),0,0);
    }

    static boolean clickBird(ServerPlayer player) {
        if (!accessible(player) || player.isSpectator() || com.stardew.craft.cutscene.server.ServerCutsceneTracker.isActive(player.getUUID())
                || !IslandParrotWorks.aimsAtBird(player,PERCH)) return false;
        call(player.serverLevel());
        return true;
    }

    private static void call(ServerLevel level) {
        level.playSound(null,PERCH,com.stardew.craft.sound.ModSounds.PARROT_CALL.get(),net.minecraft.sounds.SoundSource.NEUTRAL,1,1);
        com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingChunk(level,new net.minecraft.world.level.ChunkPos(PERCH),
                new WillyDockNetwork.HomeParrotCall());
    }

    @SubscribeEvent public static void usePerch(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || !(event.getPos().equals(PERCH) || event.getPos().equals(PERCH.above()))
                || player.isSpectator() || !accessible(player)
                || !player.serverLevel().getBlockState(PERCH).is(GingerIslandBlocks.get("ginger_parrot_perch"))) return;
        call(player.serverLevel());
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
    }

    static boolean build(ServerLevel level) {
        if (level.dimension()!=ModDimensions.STARDEW_VALLEY || !level.hasChunksAt(ROOM,ROOM.offset(8,5,10))) return false;
        if (stage(level)==2) return true;
        if (stage(level)!=1 || !level.getBlockState(DOOR).is(WildTrees.OAK.modernLog().get())
                || !level.getBlockState(DOOR.above()).is(WildTrees.OAK.modernLog().get())
                || !level.getBlockState(DOOR.south().below()).is(ModBlocks.DARK_GRASS_BLOCK.get())) return false;
        var template = level.getStructureManager().get(INTERIOR);
        if (template.isEmpty()) return false;
        var room = ResortRestoration.states(level,template.get());
        if (room.isEmpty() || room.keySet().stream().map(ROOM::offset)
                .anyMatch(pos -> !level.getBlockState(pos).is(ModBlocks.DIRT.get()) || level.getBlockEntity(pos)!=null)) return false;
        room.forEach((offset,state) -> level.setBlock(ROOM.offset(offset),state,UPDATE));
        var bedding = ROOM.offset(6,1,4);
        var bedState = level.getBlockState(bedding);
        if (bedState.getBlock() instanceof com.stardew.craft.block.decor.MapDecorStaticBlock decor)
            decor.placeExtensions(level,bedding,bedState);
        if (level.getBlockEntity(ROOM.offset(3,3,1)) instanceof com.stardew.craft.templates.TemplateBlockEntity frame) {
            frame.setMaterial(Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState());
            frame.setFillMaterial(Blocks.GLASS.defaultBlockState());
        }
        var door = ModBlocks.RED_BROWN_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING,Direction.SOUTH);
        level.setBlock(DOOR,door.setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER),UPDATE);
        level.setBlock(DOOR.above(),door.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER),UPDATE);
        level.setBlock(DOOR.south().below(),Blocks.STRIPPED_OAK_LOG.defaultBlockState(),UPDATE);
        record(level,2);
        installRoosts(level);
        return true;
    }
}
