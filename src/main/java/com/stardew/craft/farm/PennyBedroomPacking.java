package com.stardew.craft.farm;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.api.v1.item.StardewItemDataApi;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.item.UpholsteredSeatItem;
import com.stardew.craft.block.decor.BedDecorBlock;
import com.stardew.craft.block.decor.DesertPrizeFurniture;
import com.stardew.craft.block.decor.FixedSeatFurnitureBlock;
import com.stardew.craft.block.decor.IntegratedAabbDecorBlock;
import com.stardew.craft.block.decor.WallDecalBlock;
import com.stardew.craft.block.decor.PaintedWallHangingBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.tv.TVBlock;
import com.stardew.craft.block.utility.ChairBlock;
import com.stardew.craft.block.utility.DyeableChairBlock;
import com.stardew.craft.block.utility.MapUtilityStaticBlock;
import com.stardew.craft.block.utility.OakTableBlock;
import com.stardew.craft.block.utility.OakRoundTableBlock;
import com.stardew.craft.block.utility.OutdoorTableBlock;
import com.stardew.craft.block.decor.WinterDiningTableBlock;
import com.stardew.craft.entity.seat.SofaSeatEntity;
import com.stardew.craft.block.utility.WoodenChestBlock;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import com.stardew.craft.blockentity.TimedProductionBlockEntity;
import com.stardew.craft.capability.UtilityAutomationCapabilities;
import com.stardew.craft.blockentity.WoodenChestBlockEntity;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.menu.ChestMenuLayout;
import com.stardew.craft.block.decor.CarpetDecorBlock;
import com.stardew.craft.entity.decor.CarpetEntity;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** FarmHouse.decoratePennyRoom stores displaced possessions in new player chests. */
public final class PennyBedroomPacking {
    private static final Set<String> FURNITURE_TYPES=Set.of("stardewcraft.type.furniture","stardewcraft.type.special_furniture",
            "stardewcraft.type.furniture_painting");

    private PennyBedroomPacking() {}

    // Original chest tiles projected into the authored main bedroom (same floor plan on both upgrades).
    public enum Theme {
        FOREST(1,20,7,21,7,19,3,20,3), STRAWBERRY(10,20,7,22,7,20,3,23,4), PIRATE(17,21,7,22,7,20,3,25,3);

        final int color;
        final BlockPos[] anchors;
        Theme(int color,int x1,int z1,int x2,int z2,int x3,int z3,int x4,int z4) {
            this.color=color;
            anchors=new BlockPos[]{new BlockPos(x1,1,z1),new BlockPos(x2,1,z2),new BlockPos(x3,1,z3),new BlockPos(x4,1,z4)};
        }
    }

    private record Cell(BlockState state, CompoundTag data) {}
    private record Piece(List<BlockPos> cells, List<ItemStack> contents) {}

    /** Stable save receipts. A null theme means the delivery is shared by all three room layouts. */
    public enum Delivery {
        PACK_OLD("packed"), FURNITURE("theme_furniture_1"), BED("quilt"),
        RUGS("rugs"), PAINTINGS_AND_TABLES("paintings_tables"), BEDSIDE_TABLE("bedside_table"),
        ROOM_FURNISHINGS("palms_anchor_and_seating"), WINDOWS("windows"), CEILING_FLAGS("ceiling_flags"),
        WALNUT_CHAIRS("walnut_chairs", Theme.PIRATE), WALNUT_TABLE("walnut_table", Theme.PIRATE),
        DECORATIVE_LANTERN("decorative_lantern", Theme.PIRATE), RED_BOWL_PLANT("red_bowl_plant", Theme.PIRATE),
        WALNUT_BENCH("walnut_bench", Theme.PIRATE), CANDLE_LAMP("candle_lamp", Theme.PIRATE),
        COUNTRY_LAMP("country_lamp", Theme.FOREST),
        DIVINER_TABLE("diviner_table", Theme.STRAWBERRY), HOLLY_PLANTER("holly_planter", Theme.STRAWBERRY),
        BLUE_CACTUS("blue_cactus", Theme.STRAWBERRY), OCHRE_POTTED_TREE("ochre_potted_tree", Theme.STRAWBERRY),
        ELEGANT_FIREPLACE("elegant_fireplace", Theme.STRAWBERRY),
        WOODSY_COUCH("woodsy_couch", Theme.STRAWBERRY),
        VARIEGATED_HOUSE_PLANT("variegated_house_plant", Theme.STRAWBERRY),
        ARCHING_LEAF_PLANTER("arching_leaf_planter", Theme.STRAWBERRY), ORNATE_LAMP("ornate_lamp", Theme.STRAWBERRY);

        public final String receipt;
        private final Theme theme;

        Delivery(String key) { this(key, null); }

        Delivery(String key, Theme theme) {
            this.receipt = "stardewcraft_penny_bedroom_" + key;
            this.theme = theme;
        }

        public boolean appliesTo(Theme selected) { return theme == null || theme == selected; }
    }


    public static boolean pack(ServerLevel level, SpouseResidence home, Theme theme, Set<Delivery> delivery) {
        var homes=FarmhouseUpgrades.get(level.getServer());
        int tier=home.cabin()==null ? homes.layout(home.id()) : home.cabin().tier();
        int flags=home.cabin()==null ? homes.renovations(home.id()) : home.cabin().flags();
        if (tier<1 || FarmhouseFloorPlan.surfaces(level,tier,flags).isEmpty()) return false;
        var pieces=new ArrayList<Piece>();
        var footprint=new LinkedHashSet<BlockPos>();
        var slots=new ArrayList<ItemStack>();
        var floor=new LinkedHashSet<BlockPos>();
        for (int x=19;x<=27;x++) for (int z=1;z<=7;z++) {
            if (!FarmhouseFloorPlan.authoredSurface(level,new BlockPos(x,0,z),tier,flags,true)) continue;
            floor.add(home.position(x,1,z));
        }
        if (delivery.contains(Delivery.PACK_OLD)) for (var base : floor) {
            for (int y=0;y<4;y++) {
                var pos=base.above(y);
                var piece=readPiece(level,pos);
                if (piece==null || piece.cells().stream().anyMatch(cell -> !floor.contains(new BlockPos(cell.getX(),base.getY(),cell.getZ())))) continue;
                pieces.add(piece);
                footprint.addAll(piece.cells());
                piece.contents().forEach(stack -> addToSlots(slots,stack));
            }
        }
        var reserved=new LinkedHashSet<BlockPos>();
        var additions=new ArrayList<PennyBedroomLayout.Piece>();
        if (delivery.contains(Delivery.BED) && !planBed(level,home,theme,slots,pieces,footprint,reserved,additions)) return false;
        var oldRugs = new ArrayList<CarpetEntity>();
        if (delivery.contains(Delivery.PACK_OLD)) {
            var bounds = new AABB(home.position(19,1,1)).minmax(new AABB(home.position(27,1,7)));
            for (var rug : level.getEntitiesOfClass(CarpetEntity.class,bounds)) {
                if (floor.contains(rug.blockPosition())) {
                    oldRugs.add(rug);
                    addToSlots(slots,rug.getPickResult());
                }
            }
        }
        var newRugs = new ArrayList<CarpetEntity>();
        if (delivery.contains(Delivery.RUGS)) {
            for (var gift : PennyBedroomLayout.rugs(theme,tier>=2)) {
                var rug = gift.create(level,home);
                if (rug == null) return false;
                var bounds = rug.getBoundingBox().deflate(.02,0,.02);
                if (canLayRug(level,bounds,floor,footprint)
                        && level.getEntitiesOfClass(CarpetEntity.class,bounds,other -> !oldRugs.contains(other)).isEmpty()
                        && newRugs.stream().noneMatch(other -> bounds.intersects(other.getBoundingBox()))) {
                    newRugs.add(rug);
                } else {
                    addToSlots(slots,new ItemStack(gift.block()));
                }
            }
        }
        var furniture = new ArrayList<PennyBedroomLayout.Piece>();
        if (delivery.contains(Delivery.FURNITURE)) furniture.addAll(PennyBedroomLayout.pieces(home,theme,tier>=2));
        if (delivery.contains(Delivery.RUGS) && theme == Theme.STRAWBERRY) furniture.add(PennyBedroomLayout.strawberryWindow(home));
        if (delivery.contains(Delivery.PAINTINGS_AND_TABLES)) furniture.addAll(PennyBedroomLayout.finishingPieces(home,theme,tier>=2));
        if (delivery.contains(Delivery.BEDSIDE_TABLE)) furniture.add(PennyBedroomLayout.bedsideTable(home,theme,tier>=2));
        if (delivery.contains(Delivery.ROOM_FURNISHINGS)) furniture.addAll(PennyBedroomLayout.roomFurnishings(home,theme,tier>=2));
        if (delivery.contains(Delivery.WINDOWS)) furniture.addAll(PennyBedroomLayout.windows(home,theme,tier>=2));
        if (delivery.contains(Delivery.CEILING_FLAGS)) furniture.addAll(PennyBedroomLayout.ceilingFlags(home,theme));
        if (delivery.contains(Delivery.WALNUT_CHAIRS)) furniture.addAll(PennyBedroomLayout.walnutChairs(home,theme,tier>=2));
        if (delivery.contains(Delivery.DIVINER_TABLE)) furniture.add(PennyBedroomLayout.divinerTable(home,tier>=2));
        if (delivery.contains(Delivery.ELEGANT_FIREPLACE)) furniture.add(PennyBedroomLayout.elegantFireplace(home,tier >= 2));
        if (delivery.contains(Delivery.WOODSY_COUCH) && tier >= 2) furniture.add(PennyBedroomLayout.woodsyCouch(home));
        if (delivery.contains(Delivery.VARIEGATED_HOUSE_PLANT) && tier >= 2) furniture.add(PennyBedroomLayout.variegatedHousePlant(home));
        if (delivery.contains(Delivery.ARCHING_LEAF_PLANTER) && tier >= 2) furniture.add(PennyBedroomLayout.archingLeafPlanter(home));
        if (delivery.contains(Delivery.OCHRE_POTTED_TREE) && tier >= 2) furniture.add(PennyBedroomLayout.ochrePottedTree(home));
        if (delivery.contains(Delivery.BLUE_CACTUS) && tier >= 2) furniture.add(PennyBedroomLayout.blueCactus(home));
        if (delivery.contains(Delivery.HOLLY_PLANTER)) furniture.add(PennyBedroomLayout.hollyPlanter(home,tier>=2));
        boolean newTable = delivery.contains(Delivery.WALNUT_TABLE);
        boolean giveOrnament = delivery.contains(tier >= 2 ? Delivery.DECORATIVE_LANTERN : Delivery.RED_BOWL_PLANT);
        var ornament = tier >= 2 ? ModBlocks.DECORATIVE_LANTERN.get() : ModBlocks.RED_BOWL_HOUSE_PLANT.get();
        BlockPos existingTableSlot = null;
        if (newTable || giveOrnament) {
            var table = PennyBedroomLayout.walnutTable(home,tier >= 2);
            if (!newTable && tier >= 2 && !level.getBlockState(table.root()).equals(table.state()))
                table = PennyBedroomLayout.formerLargeWalnutTable(home);
            if (newTable) {
                furniture.add(new PennyBedroomLayout.Piece(table.root(), table.state(), table.cells(), giveOrnament ? ornament : null));
            } else if (table.hasEmptyDiningTable(level)) {
                existingTableSlot = table.displayPosition();
            } else {
                addToSlots(slots,new ItemStack(ornament));
            }
        }
        if (delivery.contains(Delivery.CANDLE_LAMP)) furniture.add(PennyBedroomLayout.candleLamp(home,tier>=2));
        if (delivery.contains(Delivery.ORNATE_LAMP)) furniture.addAll(PennyBedroomLayout.ornateLamps(home,tier>=2));
        if (delivery.contains(Delivery.COUNTRY_LAMP)) furniture.addAll(PennyBedroomLayout.countryLamps(home,tier>=2));
        if (delivery.contains(Delivery.WALNUT_BENCH)) furniture.add(PennyBedroomLayout.walnutBench(home, tier >= 2));
        for (var piece : furniture) {
            if (piece.fits(level,footprint,reserved,floor,home.position(0,1,0).getY())) {
                additions.add(piece);
                reserved.addAll(piece.cells());
            } else {
                addToSlots(slots,piece.furnitureItem());
                if (piece.tabletop()!=null) addToSlots(slots,new ItemStack(piece.tabletop()));
            }
        }
        var sites=new ArrayList<BlockPos>();
        int capacity=ChestMenuLayout.NORMAL_CAPACITY;
        for (int i=0;i<slots.size();i+=capacity) {
            var anchor = theme.anchors[(tier >= 2 ? 2 : 0) + (i == 0 ? 0 : 1)];
            var spot = nearbyChestSite(home, anchor, pos -> floor.contains(pos)
                    && !sites.contains(pos) && !reserved.contains(pos) && !reserved.contains(pos.above())
                    && (level.isEmptyBlock(pos) || footprint.contains(pos))
                    && (level.isEmptyBlock(pos.above()) || footprint.contains(pos.above()))
                    && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                    && level.getEntities((Entity)null, new AABB(pos), entity -> entity.isAlive()
                            && !entity.isSpectator() && !(entity instanceof CarpetEntity)).isEmpty());
            if (spot==null) return false;
            sites.add(spot);
        }
        var saved=new LinkedHashMap<BlockPos,Cell>();
        for (var pos : footprint) snapshot(level,pos,saved);
        for (var pos : reserved) snapshot(level,pos,saved);
        for (var pos : sites) snapshot(level,pos,saved);
        final BlockPos existingDisplay = existingTableSlot;
        if (existingDisplay != null) snapshot(level,existingDisplay,saved);
        BuildingProtection.internal(() -> {
            var installed=new ArrayList<WoodenChestBlockEntity>();
            try {
                for (var piece : pieces) {
                    for (var cell : piece.cells())
                        if (level.getBlockEntity(cell) instanceof TableDisplayBlockEntity table) table.removeDisplayItem();
                    for (var cell : piece.cells()) {
                        MapDecorStaticBlock.replaceStructureCell(level,cell,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                        if (!level.isEmptyBlock(cell)) throw new IllegalStateException("Cannot pack furniture at " + cell);
                    }
                }
                for (var piece : additions) piece.install(level);
                if (existingDisplay != null) {
                    var table = (TableDisplayBlockEntity)level.getBlockEntity(existingDisplay);
                    var facing = table.getBlockState().getValue(MapDecorStaticBlock.FACING);
                    table.setDisplayItem(new ItemStack(ornament),facing.getOpposite().toYRot());
                }
                for (int i=0;i<sites.size();i++) {
                    var pos=sites.get(i);
                    if (!level.isEmptyBlock(pos)) throw new IllegalStateException("Return chest location occupied at " + pos);
                    level.setBlockAndUpdate(pos,ModBlocks.WOODEN_CHEST.get().defaultBlockState()
                            .setValue(WoodenChestBlock.FACING,Direction.SOUTH).rotate(home.rotation()));
                    if (!(level.getBlockEntity(pos) instanceof WoodenChestBlockEntity chest))
                        throw new IllegalStateException("Cannot install Penny's return chest at " + pos);
                    installed.add(chest);
                    chest.setColorSelection(theme.color);
                    for (int j=0;j<capacity && i*capacity+j<slots.size();j++)
                        chest.setItem(j,slots.get(i*capacity+j));
                }
                for (var rug : newRugs) {
                    if (!level.addFreshEntity(rug)) throw new IllegalStateException("Cannot place Penny rug at " + rug.blockPosition());
                }
                oldRugs.forEach(Entity::discard);
            } catch (RuntimeException ex) {
                newRugs.stream().filter(Entity::isAddedToWorld).forEach(Entity::discard);
                installed.forEach(WoodenChestBlockEntity::clearContent);
                for (var addition : additions) {
                    if (addition.tabletop()!=null && level.getBlockEntity(addition.displayPosition()) instanceof TableDisplayBlockEntity table)
                        table.removeDisplayItem();
                }
                for (var entry : saved.entrySet()) {
                    var pos=entry.getKey();
                    var cell=entry.getValue();
                    MapDecorStaticBlock.replaceStructureCell(level,pos,cell.state(),Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    var entity=level.getBlockEntity(pos);
                    if (entity!=null && cell.data()!=null) {
                        entity.load(cell.data());
                        entity.setChanged();
                        level.sendBlockUpdated(pos,cell.state(),cell.state(),Block.UPDATE_CLIENTS);
                    }
                }
                throw ex;
            }
        });
        return true;
    }

    // FarmHouse.PlaceInNearbySpace uses west, east, south, north in the house's own coordinates.
    private static BlockPos nearbyChestSite(SpouseResidence home, BlockPos anchor, Predicate<BlockPos> available) {
        var queue = new ArrayDeque<BlockPos>();
        var visited = new java.util.HashSet<BlockPos>();
        queue.add(anchor);
        visited.add(anchor);
        while (!queue.isEmpty()) {
            var local = queue.removeFirst();
            var world = home.position(local);
            if (available.test(world)) return world;
            for (var next : List.of(local.west(), local.east(), local.south(), local.north())) {
                if (next.getX() >= 19 && next.getX() <= 27 && next.getZ() >= 1 && next.getZ() <= 7
                        && visited.add(next)) queue.addLast(next);
            }
        }
        return null;
    }

    private static boolean canLayRug(ServerLevel level, AABB bounds, Set<BlockPos> floor, Set<BlockPos> vacated) {
        if (!BlockPos.betweenClosedStream(bounds).allMatch(cell -> floor.contains(cell)
                && level.getBlockState(cell.below()).isFaceSturdy(level,cell.below(),Direction.UP)
                && (!level.getBlockState(cell).isCollisionShapeFullBlock(level,cell) || vacated.contains(cell)))) return false;
        // Legacy saves may still hold a rug as one block whose model hangs over adjacent cells.
        return BlockPos.betweenClosedStream(bounds.inflate(3,0,3)).noneMatch(cell -> {
            var state = level.getBlockState(cell);
            if (!(state.getBlock() instanceof CarpetDecorBlock) || vacated.contains(cell)) return false;
            var shape = state.getShape(level,cell);
            return !shape.isEmpty() && bounds.intersects(shape.bounds().move(cell));
        });
    }

    private static boolean planBed(ServerLevel level, SpouseResidence home, Theme theme, List<ItemStack> slots,
                                   List<Piece> pieces, Set<BlockPos> footprint, Set<BlockPos> reserved,
                                   List<PennyBedroomLayout.Piece> additions) {
        var sleeper = FarmhouseInterior.bedAt(level,home);
        if (sleeper == null) return false;
        var root = sleeper.block();
        var oldState = level.getBlockState(root);
        var previousBed = (BedDecorBlock) oldState.getBlock();
        var facing = oldState.getValue(MapDecorStaticBlock.FACING);
        var newBed = (BedDecorBlock) switch (theme) {
            case FOREST -> ModBlocks.STARRY_DOUBLE_BED.get();
            case STRAWBERRY -> ModBlocks.STRAWBERRY_DOUBLE_BED.get();
            case PIRATE -> ModBlocks.PIRATE_DOUBLE_BED.get();
        };
        if (previousBed != newBed) {
            var oldCells = List.copyOf(previousBed.placementPositions(root,facing));
            // Longer beds can have their origin on the opposite footpost. Keep the
            // pillows at the head of the old bed and the full new bed over its footprint.
            var pillowOffset = newBed.pillowCell(BlockPos.ZERO,facing,false);
            var newRoot = java.util.stream.Stream.of(previousBed.pillowCell(root,facing,false),
                            previousBed.pillowCell(root,facing,true))
                    .map(pillow -> pillow.subtract(pillowOffset))
                    .filter(pos -> oldCells.containsAll(newBed.placementPositions(pos,facing)))
                    .findFirst().orElse(null);
            if (newRoot == null) return false;
            var newCells = newBed.placementPositions(newRoot,facing);
            if (oldCells.stream().anyMatch(cell -> !level.getBlockState(cell).is(previousBed) || !root.equals(previousBed.findMainPos(level,cell,level.getBlockState(cell))))) return false;
            for (var cell : newCells) {
                if (!home.contains(cell) || (!oldCells.contains(cell) && !level.isEmptyBlock(cell))) return false;
            }
            var oldItem = new ItemStack(previousBed);
            if (oldState.getValue(BedDecorBlock.DYED))
                PortItemData.set(oldItem, DataComponents.BLOCK_STATE,BlockItemStateProperties.EMPTY.with(BedDecorBlock.DYED,oldState).with(BedDecorBlock.COLOR,oldState));
            addToSlots(slots,oldItem);
            pieces.add(new Piece(oldCells,List.of(oldItem)));
            footprint.addAll(oldCells);
            reserved.addAll(newCells);
            additions.add(new PennyBedroomLayout.Piece(newRoot,newBed.defaultBlockState().setValue(MapDecorStaticBlock.FACING,facing),newCells));
        }
        return true;
    }

    private static void snapshot(ServerLevel level,BlockPos pos,Map<BlockPos,Cell> saved) {
        if (saved.containsKey(pos)) return;
        var entity=level.getBlockEntity(pos);
        saved.put(pos,new Cell(level.getBlockState(pos),entity==null?null:entity.saveWithoutMetadata()));
    }

    private static Piece idleMachine(ServerLevel level, BlockPos pos, BlockState state, TimedProductionBlockEntity machine) {
        var item = new ItemStack(state.getBlock());
        if (item.isEmpty() || !machine.stardewInput().isEmpty() || !machine.stardewOutput().isEmpty()
                || !machine.getAutomationExtraDrop().isEmpty() || machine.stardewReadyAtAbsoluteMinute() >= 0) return null;
        List<BlockPos> cells;
        if (state.getBlock() instanceof MapUtilityStaticBlock model) {
            if (state.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN) return null;
            cells = List.copyOf(model.placementPositions(pos,state.getValue(MapDecorStaticBlock.FACING)));
        } else if (state.is(ModBlocks.OIL_MAKER.get()) || state.is(ModBlocks.ANVIL_MASTERY.get())) {
            cells = List.of(pos);
        } else {
            // The legacy upright machines expose both halves through the same root lookup as their hoppers.
            var upper = pos.above();
            var part = level.getBlockState(upper);
            if (!part.is(state.getBlock()) || !pos.equals(UtilityAutomationCapabilities.resolveMainPos(level,upper,part))) return null;
            cells = List.of(pos,upper);
        }
        for (var cell : cells) {
            var part = level.getBlockState(cell);
            // Forge exposes a hopper proxy on extension cells. Its inventory belongs to the root.
            var entity = level.getBlockEntity(cell);
            boolean separateEntity = !cell.equals(pos) && entity != null
                    && !(entity instanceof com.stardew.craft.port.PortMachineExtensions.ExtensionBlockEntity);
            if (!part.is(state.getBlock()) || !pos.equals(UtilityAutomationCapabilities.resolveMainPos(level,cell,part))
                    || state.hasProperty(MapDecorStaticBlock.FACING) && state.getValue(MapDecorStaticBlock.FACING) != part.getValue(MapDecorStaticBlock.FACING)
                    || separateEntity || FarmhouseInterior.protects(level,cell)) return null;
        }
        return new Piece(cells,List.of(item));
    }

    private static Piece readPiece(ServerLevel level,BlockPos pos) {
        var state=level.getBlockState(pos);
        var block=state.getBlock();
        var entity=level.getBlockEntity(pos);
        if (entity instanceof TimedProductionBlockEntity machine) return idleMachine(level,pos,state,machine);
        if ((block instanceof OakTableBlock || block instanceof OutdoorTableBlock)
                && entity instanceof TableDisplayBlockEntity table && table.getFestivalSetting()==null
                && !FarmhouseInterior.protects(level,pos)) {
            var stack = block instanceof OutdoorTableBlock outdoor ? outdoor.getCloneItemStack(level,pos,state) : new ItemStack(block);
            if (block instanceof OakTableBlock && state.getValue(OakTableBlock.HAS_CLOTH)) {
                PortItemData.set(stack, DataComponents.BLOCK_STATE,BlockItemStateProperties.EMPTY.with(OakTableBlock.HAS_CLOTH,state)
                        .with(OakTableBlock.CLOTH_STYLE,state));
                var cloth=new TableDisplayBlockEntity(pos,state);
                cloth.setClothColor(table.getClothColor());
                cloth.saveToItem(stack);
            }
            return new Piece(List.of(pos),List.of(table.getDisplayItem().copy(),stack));
        }
        if (block instanceof WinterDiningTableBlock || block instanceof OakRoundTableBlock) {
            if (state.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN) return null;
            var tableBlock = (MapDecorStaticBlock)block;
            var cells = tableBlock.placementPositions(pos,state.getValue(MapDecorStaticBlock.FACING));
            var contents = new ArrayList<ItemStack>();
            for (var cell : cells) {
                var part = level.getBlockState(cell);
                if (!part.is(block) || !pos.equals(tableBlock.findMainPos(level,cell,part)) || FarmhouseInterior.protects(level,cell)) return null;
                var tile = level.getBlockEntity(cell);
                if (tile == null && block instanceof WinterDiningTableBlock) continue;
                if (!(tile instanceof TableDisplayBlockEntity table) || table.getFestivalSetting()!=null) return null;
                contents.add(table.getDisplayItem().copy());
            }
            if (contents.isEmpty()) return null;
            contents.add(tableBlock.getCloneItemStack(level,pos,state));
            return new Piece(List.copyOf(cells),contents);
        }
        if (block instanceof com.stardew.craft.block.utility.SofaBlock && !FarmhouseInterior.protects(level,pos)) {
            if (SofaSeatEntity.occupied(level,pos)) return null;
            return new Piece(List.of(pos),List.of(UpholsteredSeatItem.fromState(state)));
        }
        if (block instanceof CarpetDecorBlock carpet && !FarmhouseInterior.protects(level,pos))
            return new Piece(List.of(pos),List.of(carpet.getCloneItemStack(level,pos,state)));
        // Only portable families with a complete packing contract. Inventories, beds, pots and fitted walls remain in place.
        boolean fence=state.is(ModBlocks.WOOD_FENCE.get()) || state.is(ModBlocks.HARDWOOD_FENCE.get());
        boolean simpleModel=block instanceof IntegratedAabbDecorBlock
                && state.getProperties().stream().allMatch(key -> key==MapDecorStaticBlock.PART || key==MapDecorStaticBlock.FACING);
        var family=block.getClass();
        boolean homeTelevision = block instanceof TVBlock && !state.getValue(TVBlock.SPORTS_BROADCAST);
        if (!fence && !simpleModel && !homeTelevision && family!=MapDecorStaticBlock.class && family!=MapUtilityStaticBlock.class && family!=DesertPrizeFurniture.class && !(block instanceof com.stardew.craft.block.decor.DaylightFurnitureBlock)
                && !(block instanceof FixedSeatFurnitureBlock) && !(block instanceof DesertPrizeFurniture.Light) && family!=com.stardew.craft.block.utility.SamsBoomboxBlock.class
                && family!=WallDecalBlock.class && family!=PaintedWallHangingBlock.class && !(block instanceof ChairBlock) && family!=DyeableChairBlock.class) return null;
        var decor=(MapDecorStaticBlock)block;
        var stack=new ItemStack(block);
        if (stack.isEmpty() || entity!=null || state.getValue(MapDecorStaticBlock.PART)!=MapDecorStaticBlock.Part.MAIN
                || FarmhouseInterior.protects(level,pos) || (!fence && !FURNITURE_TYPES.contains(StardewItemDataApi.getTypeKey(stack)))) return null;
        var cells=decor.placementPositions(pos,state.getValue(MapDecorStaticBlock.FACING));
        boolean seat = block instanceof ChairBlock || block instanceof DyeableChairBlock || block instanceof FixedSeatFurnitureBlock
                || block instanceof DesertPrizeFurniture furniture && furniture.isChair();
        for (var cell : cells) {
            var part=level.getBlockState(cell);
            if (seat && cell.getY() == pos.getY() && SofaSeatEntity.occupied(level,cell)) return null;
            if (!part.is(block) || !pos.equals(decor.findMainPos(level,cell,part)) || level.getBlockEntity(cell)!=null
                    || FarmhouseInterior.protects(level,cell)) return null;
        }
        if (block instanceof DyeableChairBlock) {
            stack = UpholsteredSeatItem.fromState(state);
        } else if (block instanceof com.stardew.craft.block.decor.PaintedFurniture painted) {
            stack = painted.packed(state);
        } else if (block instanceof FixedSeatFurnitureBlock fixedSeat) {
            stack = fixedSeat.getCloneItemStack(level,pos,state);
        }
        return new Piece(List.copyOf(cells),List.of(stack));
    }

    private static void addToSlots(List<ItemStack> slots, ItemStack source) {
        int remaining=source.getCount();
        if (source.isEmpty()) return;
        for (var slot : slots) {
            if (!ItemStack.isSameItemSameTags(slot,source)) continue;
            int amount=Math.min(remaining,slot.getMaxStackSize()-slot.getCount());
            slot.grow(amount);
            remaining-=amount;
            if (remaining==0) return;
        }
        while (remaining>0) {
            int amount=Math.min(source.getMaxStackSize(),remaining);
            slots.add(source.copyWithCount(amount));
            remaining-=amount;
        }
    }
}
