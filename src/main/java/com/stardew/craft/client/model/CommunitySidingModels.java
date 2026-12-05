package com.stardew.craft.client.model;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/** World-aligned siding sheets repeat every four blocks horizontally and three vertically. Existing walls need no saved orientation or block entity. */
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CommunitySidingModels {
    private static final ModelProperty<Integer> CELL = new ModelProperty<>();
    private static final ModelResourceLocation OLD = sheet("old_community_center_siding");
    private static final ModelResourceLocation RESTORED = sheet("lavender_siding");
    private static final ModelResourceLocation WAREHOUSE = sheet("joja_warehouse_siding");
    private static final ModelResourceLocation MART = sheet("joja_mart_wall");

    private CommunitySidingModels() {}

    private static ModelResourceLocation sheet(String material) {
        return new ModelResourceLocation(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,
                "block/" + material + "_courses"), "standalone");
    }

    @SubscribeEvent
    public static void register(ModelEvent.RegisterAdditional event) {
        event.register(OLD);
        event.register(RESTORED);
        event.register(WAREHOUSE);
        event.register(MART);
    }

    @SubscribeEvent
    public static void bake(ModelEvent.ModifyBakingResult event) {
        wrap(event.getModels(), ModBlocks.OLD_COMMUNITY_CENTER_SIDING.get(), OLD);
        wrap(event.getModels(), ModBlocks.LAVENDER_SIDING.get(), RESTORED);
        wrap(event.getModels(), ModBlocks.JOJA_WAREHOUSE_SIDING.get(), WAREHOUSE);
        wrap(event.getModels(), ModBlocks.JOJA_MART_WALL.get(), MART);
    }

    private static void wrap(Map<ModelResourceLocation, BakedModel> models, Block block, ModelResourceLocation sheet) {
        var key = BlockModelShaper.stateToModelLocation(block.defaultBlockState());
        models.put(key, new Siding(Objects.requireNonNull(models.get(key)), Objects.requireNonNull(models.get(sheet))));
    }

    private static final class Siding extends BakedModelWrapper<BakedModel> implements IDynamicBakedModel {
        private final Map<Direction, List<List<BakedQuad>>> faces = new EnumMap<>(Direction.class);

        Siding(BakedModel base, BakedModel sheet) {
            super(base);
            for (Direction face : Direction.Plane.HORIZONTAL) {
                var quad = sheet.getQuads(null, face, RandomSource.create(0)).getFirst();
                var cells = new ArrayList<List<BakedQuad>>(12);
                for (int row = 0; row < 3; row++) {
                    for (int col = 0; col < 4; col++) cells.add(List.of(crop(quad, row, col)));
                }
                faces.put(face, List.copyOf(cells));
            }
        }

        private static BakedQuad crop(BakedQuad quad, int row, int col) {
            var sprite = quad.getSprite();
            int[] vertices = quad.getVertices().clone();
            int stride = vertices.length / 4;
            for (int v = 0; v < vertices.length; v += stride) {
                float u = Float.intBitsToFloat(vertices[v + 4]);
                float t = Float.intBitsToFloat(vertices[v + 5]);
                float x = u < (sprite.getU0() + sprite.getU1()) * .5f ? .001f : 15.999f;
                float y = t < (sprite.getV0() + sprite.getV1()) * .5f ? .001f : 15.999f;
                vertices[v + 4] = Float.floatToRawIntBits(sprite.getU((col * 16 + x) / 64f));
                vertices[v + 5] = Float.floatToRawIntBits(sprite.getV((row * 16 + y) / 64f));
            }
            return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), sprite,
                    quad.isShade(), quad.hasAmbientOcclusion());
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            int row = 2 - Math.floorMod(pos.getY(), 3);
            int cell = row * 16 + (pos.getZ() & 3) * 4 + (pos.getX() & 3);
            return originalModel.getModelData(level, pos, state, data).derive().with(CELL, cell).build();
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                        ModelData data, @Nullable RenderType renderType) {
            Integer cell = data.get(CELL);
            if (cell == null || side == null || side.getAxis().isVertical()) {
                return originalModel.getQuads(state, side, random, data, renderType);
            }
            int x = cell & 3;
            int z = (cell >> 2) & 3;
            int col = switch (side) {
                case SOUTH -> x;
                case NORTH -> 3 - x;
                case EAST -> 3 - z;
                case WEST -> z;
                default -> throw new IllegalStateException();
            };
            return faces.get(side).get(4 * (cell >> 4) + col);
        }
    }
}
