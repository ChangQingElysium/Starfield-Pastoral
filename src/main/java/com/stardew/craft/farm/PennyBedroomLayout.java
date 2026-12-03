package com.stardew.craft.farm;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.WallDecalBlock;
import com.stardew.craft.block.decor.WinterDiningTableBlock;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import com.stardew.craft.block.utility.FurnitureStorageBlock;
import com.stardew.craft.block.utility.DyeableChairBlock;
import com.stardew.craft.block.utility.SofaBlock;
import com.stardew.craft.item.UpholsteredSeatItem;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.entity.decor.CarpetEntity;
import com.stardew.craft.entity.decor.CarpetPlacementService;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

/** Verified furniture from FarmHouse.decoratePennyRoom projected into the built 9 by 7 bedroom. */
final class PennyBedroomLayout {
    record Piece(BlockPos root, BlockState state, Collection<BlockPos> cells, Block tabletop) {
        Piece(BlockPos root, BlockState state, Collection<BlockPos> cells) {
            this(root,state,cells,null);
        }

        BlockPos displayPosition() {
            return state.getBlock() instanceof WinterDiningTableBlock table
                    ? table.displayPosition(root,state.getValue(MapDecorStaticBlock.FACING)) : root;
        }

        boolean hasEmptyDiningTable(ServerLevel level) {
            if (!(state.getBlock() instanceof WinterDiningTableBlock table) || !level.getBlockState(root).equals(state)) return false;
            for (var cell : cells) {
                var part = level.getBlockState(cell);
                if (!part.is(table) || !root.equals(table.findMainPos(level,cell,part))) return false;
            }
            return level.getBlockEntity(displayPosition()) instanceof TableDisplayBlockEntity slot
                    && !slot.hasDisplayItem() && slot.getFestivalSetting()==null;
        }

        ItemStack furnitureItem() {
            if (state.getBlock() instanceof DyeableChairBlock) return UpholsteredSeatItem.fromState(state);
            if (!(state.getBlock() instanceof SofaBlock)) return new ItemStack(state.getBlock());
            var stack = UpholsteredSeatItem.fromState(state);
            stack.setCount(cells.size());
            return stack;
        }

        boolean fits(ServerLevel level, java.util.Set<BlockPos> vacated, java.util.Set<BlockPos> reserved,
                     java.util.Set<BlockPos> floor, int floorY) {
            for (var cell : cells) {
                if (!floor.contains(new BlockPos(cell.getX(),floorY,cell.getZ()))
                        || reserved.contains(cell) || !level.isEmptyBlock(cell) && !vacated.contains(cell)) return false;
                if (state.is(ModBlocks.CC_SHIP_ANCHOR.get())) {
                    var facing = state.getValue(MapDecorStaticBlock.FACING);
                    var wall = cell.relative(facing.getOpposite());
                    if (!level.getBlockState(wall).isFaceSturdy(level,wall,facing)) return false;
                }
                if (level.getBlockEntity(cell.below()) instanceof com.stardew.craft.blockentity.WoodenChestBlockEntity) return false;
                if (!(state.getBlock() instanceof WallDecalBlock) && !level.getEntities((net.minecraft.world.entity.Entity)null,new AABB(cell),
                        entity -> entity.isAlive() && !entity.isSpectator() && !(entity instanceof CarpetEntity)).isEmpty()) return false;
            }
            if (state.getBlock() instanceof SofaBlock) {
                // Placing a module turns nearby isolated seats. Preserve an existing sofa arrangement.
                for (var cell : cells) for (var side : Direction.Plane.HORIZONTAL) {
                    var neighbor = cell.relative(side);
                    if (!cells.contains(neighbor) && !vacated.contains(neighbor) && level.getBlockState(neighbor).is(state.getBlock())) return false;
                }
            }
            return state.canSurvive(level,root);
        }

        void install(ServerLevel level) {
            if (state.getBlock() instanceof SofaBlock) {
                for (var cell : cells)
                    if (!level.setBlockAndUpdate(cell,state)) throw new IllegalStateException("Cannot install sofa seat at "+cell);
                return;
            }
            if (!level.setBlock(root,state,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE))
                throw new IllegalStateException("Penny furniture root at "+root);
            if (state.getBlock() instanceof MapDecorStaticBlock decor) {
                if (!decor.placeExtensions(level,root,state)) throw new IllegalStateException("Penny furniture extensions at "+root);
            } else {
                state.getBlock().setPlacedBy(level,root,state,null,new ItemStack(state.getBlock()));
            }
            if (cells.stream().anyMatch(cell -> !level.getBlockState(cell).is(state.getBlock())))
                throw new IllegalStateException("Incomplete Penny furniture at "+root);
            if (tabletop != null) {
                if (!(level.getBlockEntity(displayPosition()) instanceof TableDisplayBlockEntity table) || table.hasDisplayItem())
                    throw new IllegalStateException("Missing empty table at "+root);
                float yaw = state.hasProperty(MapDecorStaticBlock.FACING)
                        ? state.getValue(MapDecorStaticBlock.FACING).getOpposite().toYRot() : 0F;
                table.setDisplayItem(new ItemStack(tabletop),yaw);
            }
        }
    }

    private record Source(int id, int x, int z, Direction front) {
        Source(int id, int x, int z) { this(id,x,z,Direction.SOUTH); }
    }

    private static final List<Source> FOREST_SMALL = List.of(
            new Source(1916,20,1),new Source(1914,21,1),new Source(1915,22,1),new Source(1914,23,1),new Source(1916,24,1),
            new Source(6,25,10,Direction.EAST));
    private static final List<Source> FOREST_LARGE = List.of(
            new Source(1916,38,20),new Source(1914,39,20),new Source(1915,43,20),new Source(1916,45,20),
            new Source(1914,47,20),new Source(1916,48,20),new Source(714,46,23),new Source(6,45,32,Direction.EAST));
    private static final List<Source> STRAWBERRY_SMALL = List.of(new Source(1907,24,1));
    private static final List<Source> STRAWBERRY_LARGE = List.of(new Source(1907,40,20),new Source(1907,45,20),
            new Source(1916,48,20),new Source(1449,48,32));
    private static final List<Source> PIRATE_SMALL = List.of(new Source(1900,25,1),new Source(1798,26,4));
    private static final List<Source> PIRATE_LARGE = List.of(new Source(1900,45,20),new Source(1798,47,23),
            new Source(709,38,31,Direction.EAST));

    // Coordinates mark the northwest corner on the built bedroom floor. The model origin
    // is one cell in from its edge and turns with the residence.
    record Rug(Block block, int x, int z, boolean turned) {
        CarpetEntity create(ServerLevel level, SpouseResidence home) {
            var facing = home.rotation().rotate(turned ? Direction.EAST : Direction.NORTH);
            return CarpetPlacementService.create(level, home.position(x + 1, 1, z + (turned ? 1 : 0)),
                    block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        }
    }

    static List<Rug> rugs(PennyBedroomPacking.Theme theme, boolean large) {
        return switch (theme) {
            case FOREST -> large ? List.of(new Rug(ModBlocks.CARPET_10.get(),22,3,false), new Rug(ModBlocks.CARPET_6.get(),26,3,true),
                    new Rug(ModBlocks.CARPET_6.get(),19,4,true))
                    : List.of(new Rug(ModBlocks.CARPET_10.get(),20,4,false), new Rug(ModBlocks.CARPET_6.get(),26,3,true));
            case STRAWBERRY -> large ? List.of(new Rug(ModBlocks.CARPET_3.get(),22,3,false), new Rug(ModBlocks.CARPET_2.get(),23,6,false),
                    new Rug(ModBlocks.CARPET_9.get(),26,2,true), new Rug(ModBlocks.CARPET_9.get(),19,4,true))
                    : List.of(new Rug(ModBlocks.CARPET_3.get(),20,4,false), new Rug(ModBlocks.CARPET_2.get(),20,6,false),
                    new Rug(ModBlocks.CARPET_9.get(),26,3,true));
            case PIRATE -> large ? List.of(new Rug(ModBlocks.CARPET_11.get(),25,3,false), new Rug(ModBlocks.CARPET_12.get(),21,4,false))
                    : List.of(new Rug(ModBlocks.CARPET_11.get(),24,3,false), new Rug(ModBlocks.CARPET_12.get(),20,6,false));
        };
    }

    static List<Piece> countryLamps(SpouseResidence home, boolean large) {
        // Source 1443: (27,4) in the small bedroom, (38,23) and (48,23) in the large one.
        var lamp = ModBlocks.COUNTRY_LAMP.get();
        var facing = home.rotation().rotate(Direction.SOUTH);
        return large ? List.of(decorPiece(lamp,home.position(19,1,2),facing),decorPiece(lamp,home.position(27,1,3),facing))
                : List.of(decorPiece(lamp,home.position(26,1,3),facing));
    }

    static Piece candleLamp(SpouseResidence home, boolean large) {
        // Source (22,6) in the small pirate bedroom and (38,23) in the large one.
        // In the large bedroom the west wall painting extends above the original floor tile.
        // Keep the lamp beside the bed, on its clear east side.
        return decorPiece(ModBlocks.CANDLE_LAMP.get(),home.position(large ? 22 : 23,1,large ? 2 : 4),
                home.rotation().rotate(Direction.SOUTH));
    }

    static List<Piece> ornateLamps(SpouseResidence home, boolean large) {
        // Source (24,10) in the small room; (38,23) and (41,30) in the large room.
        var lamp = ModBlocks.ORNATE_LAMP.get();
        var facing = home.rotation().rotate(Direction.SOUTH);
        return large ? List.of(decorPiece(lamp,home.position(19,1,2),facing),decorPiece(lamp,home.position(22,1,7),facing))
                : List.of(decorPiece(lamp,home.position(24,1,7),facing));
    }

    static Piece elegantFireplace(SpouseResidence home, boolean large) {
        // FarmHouse.decoratePennyRoom places 1866 against the northeastern bedroom wall.
        return decorPiece(ModBlocks.ELEGANT_FIREPLACE.get(), home.position(large ? 26 : 25,1,1),
                home.interiorFacing(Direction.SOUTH));
    }

    static Piece woodsyCouch(SpouseResidence home) {
        // (47,30), rotation 3. The long back runs north from the southeastern end.
        return decorPiece(ModBlocks.WOODSY_COUCH.get(),home.position(25,1,7),home.rotation().rotate(Direction.WEST));
    }

    static Piece variegatedHousePlant(SpouseResidence home) {
        // (38,24). Keep the existing bedside table and the exit at the foot of the bed clear.
        return decorPiece(ModBlocks.VARIEGATED_HOUSE_PLANT.get(),home.position(20,1,4),home.rotation().rotate(Direction.SOUTH));
    }

    static Piece archingLeafPlanter(SpouseResidence home) {
        // Source (41,31). The south wall puts the nearest free tile east of the ornate lamp.
        return decorPiece(ModBlocks.ARCHING_LEAF_PLANTER.get(), home.position(23,1,7), home.rotation().rotate(Direction.SOUTH));
    }

    static Piece ochrePottedTree(SpouseResidence home) {
        // Source (48,29); step in from the east-wall bunting, just north of the cactus.
        return decorPiece(ModBlocks.OCHRE_POTTED_TREE.get(), home.position(26,1,5), home.rotation().rotate(Direction.SOUTH));
    }

    static Piece blueCactus(SpouseResidence home) {
        return decorPiece(ModBlocks.BLUE_GLAZE_CACTUS.get(), home.position(26,1,6), home.rotation().rotate(Direction.SOUTH));
    }

    static Piece hollyPlanter(SpouseResidence home, boolean large) {
        return decorPiece(ModBlocks.WINTER_HOLLY_PLANTER.get(), home.position(large ? 25 : 21, 1, large ? 3 : 7),
                home.rotation().rotate(Direction.SOUTH));
    }

    static Piece divinerTable(SpouseResidence home, boolean large) {
        var table = decorPiece(ModBlocks.DIVINER_TABLE.get(), home.position(large ? 20 : 26, 1, 6),
                home.rotation().rotate(Direction.NORTH));
        return new Piece(table.root(), table.state(), table.cells(), ModBlocks.RED_BOWL_HOUSE_PLANT.get());
    }

    static Piece walnutTable(SpouseResidence home, boolean large) {
        return decorPiece(ModBlocks.WALNUT_TABLE.get(), home.position(25, 1, large ? 5 : 6),
                home.rotation().rotate(Direction.NORTH));
    }

    static Piece formerLargeWalnutTable(SpouseResidence home) {
        return decorPiece(ModBlocks.WALNUT_TABLE.get(), home.position(26, 1, 5), home.rotation().rotate(Direction.NORTH));
    }

    static Piece walnutBench(SpouseResidence home, boolean large) {
        // Both benches stand on the east side of the table, facing west.
        return decorPiece(ModBlocks.WALNUT_BENCH.get(), home.position(27, 1, large ? 6 : 7),
                home.rotation().rotate(Direction.WEST));
    }

    static List<Piece> walnutChairs(SpouseResidence home, PennyBedroomPacking.Theme theme, boolean large) {
        if (theme != PennyBedroomPacking.Theme.PIRATE) return List.of();
        var chair = ModBlocks.WALNUT_CHAIR.get();
        if (!large) return List.of(decorPiece(chair,home.position(24,1,7),home.rotation().rotate(Direction.EAST)));
        return List.of(decorPiece(chair,home.position(25,1,4),home.rotation().rotate(Direction.SOUTH)),
                decorPiece(chair,home.position(26,1,7),home.rotation().rotate(Direction.NORTH)));
    }

    static List<Piece> ceilingFlags(SpouseResidence home, PennyBedroomPacking.Theme theme) {
        if (theme != PennyBedroomPacking.Theme.STRAWBERRY) return List.of();
        // The rear decals and upstairs nursery opening leave one uninterrupted three-block span on the east wall.
        var facing = home.rotation().rotate(Direction.WEST);
        return java.util.stream.IntStream.range(0,3).mapToObj(i -> decorPiece(ModBlocks.CEILING_FLAGS.get(),
                home.position(27,2,3+i),facing)).toList();
    }

    static List<Piece> windows(SpouseResidence home, PennyBedroomPacking.Theme theme, boolean large) {
        var facing = home.rotation().rotate(Direction.SOUTH);
        if (theme == PennyBedroomPacking.Theme.PIRATE)
            return List.of(decorPiece(ModBlocks.PORTHOLE.get(),home.position(19,2,1),facing));
        if (theme == PennyBedroomPacking.Theme.FOREST && !large)
            return List.of(decorPiece(ModBlocks.CARVED_WINDOW.get(),home.position(25,1,1),facing));
        return List.of();
    }

    static Piece strawberryWindow(SpouseResidence home) {
        var block = (MapDecorStaticBlock) ModBlocks.ORNATE_WINDOW.get();
        var root = home.position(19,1,1);
        var facing = home.rotation().rotate(Direction.SOUTH);
        return new Piece(root,block.defaultBlockState().setValue(MapDecorStaticBlock.FACING,facing),block.placementPositions(root,facing));
    }

    static Piece bedsideTable(SpouseResidence home, PennyBedroomPacking.Theme theme, boolean large) {
        Block table;
        Block ornament;
        int x;
        int z = 3;
        switch (theme) {
            case FOREST -> {
                table=ModBlocks.BIRCH_END_TABLE.get();
                ornament=ModBlocks.TABLE_PLANT.get();
                x=large ? 22 : 25;
                if (large) z=2;
            }
            case STRAWBERRY -> {
                table=ModBlocks.GRANDMOTHER_END_TABLE.get();
                ornament=ModBlocks.BEAR_FIGURINE.get();
                x=large ? 19 : 24;
            }
            case PIRATE -> {
                table=ModBlocks.WALNUT_END_TABLE.get();
                ornament=ModBlocks.SAILBOAT.get();
                x=large ? 19 : 24;
            }
            default -> throw new IllegalStateException("Unknown bedroom theme " + theme);
        }
        var root=home.position(x,1,z);
        var state=table.defaultBlockState().setValue(MapDecorStaticBlock.FACING,home.rotation().rotate(Direction.SOUTH));
        return new Piece(root,state,List.of(root),ornament);
    }

    static List<Piece> finishingPieces(SpouseResidence home, PennyBedroomPacking.Theme theme, boolean large) {
        if (theme == PennyBedroomPacking.Theme.STRAWBERRY) return List.of();
        var facing = home.rotation().rotate(Direction.SOUTH);
        if (theme == PennyBedroomPacking.Theme.PIRATE) {
            // Upstairs the flag and stair opening share the rear wall. The adjacent west wall has three supported columns.
            return List.of(large ? decorPiece(ModBlocks.QUEEN_OF_THE_GEM_SEA.get(),home.position(19,2,3),home.rotation().rotate(Direction.EAST))
                    : decorPiece(ModBlocks.QUEEN_OF_THE_GEM_SEA.get(),home.position(21,2,1),facing));
        }
        // Birch chair faces east towards the table in both original layouts.
        var root = home.position(large ? 26 : 25,1,7);
        var table = new Piece(root,ModBlocks.BIRCH_TABLE.get().defaultBlockState(),List.of(root),ModBlocks.SMALL_CRYSTAL.get());
        var smallPine = ModBlocks.SMALL_PINE.get();
        var trimmedPine = ModBlocks.MANICURED_PINE.get();
        return large ? List.of(decorPiece(ModBlocks.BLUE_CITY.get(),home.position(21,2,1),facing),table,
                decorPiece(smallPine,home.position(19,1,3),facing),decorPiece(trimmedPine,home.position(19,1,6),facing),
                decorPiece(trimmedPine,home.position(27,1,6),facing))
                : List.of(table,decorPiece(smallPine,home.position(24,1,3),facing),decorPiece(smallPine,home.position(23,1,7),facing),
                decorPiece(trimmedPine,home.position(27,1,6),facing));
    }

    static List<Piece> roomFurnishings(SpouseResidence home, PennyBedroomPacking.Theme theme, boolean large) {
        Direction south = home.rotation().rotate(Direction.SOUTH);
        Direction east = home.rotation().rotate(Direction.EAST);
        if (theme == PennyBedroomPacking.Theme.FOREST) {
            return large ? List.of(couch(home,21,7,Direction.NORTH,1)) : List.of();
        }
        if (theme == PennyBedroomPacking.Theme.STRAWBERRY) {
            if (large) {
                var dresser = (FurnitureStorageBlock)ModBlocks.REDWOOD_DRESSER.get();
                var root = home.position(19,1,5);
                var state = dresser.defaultBlockState().setValue(FurnitureStorageBlock.FACING,east);
                return List.of(new Piece(root,state,dresser.placementCells(root,state)),couch(home,22,5,Direction.EAST,10));
            }
            var chair = (DyeableChairBlock)ModBlocks.DINING_CHAIR_IRON.get();
            var root = home.position(25,1,7);
            var state = chair.defaultBlockState().setValue(MapDecorStaticBlock.FACING,east).setValue(DyeableChairBlock.COLOR,10);
            return List.of(new Piece(root,state,chair.placementPositions(root,east)));
        }
        var palm = ModBlocks.STUDIO_POTTED_PALM.get();
        return List.of(decorPiece(ModBlocks.CC_SHIP_ANCHOR.get(),home.position(large ? 21 : 26,2,1),south),
                decorPiece(palm,home.position(20,1,large ? 5 : 7),south),
                decorPiece(palm,home.position(large ? 20 : 23,1,large ? 6 : 7),south));
    }

    private static Piece couch(SpouseResidence home, int x, int z, Direction front, int color) {
        var facing = home.rotation().rotate(front);
        var root = home.position(x,1,z);
        var state = ModBlocks.SOFA.get().defaultBlockState().setValue(SofaBlock.FACING,facing).setValue(SofaBlock.COLOR,color);
        return new Piece(root,state,List.of(root,root.relative(facing.getClockWise())));
    }

    private static Piece decorPiece(Block block, BlockPos root, Direction facing) {
        var decor = (MapDecorStaticBlock)block;
        return new Piece(root,block.defaultBlockState().setValue(MapDecorStaticBlock.FACING,facing),decor.placementPositions(root,facing));
    }

    static List<Piece> pieces(SpouseResidence home,PennyBedroomPacking.Theme theme,boolean large) {
        var layout=switch(theme) {
            case FOREST -> large ? FOREST_LARGE : FOREST_SMALL;
            case STRAWBERRY -> large ? STRAWBERRY_LARGE : STRAWBERRY_SMALL;
            case PIRATE -> large ? PIRATE_LARGE : PIRATE_SMALL;
        };
        return layout.stream().map(s -> {
            Block block=switch(s.id) {
                case 6 -> ModBlocks.CHAIR_3.get();
                case 709 -> ModBlocks.WALNUT_DRESSER.get();
                case 714 -> ModBlocks.DRESSER_2.get();
                case 1449 -> ModBlocks.CLASSIC_LAMP.get();
                case 1798 -> GingerIslandBlocks.get("ginger_stove_fireplace");
                case 1900 -> ModBlocks.PIRATE_FLAG.get();
                case 1907 -> ModBlocks.STRAWBERRY_DECAL.get();
                case 1914 -> ModBlocks.NIGHT_SKY_DECAL_1.get();
                case 1915 -> ModBlocks.NIGHT_SKY_DECAL_2.get();
                case 1916 -> ModBlocks.NIGHT_SKY_DECAL_3.get();
                default -> throw new IllegalStateException("Unknown Penny furniture "+s.id);
            };
            int x=large ? 19+Math.round((s.x-38)*.8f) : 19+s.x-20;
            int z=large ? 1+Math.round((s.z-20)*.5f) : 1+Math.round((s.z-1)*2/3f);
            boolean wall = block instanceof WallDecalBlock;
            // The nursery opens through columns 24 and 25 of the rear wall.
            if (wall && large && s.x == 45) x = 23;
            if (wall && large && s.x == 43) x = 22;
            // The corner sconces occupy the upper half of a two-block decal.
            int height = wall && x != 19 && x != 27 ? 2 : 1;
            var root=home.position(x,height,z);
            var facing=home.rotation().rotate(s.front);
            var state=block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,facing);
            Collection<BlockPos> cells=block instanceof MapDecorStaticBlock decor ? decor.placementPositions(root,facing)
                    : ((FurnitureStorageBlock)block).placementCells(root,state);
            return new Piece(root,state,cells);
        }).toList();
    }
}
