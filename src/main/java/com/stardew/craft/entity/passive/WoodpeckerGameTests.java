package com.stardew.craft.entity.passive;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.farm.FarmChoreTiles;
import com.stardew.craft.tree.prefab.PrefabTreeInstance;
import io.netty.buffer.Unpooled;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_wildlife")
@PrefixGameTestTemplate(false)
public final class WoodpeckerGameTests {
    @GameTest(template = "empty")
    public static void daylightAndNonTreeFeatures(GameTestHelper test) {
        for (int season = 0; season < 4; season++) {
            int end = new int[]{1080, 1080, 1020, 900}[season];
            test.assertTrue(WoodpeckerHabitat.daylight(season, end - 1)
                    && !WoodpeckerHabitat.daylight(season, end), "Daylight boundary in season " + season);
        }
        var level = test.getLevel();
        var tile = test.absolutePos(new BlockPos(2, 1, 2));
        var chunk = level.getChunkAt(tile);
        level.setBlockAndUpdate(tile, Blocks.FARMLAND.defaultBlockState());
        test.assertTrue(FarmChoreTiles.countLoadedTerrain(chunk, tile::equals) == 1, "Tilled tile missing from draw");
        level.setBlockAndUpdate(tile, Blocks.GRASS_BLOCK.defaultBlockState());
        test.assertTrue(FarmChoreTiles.countLoadedTerrain(chunk, tile::equals) == 0, "Ordinary ground inflated pool");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void trunkAndTwoObservers(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(4, 1, 4));
        var log = root.above(2);
        level.setBlockAndUpdate(log, ModBlocks.OAK_LOG.get().defaultBlockState());
        var tree = new PrefabTreeInstance(root, "oak", 1, Set.of(root, log), false);
        var grip = WoodpeckerHabitat.bark(level, tree, 0);
        test.assertTrue(grip != null, "No support on open oak");
        var bird = ModEntities.WOODPECKER.get().create(level);
        bird.attach(root, grip);
        bird.leaveTree(null);
        for (int i = 0; i < 2; i++) {
            var observer = ModEntities.WOODPECKER.get().create(level);
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
            try {
                var update = new ClientboundSetEntityDataPacket(bird.getId(), bird.getEntityData().getNonDefaultValues());
                ClientboundSetEntityDataPacket.STREAM_CODEC.encode(buf, update);
                observer.getEntityData().assignValues(ClientboundSetEntityDataPacket.STREAM_CODEC.decode(buf).packedItems());
                test.assertTrue(observer.modelAnimation(false, .5F).equals(bird.modelAnimation(false, .5F)),
                        "New observer missed departure pose or phase");
            } finally {
                buf.release();
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            level.setBlockAndUpdate(log.relative(side), Blocks.STONE.defaultBlockState());
        }
        test.assertTrue(WoodpeckerHabitat.bark(level, tree, 0) == null, "Clung inside a blocked tree");
        test.succeed();
    }
}
