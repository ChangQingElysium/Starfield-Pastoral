package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.GeoFestivalDecorBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.KegBlock;
import com.stardew.craft.block.utility.MapUtilityStaticBlock;
import com.stardew.craft.block.utility.UtilityMachineRenderState;
import com.stardew.craft.blockentity.AnvilBlockEntity;
import com.stardew.craft.blockentity.GardenPotBlockEntity;
import com.stardew.craft.blockentity.KegBlockEntity;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.projectile.SlingshotProjectile;
import com.stardew.craft.item.ModItems;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.SharedConstants;
import net.minecraft.client.Camera;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Actual registered production BEs and Minecraft dispatcher; lighting world/GPU upload are test doubles. */
class ProductionMachineRenderTest {
    @BeforeAll static void registerFixtures() throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // Unit tests need only these production registrations, not an entire client/mod startup.
        // Use the exact maintained registration suppliers and identities; never replace loaded entries.
        registerIfMissing(BuiltInRegistries.BLOCK, ModBlocks.BLOCKS, ModBlocks.KEG);
        registerIfMissing(BuiltInRegistries.BLOCK, ModBlocks.BLOCKS, ModBlocks.ANVIL_MASTERY);
        registerIfMissing(BuiltInRegistries.BLOCK, ModBlocks.BLOCKS, ModBlocks.GARDEN_POT);
        registerIfMissing(BuiltInRegistries.BLOCK, ModBlocks.BLOCKS, ModBlocks.SEED_MAKER);
        registerIfMissing(BuiltInRegistries.BLOCK, ModBlocks.BLOCKS, ModBlocks.PRESERVES_JAR);
        registerIfMissing(BuiltInRegistries.BLOCK, ModBlocks.BLOCKS, ModBlocks.SQUID_FEST_PROMO_POSTER);
        registerIfMissing(BuiltInRegistries.BLOCK, ModBlocks.BLOCKS, ModBlocks.SQUID_FEST_REQUIREMENT_POSTER);
        registerIfMissing(BuiltInRegistries.ENTITY_TYPE, ModEntities.ENTITY_TYPES, ModEntities.SLINGSHOT_PROJECTILE);
        registerIfMissing(BuiltInRegistries.ITEM, ModItems.ITEMS, ModItems.POLKA_DOT_SHORTS);
        registerIfMissing(BuiltInRegistries.BLOCK_ENTITY_TYPE, ModBlockEntities.BLOCK_ENTITIES, ModBlockEntities.KEG);
        registerIfMissing(BuiltInRegistries.BLOCK_ENTITY_TYPE, ModBlockEntities.BLOCK_ENTITIES, ModBlockEntities.ANVIL);
        registerIfMissing(BuiltInRegistries.BLOCK_ENTITY_TYPE, ModBlockEntities.BLOCK_ENTITIES, ModBlockEntities.GARDEN_POT);
    }

    @Test void mapOnlyFestivalDecorCanEmitHitAndBreakParticles() throws Exception {
        var world = allocate(CountingLevel.class);
        world.particles = new ArrayList<>();
        var hit = new BlockHitResult(Vec3.atCenterOf(BlockPos.ZERO), Direction.SOUTH, BlockPos.ZERO, false);
        for (var block : List.of(ModBlocks.SQUID_FEST_PROMO_POSTER.get(), ModBlocks.SQUID_FEST_REQUIREMENT_POSTER.get())) {
            assertTrue(new ItemStack(block).isEmpty(), "Map-only fixture unexpectedly has a block item");
            List<IClientBlockExtensions> extensions = new ArrayList<>();
            ((GeoFestivalDecorBlock) block).initializeClient(extensions::add);
            var effects = extensions.getFirst();
            var main = block.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.WEST);
            var extension = main.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
            assertTrue(effects.addHitEffects(extension, world, hit, null));
            assertEquals(4, world.particles.size());
            for (var option : world.particles) assertSame(main, assertInstanceOf(BlockParticleOption.class, option).getState());
            world.particles.clear();

            assertTrue(effects.addDestroyEffects(main, world, BlockPos.ZERO, null));
            assertFalse(world.particles.isEmpty());
            for (var option : world.particles) assertSame(main, assertInstanceOf(BlockParticleOption.class, option).getState());
            world.particles.clear();
        }
    }

    @Test void slingshotImpactCanArriveWithoutAnAmmoStack() throws Exception {
        var world = allocate(CountingLevel.class);
        world.particles = new ArrayList<>();
        var shot = new SlingshotProjectile(ModEntities.SLINGSHOT_PROJECTILE.get(), world);
        shot.handleEntityEvent((byte) 3);
        assertTrue(world.particles.isEmpty());

        shot.setItem(new ItemStack(Items.FLINT));
        shot.handleEntityEvent((byte) 3);
        assertEquals(6, world.particles.size());
        for (var option : world.particles) assertTrue(assertInstanceOf(ItemParticleOption.class, option).getItem().is(Items.FLINT));
    }

    @Test void pantsLayerDrawsOnlyEquippedPantsAfterAppearanceSync() throws Exception {
        var player = allocate(VisiblePlayer.class);
        player.setUUID(UUID.randomUUID());
        var model = new PlayerModel<AbstractClientPlayer>(
                PlayerModel.createMesh(CubeDeformation.NONE, false).getRoot().bake(64, 64), false);
        var layer = new SewnPantsLayer(new RenderLayerParent<>() {
            @Override public PlayerModel<AbstractClientPlayer> getModel() { return model; }
            @Override public ResourceLocation getTextureLocation(AbstractClientPlayer entity) {
                return ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");
            }
        });
        var vertices = new CountingVertices();
        var poses = new PoseStack();
        MultiBufferSource buffers = type -> vertices;

        ClientPlayerDataCache.setCosmeticAppearance(player.getUUID(), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
        layer.render(poses, buffers, 0, player, 0, 0, 0, 0, 0, 0);
        assertEquals(0, vertices.count, "Joining with an empty pants slot must leave the player's skin visible");

        ClientPlayerDataCache.setCosmeticAppearance(player.getUUID(), ItemStack.EMPTY, ItemStack.EMPTY,
                new ItemStack(ModItems.POLKA_DOT_SHORTS.get()));
        layer.render(poses, buffers, 0, player, 0, 0, 0, 0, 0, 0);
        assertTrue(vertices.count > 0, "Equipped polka-dot shorts should draw normally");

        vertices.count = 0;
        ClientPlayerDataCache.setCosmeticAppearance(player.getUUID(), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
        layer.render(poses, buffers, 0, player, 0, 0, 0, 0, 0, 0);
        assertEquals(0, vertices.count, "Unequipping shorts must remove the whole layer");
    }

    @Test void modelBakeOnlyMovesUpperFacesIntoAStateThatRendersModels() {
        var seedMaker = (MapDecorStaticBlock) ModBlocks.SEED_MAKER.get();
        var jar = (MapDecorStaticBlock) ModBlocks.PRESERVES_JAR.get();
        var registry = (MappedRegistry<Block>) BuiltInRegistries.BLOCK;
        MapDecorStaticBlock decor;
        registry.unfreeze();
        try {
            decor = Registry.register(registry, ResourceLocation.fromNamespaceAndPath("machine_rendering_test", "two_cell_decor"),
                    new MapDecorStaticBlock(Block.Properties.of().noOcclusion(), "stardewcraft:block/utility/seed_maker"));
        } finally {
            registry.freeze();
        }

        var models = new java.util.HashMap<ModelResourceLocation, BakedModel>();
        var emptyFaces = new EnumMap<Direction, List<BakedQuad>>(Direction.class);
        for (Direction side : Direction.values()) emptyFaces.put(side, List.of());
        var whole = new SimpleBakedModel(List.of(verticalFace(0, 1.5f)), emptyFaces, true, true, true,
                null, ItemTransforms.NO_TRANSFORMS, ItemOverrides.EMPTY);
        var empty = new SimpleBakedModel(List.of(), emptyFaces, true, true, true,
                null, ItemTransforms.NO_TRANSFORMS, ItemOverrides.EMPTY);
        for (var block : List.of(seedMaker, jar, decor)) {
            assertTrue(block.hasSingleUpperExtension(), block.toString());
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                var main = block.defaultBlockState().setValue(MapDecorStaticBlock.FACING, facing);
                var upper = main.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
                models.put(BlockModelShaper.stateToModelLocation(main), whole);
                models.put(BlockModelShaper.stateToModelLocation(upper), empty);
            }
        }

        TwoCellDecorModels.bake(new ModelEvent.ModifyBakingResult(models, material -> null, null));

        var random = RandomSource.create(0);
        for (var block : List.of(seedMaker, jar, decor)) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                var main = block.defaultBlockState().setValue(MapDecorStaticBlock.FACING, facing);
                var upper = main.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
                var bakedMain = models.get(BlockModelShaper.stateToModelLocation(main));
                var bakedUpper = models.get(BlockModelShaper.stateToModelLocation(upper));
                if (block == decor) {
                    assertEquals(RenderShape.MODEL, upper.getRenderShape());
                    assertNotSame(whole, bakedMain);
                    assertFalse(bakedUpper.getQuads(upper, null, random).isEmpty());
                } else {
                    assertEquals(RenderShape.MODEL, main.getRenderShape());
                    assertEquals(RenderShape.INVISIBLE, upper.getRenderShape());
                    assertSame(whole, bakedMain, "Both halves must stay with the rendered machine state: " + main);
                    assertSame(empty, bakedUpper);
                }
            }
        }
    }

    private static BakedQuad verticalFace(float bottom, float top) {
        int[] vertices = new int[32];
        for (int vertex = 0; vertex < 4; vertex++) {
            int index = vertex * 8;
            vertices[index] = Float.floatToRawIntBits(vertex == 0 || vertex == 3 ? .25f : .75f);
            vertices[index + 1] = Float.floatToRawIntBits(vertex < 2 ? top : bottom);
            vertices[index + 2] = Float.floatToRawIntBits(.25f);
            vertices[index + 3] = -1;
        }
        return new BakedQuad(vertices, -1, Direction.NORTH, null, true);
    }

    @Test void twentyAndOneThousandEmptyKegsSkipActualDispatcherLightAndRenderCallbacks() throws Exception {
        for (int size : new int[]{20, 1000}) {
            CountingLevel world = allocate(CountingLevel.class);
            CountingKegRenderer current = new CountingKegRenderer();
            BlockEntityRenderDispatcher dispatcher = dispatcher(current);
            List<KegBlockEntity> machines = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                KegBlockEntity be = new KegBlockEntity(new BlockPos(i % 32 - 16, 0, i / 32 - 16),
                        ModBlocks.KEG.get().defaultBlockState());
                be.setLevel(world);
                assertSame(ModBlockEntities.KEG.get(), be.getType());
                assertFalse(be.hasInput());
                assertFalse(be.isReady());
                assertEquals(RenderShape.MODEL, be.getBlockState().getRenderShape());
                machines.add(be);
            }
            // Same actual dispatcher with the old default renderer gate demonstrates the removed work.
            field(BlockEntityRenderDispatcher.class, "renderers").set(dispatcher,
                    Map.of(ModBlockEntities.KEG.get(), legacyGate(current)));
            for (var be : machines) dispatcher.render(be, 0, new PoseStack(), type -> null);
            assertEquals(size * 2, world.lightReads);
            assertEquals(size, current.callbacks);
            assertEquals(0, current.bodies);
            assertEquals(0, current.bubbles);
            world.reset();
            current.reset();
            field(BlockEntityRenderDispatcher.class, "renderers").set(dispatcher, Map.of(ModBlockEntities.KEG.get(), current));
            for (var be : machines) dispatcher.render(be, 0, new PoseStack(), type -> null);
            assertEquals(0, world.stateReads);
            assertEquals(0, world.lightReads, "No packedLight lookup may run for an empty static machine");
            assertEquals(0, current.callbacks, "Idle chunk-mesh bodies must not enter the BER callback");
            assertEquals(0, current.bodies);
            assertEquals(0, current.bubbles);
            System.out.printf("EMPTY-KEG %d real BEs: native dispatcher light reads %d -> 0; render callbacks %d -> 0%n",
                    size, size * 2, size);
        }
    }

    @Test void actualSavedWorkingAndReadyKegStatesStillDispatchAndRespectDistance() throws Exception {
        CountingLevel world = allocate(CountingLevel.class);
        CountingKegRenderer renderer = new CountingKegRenderer();
        BlockEntityRenderDispatcher dispatcher = dispatcher(renderer);
        KegBlockEntity be = new KegBlockEntity(BlockPos.ZERO, ModBlocks.KEG.get().defaultBlockState());
        be.setLevel(world);
        load(be, false, true);
        be.setBlockState(be.getBlockState().setValue(KegBlock.WORKING, true));
        assertTrue(be.isWorking());
        assertFalse(be.isReady());
        dispatcher.render(be, 0, new PoseStack(), type -> null);
        assertEquals(1, renderer.callbacks);
        assertEquals(1, renderer.bodies);
        assertEquals(0, renderer.bubbles);
        assertEquals(2, world.lightReads);

        renderer.reset(); world.reset();
        load(be, true, true);
        be.setBlockState(be.getBlockState().setValue(KegBlock.WORKING, false));
        assertFalse(be.isWorking());
        assertTrue(be.isReady());
        assertFalse(be.getProduct().isEmpty());
        assertEquals(RenderShape.MODEL, be.getBlockState().getRenderShape());
        dispatcher.render(be, 0, new PoseStack(), type -> null);
        assertEquals(1, renderer.callbacks);
        assertEquals(0, renderer.bodies, "Ready body stays in the chunk mesh");
        assertEquals(1, renderer.bubbles);
        assertEquals(2, world.lightReads);
        assertFalse(renderer.shouldRender(be, new Vec3(100, 0, 0)));

        renderer.reset(); world.reset();
        load(be, false, false);
        dispatcher.render(be, 0, new PoseStack(), type -> null);
        assertEquals(0, renderer.callbacks, "Collecting the output must restore the idle gate");
        assertEquals(0, world.lightReads);
        // A resource-pack/addon dynamic body retains its renderer even before its BE work flag is synced.
        be.setBlockState(be.getBlockState().setValue(KegBlock.WORKING, true));
        assertTrue(renderer.shouldRender(be, Vec3.ZERO));
        assertFalse(renderer.shouldRender(be, new Vec3(100, 0, 0)));
    }

    @Test void idleAlwaysDynamicBodiesAndUnknownAddonBodiesArePreserved() {
        var anvil = new AnvilBlockEntity(BlockPos.ZERO, ModBlocks.ANVIL_MASTERY.get().defaultBlockState());
        var anvilRenderer = new AnvilBlockEntityRenderer(null);
        assertFalse(anvil.isReady());
        assertEquals(RenderShape.ENTITYBLOCK_ANIMATED, anvil.getBlockState().getRenderShape());
        assertTrue(anvilRenderer.shouldRender(anvil, Vec3.ZERO), "Idle anvil has no chunk-mesh body");
        assertFalse(anvilRenderer.shouldRenderOffScreen(anvil));
        var pot = new GardenPotBlockEntity(BlockPos.ZERO, ModBlocks.GARDEN_POT.get().defaultBlockState());
        var potRenderer = new GardenPotBlockEntityRenderer(null);
        assertTrue(potRenderer.shouldRender(pot, Vec3.ZERO));
        assertFalse(potRenderer.shouldRenderOffScreen(pot));
        assertTrue(contains(potRenderer.getRenderBoundingBox(pot), pot.getRenderBoundingBox()),
                "Frustum bounds must retain every existing potted-crop bound");
        var addon = new ChestBlockEntity(BlockPos.ZERO, Blocks.CHEST.defaultBlockState());
        ProductionMachineBlockEntityRenderer<ChestBlockEntity> addonRenderer = new ProductionMachineBlockEntityRenderer<>() {
            @Override public boolean isReadyForBubble(ChestBlockEntity be) { return false; }
            @Override public void render(ChestBlockEntity be, float tick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {}
        };
        assertTrue(addonRenderer.shouldRender(addon, Vec3.ZERO), "Dynamic models do not require a Stardew work/ready contract");
    }

    @Test void machineSpecificBoundsAndBillboardCornersSurviveAllFacingsAndCameraPitch() {
        KegBlockEntityRenderer kegRenderer = new KegBlockEntityRenderer(null);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockState state = ModBlocks.KEG.get().defaultBlockState().setValue(MapUtilityStaticBlock.FACING, facing);
            var keg = new KegBlockEntity(BlockPos.ZERO, state);
            assertEquals(new AABB(BlockPos.ZERO).inflate(2, 2, 2), kegRenderer.getRenderBoundingBox(keg),
                    "Existing specific keg bounds must be preserved");
        }
        var pot = new GardenPotBlockEntity(BlockPos.ZERO, ModBlocks.GARDEN_POT.get().defaultBlockState());
        AABB bounds = new GardenPotBlockEntityRenderer(null).getRenderBoundingBox(pot);
        for (int yaw = 0; yaw < 360; yaw += 15) for (int pitch = -90; pitch <= 90; pitch += 15) {
            var rotation = new Quaternionf().rotationYXZ((float)Math.toRadians(yaw), (float)Math.toRadians(pitch), 0);
            for (float x : new float[]{-20F / 64, 20F / 64}) for (float y : new float[]{0, 24F / 32}) {
                Vector3f corner = rotation.transform(new Vector3f(x, y, .002F));
                assertTrue(bounds.contains(corner.x + .5, corner.y + 1, corner.z + .5),
                        "Bubble corner clipped at yaw=" + yaw + " pitch=" + pitch);
            }
        }
    }

    private static void load(KegBlockEntity be, boolean ready, boolean contents) {
        var lookup = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var tag = new CompoundTag();
        if (contents) {
            tag.put("input", new ItemStack(Items.APPLE).save(lookup));
            tag.put("product", new ItemStack(Items.GOLD_INGOT).save(lookup));
        }
        tag.putLong("readyAtAbsMinute", contents ? 100 : -1);
        tag.putBoolean("ready", ready);
        tag.putInt("stardewcraftMachineClock", 1600);
        be.loadCustomOnly(tag, lookup);
    }

    private static BlockEntityRenderDispatcher dispatcher(CountingKegRenderer renderer) throws Exception {
        var dispatcher = new BlockEntityRenderDispatcher(null, null, () -> null, () -> null, () -> null);
        dispatcher.camera = new Camera();
        field(BlockEntityRenderDispatcher.class, "renderers").set(dispatcher, Map.of(ModBlockEntities.KEG.get(), renderer));
        return dispatcher;
    }

    private static BlockEntityRenderer<KegBlockEntity> legacyGate(CountingKegRenderer target) {
        return new BlockEntityRenderer<>() {
            @Override public void render(KegBlockEntity be, float tick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
                target.render(be, tick, pose, buffer, light, overlay);
            }
        };
    }

    private static final class CountingKegRenderer extends KegBlockEntityRenderer {
        int callbacks, bodies, bubbles;
        CountingKegRenderer() { super(null); }
        @Override public void render(KegBlockEntity be, float tick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
            callbacks++;
            assertEquals(15728880, light, "Packed light must still come from the native dispatcher");
            if (UtilityMachineRenderState.rendersDynamicBody(be.getBlockState())) bodies++;
            if (be.isReady() && !be.getProduct().isEmpty()) bubbles++;
        }
        void reset() { callbacks = bodies = bubbles = 0; }
    }

    private static final class VisiblePlayer extends AbstractClientPlayer {
        private VisiblePlayer() { super(null, null); }
        @Override public boolean isInvisible() { return false; }
    }

    private static final class CountingVertices implements VertexConsumer {
        int count;
        @Override public VertexConsumer addVertex(float x, float y, float z) { count++; return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }

    private static final class CountingLevel extends ClientLevel {
        int stateReads, lightReads;
        List<ParticleOptions> particles;
        // Never called: allocateInstance provides only the two world queries the native light sampler uses.
        private CountingLevel() { super(null, null, null, null, 0, 0, null, null, false, 0); }
        @Override public BlockState getBlockState(BlockPos pos) { stateReads++; return Blocks.AIR.defaultBlockState(); }
        @Override public int getBrightness(LightLayer layer, BlockPos pos) { lightReads++; return 15; }
        @Override public void addParticle(ParticleOptions type, double x, double y, double z, double vx, double vy, double vz) {
            particles.add(type);
        }
        void reset() { stateReads = lightReads = 0; }
    }

    private static boolean contains(AABB outer, AABB inner) {
        return outer.minX <= inner.minX && outer.minY <= inner.minY && outer.minZ <= inner.minZ
                && outer.maxX >= inner.maxX && outer.maxY >= inner.maxY && outer.maxZ >= inner.maxZ;
    }

    @SuppressWarnings("unchecked")
    private static <T> void registerIfMissing(Registry<T> registry, DeferredRegister<T> registrations,
                                              DeferredHolder<T, ? extends T> entry) throws Exception {
        if (registry.containsKey(entry.getId())) return;
        var suppliers = (Map<DeferredHolder<T, ? extends T>, Supplier<? extends T>>)field(DeferredRegister.class, "entries").get(registrations);
        var mutable = (MappedRegistry<T>)registry;
        mutable.unfreeze();
        try {
            T value = Registry.register(registry, entry.getId(), suppliers.get(entry).get());
            if (value instanceof Block block) block.getStateDefinition().getPossibleStates().forEach(BlockState::initCache);
        } finally { mutable.freeze(); }
    }

    private static Field field(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static <T> T allocate(Class<T> type) throws Exception {
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        return type.cast(unsafe.getMethod("allocateInstance", Class.class).invoke(field(unsafe, "theUnsafe").get(null), type));
    }
}
