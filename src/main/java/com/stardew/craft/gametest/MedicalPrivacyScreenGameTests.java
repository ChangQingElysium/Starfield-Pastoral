package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MedicalPrivacyScreenBlock;
import com.stardew.craft.item.MedicalPrivacyScreenItem;
import com.stardew.craft.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_medical_screen")
@PrefixGameTestTemplate(false)
public final class MedicalPrivacyScreenGameTests {
    private static boolean place(GameTestHelper h, BlockPos at, boolean desert) {
        var level = h.getLevel();
        var player = PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);
        player.setPos(at.getX() + 3, at.getY(), at.getZ() + 3);
        level.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, MedicalPrivacyScreenItem.stack(ModItems.MEDICAL_PRIVACY_SCREEN.get(), desert));
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(at), Direction.UP, at.below(), false);
        return player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction();
    }

    @GameTest(templateNamespace = "stardewcraft_medical_screen", template = "screen")
    public static void mixedClothsConnectOnBothHalvesAndRetainColour(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 3));
        h.assertTrue(place(h, p, false), "Standalone clinic screen could not be placed");
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            var next = p.relative(direction);
            h.assertTrue(place(h, next, true), "Neighbour could not be placed: " + direction);
            for (int y = 0; y < 2; y++) {
                var center = level.getBlockState(p.above(y));
                var end = level.getBlockState(next.above(y));
                h.assertTrue(center.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction)) &&
                        end.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction.getOpposite())), "One-sided connection");
                h.assertTrue(!center.getValue(MedicalPrivacyScreenBlock.DESERT) && end.getValue(MedicalPrivacyScreenBlock.DESERT), "Lost colour");
                h.assertTrue(end.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == (y==0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER), "Wrong half");
            }
        }
        var upper = level.getBlockState(p.east().above());
        var drops = Block.getDrops(upper, level, p.east().above(), null);
        h.assertTrue(drops.size()==1 && MedicalPrivacyScreenItem.desert(com.stardew.craft.port.PortJava.getFirst(drops)), "Wrong upper-half loot");
        level.destroyBlock(p.east().above(), false);
        h.assertTrue(level.isEmptyBlock(p.east()) && !level.getBlockState(p).getValue(BlockStateProperties.EAST)
                && !level.getBlockState(p.above()).getValue(BlockStateProperties.EAST), "Dangling foot or connection");
        level.destroyBlock(p.below(),false);
        h.assertTrue(!level.getBlockState(p.above()).is(ModBlocks.MEDICAL_PRIVACY_SCREEN.get()), "Left a floating cloth");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_medical_screen", template = "screen")
    public static void blockedHeadAndFloodedColumn(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(p.above(), Blocks.STONE.defaultBlockState());
        h.assertTrue(!place(h, p, false) && level.isEmptyBlock(p), "Placed half a screen under obstruction");
        level.setBlockAndUpdate(p.above(), Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(p, Blocks.WATER.defaultBlockState());
        h.assertTrue(place(h,p,true), "Flooded placement failed");
        h.assertTrue(level.getBlockState(p).getValue(BlockStateProperties.WATERLOGGED)
                && level.getBlockState(p.above()).getValue(BlockStateProperties.WATERLOGGED), "Lost water at placement");
        level.destroyBlock(p,false);
        h.assertTrue(level.getFluidState(p).is(FluidTags.WATER) && level.getFluidState(p.above()).is(FluidTags.WATER), "Lost water at removal");
        h.succeed();
    }
}
