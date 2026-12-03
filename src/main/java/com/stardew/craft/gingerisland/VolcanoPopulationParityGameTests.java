package com.stardew.craft.gingerisland;

import com.stardew.craft.util.StardewDeterministicRandom;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_volcano_party")
@PrefixGameTestTemplate(false)
public final class VolcanoPopulationParityGameTests {
    // Independent C# VolcanoDungeon.GenerateEntities replay, save 123456789, neutral luck,
    // no musk, no farmers on the map, zero mine-bottom visits, Game1.random seeded at method entry.
    // Cells are x + 64*y. Node rows start with type (764 gold, -1/-2 coal 0/1, 851 forage).
    // Hashes cover 4096 signed little-endian node ints and UTF-8 "species@cell\n" in spawn order.
    private record Fixture(int floor, int day, int layout, String nodeHash, String spawnHash,
                           String nodeRows, String spawns, String features) {}

    private static final long SAVE = 123456789L;
    private static final int SIDE_SEED = 424242;
    private static final List<Fixture> FIXTURES = List.of(
            new Fixture(1, 1, 27,
                    "946f1913da26d5f90063c4a77ae3b58fa59040ea8a91f3104e63b7c6bcf64a58",
                    "97921b6bbd547478cf2de22658122ba1d09624e3324bd885d4668e6b52d09780",
                    """
                    -1 1375 1481 1906
                    844 1763
                    845 419 475 482 484 534 676 677 739 848 1038 1122 1227 1298 1322 1323 1324
                    845 1362 1374 1387 1440 1448 1464 1494 1524 1560 1592 1647 1651 1739 1803 1874 1876
                    845 1907 1909 2057 2102 2160 2319 2360 2375 2997 3091 3159 3160 3282 3316 3429 3440
                    845 3444 3558
                    846 283 418 478 721 934 1000 1123 1124 1258 1320 1333 1391 1512 1518 1522 1528
                    846 1545 1574 1591 1613 1614 1702 1812 1936 1970 1973 2000 2064 2097 2230 2297 2311
                    846 2898 2996 3060 3292 3346 3357 3493
                    847 411 537 595 613 871 912 935 997 1058 1128 1182 1257 1337 1363 1437 1484
                    847 1517 1567 1649 1650 1686 1804 1869 1937 2001 2104 2161 2383 2998 3038 3162 3253
                    847 3281 3314 3315 3317 3381 3421 3554 3555
                    849 784 785 786 913
                    850 1685 3552
                    851 3502
                    """,
                    """
                    magma_sprite@995 lava_lurk@1745 tiger_slime@2189 tiger_slime@3227 lava_lurk@406
                    """,
                    """
                    barrel@847 barrel@1263
                    """),
            new Fixture(2, 38, 32,
                    "afcda791fd16b4d2ba1fe01d9b978168462aea4ef38adccc170dd387e2514802",
                    "e54074b1614624ef3b21ec154b1841886df111ae5181d97ae2cda27c3f9047dc",
                    """
                    851 1765 1945 2008 2079 2084 2462
                    """,
                    """
                    false_magma_cap@2078 false_magma_cap@2400
                    """,
                    """
                    plant8@1438 plant7@1439 plant6@1509 plant6@1571 plant7@1572 plant6@1573 plant6@1816
                    plant7@1818 plant6@1879 plant8@1893 plant8@1894 plant8@1948 plant6@1958 plant8@2012
                    plant7@2022 plant6@2071 plant7@2076 plant7@2459 plant6@2526 plant6@2590 plant7@2654
                    plant6@2659
                    """),
            new Fixture(9, 2, 30,
                    "4fe7b59af6de3b665b67788cc2f99892ab827efae3a467342b3bb4e3bc8e5bfe",
                    "c2833fc7b216609a05a71f9e19d345b489b2e1f4f5b64fe850ff28504e3553c9",
                    "",
                    """
                    magma_sprite@1297 magma_sparker@3025 magma_sprite@3118 tiger_slime@2644 tiger_slime@2412
                    tiger_slime@1492 tiger_slime@1495 tiger_slime@2093 tiger_slime@1772 tiger_slime@1765
                    """,
                    ""),
            new Fixture(1, 37, 1,
                    "815b10a7bcffa0b38328529498e492d2e04c6b8af4b3444b6e70ec00951ef30a",
                    "ae8e783a182a0a969100bc036b0b5de8c7e6ab09e5ca9bf02963ac68282dafda",
                    """
                    -1 2013
                    764 3365
                    843 3242
                    844 1360 1361 1362 1424 1425 1488 1490 1553 3377
                    845 605 1007 1073 1195 1317 1384 1386 1451 1452 1551 1552 1643 1713 2103 2105 2106
                    845 2213 2343 2387 2523 2779 3161 3180 3183 3366 3579 3638
                    846 203 393 648 779 943 1006 1199 1230 1233 1322 1429 1430 1486 1493 1518 1615
                    846 1617 1800 1869 1873 1953 2015 2023 2077 2236 2344 2412 2452 2515 2923 2963 2966
                    846 3097 3297 3427
                    847 394 411 457 582 583 712 798 846 907 1005 1103 1190 1290 1297 1356 1515
                    847 1550 1647 2041 2076 2173 2289 2348 2353 2459 2603 2796 2843 2860 2967 2987 3030
                    847 3293 3294 3299 3311 3358 3360 3425 3445 3574 3577
                    849 2351
                    """,
                    """
                    magma_sprite@2296 tiger_slime@525 tiger_slime@3376 tiger_slime@1119 tiger_slime@3303
                    tiger_slime@326
                    """,
                    ""),
            new Fixture(1, 89, 52,
                    "a3f5c4b3b1ffed7128c6044b9ac4577d18423b734c3cd1ac0ac8732cda17d9d6",
                    "784d79acb2db8fbcefc2eaafbc0c80430ab12276b8cbed92467477213e4bda13",
                    """
                    -2 1518
                    -1 762
                    764 3461
                    765 3703
                    843 3255
                    844 1003
                    845 239 302 304 425 494 495 500 613 677 678 681 811 1065 1113 1170 1242
                    845 1243 1304 1322 1324 1388 1390 1517 1524 1529 1587 1592 1593 1657 1896 2091 2224
                    845 2361 2364 2618 2679 2683 2821 2823 2860 2863 2989 3063 3256 3383 3467 3525 3529
                    845 3530 3531 3537 3593 3601 3660 3662 3797 3872
                    846 502 564 566 612 629 679 683 786 810 874 934 954 1004 1064 1173 1193
                    846 1225 1262 1264 1289 1337 1394 1399 1901 2094 2219 2291 2417 2492 2550 2822 2859
                    846 2987 2991 3049 3051 3079 3192 3205 3334 3470 3472 3536 3602 3608 3668 3871
                    847 177 363 505 547 561 617 680 687 745 746 760 826 890 1068 1069 1081
                    847 1111 1178 1199 1210 1237 1265 1301 1336 1389 1431 1451 1704 2093 2288 2290 2352
                    847 2354 2416 2419 2681 2682 2795 2799 2990 2993 3061 3068 3176 3309 3363 3407 3594
                    847 3598 3600 3659
                    849 980 1321 1368 2986 3382
                    850 2486
                    851 1454
                    """,
                    """
                    magma_duggy@3504 magma_duggy@1904 magma_sprite@2869 tiger_slime@1131 tiger_slime@2781
                    tiger_slime@2698 lava_lurk@2217 tiger_slime@3732 hot_head@2858 spiker:1@1865 spiker:1@1929
                    spiker:1@1993 spiker:1@2057 spiker:1@2377 spiker:3@2190 spiker:3@2254 spiker:1@1888
                    spiker:2@2786 spiker:2@2083 spiker:1@2659
                    """,
                    """
                    barrel@982 barrel@1367 barrel@3450
                    """));

    @GameTest(templateNamespace = "stardewcraft_volcano_party", template = "empty")
    public static void populationMatchesSource(GameTestHelper test) throws NoSuchAlgorithmException {
        verifyFixtures();
        test.succeed();
    }

    static void verifyFixtures() throws NoSuchAlgorithmException {
        for (var fixture : FIXTURES) {
            var base = VolcanoLayouts.ALL.get(fixture.layout());
            var plan = VolcanoDailyPieces.plan(VolcanoDailyPieces.draw(base, SAVE, fixture.floor(), fixture.day()));
            var roll = new VolcanoMinerals.Roll(SAVE, fixture.floor(), fixture.day(), 0, 1,
                    true, true, true, true, false, true);
            var field = new VolcanoMinerals(plan, roll, StardewDeterministicRandom.fromSystemSeed(SIDE_SEED));
            boolean mushroom = fixture.layout() >= 32 && fixture.layout() <= 34;
            var population = field.generate(plan, !mushroom, mushroom);
            verifyNodes(fixture, plan.name(), population.nodes());

            var births = new ArrayList<String>();
            for (int birth : population.births()) {
                var species = VolcanoEncounters.Birth.values()[birth / 4096].species;
                births.add(species + "@" + (birth % 4096));
            }
            // These fixtures' original spiker markers all passed CanSpawnCharacterHere.
            // Minecraft stores them on the separate trap plan. Original visit order is x, then y.
            plan.traps().stream().sorted(Comparator.comparingInt((VolcanoLayouts.Trap t) -> t.position().getX())
                    .thenComparingInt(t -> t.position().getZ())).forEach(trap -> {
                        int direction = (trap.heading().get2DDataValue() + 2) % 4;
                        births.add("spiker:" + direction + "@" + site(trap.position()));
                    });
            check(plan.name(), "births and trap headings", words(fixture.spawns()), births);
            var spawnBytes = (String.join("\n", births) + "\n").getBytes(StandardCharsets.UTF_8);
            check(plan.name(), "spawn SHA-256", fixture.spawnHash(), sha256(spawnBytes));

            var features = population.features().stream().sorted(Comparator.comparingInt(VolcanoMinerals.Feature::site))
                    .map(f -> (f.fungus() ? "plant" + (f.variant() + 6) : "barrel") + "@" + f.site()).toList();
            check(plan.name(), "edge features", words(fixture.features()), features);
        }
    }

    private static void verifyNodes(Fixture fixture, String room, int[] actual) throws NoSuchAlgorithmException {
        var expected = new int[4096];
        for (String row : fixture.nodeRows().strip().lines().toList()) {
            var fields = words(row);
            int id = Integer.parseInt(com.stardew.craft.port.PortJava.getFirst(fields));
            for (int i = 1; i < fields.size(); i++) expected[Integer.parseInt(fields.get(i))] = id;
        }
        check(room, "node array length", expected.length, actual.length);
        int first = Arrays.mismatch(expected, actual);
        if (first >= 0) check(room, "node at (" + first % 64 + "," + first / 64 + ")", expected[first], actual[first]);
        var bytes = ByteBuffer.allocate(actual.length * Integer.BYTES).order(ByteOrder.LITTLE_ENDIAN);
        bytes.asIntBuffer().put(actual);
        check(room, "node SHA-256", fixture.nodeHash(), sha256(bytes.array()));

        if (fixture.floor() == 1 && fixture.day() == 37) {
            // Source recursiveObjectPlacement order. All eight cloned nodes are (O)844.
            for (int site : new int[]{1425, 1424, 1490, 1488, 1553, 1361, 1362, 1360}) {
                check(room, "clump node at " + site, 844, actual[site]);
            }
        }
    }

    private static List<String> words(String text) {
        return text.isBlank() ? List.of() : Arrays.asList(text.strip().split("\\s+"));
    }

    private static int site(BlockPos position) {
        return position.getX() + 64 * position.getZ();
    }

    private static String sha256(byte[] bytes) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static void check(String room, String field, Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new IllegalStateException(room + " " + field + " expected " + expected + ", got " + actual);
        }
    }

    private VolcanoPopulationParityGameTests() {}
}
