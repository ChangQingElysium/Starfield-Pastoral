package com.stardew.craft.gametest;

import com.stardew.craft.templates.MaterialTemplateBlock;
import com.stardew.craft.templates.RoofTemplateBlock;
import com.stardew.craft.templates.SmartRoofTemplateBlock;
import com.stardew.craft.templates.TemplateBlockEntity;
import com.stardew.craft.templates.TemplateContent;
import com.stardew.craft.templates.TemplateShape;
import com.stardew.craft.templates.TemplateShapeCache;
import java.lang.reflect.Proxy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_template_light_loading")
@PrefixGameTestTemplate(false)
public final class TemplateLightLoadingGameTests {
    private TemplateLightLoadingGameTests() {}

    @GameTest(templateNamespace = "stardewcraft_template_light_loading", template = "roof_templates")
    public static void roofLoadRestoresMaterialLightWithoutWarmingCollisionCache(GameTestHelper helper) throws ReflectiveOperationException {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 3, 8));
        var block = TemplateContent.TEMPLATE_BLOCKS.get(TemplateShape.ROOF_UPPER_LOW).get();
        level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(MaterialTemplateBlock.FACING, Direction.EAST));
        var original = (TemplateBlockEntity) level.getBlockEntity(pos);
        original.setMaterial(Blocks.STONE.defaultBlockState());
        original.setFillMaterial(Blocks.GLOWSTONE.defaultBlockState());
        var savedState = level.getBlockState(pos);
        var restored = new TemplateBlockEntity(pos, savedState);
        restored.loadWithComponents(original.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        level.setBlockEntity(restored);
        var lights = level.getAuxLightManager(pos);
        lights.setLightAt(pos, 0);

        var collision = savedState.getCollisionShape(level, pos);
        var cacheField = TemplateShapeCache.class.getDeclaredField("CACHE");
        cacheField.setAccessible(true);
        var cache = ((com.stardew.craft.block.shape.StateShapeCache<?, ?>) cacheField.get(null)).view();
        var key = cache.entrySet().stream().filter(entry -> entry.getValue() == collision)
                .findFirst().orElseThrow().getKey();
        cache.remove(key);
        try {
            restored.onLoad();
            helper.assertTrue(level.getBlockState(pos) == savedState && restored.material().is(Blocks.STONE)
                            && restored.fillMaterial().is(Blocks.GLOWSTONE) && lights.getLightAt(pos) == 15,
                    "Roof load lost saved materials, block state, or light");
            helper.assertTrue(!cache.containsKey(key), "An unchanged roof computed collision during load");

            restored.setMaterial(Blocks.BRICKS.defaultBlockState());
            helper.assertTrue(level.getBlockState(pos) == savedState && restored.material().is(Blocks.BRICKS)
                            && lights.getLightAt(pos) == 15 && !cache.containsKey(key),
                    "Changing only the material rebuilt collision or changed the roof state or light");
        } finally {
            savedState.getCollisionShape(level, pos);
        }

        level.setBlock(pos, savedState.setValue(RoofTemplateBlock.FILLED, false), Block.UPDATE_CLIENTS);
        restored.onLoad();
        helper.assertTrue(level.getBlockState(pos).getValue(RoofTemplateBlock.FILLED),
                "A stale saved roof state did not recover its fill");
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_template_light_loading", template = "roof_templates", timeoutTicks = 300)
    public static void watchingAStaleWindowRestoresTheRoom(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 5, 8));
        var adjacent = pos.east();
        var chunk = level.getChunkAt(pos);
        var light = level.getChunkSource().getLightEngine();
        var window = com.stardew.craft.block.ModBlocks.SHOP_WINDOW_1.get();
        var state = window.defaultBlockState().setValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING, Direction.EAST);
        var layer = net.minecraft.world.level.LightLayer.BLOCK;
        level.setBlockAndUpdate(pos.west(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        level.removeBlock(adjacent, false);
        level.setBlockAndUpdate(pos, state);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(
                level.getBrightness(layer, adjacent) >= level.getBlockState(pos).getLightEmission(level, pos) - 1
                        && level.getBlockState(pos).is(window), "Window illuminates the neighboring air"))
                .thenExecute(() -> {
                    // Emulate a saved section whose block palette is correct but whose light layer is empty.
                    light.queueSectionData(layer, net.minecraft.core.SectionPos.of(pos), new net.minecraft.world.level.chunk.DataLayer());
                    light.tryScheduleUpdate();
                }).thenWaitUntil(() -> helper.assertTrue(level.getBrightness(layer, pos) == 0, "Install stale light data"))
                .thenExecute(() -> com.stardew.craft.block.decor.DaylightWindow.enteredView(
                        new net.neoforged.neoforge.event.level.ChunkWatchEvent.Sent(
                                net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level), chunk, level)))
                .thenWaitUntil(() -> helper.assertTrue(level.getBrightness(layer, adjacent) >=
                                level.getBlockState(pos).getLightEmission(level, pos) - 1 && level.getBrightness(layer, adjacent) > 0,
                        "Watching the unchanged window repairs the saved light field")).thenSucceed();
    }

    @GameTest(templateNamespace = "stardewcraft_template_light_loading", template = "roof_templates")
    public static void workshopRoofsDoNotReadWorldDuringLighting(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(8, 3, 8));
        int[] blockEntityReads = {0};
        BlockGetter lightingWorld = (BlockGetter) Proxy.newProxyInstance(
                TemplateLightLoadingGameTests.class.getClassLoader(),
                new Class<?>[]{BlockGetter.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getMaxLightLevel" -> 15;
                    // ServerLevel returns null here on the lighting worker. Let the old
                    // roof implementation continue to its dangerous neighbor-state read.
                    case "getBlockEntity" -> {
                        blockEntityReads[0]++;
                        yield null;
                    }
                    case "toString" -> "LIGHT-stage world without loaded chunks";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> throw new AssertionError("Roof lighting queried world: "
                            + method.getName() + " at " + (args == null || args.length == 0 ? "<none>" : args[0]));
                });

        // These are the workshop's two eave profiles. Even with opaque backing,
        // each leaves air within its cell: it must not become a full light blocker.
        // The rotated/flipped cases cover the same physical profile, not new geometry.
        for (TemplateShape shape : new TemplateShape[]{TemplateShape.ROOF_LOWER, TemplateShape.ROOF_UPPER_LOW}) {
            var block = TemplateContent.TEMPLATE_BLOCKS.get(shape).get();
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (boolean flipped : new boolean[]{false, true}) {
                    for (boolean filled : new boolean[]{false, true}) {
                        for (boolean opaque : new boolean[]{true, false}) {
                            var state = block.defaultBlockState()
                                    .setValue(MaterialTemplateBlock.FACING, facing)
                                    .setValue(MaterialTemplateBlock.FLIPPED, flipped)
                                    .setValue(MaterialTemplateBlock.SOLID, opaque)
                                    .setValue(MaterialTemplateBlock.PROPAGATES_SKYLIGHT, !opaque)
                                    .setValue(RoofTemplateBlock.FILLED, filled)
                                    .setValue(SmartRoofTemplateBlock.ROOF_SHAPE, StairsShape.STRAIGHT);
                            String context = shape + " facing=" + facing + " flipped=" + flipped
                                    + " filled=" + filled + " opaque=" + opaque;
                            blockEntityReads[0] = 0;
                            helper.assertTrue(state.getLightBlock(lightingWorld, pos) == 0,
                                    "Partial roof blocked sky light: " + context);
                            helper.assertTrue(state.propagatesSkylightDown(lightingWorld, pos),
                                    "Partial roof lost its sky aperture: " + context);
                            helper.assertTrue(state.getOcclusionShape(lightingWorld, pos).isEmpty(),
                                    "Partial roof acquired a full-cell light occluder: " + context);
                            helper.assertTrue(blockEntityReads[0] == 0,
                                    "Roof lighting required block-entity data: " + context);
                        }
                    }
                }
            }
        }
        helper.succeed();
    }
}
