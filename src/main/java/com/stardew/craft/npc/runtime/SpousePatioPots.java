package com.stardew.craft.npc.runtime;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.SpousePatioPotBlock;
import com.stardew.craft.block.decor.SpousePatioPotBlock.Display;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;

/** Placements in the Buildings layer of the original 4×4 spousePatios overrides. */
final class SpousePatioPots {
    private static final int[] COLUMNS = {0, 1, 3};
    private static final List<Display> SNOW = List.of(Display.SNOW);
    private static final List<Display> GREEN_PALM = List.of(Display.PALM_BASE, Display.STEM, Display.GREEN_CROWN);
    private static final List<Display> PURPLE_PALM = List.of(Display.PALM_BASE, Display.STEM, Display.PURPLE_CROWN);

    enum Layout {
        NONE, THREE_POTS, PALMS, SCULPTURE;

        static Layout of(String npc) {
            if (npc == null) return NONE;
            return switch (npc) {
                case "abigail", "elliott", "harvey", "penny" -> THREE_POTS;
                case "haley" -> PALMS;
                case "leah" -> SCULPTURE;
                default -> NONE;
            };
        }

        List<Display> column(int offset, int season) {
            return switch (this) {
                case NONE -> List.of();
                case SCULPTURE -> offset == 1 && season == 3 ? SNOW : List.of();
                case PALMS -> offset == 1 ? List.of() : season == 3 ? SNOW
                        : season == 2 ? PURPLE_PALM : GREEN_PALM;
                case THREE_POTS -> season == 3 ? SNOW : List.of(offset == 1 ? Display.EMPTY
                        : season == 2 ? Display.MUSHROOM : Display.LEAVES);
            };
        }
    }

    static BlockPos site(FarmInstance farm) {
        var corner = SpousePatio.corner(farm);
        return corner == null ? null : corner.south(2);
    }

    private static boolean loaded(ServerLevel level, BlockPos first) {
        return level.hasChunkAt(first) && level.hasChunkAt(first.east(3));
    }

    private static void remember(ServerLevel level, FarmInstance farm, BlockPos first) {
        if (Objects.equals(first, farm.patioPots())) return;
        farm.setPatioPots(first);
        FarmInstanceRegistry.get(level.getServer()).setDirty();
    }

    private static boolean owned(BlockState state, int height) {
        if (!state.is(ModBlocks.SPOUSE_PATIO_POT.get())) return false;
        return switch (state.getValue(SpousePatioPotBlock.DISPLAY)) {
            case STEM -> height == 1;
            case GREEN_CROWN, PURPLE_CROWN -> height == 2;
            default -> height == 0;
        };
    }

    private static void trim(ServerLevel level, BlockPos base, int keep) {
        for (int y = 2; y >= keep; y--) {
            var pos = base.above(y);
            if (owned(level.getBlockState(pos), y)) level.removeBlock(pos, false);
        }
    }

    private static void clear(ServerLevel level, BlockPos first) {
        for (int x : COLUMNS) trim(level, first.east(x), 0);
    }

    static void removeFarm(ServerLevel level, FarmInstance farm) {
        var first = site(farm);
        if (farm.patioPots() != null) clear(level, farm.patioPots());
        if (first != null && loaded(level, first) && !first.equals(farm.patioPots())) clear(level, first);
    }

    static void refresh(ServerLevel level, FarmInstance farm, Layout layout, int season) {
        var first = site(farm);
        var previous = farm.patioPots();
        if (previous != null && !previous.equals(first)) {
            if (!loaded(level, previous)) return;
            clear(level, previous);
            remember(level, farm, null);
        }
        if (first == null || !loaded(level, first)) return;
        boolean installed = false;
        for (int x : COLUMNS) installed |= placeColumn(level, first.east(x), layout.column(x, season));
        remember(level, farm, installed ? first : null);
    }

    private static boolean placeColumn(ServerLevel level, BlockPos base, List<Display> pieces) {
        if (pieces.isEmpty() || !level.getBlockState(base.below()).isFaceSturdy(level, base.below(), Direction.UP)) {
            trim(level, base, 0);
            return false;
        }
        var pot = ModBlocks.SPOUSE_PATIO_POT.get().defaultBlockState();
        boolean occupied = false;
        for (int y = 0; y < pieces.size(); y++) {
            var pos = base.above(y);
            var current = level.getBlockState(pos);
            if ((!current.isAir() && !owned(current, y)) || BuildingProtection.protects(level, pos)) {
                trim(level, base, 0);
                return false;
            }
            var target = pot.setValue(SpousePatioPotBlock.DISPLAY, pieces.get(y));
            if (target == current) continue;
            var added = Shapes.joinUnoptimized(target.getCollisionShape(level, pos),
                    current.getCollisionShape(level, pos), BooleanOp.ONLY_FIRST);
            for (var box : added.toAabbs()) {
                if (!level.getEntitiesOfClass(LivingEntity.class, box.move(pos), actor -> !actor.isSpectator()).isEmpty()) {
                    occupied = true;
                    break;
                }
            }
        }
        if (occupied) return owned(level.getBlockState(base), 0);
        trim(level, base, pieces.size());
        for (int y = 0; y < pieces.size(); y++) {
            var pos = base.above(y);
            var target = pot.setValue(SpousePatioPotBlock.DISPLAY, pieces.get(y));
            if (level.getBlockState(pos) != target && !level.setBlockAndUpdate(pos, target)) {
                trim(level, base, 0);
                return false;
            }
        }
        return true;
    }

    private SpousePatioPots() {}
}
