package com.stardew.craft.communitycenter;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A paid board keeps its slot numbers even after a prize has been removed. */
public record CraneBoard(List<Integer> slots) {
    public static final int EMPTY = -1;
    private static final int LEGACY_SIZE = 4;
    private static final int REGULAR_SLOTS = 11;
    public static final int SIZE = REGULAR_SLOTS + 1;
    private static final int[] BONUS_ITEMS = {CraneMotion.DINO_EGG, CraneMotion.OMNI_GEODES,
            CraneMotion.FARM_TOTEMS, CraneMotion.MEGA_BOMBS};
    private static final int[] SPRING_PRIZES = {
            1, CraneMotion.FLAMINGO, CraneMotion.SEASONAL_DECOR, CraneMotion.PLANT_A,
            CraneMotion.PLANT_B, CraneMotion.PLANT_C, CraneMotion.PLANT_D
    };
    private static final int[] FALL_PRIZES = {
            CraneMotion.HARVEST_PUMPKIN, CraneMotion.DRIED_FLOWERS, CraneMotion.GRAVE_STONE,
            CraneMotion.GREEN_SERPENT, CraneMotion.PURPLE_SERPENT
    };
    private static final int[] WINTER_PRIZES = {
            CraneMotion.FESTIVE_TREE, CraneMotion.RED_CANE, CraneMotion.GREEN_CANE,
            CraneMotion.GREEN_CANES, CraneMotion.RED_CANES, CraneMotion.MIXED_CANES
    };
    private static final float MODEL_SCALE = .60f;
    // Stagger the rows so the back toys remain visible from the controls. Two sit behind the return pocket.
    private static final float[] X = {0,6.2f,2.8f,8.9f,0,6.3f,3.05f,12.85f,.65f,7.95f,15.05f};
    private static final float[] Z = {3.15f,3.55f,6.4f,7.0f,9.25f,9.95f,12.35f,12.85f,15.25f,15.05f,15.45f};

    public CraneBoard {
        slots = List.copyOf(slots);
        if (slots.size() != SIZE && slots.size() != REGULAR_SLOTS && slots.size() != LEGACY_SIZE) throw new IllegalArgumentException("Invalid crane board size");
        for (int prize : slots)
            if (prize < EMPTY || prize >= CraneMotion.PRIZES) throw new IllegalArgumentException("Invalid crane prize " + prize);
    }

    public static CraneBoard draw(RandomSource random, int season, int film) {
        int seasonal = switch (season) {
            case 0 -> CraneMotion.SPRING_BASKET;
            case 1 -> CraneMotion.PALM;
            case 2 -> CraneMotion.WALL_PUMPKIN;
            case 3 -> CraneMotion.WINTER_TREE;
            default -> EMPTY;
        };
        List<Integer> cells = new ArrayList<>(SIZE);
        for (int slot = 0; slot < REGULAR_SLOTS; slot++) {
            int prize = switch (slot) {
                case 4, 9 -> switch (random.nextInt(5)) {
                    case 0 -> CraneMotion.JADE_PLANT;
                    case 1 -> CraneMotion.OPAL_CACTUS;
                    case 2 -> CraneMotion.HOUSE_PLANT;
                    case 3 -> CraneMotion.LARGE_BEAR;
                    default -> seasonal;
                };
                case 10 -> switch (season) {
                    case 0 -> SPRING_PRIZES[random.nextInt(SPRING_PRIZES.length)];
                    case 1 -> {
                        if (film == 3) yield EMPTY;
                        yield random.nextBoolean() ? CraneMotion.LONG_PALM : CraneMotion.LONG_CACTUS;
                    }
                    case 2 -> FALL_PRIZES[random.nextInt(FALL_PRIZES.length)];
                    case 3 -> WINTER_PRIZES[random.nextInt(WINTER_PRIZES.length)];
                    default -> EMPTY;
                };
                default -> {
                    int draw = random.nextInt(7);
                    yield switch (draw) {
                        case 0 -> CraneMotion.FIRST_POSTER + film;
                        case 1 -> CraneMotion.FUTAN_BEAR;
                        case 2 -> CraneMotion.FUTAN_RABBIT;
                        default -> CraneMotion.FIRST_SMALL_PLUSH + draw - 3;
                    };
                }
            };
            cells.add(prize);
        }
        // This optional prize is in addition to the eleven regular draws. The ticket only
        // rolls on a miss, so 18% of new boards have a ticket and 72% have no bonus.
        if (random.nextDouble() < .1) cells.add(BONUS_ITEMS[random.nextInt(BONUS_ITEMS.length)]);
        else if (random.nextDouble() < .2) cells.add(CraneMotion.BONUS_TICKET);
        return new CraneBoard(cells);
    }

    public static CraneBoard legacy(int mask) {
        Integer[] cells = {EMPTY, EMPTY, EMPTY, EMPTY};
        for (int prize = 0; prize <= CraneMotion.FIRST_SMALL_PLUSH + 3; prize++) {
            if ((mask & (1 << prize)) == 0) continue;
            int slot = prize <= 2 ? prize : prize <= CraneMotion.WINTER_TREE ? 3 : 0;
            cells[slot] = prize;
        }
        return new CraneBoard(Arrays.asList(cells));
    }

    public static CraneBoard read(CompoundTag row, String key) {
        if (row.contains(key, net.minecraft.nbt.Tag.TAG_INT_ARRAY)) {
            return new CraneBoard(Arrays.stream(row.getIntArray(key)).boxed().toList());
        }
        return legacy(row.getInt(key));
    }

    public void write(CompoundTag row, String key) { row.putIntArray(key, slots); }

    public CraneBoard remove(int slot) {
        var changed = new ArrayList<>(slots);
        changed.set(slot, EMPTY);
        return new CraneBoard(changed);
    }

    public int prize(int slot) { return slot < 0 ? EMPTY : slots.get(slot); }
    public float scale() { return slots.size() == LEGACY_SIZE ? 1 : MODEL_SCALE; }
    public float x(int slot) {
        if (slot == REGULAR_SLOTS) return prize(slot) == CraneMotion.BONUS_TICKET ? 9.6f : -.25f;
        return slots.size() == LEGACY_SIZE ? CraneMotion.grip(prize(slot)).bedX() : X[slot];
    }
    public float z(int slot) {
        if (slot == REGULAR_SLOTS) return prize(slot) == CraneMotion.BONUS_TICKET ? 2.6f : 12.4f;
        return slots.size() == LEGACY_SIZE ? CraneMotion.grip(prize(slot)).bedZ() : Z[slot];
    }

    public CraneMotion.Grip grip(int slot) {
        var base = CraneMotion.grip(prize(slot));
        if (slot < 0 || slots.size() == LEGACY_SIZE) return base;
        return base.atScale(MODEL_SCALE, x(slot), z(slot));
    }
}
