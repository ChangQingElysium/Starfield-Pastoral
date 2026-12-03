package com.stardew.craft.gingerisland;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;

/** Marker coordinates accompany the baked 64-tile room that owns them. */
final class VolcanoLayouts {
    record Trap(BlockPos position,net.minecraft.core.Direction heading) {}
    record Branch(BlockPos door, List<BlockPos> buttons, double chance) {}
    record Plan(int index,String name,BlockPos start,BlockPos end,List<BlockPos> cyan,List<BlockPos> switches,List<BlockPos> switchCandidates,List<Trap> traps,List<Branch> branches,BitSet canisterGround,List<BlockPos> looseTeeth,List<BlockPos> markedCanisters) {
        List<BlockPos> exitButtons(List<BlockPos> selected) {
            if (index == 30) return List.of(); // The fixed ninth-floor gate has its own controller.
            return branches.isEmpty() ? selected : selected.stream().filter(switchCandidates::contains).toList();
        }
    }
    private record Input(int index,String name,int[] start,int[] end,int[][] cyan,int[][] switches,int[][] switchCandidates,int[][] traps,BranchInput[] branches,int[] canisterGround,int[][] looseTeeth,int[][] markedCanisters) {}
    private record BranchInput(int[] door,int[][] buttons,double chance) {}
    static final List<Plan> ALL=load("volcano_layouts");
    static final Map<String,Plan> BY_NAME=java.util.stream.Stream.of(ALL,load("volcano_halls"),load("volcano_chambers")).flatMap(List::stream).collect(java.util.stream.Collectors.toUnmodifiableMap(Plan::name,p->p));

    private static BlockPos at(int[] xz,int height) {
        if (xz.length!=2 || xz[0]<0 || xz[0]>=64 || xz[1]<0 || xz[1]>=64)
            throw new IllegalArgumentException("Invalid volcano marker "+Arrays.toString(xz));
        return new BlockPos(xz[0],height,xz[1]);
    }
    private static List<BlockPos> sites(int[][] positions) {
        return positions == null ? List.of() : Arrays.stream(positions).map(p -> at(p,5)).toList();
    }

    private static List<Plan> load(String file) {
        var path="/data/stardewcraft/ginger_island/"+file+".json";
        try(var reader=new InputStreamReader(Objects.requireNonNull(VolcanoLayouts.class.getResourceAsStream(path)),StandardCharsets.UTF_8)) {
            var result=new ArrayList<Plan>();
            for(var row:new Gson().fromJson(reader,Input[].class)) {
                if(file.equals("volcano_layouts") && row.index!=result.size())throw new IllegalArgumentException("Missing volcano layout "+result.size());
                var extraGround = new BitSet(64*64);
                for (int cell : row.canisterGround) extraGround.set(cell);
                result.add(new Plan(row.index,row.name,at(row.start,0),at(row.end,0),
                        Arrays.stream(row.cyan).map(v->at(v,5)).distinct().toList(),
                        Arrays.stream(row.switches).map(v->at(v,5)).distinct().toList(),
                        Arrays.stream(row.switchCandidates).map(v->at(v,5)).distinct().toList(),
                        Arrays.stream(row.traps).map(v->new Trap(at(new int[]{v[0],v[1]},5),
                                net.minecraft.core.Direction.from2DDataValue((v[2]+2)%4))).toList(),
                        row.branches==null ? List.of() : Arrays.stream(row.branches).map(b ->
                                new Branch(at(b.door,5), Arrays.stream(b.buttons).map(v -> at(v,5)).toList(), b.chance)).toList(), extraGround,sites(row.looseTeeth),sites(row.markedCanisters)));
            }
            if(file.equals("volcano_layouts") && result.size()!=58)throw new IllegalArgumentException("Incomplete volcano floor pool");
            return List.copyOf(result);
        } catch(Exception e){throw new IllegalStateException("Reading "+path,e);}
    }
    static List<BlockPos> chooseSwitches(Plan plan, long seed, int floor, int day) {
        if (VolcanoDailyPieces.sourceOrder(plan.name()))
            return VolcanoDailyPieces.switches(plan.name());
        var exit = chooseExitSwitches(plan, seed, floor, day);
        if (plan.branches().isEmpty()) return exit;
        var selected = new ArrayList<>(exit);
        var random = com.stardew.craft.util.StardewDeterministicRandom.create(seed, floor, day, plan.index(), 32);
        for (var branch : plan.branches()) {
            if (random.nextDouble() < branch.chance()) {
                selected.add(branch.buttons().get(random.nextInt(branch.buttons().size())));
            }
        }
        return List.copyOf(selected);
    }

    private static List<BlockPos> chooseExitSwitches(Plan plan, long seed, int floor, int day) {
        if (plan.index() == 30 || plan.switchCandidates().isEmpty()) return List.of();
        boolean monsterRoom = plan.index() >= 35 && plan.index() <= 37;
        var random = com.stardew.craft.util.StardewDeterministicRandom.create((long) day * (floor + 1),
                floor * 5152L, seed / 2, plan.index(), 31);
        if (!monsterRoom && random.nextDouble() >= .2) return List.of();
        var points = new ArrayList<>(plan.switchCandidates());
        for (int i = points.size() - 1; i > 0; i--) Collections.swap(points, i, random.nextInt(i + 1));
        int max = Math.min(3, points.size());
        int count = monsterRoom ? max : 1 + random.nextInt(Math.max(1, max - 1));
        return List.copyOf(points.subList(0, count));
    }
    private VolcanoLayouts() {}
}
