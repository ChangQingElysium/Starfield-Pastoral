package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.ModBlocks;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.mining.GoldenWalnutData;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

@net.neoforged.fml.common.EventBusSubscriber(modid="stardewcraft")
public final class AuthoredEastJungle {
    static final BlockPos BUSH = new BlockPos(221, 63, 1859);
    static final BlockPos SHRINE_BUSH = new BlockPos(246,63,1860);
    public static final BlockPos OLD_ALTAR = new BlockPos(214, 63, 1847);
    public static final BlockPos ALTAR = OLD_ALTAR.east(2);
    static final String SOURCE = "Bush_IslandEast_17_37";

    static final Map<BlockPos,String> WEST_BUSHES = Map.of(
            new BlockPos(79,60,1859), "Bush_IslandWest_15_3",
            new BlockPos(95,63,1867), "Bush_IslandWest_31_24",
            new BlockPos(89,60,1879), "Bush_IslandWest_25_30",
            new BlockPos(99,60,1896), "Bush_IslandWest_38_56",
            new BlockPos(111,63,1868), "Bush_IslandWest_54_18",
            new BlockPos(119,63,1875), "Bush_IslandWest_64_30",
            new BlockPos(132,63,1872), "Bush_IslandWest_75_29",
            new BlockPos(152,65,1856), "Bush_IslandWest_104_3");

    private static final Map<BlockPos,String> BUSH_KEYS;
    static {
        var keys = new java.util.HashMap<>(Map.of(
            BUSH, SOURCE, new BlockPos(138,62,1808), "Bush_IslandNorth_5_30",
            new BlockPos(147,62,1810), "Bush_IslandNorth_13_33", CaptainRoom.BUSH, CaptainRoom.SOURCE));
        keys.put(new BlockPos(135,66,1822), "Bush_IslandNorth_4_42");
        keys.put(new BlockPos(158,66,1807), "Bush_IslandNorth_20_26");
        keys.put(new BlockPos(180,66,1816), "Bush_IslandNorth_45_38");
        keys.put(new BlockPos(183,66,1817), "Bush_IslandNorth_47_40");
        keys.put(new BlockPos(188,62,1805), "Bush_IslandNorth_56_27");
        keys.put(new BlockPos(152,65,1852), "Bush_IslandNorth_9_84");
        keys.put(new BlockPos(196,63,1875), "Bush_IslandSouth_31_5");
        keys.put(SHRINE_BUSH, "Bush_IslandShrine_23_34");
        keys.putAll(WEST_BUSHES);
        BUSH_KEYS = Map.copyOf(keys);
    }

    private static final Map<BlockPos, String> SUMMIT_BUSHES = Map.of(
            new BlockPos(-2, 96, 47), "Bush_Caldera_9_34",
            new BlockPos(32, 97, 56), "Bush_Caldera_28_36");

    private static Map<BlockPos, String> bushes(Level level) {
        if (level.dimension() == ModDimensions.GINGER_CALDERA) return SUMMIT_BUSHES;
        return isIslandSurface(level) ? BUSH_KEYS : Map.of();
    }

    private static Map<BlockPos, String> bushes(Level level, BlockPos near) {
        if (level.dimension() != IslandInstanceSlots.DIMENSION) return bushes(level);
        boolean summit = IslandInstanceSlots.summitTerrain(near);
        var offset = summit ? IslandInstanceSlots.summitOffset(near) : IslandInstanceSlots.translation(level, near);
        var sources = summit ? SUMMIT_BUSHES : BUSH_KEYS;
        if (offset.equals(BlockPos.ZERO)) return sources;
        var result = new java.util.HashMap<BlockPos,String>();
        sources.forEach((pos, key) -> result.put(pos.offset(offset), key));
        return result;
    }

    private static String bushSource(Level level, BlockPos pos) {
        if (level.dimension() != IslandInstanceSlots.DIMENSION) return bushes(level).get(pos);
        if (IslandInstanceSlots.summitTerrain(pos)) return SUMMIT_BUSHES.get(pos.subtract(IslandInstanceSlots.summitOffset(pos)));
        return BUSH_KEYS.get(IslandInstanceSlots.local(pos));
    }

    /** Install once when upgrading the summit. Occupied cells in an existing build are preserved. */
    static void plantSummitBushes(ServerLevel level, BlockPos offset) {
        var bush = (MapDecorStaticBlock) GingerIslandBlocks.get("ginger_golden_walnut_bush_rework");
        var farm = VolcanoPassages.owner(level, offset.offset(VolcanoSummit.REWARD));
        var ripe = bush.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.SOUTH);
        for (var site : SUMMIT_BUSHES.entrySet()) {
            var root = site.getKey().offset(offset);
            if (level.getBlockState(root.below()).getCollisionShape(level, root.below()).isEmpty()
                    || bush.placementPositions(root, Direction.SOUTH).stream().anyMatch(cell -> !level.isEmptyBlock(cell))) continue;
            boolean collected = farm.map(id -> GoldenWalnutData.get(level.getServer(), id).isCollected(site.getValue())).orElse(false);
            var state = collected ? ripe.setValue(GingerIslandStateDecorBlock.VARIANT, 1) : ripe;
            if (level.setBlock(root, state, Block.UPDATE_CLIENTS) && !bush.placeExtensions(level, root, state))
                MapDecorStaticBlock.runWithDropsSuppressed(() -> level.removeBlock(root, false));
        }
    }

    private AuthoredEastJungle() {}

    @net.neoforged.bus.api.SubscribeEvent
    public static void watchBushes(net.neoforged.neoforge.event.level.ChunkWatchEvent.Sent event) {
        var level=event.getLevel();
        for (var entry:bushes(level,event.getPos().getWorldPosition()).entrySet()) {
            var pos=entry.getKey();
            if (!event.getPos().equals(new net.minecraft.world.level.ChunkPos(pos)) || !isRewardPoint(level,pos)) continue;
            var farm=IslandContext.farmInstance(level,pos);
            if (farm.isPresent() && GoldenWalnutData.get(level.getServer(),farm.get()).goldenParrotActivated())
                shake(level,pos,level.getBlockState(pos),farm.get());
        }
    }

    static void clearPurchasedFruits(ServerLevel level,UUID farm) {
        if (level.dimension() == ModDimensions.STARDEW_VALLEY) {
            var summit = level.getServer().getLevel(ModDimensions.GINGER_CALDERA);
            if (summit != null) clearPurchasedFruits(summit, farm);
        }
        var all = new java.util.HashSet<>(bushes(level).keySet());
        if (level.dimension() == IslandInstanceSlots.DIMENSION) IslandInstanceSlots.get(level.getServer()).origin(farm).ifPresent(offset -> {
            BUSH_KEYS.keySet().forEach(pos -> all.add(offset.offset(pos)));
            var summit = IslandInstanceSlots.summitOffset(offset.offset(WillyDockLanding.FEET));
            SUMMIT_BUSHES.keySet().forEach(pos -> all.add(summit.offset(pos)));
        });
        for (var pos:all) {
            if (isRewardPoint(level,pos) && IslandContext.farmInstance(level,pos).filter(farm::equals).isPresent())
                shake(level,pos,level.getBlockState(pos),farm);
        }
    }

    /** Turn the original three occupied cells toward the southern approach, keeping the forest approach behind them. */
    public static boolean turnAltar(ServerLevel level, BlockPos pos) {
        if (!island(level) || !pos.subtract(IslandInstanceSlots.translation(level,pos)).equals(OLD_ALTAR)) return false;
        var storage=level.getServer().getCommandStorage();
        var key=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("stardewcraft","east_banana_altar_facing");
        if (level.dimension()==IslandInstanceSlots.DIMENSION) {
            var farm=IslandContext.farmInstance(level,pos);
            if (farm.isEmpty()) return false;
            key=key.withSuffix("/"+farm.get());
        }
        if (storage.get(key).getBoolean("turned")) return false;
        var block=GingerIslandBlocks.get("ginger_banana_altar_assembly");
        var before=block.defaultBlockState().setValue(MapDecorStaticBlock.FACING,Direction.NORTH);
        for (int i=0;i<3;i++) {
            var part=i==0 ? MapDecorStaticBlock.Part.MAIN : MapDecorStaticBlock.Part.EXTENSION;
            if (level.getBlockState(pos.east(i))!=before.setValue(MapDecorStaticBlock.PART,part)) return false;
        }
        level.removeBlockEntity(pos);
        for (int i=0;i<3;i++) {
            var part=i==2 ? MapDecorStaticBlock.Part.MAIN : MapDecorStaticBlock.Part.EXTENSION;
            level.setBlock(pos.east(i),before.setValue(MapDecorStaticBlock.FACING,Direction.SOUTH)
                    .setValue(MapDecorStaticBlock.PART,part), Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
        }
        var mark=new net.minecraft.nbt.CompoundTag();
        mark.putBoolean("turned",true);
        storage.set(key,mark);
        return true;
    }

    /** Both builder variants have the same low foliage in front of the gorilla's approach.
     * Match the entire cut before pruning, including leaf persistence, fluid and fence connections. */
    public static void openGorillaPath(ServerLevel level, BlockPos altar) {
        var offset = IslandInstanceSlots.translation(level, altar);
        var local = altar.subtract(offset);
        if (!(ALTAR.equals(local) || OLD_ALTAR.equals(local)) || !island(level)) return;
        var originals = Map.of(
                Blocks.MANGROVE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true).setValue(LeavesBlock.DISTANCE,3),
                java.util.List.of(new BlockPos(216,63,1842), new BlockPos(216,63,1845)),
                Blocks.BARRIER.defaultBlockState(),
                java.util.List.of(new BlockPos(216,64,1842), new BlockPos(216,63,1843), new BlockPos(216,63,1844), new BlockPos(215,63,1845), new BlockPos(216,64,1845)),
                ModBlocks.PALM_PLANKS_FENCE.get().defaultBlockState(),
                java.util.List.of(new BlockPos(215,63,1843)),
                Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true).setValue(LeavesBlock.DISTANCE,7),
                java.util.List.of(new BlockPos(215,64,1843), new BlockPos(216,64,1843), new BlockPos(215,63,1844), new BlockPos(215,64,1844), new BlockPos(214,63,1845), new BlockPos(214,64,1845)),
                Blocks.MANGROVE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true).setValue(LeavesBlock.DISTANCE,7),
                java.util.List.of(new BlockPos(216,64,1844), new BlockPos(215,64,1845))
        );
        for (var group : originals.entrySet()) {
            for (var authored : group.getValue()) {
                var pos = authored.offset(offset);
                if (!level.hasChunkAt(pos) || level.getBlockEntity(pos)!=null) return;
                var actual = level.getBlockState(pos);
                if (!actual.isAir() && !actual.equals(group.getKey())) return;
            }
        }
        for (var cells : originals.values()) for (var authored : cells) {
            level.setBlock(authored.offset(offset),Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
        }
    }

    // The builder beach includes a side-by-side ripe/empty catalog sample in addition to the cliff reward.
    static void retireBeachSamples(ServerLevel level) {
        var storage = level.getServer().getCommandStorage();
        var key = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("stardewcraft","island_beach_bush_samples");
        if (storage.get(key).getBoolean("checked")) return;
        var first = new BlockPos(176,60,1880);
        var second = first.east(2);
        if (!level.hasChunkAt(first)) return;
        var bush = GingerIslandBlocks.get("ginger_golden_walnut_bush_rework").defaultBlockState()
                .setValue(MapDecorStaticBlock.FACING,Direction.NORTH);
        if (level.getBlockState(first) == bush && level.getBlockState(second) == bush.setValue(GingerIslandStateDecorBlock.VARIANT,1)
                && level.getBlockState(first.below()).is(ModBlocks.SAND.get()) && level.getBlockState(second.below()).is(ModBlocks.SAND.get())) {
            level.removeBlock(first,false);
            level.removeBlock(second,false);
        }
        var mark = storage.get(key).copy();
        mark.putBoolean("checked",true);
        storage.set(key,mark);
    }

    static void clearShrineCrown(ServerLevel level) {
        clearShrineCrown(level, BlockPos.ZERO);
    }

    static void clearShrineCrown(ServerLevel level, BlockPos offset) {
        var storage = level.getServer().getCommandStorage();
        var key = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("stardewcraft","island_shrine_bush_crown");
        var bush = SHRINE_BUSH.offset(offset);
        if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            var farm = IslandContext.farmInstance(level, bush);
            if (farm.isEmpty()) return;
            key = key.withSuffix("/" + farm.get());
        }
        if (!level.hasChunkAt(bush) || !isRewardPoint(level,bush) || storage.get(key).getBoolean("checked")) return;
        var leaf = Blocks.MANGROVE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true).setValue(LeavesBlock.DISTANCE,7);
        var top = bush.above(2);
        for (var pos : java.util.List.of(top,top.east(),top.north())) {
            if (level.getBlockState(pos) == leaf && level.getBlockState(pos.above()) == Blocks.BARRIER.defaultBlockState()) {
                level.removeBlock(pos.above(),false);
                level.removeBlock(pos,false);
            }
        }
        var mark = storage.get(key).copy();
        mark.putBoolean("checked",true);
        storage.set(key,mark);
    }

    private static boolean island(Level level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }

    private static boolean isIslandSurface(Level level) {
        return level.dimension().equals(ModDimensions.STARDEW_VALLEY) || level.dimension().equals(Level.OVERWORLD);
    }

    static boolean isRewardPoint(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        if (bushSource(level,pos) != null)
            return level.getBlockState(pos).is(GingerIslandBlocks.get("ginger_golden_walnut_bush_rework"));
        var local = pos.subtract(IslandInstanceSlots.translation(level,pos));
        return (isIslandSurface(level) || level.dimension() == IslandInstanceSlots.DIMENSION) && (local.equals(ALTAR) || local.equals(OLD_ALTAR))
                && level.getBlockState(pos).is(GingerIslandBlocks.get("ginger_banana_altar_assembly"));
    }

    /** The walnut is above and beside its stem. Trace the fruit while keeping the trunk's small collision. */
    public static Optional<BlockPos> targetedFruit(Player player) {
        if (player.isSpectator() || !player.isAlive()) return Optional.empty();
        var eye = player.getEyePosition();
        var reach = player.blockInteractionRange();
        var end = eye.add(player.getLookAngle().scale(reach));
        BlockPos nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (var pos : bushes(player.level(),player.blockPosition()).keySet()) {
            if (!pos.closerToCenterThan(eye, reach+2) || !isRewardPoint(player.level(), pos)) continue;
            var state = player.level().getBlockState(pos);
            if (state.getValue(GingerIslandStateDecorBlock.VARIANT) != 0) continue;
            var facing = state.getValue(MapDecorStaticBlock.FACING);
            // The exporter centers the stem by translating the authored mesh eight pixels west.
            var center = Vec3.atCenterOf(pos).relative(facing, 1.0/16);
            boolean side = facing.getAxis() == Direction.Axis.X;
            double dx = (side ? 4 : 7)/16.0, dz = (side ? 7 : 4)/16.0;
            var fruit = new AABB(center.x-dx, pos.getY()+17/16.0, center.z-dz,
                    center.x+dx, pos.getY()+28/16.0, center.z+dz);
            var crown = new AABB(center.x-(side ? .54 : .86), pos.getY()+.78, center.z-(side ? .86 : .54),
                    center.x+(side ? .54 : .86), pos.getY()+1.36, center.z+(side ? .86 : .54));
            for (var surface : new AABB[]{fruit, crown}) {
                var hit = surface.clip(eye,end);
                if (hit.isEmpty() || eye.distanceToSqr(hit.get()) >= distance) continue;
                var obstacle = player.level().clip(new ClipContext(eye,hit.get(),
                        ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
                if (obstacle.getType() == HitResult.Type.MISS || obstacle.getBlockPos().equals(pos)) {
                    nearest = pos;
                    distance = eye.distanceToSqr(hit.get());
                }
            }
        }
        return Optional.ofNullable(nearest);
    }

    static boolean harvest(ServerPlayer player, BlockPos pos, BlockState state) {
        var level = player.serverLevel();
        var farm = IslandContext.farmInstance(level, pos);
        if (player.isSpectator() || farm.isEmpty() || !IslandContext.canModify(player, farm.get())
                || state.getValue(GingerIslandStateDecorBlock.VARIANT) != 0) return false;
        var source = bushSource(level,pos);
        if (source == null || !NorthWalnutLedges.canReach(player, pos)) return false;
        var local = pos.subtract(IslandInstanceSlots.translation(level,pos));
        if ((local.equals(CaptainRoom.BUSH) || WEST_BUSHES.containsKey(local))
                && !IslandContext.farm(level,pos).map(IslandParrotWorks.WEST::completed).orElse(false)) return false;
        // The ledge above the south beach is entered from IslandNorth's eastern return path.
        if ((source.startsWith("Bush_IslandNorth_") || source.equals("Bush_IslandSouth_31_5"))
                && !NorthTurtlePassage.open(GoldenWalnutData.get(level.getServer(), farm.get()), level.getGameTime())) return false;
        return shakeSource(level, pos, state, farm.get(), source);
    }

    static boolean shake(ServerLevel level, BlockPos pos, BlockState state, UUID farm) {
        var key = bushSource(level,pos);
        return key != null && shakeSource(level, pos, state, farm, key);
    }

    /** Once a site has resolved its source, apply the shared spawn-and-mark operation. */
    static boolean shakeSource(ServerLevel level, BlockPos pos, BlockState state, UUID farm, String key) {
        if (level.getBlockState(pos) != state || !state.is(GingerIslandBlocks.get("ginger_golden_walnut_bush_rework"))
                || state.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN
                || state.getValue(GingerIslandStateDecorBlock.VARIANT) != 0) return false;
        var data = GoldenWalnutData.get(level.getServer(), farm);
        boolean first = !data.isCollected(key);
        if (first && !WalnutDebris.tryReward(level, pos.above(), 1, Optional.of(farm))) return false;
        if (first) data.markCollectedNut(key);
        level.setBlock(pos, state.setValue(GingerIslandStateDecorBlock.VARIANT, 1), Block.UPDATE_CLIENTS);
        if (first) {
            rustle(level, pos);
            level.scheduleTick(pos, state.getBlock(), 2);
        }
        return first;
    }

    static void rustle(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, ModSounds.LEAFRUSTLE.get(), SoundSource.BLOCKS, 1F, 1F);
    }

}
