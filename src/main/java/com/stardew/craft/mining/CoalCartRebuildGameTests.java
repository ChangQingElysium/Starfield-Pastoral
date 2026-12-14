package com.stardew.craft.mining;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.minecart.CoalMinecartEntity;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_coal_cart_rebuild")
@PrefixGameTestTemplate(false)
public final class CoalCartRebuildGameTests {
    /** A cart saved with an earlier build of the floor must not load on top of the new one. */
    @GameTest(templateNamespace = "stardewcraft_ordinary_mine", template = "ring_utilities", timeoutTicks = 400)
    public static void olderBuildCartsStayOut(GameTestHelper h) {
        var level = h.getLevel();
        CoalMinecartEntity cart = null;
        int floor = 0;
        for (int candidate : new int[]{12, 18, 28, 38, 92, 108, 118}) {
            var previous = MineFloorDataManager.get(level).getFloorData(candidate);
            if (previous != null) previous.setGenerationVersion(0);
            OrdinaryMineRuntime.ensure(level, candidate);
            var layout = OrdinaryMineLayout.load(level, candidate);
            var origin = layout.origin(candidate);
            var found = level.getEntitiesOfClass(CoalMinecartEntity.class, new AABB(Vec3.atLowerCornerOf(origin),
                    Vec3.atLowerCornerOf(origin.offset(layout.size))));
            if (!found.isEmpty()) { cart = found.get(0); floor = candidate; break; }
        }
        h.assertTrue(cart != null, "No approved floor placed a coal cart");
        var data = MineFloorDataManager.get(level).getFloorData(floor);
        h.assertTrue(data.generationId().equals(cart.mineGeneration()) && !OrdinaryMineRuntime.staleCoalCart(level, cart),
                "The new build's cart was not marked as current");

        var older = ModEntities.COAL_MINECART.get().create(level);
        older.setPos(cart.position());
        older.setMineGeneration(UUID.randomUUID());
        h.assertTrue(OrdinaryMineRuntime.staleCoalCart(level, older), "A cart from an older build was kept");

        var unmarked = ModEntities.COAL_MINECART.get().create(level);
        unmarked.setPos(cart.position());
        h.assertTrue(OrdinaryMineRuntime.staleCoalCart(level, unmarked), "An unmarked cart stacked on the current one");
        unmarked.setPos(cart.position().add(0, 0, 40));
        h.assertTrue(!OrdinaryMineRuntime.staleCoalCart(level, unmarked), "A lone unmarked cart was dropped");

        data.setGenerationVersion(0);
        OrdinaryMineRuntime.ensure(level, floor);
        h.assertTrue(OrdinaryMineRuntime.staleCoalCart(level, cart), "The previous build's cart still counts as current");
        h.succeed();
    }
}
