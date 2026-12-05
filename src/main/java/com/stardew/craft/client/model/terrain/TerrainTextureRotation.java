package com.stardew.craft.client.model.terrain;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.mine.MineGroundMaterial;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/** Rotates native material UVs before edge composition, never the edge mask or geometry. */
public final class TerrainTextureRotation {
    public static final ModelProperty<BlockPos> POSITION = new ModelProperty<>();
    private record Key(BakedQuad quad, int turns) {}
    // Shared across states/seasons; bounded and safe for parallel chunk compilation.
    private static final Map<Key, BakedQuad> CACHE = new LinkedHashMap<>(64, .75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, BakedQuad> e) { return size() > 4096; }
    };
    private TerrainTextureRotation() {}

    public static int turns(BlockPos pos, Direction face) {
        long seed = Mth.getSeed(pos) ^ (0x9E3779B97F4A7C15L * (face.ordinal() + 1));
        seed = (seed ^ (seed >>> 30)) * 0xBF58476D1CE4E5B9L;
        seed = (seed ^ (seed >>> 27)) * 0x94D049BB133111EBL;
        return (int)(seed ^ (seed >>> 31)) & 3;
    }

    public static boolean eligible(BlockState state, Direction face) {
        if (state.is(ModBlocks.SAND.get()) || state.is(ModBlocks.HARD_SOIL.get())) return true;
        // The quarry floor carries directional wall shadows and fixed soil borders.
        if (state.is(ModBlocks.MINE_QUARRY_FLOOR.get())) return false;
        // Soil strata and the grass fringe have a vertical direction. Keep their sides upright.
        if (face.getAxis() != Direction.Axis.Y) return false;
        if (state.is(ModBlocks.DIRT.get()) || state.is(ModBlocks.GRASS_BLOCK.get())
                || state.is(ModBlocks.DARK_GRASS_BLOCK.get())) return true;
        for (var theme : MineGroundMaterial.values())
            if (state.is(theme.soil()) || state.is(theme.looseSoil()))
                return theme != MineGroundMaterial.DANGEROUS_COAST && theme != MineGroundMaterial.DANGEROUS_SHALE;
        return false; // Farmland furrows, wall courses, planks and clue markings retain their direction.
    }

    public static List<BakedQuad> apply(@Nullable BlockState state, @Nullable BlockPos pos, List<BakedQuad> quads) {
        if (state == null || pos == null || quads.isEmpty()) return quads;
        return quads.stream().map(q -> apply(state, pos, q)).toList();
    }

    public static BakedQuad apply(BlockState state, BlockPos pos, BakedQuad quad) {
        return eligible(state, quad.getDirection()) ? rotate(quad, turns(pos, quad.getDirection())) : quad;
    }

    public static BakedQuad rotate(BakedQuad quad, int turns) {
        turns = Math.floorMod(turns, 4);
        if (turns == 0) return quad;
        synchronized (CACHE) { return CACHE.computeIfAbsent(new Key(quad, turns), TerrainTextureRotation::build); }
    }

    private static BakedQuad build(Key key) {
        BakedQuad q = key.quad();
        int[] vertices = q.getVertices().clone();
        var sprite = q.getSprite();
        float width = sprite.getU1()-sprite.getU0(), height = sprite.getV1()-sprite.getV0();
        int stride = vertices.length / 4;
        for (int i=0; i<4; i++) {
            int at=i*stride;
            float u=(Float.intBitsToFloat(vertices[at+4])-sprite.getU0())/width;
            float v=(Float.intBitsToFloat(vertices[at+5])-sprite.getV0())/height;
            for (int t=0; t<key.turns(); t++) { float old=u; u=1-v; v=old; }
            vertices[at+4]=Float.floatToRawIntBits(sprite.getU0()+u*width);
            vertices[at+5]=Float.floatToRawIntBits(sprite.getV0()+v*height);
        }
        return new BakedQuad(vertices, q.getTintIndex(), q.getDirection(), sprite, q.isShade(), q.hasAmbientOcclusion());
    }
}
