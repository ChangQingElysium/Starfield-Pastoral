package com.stardew.craft.client.gingerisland;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;

/** Summit-only sprites for actual lava sources. The painted current continues across blocks and chunk boundaries. */
public final class CalderaMelt {
    static final String SUMMIT_UNIFORM = """
            #ifndef STARDEW_CALDERA_UNIFORM
            #define STARDEW_CALDERA_UNIFORM
            uniform bool stardewCaldera;
            #endif
            """;
    private static final int COLUMNS = 6;
    private static final int ROWS = 4;
    private static final int SOUTH_OFFSET = 2;
    public static final ResourceLocation[] TILES = java.util.stream.IntStream.range(0, COLUMNS * ROWS)
            .mapToObj(i -> ResourceLocation.fromNamespaceAndPath("stardewcraft","block/ginger_island/caldera/caldera_melt_"+i))
            .toArray(ResourceLocation[]::new);
    public static int tile(BlockAndTintGetter view, BlockPos pos, FluidState state) {
        if (pos == null || !state.is(FluidTags.LAVA)) return -1;
        var level = view instanceof Level world ? world : Minecraft.getInstance().level;
        if (level == null || !com.stardew.craft.gingerisland.VolcanoPassages.calderaAt(level, pos)) return -1;
        if (level.dimension() == com.stardew.craft.gingerisland.IslandInstanceSlots.DIMENSION)
            pos = pos.subtract(com.stardew.craft.gingerisland.IslandInstanceSlots.summitOffset(pos));
        int band = Math.floorDiv(pos.getZ(), ROWS);
        int column = Math.floorMod(pos.getX() - SOUTH_OFFSET * band, COLUMNS);
        return Math.floorMod(pos.getZ(), ROWS) * COLUMNS + column;
    }
    /** Applied to the expanded Complementary terrain fragment stage, after its lava material calculation. */
    public static String complementaryTerrain(String source) {
        String emission = "emission = GetLuminance(color.rgb) * 7.48 + 0.5;";
        if (!source.contains("#version") || !source.contains("flat in int mat;") || !source.contains(emission)
                || !source.contains("in vec2 texCoord;") || source.contains("uniform bool stardewCaldera")) return source;
        return source.replace("flat in int mat;", SUMMIT_UNIFORM + "flat in int mat;")
                .replace(emission,emission + """

                        if (stardewCaldera) {
                            color.rgb = texture2D(tex, texCoord).rgb * vec3(0.94, 0.74, 0.68);
                            emission = 0.85 + 1.5 * GetLuminance(color.rgb);
                        }
                        """);
    }

    public static void registerIrisUniform(Object holder) {
        try {
            var frequency = Class.forName("net.irisshaders.iris.gl.uniform.UniformUpdateFrequency");
            var api = Class.forName("net.irisshaders.iris.gl.uniform.UniformHolder");
            java.util.function.BooleanSupplier summit = () -> {
                var level = Minecraft.getInstance().level;
                return level != null && com.stardew.craft.gingerisland.VolcanoPassages.calderaAt(level,
                        Minecraft.getInstance().gameRenderer.getMainCamera().getBlockPosition());
            };
            api.getMethod("uniform1b",frequency,String.class,java.util.function.BooleanSupplier.class)
                    .invoke(holder,frequency.getField("PER_TICK").get(null),"stardewCaldera",summit);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Caldera terrain uniform registration failed",ex);
        }
    }
    private CalderaMelt() {}
}
