package com.stardew.craft.block.mine;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Ground-only palette; adding volcano ground must not invent volcano elevator/crate themes. */
public record MineGroundMaterial(String id, Supplier<Block> soilSource, Supplier<Block> looseSource,
                                 Supplier<Block> wallSource, boolean nativeTopEdges) {
    public static final MineGroundMaterial DANGEROUS_COAST = new MineGroundMaterial("danger_coast",
            ModBlocks.MINE_DANGER_COAST_SOIL::get, ModBlocks.MINE_DANGER_COAST_LOOSE_SOIL::get, ModBlocks.MINE_DANGER_COAST_WALL::get, true);
    public static final MineGroundMaterial DANGEROUS_SHALE = new MineGroundMaterial("danger_shale",
            ModBlocks.MINE_DANGER_SHALE_SOIL::get, ModBlocks.MINE_DANGER_SHALE_LOOSE_SOIL::get, ModBlocks.MINE_DANGER_SHALE_WALL::get, true);
    public static final MineGroundMaterial PREHISTORIC = new MineGroundMaterial("prehistoric",
            ModBlocks.MINE_PREHISTORIC_SOIL::get, ModBlocks.MINE_PREHISTORIC_LOOSE_SOIL::get, ModBlocks.MINE_PREHISTORIC_WALL::get, true);
    public static final MineGroundMaterial QUARRY = new MineGroundMaterial("quarry",
            ModBlocks.MINE_QUARRY_FLOOR::get, ModBlocks.MINE_QUARRY_LOOSE_SOIL::get, ModBlocks.MINE_QUARRY_WALL::get, true);
    private static final List<MineGroundMaterial> ALL = create();
    public static List<MineGroundMaterial> values() { return ALL; }
    public Block soil() { return soilSource.get(); }
    public Block looseSoil() { return looseSource.get(); }
    public Block wall() { return wallSource.get(); }
    public int rank(BlockState state) {
        return state.is(looseSoil()) ? 2 : state.is(soil()) ? 1 : state.is(wall()) ? 0 : -1;
    }
    private static List<MineGroundMaterial> create() {
        List<MineGroundMaterial> result = new ArrayList<>();
        for (var theme : MineBuildingTheme.values())
            result.add(new MineGroundMaterial(theme.id(), theme::soil, theme::looseSoil, theme::wall, false));
        result.add(new MineGroundMaterial("volcano", () -> GingerIslandBlocks.get("ginger_volcano_floor"),
                () -> GingerIslandBlocks.get("ginger_volcano_mud"), () -> GingerIslandBlocks.get("ginger_volcano_wall"), false));
        result.add(DANGEROUS_COAST);
        result.add(DANGEROUS_SHALE);
        result.add(PREHISTORIC);
        result.add(QUARRY);
        return List.copyOf(result);
    }
}
