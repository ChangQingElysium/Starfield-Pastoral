package com.stardew.craft.resources;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Validates the real vanilla parser and production collision loader without a client. */
class StartupModelResourcesTest {
    @BeforeAll static void bootstrapForgeRegistries() throws Exception {
        // Plain JUnit omits ModLauncher's Event transformation. Supply the normal
        // inherited lists needed by Forge's bootstrap network registration.
        var helper = net.minecraftforge.eventbus.api.EventListenerHelper.class
                .getDeclaredMethod("getListenerListInternal", Class.class, boolean.class);
        helper.setAccessible(true);
        prepareListeners(net.minecraftforge.network.NetworkEvent.class, helper);
        for (var type : net.minecraftforge.network.NetworkEvent.class.getDeclaredClasses()) {
            if (net.minecraftforge.eventbus.api.Event.class.isAssignableFrom(type)) prepareListeners(type, helper);
        }
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    private static void prepareListeners(Class<?> type, java.lang.reflect.Method helper) throws Exception {
        if (type != net.minecraftforge.eventbus.api.Event.class) prepareListeners(type.getSuperclass(), helper);
        helper.invoke(null, type, true);
    }

    private static String model(String name) throws Exception {
        try (var stream = StartupModelResourcesTest.class.getResourceAsStream("/assets/stardewcraft/models/" + name + ".json")) {
            assertNotNull(stream, name);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test void reproducesTheEmptyFacesParserFailure() {
        String invalid = "{\"elements\":[{\"from\":[1,0,1],\"to\":[15,18.5,15],\"faces\":{}}]}";
        assertThrows(JsonParseException.class, () -> BlockModel.fromStream(new StringReader(invalid)));
    }

    @Test void collisionOnlyChestsParseWithoutVisibleGeometryAndKeepTheirFullBounds() throws Exception {
        var bounds = Map.of(
                "wooden_chest", new AABB(1, 0, 1, 15, 18.5, 15),
                "stone_chest", new AABB(1, 0, 1, 15, 16.5, 15),
                "big_chest", new AABB(0, 0, 0, 16, 21.5, 16),
                "big_stone_chest", new AABB(0, 0, 0, 16, 20.5, 16),
                "junimo_chest", new AABB(1, 0, 1, 15, 21, 15));
        for (var entry : bounds.entrySet()) {
            String name = "block/utility/" + entry.getKey() + "_collision";
            var parsed = BlockModel.fromStream(new StringReader(model(name)));
            assertTrue(parsed.getElements().isEmpty(), "Collision helper must not add rendered faces: " + name);
            var actual = ModelVoxelShapeCache.requiredShape("stardewcraft:" + name).bounds();
            var b = entry.getValue();
            assertEquals(new AABB(b.minX / 16, b.minY / 16, b.minZ / 16,
                    b.maxX / 16, b.maxY / 16, b.maxZ / 16), actual, name);
        }
    }

    @Test void correctedParentsResolveToTheRealVanillaBlockTemplate() throws Exception {
        for (String name : List.of("decor/common/joja_supermarket_crate", "decor/common/joja_supermarket_crate_top",
                "decor/common/joja_supermarket_crate_double", "decor/common/shopping_basket",
                "block/decor/extensions/shopping_basket_extension_empty", "block/utility/template_workbench",
                "block/utility/stone_workbench", "block/utility/wood_workbench")) {
            String json = model(name);
            assertEquals("minecraft:block/block", JsonParser.parseString(json).getAsJsonObject().get("parent").getAsString(), name);
            assertDoesNotThrow(() -> BlockModel.fromStream(new StringReader(json)), name);
        }
        try (var stream = getClass().getClassLoader().getResourceAsStream("assets/minecraft/models/block/block.json")) {
            assertNotNull(stream, "The chosen parent must exist in Minecraft's resources");
            assertDoesNotThrow(() -> BlockModel.fromStream(new InputStreamReader(stream, StandardCharsets.UTF_8)));
        }
    }
}
