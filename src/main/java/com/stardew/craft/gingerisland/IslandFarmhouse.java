package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.FlooringBlock;
import com.stardew.craft.blockentity.DecorBlockEntity;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.warp.ModTeleport;
import com.stardew.craft.templates.TemplateContent;
import com.stardew.craft.templates.TemplateShape;
import com.stardew.craft.templates.TemplateBlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import java.util.Map;
import java.util.HashSet;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;

@EventBusSubscriber(modid="stardewcraft")
public final class IslandFarmhouse {
    private static final BlockPos FACADE = new BlockPos(128,60,1874);
    public static final BlockPos ROOM = new BlockPos(119,35,1860);
    public static final BlockPos DOOR = new BlockPos(133,61,1879);
    public static final BlockPos INSIDE = ROOM.offset(14,1,17);
    private static final ResourceLocation ROOM_DATA = ResourceLocation.fromNamespaceAndPath("stardewcraft","island_farmhouse_room");

    // Existing overhead fill lights in the sitting room, entrance and bedroom.
    private static final BlockPos[] ROOM_LIGHTS = {ROOM.offset(4,4,11), ROOM.offset(14,4,12), ROOM.offset(24,4,13)};

    private static final BlockPos[] DAYLIGHT_BAYS = {ROOM.offset(6,4,6), ROOM.offset(14,4,8), ROOM.offset(22,5,6)};
    private static final int ROOM_REVISION = 9;

    private IslandFarmhouse() {}

    private static Map<BlockPos,BlockState> cells(ServerLevel level,String name) {
        return level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath("stardewcraft","ginger_island/farmhouse_"+name))
                .map(template -> ResortRestoration.states(level,template)).orElse(Map.of());
    }

    private static boolean island(net.minecraft.world.level.Level level) {
        return level.dimension()==ModDimensions.STARDEW_VALLEY || level.dimension()==IslandInstanceSlots.DIMENSION;
    }

    /** Authored coordinates of a position on any island copy. */
    private static BlockPos local(net.minecraft.world.level.Level level, BlockPos pos) {
        return pos.subtract(IslandInstanceSlots.translation(level,pos));
    }

    static boolean facade(ServerLevel level, boolean repaired, boolean write) {
        return facade(level,BlockPos.ZERO,repaired,write);
    }

    /** {@code shift} is the island instance site translation (zero for the authored copy). */
    static boolean facade(ServerLevel level, BlockPos shift, boolean repaired, boolean write) {
        var FACADE = IslandFarmhouse.FACADE.offset(shift);
        var DOOR = IslandFarmhouse.DOOR.offset(shift);
        var ruin = cells(level,"ruin");
        var finished = cells(level,"repaired");
        if (ruin.isEmpty() || !ruin.keySet().equals(finished.keySet()) || !level.getBlockState(DOOR).is(Blocks.WAXED_OXIDIZED_COPPER_DOOR))
            return false;
        var legacy = cells(level,"ruin_legacy");
        if (!legacy.keySet().equals(ruin.keySet())) return false;
        var target = repaired ? finished : ruin;
        for (var offset : target.keySet()) {
            var pos = FACADE.offset(offset);
            if (!level.hasChunkAt(pos)) return false;
            var current = level.getBlockState(pos);
            if (current == target.get(offset)) continue;
            if (current != legacy.get(offset)
                    && current != ruin.get(offset) && current != finished.get(offset)) return false;
            if (level.getBlockEntity(pos)!=null) return false;
            if (!target.get(offset).isAir() && !level.getEntities((net.minecraft.world.entity.Entity)null,new AABB(pos), e -> !e.isSpectator()).isEmpty()) return false;
        }
        if (write) target.forEach((offset,state) -> {
            var pos = FACADE.offset(offset);
            if (level.getBlockState(pos)!=state) MapDecorStaticBlock.replaceStructureCell(level,pos,state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
        });
        return true;
    }

    /** The authored room keeps its global ledger; every instance copy has its own, keyed by its farm. */
    private static ResourceLocation roomData(ServerLevel level, BlockPos shift) {
        if (level.dimension()!=IslandInstanceSlots.DIMENSION) return ROOM_DATA;
        return IslandParrotWorks.HOUSE.farmAt(level,ROOM.offset(shift))
                .map(farm -> ResourceLocation.fromNamespaceAndPath("stardewcraft","island_farmhouse_room/"+farm.getInstanceId()))
                .orElse(null);
    }

    private static boolean prepareRoom(ServerLevel level, BlockPos shift, boolean write) {
        var ROOM = IslandFarmhouse.ROOM.offset(shift);
        var ROOM_DATA = roomData(level,shift);
        if (ROOM_DATA==null) return false;
        var store = level.getServer().getCommandStorage();
        var status=store.get(ROOM_DATA);
        int revision=status.getInt("revision");
        if (revision>=ROOM_REVISION) return true;
        var room = cells(level,"interior");
        if (room.isEmpty()) return false;
        boolean upgrading=revision>0 || status.getBoolean("installed");
        var legacy=upgrading ? cells(level,revision>=2 ? "interior_v"+revision : "interior_legacy") : Map.<BlockPos,BlockState>of();
        if (upgrading && legacy.isEmpty()) return false;
        var sand=ModBlocks.SAND.get().defaultBlockState();
        var scope=new HashSet<>(room.keySet());
        scope.addAll(legacy.keySet());
        var retained = revision == 7 ? furnishedEdits(level, ROOM, legacy, room) : java.util.Set.<BlockPos>of();
        var changes=new java.util.HashMap<BlockPos,BlockState>();
        var floorPatterns=new java.util.HashMap<BlockPos,BlockState>();
        for (var offset : scope) {
            var pos=ROOM.offset(offset);
            if (!level.hasChunkAt(pos)) return false;
            var current=level.getBlockState(pos);
            var next=room.getOrDefault(offset,sand);
            if (retained.contains(offset)) continue;
            if (revision>=3 && (next==legacy.get(offset)
                    || next.isAir() && current != legacy.get(offset) && current.getBlock() instanceof MapDecorStaticBlock decor
                    && current.getValue(MapDecorStaticBlock.PART)==MapDecorStaticBlock.Part.EXTENSION
                    && decor.findMainPos(level,pos,current)!=null)) continue;
            boolean oldDefaultFloor=revision==2 && next.getBlock() instanceof FlooringBlock
                    && current.getBlock() instanceof FlooringBlock && current.getValue(FlooringBlock.STYLE)==0;
            if (next.getBlock() instanceof FlooringBlock && (oldDefaultFloor || current==next
                    || current==legacy.getOrDefault(offset,sand))) floorPatterns.put(pos,next);
            if (current==next) continue;
            if (!oldDefaultFloor && current!=legacy.getOrDefault(offset,sand)) {
                if (upgrading) continue; // Retain player edits to an occupied home.
                return false;
            }
            var be=level.getBlockEntity(pos);
            if (be instanceof net.minecraft.world.Container inventory && !inventory.isEmpty()) continue;
            changes.put(pos,next);
        }
        if (write) {
            changes.forEach((pos,state) -> MapDecorStaticBlock.replaceStructureCell(level,pos,state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE));
            var data=new CompoundTag();
            floorPatterns.forEach((pos,state) -> {
                if (level.getBlockEntity(pos) instanceof DecorBlockEntity decor)
                    decor.setFloorPattern(state.getValue(FlooringBlock.STYLE),state.getValue(FlooringBlock.PART));
            });
            var structure = level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath("stardewcraft","ginger_island/farmhouse_interior")).orElseThrow();
            var board = TemplateContent.TEMPLATE_BLOCKS.get(TemplateShape.WALL_BOARD).get();
            for (var face : structure.filterBlocks(ROOM,new StructurePlaceSettings(),board)) {
                if (changes.containsKey(face.pos()) && face.nbt()!=null
                        && level.getBlockEntity(face.pos()) instanceof TemplateBlockEntity lining) {
                    lining.loadCustomOnly(face.nbt(),level.registryAccess());
                }
            }
            data.putInt("revision",ROOM_REVISION);
            store.set(ROOM_DATA,data);
        }
        return true;
    }

    // A bed or stove moves as a unit. If the player moved it or decorated its destination,
    // preserve the adjoining old/new footprint rather than duplicating it or leaving half behind.
    private static java.util.Set<BlockPos> furnishedEdits(ServerLevel level, BlockPos ROOM, Map<BlockPos,BlockState> before,
                                                          Map<BlockPos,BlockState> after) {
        var remaining = new HashSet<BlockPos>();
        after.forEach((p,state) -> { if (state != before.get(p)) remaining.add(p); });
        var retained = new HashSet<BlockPos>();
        while (!remaining.isEmpty()) {
            var component = new java.util.ArrayList<BlockPos>();
            var first = remaining.iterator().next();
            remaining.remove(first);
            component.add(first);
            boolean edited = false;
            for (int i = 0; i < component.size(); i++) {
                var p = component.get(i);
                var at = ROOM.offset(p);
                if (!level.hasChunkAt(at) || level.getBlockState(at) != before.get(p)) edited = true;
                for (var near : BlockPos.betweenClosed(p.offset(-1,-1,-1), p.offset(1,1,1)))
                    if (remaining.remove(near)) component.add(near.immutable());
            }
            if (edited) retained.addAll(component);
        }
        return retained;
    }

    public static boolean indoors(BlockPos pos) {
        return pos.getX()>=ROOM.getX() && pos.getX()<ROOM.getX()+30 && pos.getY()>ROOM.getY()
                && pos.getY()<ROOM.getY()+7 && pos.getZ()>=ROOM.getZ() && pos.getZ()<ROOM.getZ()+18;
    }

    /** {@code level} is the level holding {@code bed}: the valley, or the island instance dimension. */
    public static boolean maySleep(ServerPlayer player, ServerLevel level, BlockPos bed) {
        return island(level) && indoors(local(level,bed))
                && IslandParrotWorks.HOUSE.farmAt(level,bed).filter(IslandParrotWorks.HOUSE::completed)
                .filter(f -> IslandContext.canModify(player,f.getInstanceId())).isPresent();
    }

    public static Optional<Vec3> wakeBesideBed(ServerPlayer player,ServerLevel level,BlockPos bed) {
        if (!maySleep(player,level,bed) || !com.stardew.craft.block.decor.BedDecorBlock.isPlayerBed(level.getBlockState(bed))) return Optional.empty();
        var shift = IslandInstanceSlots.translation(level,bed);
        for (var pos:BlockPos.withinManhattan(bed,5,1,5)) {
            if (!indoors(pos.subtract(shift))) continue;
            var safe=LeoTreehouseDoor.landing(level,pos,player);
            if (safe.isPresent()) return safe;
        }
        return Optional.empty();
    }

    private static void adjustRoomLight(ServerLevel level, BlockPos shift) {
        int minute = com.stardew.craft.time.StardewTimeManager.get().getCurrentTime();
        int daytime = com.stardew.craft.block.decor.DaylightWindow.rainy(level, DOOR.offset(shift)) ? 13 : 15;
        float daylight = net.minecraft.util.Mth.clamp((20 * 60 - minute) / 120f, 0f, 1f);
        updateFill(level, shift, ROOM_LIGHTS, 12 + Math.round((daytime - 12) * daylight));
        updateFill(level, shift, DAYLIGHT_BAYS, Math.round((daytime == 15 ? 15 : 8) * daylight));
    }

    private static void updateFill(ServerLevel level, BlockPos shift, BlockPos[] lights, int brightness) {
        for (BlockPos authored : lights) {
            var pos = authored.offset(shift);
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (!state.is(Blocks.LIGHT)) continue;
            var intensity = net.minecraft.world.level.block.LightBlock.LEVEL;
            int old = state.getValue(intensity);
            if (old != brightness)
                level.setBlock(pos, state.setValue(intensity, brightness), Block.UPDATE_CLIENTS);
        }
    }

    static boolean repair(ServerLevel level, boolean write) {
        return repair(level,BlockPos.ZERO,write);
    }

    static boolean repair(ServerLevel level, BlockPos shift, boolean write) {
        return facade(level,shift,true,false) && prepareRoom(level,shift,write) && facade(level,shift,true,write);
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel sites && sites.dimension()==IslandInstanceSlots.DIMENSION) {
            // One update per island copy with a player near its west-side farm.
            var seen = new HashSet<BlockPos>();
            for (var player : sites.players()) {
                var shift = IslandInstanceSlots.translation(sites,player.blockPosition());
                var perch = IslandParrotWorks.HOUSE.perch.offset(shift);
                if (perch.closerToCenterThan(player.position(),96) && seen.add(shift)
                        && sites.isPositionEntityTicking(perch)) {
                    // The authored copy's turtle work is visited by WestTurtlePassage; instance copies are visited here.
                    IslandParrotWorks.WEST.visit(sites,shift);
                    tick(sites,shift);
                }
            }
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension()!=ModDimensions.STARDEW_VALLEY
                || !level.isPositionEntityTicking(IslandParrotWorks.HOUSE.perch)) return;
        tick(level,BlockPos.ZERO);
    }

    private static void tick(ServerLevel level, BlockPos shift) {
        IslandParrotWorks.HOUSE.visit(level,shift);
        IslandParrotWorks.MAILBOX.visit(level,shift);
        IslandParrotWorks.OBELISK.visit(level,shift);
        if (level.getGameTime() % 20 == 0) IslandShippingBin.refresh(level,shift);
        if (level.getGameTime()%40!=0) return;
        var ledger = roomData(level,shift);
        if (ledger==null) return;
        if (level.getServer().getCommandStorage().get(ledger).getInt("revision") >= ROOM_REVISION)
            adjustRoomLight(level,shift);
        else if (level.players().stream().anyMatch(p -> indoors(p.blockPosition().subtract(shift)))) doorwayReady(level,shift);
    }

    public static boolean restored(ServerLevel level) {
        return IslandParrotWorks.HOUSE.completed(level);
    }

    public static boolean doorwayReady(ServerLevel level) {
        return doorwayReady(level,BlockPos.ZERO);
    }

    /** For an island instance pass the site translation of the visited copy. */
    public static boolean doorwayReady(ServerLevel level, BlockPos shift) {
        return IslandParrotWorks.HOUSE.completedAt(level,IslandParrotWorks.HOUSE.perch.offset(shift)) && prepareRoom(level,shift,true);
    }

    public static boolean roomBounds(BlockPos pos) {
        return pos.getX()>=ROOM.getX() && pos.getX()<ROOM.getX()+30 && pos.getY()>=ROOM.getY()
                && pos.getY()<ROOM.getY()+8 && pos.getZ()>=ROOM.getZ() && pos.getZ()<ROOM.getZ()+18;
    }

    public static boolean exteriorShell(BlockPos pos) {
        int x=pos.getX(), y=pos.getY(), z=pos.getZ();
        if (x<129 || x>137) return false;
        if (y==65 && z>=1874 && z<=1880) return true;
        if (y==60 && z>=1875 && z<=1880) return true;
        return y>=61 && y<=64 && z>=1875 && z<=1879
                && (x==129 || x==137 || z==1875 || z==1879);
    }

    private static boolean structural(BlockState state) {
        return state.is(TemplateContent.TEMPLATE_BLOCKS.get(TemplateShape.WALL_BOARD).get())
                || state.getBlock() instanceof FlooringBlock
                || state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock
                || state.is(Blocks.BIRCH_PLANKS) || state.is(Blocks.OAK_PLANKS)
                || state.is(Blocks.STRIPPED_SPRUCE_LOG) || state.is(Blocks.STRIPPED_SPRUCE_WOOD)
                || state.is(Blocks.OCHRE_FROGLIGHT)
                || state.getBlock() instanceof net.minecraft.world.level.block.StairBlock
                || state.getBlock() instanceof net.minecraft.world.level.block.SlabBlock
                || net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().startsWith("wallpaper_")
                || state.is(ModBlocks.PALM_PLANKS.get());
    }

    /** {@code pos} is a position in the player's level; instance positions are mapped back to the authored room. */
    public static boolean mayFurnish(ServerPlayer player, BlockPos pos) {
        var level=player.serverLevel();
        var at=local(level,pos);
        var original=cells(level,"interior").get(at.subtract(ROOM));
        boolean plantStand=original!=null && original.is(ModBlocks.PALM_PLANKS.get())
                && cells(level,"interior").getOrDefault(at.above().subtract(ROOM),Blocks.AIR.defaultBlockState()).is(ModBlocks.POTTED_PLANT_2.get());
        return original!=null && (plantStand || !structural(original)) && island(level)
                && IslandParrotWorks.HOUSE.farmAt(level,pos).filter(IslandParrotWorks.HOUSE::completed)
                .filter(f -> IslandContext.canModify(player,f.getInstanceId())).isPresent();
    }

    @SubscribeEvent public static void explosion(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !island(level)) return;
        event.getAffectedBlocks().removeIf(real -> {
            var pos = local(level,real);
            return exteriorShell(pos) || roomBounds(pos)
                    && structural(cells(level,"interior").getOrDefault(pos.subtract(ROOM),Blocks.AIR.defaultBlockState()));
        });
    }
}
