package com.stardew.craft.festival.nightmarket;

import com.stardew.craft.port.PortBlockProperties;
import java.util.Map;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.*;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredBlock;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredRegister;

/** Structural enamel blocks used by the authored night market cabin. */
public final class SubmarineHull {
    public static Map<String,DeferredBlock<Block>> register(DeferredRegister.Blocks registry) {
        Map<String,DeferredBlock<Block>> hull = new LinkedHashMap<>();
        for (String coat : new String[]{"side","crown","bilge"}) {
            String id = "submarine_" + coat;
            var cube = registry.register(id, () -> new Block(properties()));
            hull.put(coat, cube);
            registry.register(id + "_stairs", () -> new StairBlock(cube.get().defaultBlockState(), properties()));
            if (!coat.equals("side")) registry.register(id + "_slab", () -> new SlabBlock(properties()));
        }
        hull.put("hatch", registry.register("submarine_hatch", () -> new SubmarineHatchBlock(properties().noOcclusion())));
        hull.put("shell", registry.register("submarine_shell", () -> new SubmarineShellBlock(properties())));
        hull.put("shutter", registry.register("submarine_shutter_collision", () -> new Block(properties().noOcclusion()) {
            @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                return Block.box(0,0,0,16,6,16);
            }
        }));
        return Map.copyOf(hull);
    }

    private static Block.Properties properties() {
        return PortBlockProperties.ofFullCopy(Blocks.COPPER_BLOCK).strength(3).sound(SoundType.COPPER);
    }
    private SubmarineHull() {}
}
