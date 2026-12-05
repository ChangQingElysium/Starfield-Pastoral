package com.stardew.craft.shop;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.DesertPrizeFurniture.Light;
import com.stardew.craft.block.decor.FurnitureCatalogueBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.UpholsteredChairBlock;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.ApplySofaColorPayload;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.internal.network.PortPayloadContext;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_player_furniture")
@PrefixGameTestTemplate(false)
public final class ClassicLampGameTests {
    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 600)
    public static void classicLampKeepsGlassFinish(GameTestHelper h) {
        var level = h.getLevel();
        var buyer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "GlassLampBuyer"));
        buyer.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var item = ModItems.CLASSIC_LAMP.get();
        var root = h.absolutePos(new BlockPos(4, 2, 4));
        var top = root.above();
        buyer.setPos(root.getCenter().add(0, 0, 3));
        var catalogue = root.east(2);
        level.setBlockAndUpdate(catalogue, ModBlocks.FURNITURE_CATALOGUE.get().defaultBlockState());
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(catalogue), level, buyer,
                new BlockHitResult(catalogue.getCenter(), Direction.UP, catalogue, false));
        h.assertTrue(FurnitureCatalogueBlock.take(buyer, item, 1) == 1, "Classic lamp in the catalogue");
        RobinFurnitureGameTests.buyRotatingFurniture(h, buyer, item, 1000);
        level.setBlockAndUpdate(root.below(), Blocks.OAK_PLANKS.defaultBlockState());
        var floorHit = new BlockHitResult(root.below().getCenter().add(0, .5, 0), Direction.UP, root.below(), false);
        var finish = UpholsteredChairBlock.UPHOLSTERY;
        int expected = 0;
        for (var facing : Direction.Plane.HORIZONTAL) {
            buyer.setYRot(facing.getOpposite().toYRot());
            h.assertTrue(buyer.getMainHandItem().useOn(new UseOnContext(buyer, InteractionHand.MAIN_HAND, floorHit)).consumesAction(),
                    "Place purchased lamp or recovered drop");
            if (expected == 0) {
                var registry = level.holderLookup(net.minecraft.core.registries.Registries.BLOCK);
                for (var cell : new BlockPos[]{root, top}) {
                    var legacy = level.getBlockState(cell).setValue(Light.FLAME, 1);
                    var tag = net.minecraft.nbt.NbtUtils.writeBlockState(legacy);
                    tag.getCompound("Properties").remove(finish.getName());
                    h.assertTrue(net.minecraft.nbt.NbtUtils.readBlockState(registry, tag).equals(legacy),
                            "Old saves restore green glass, the lit switch, part and facing");
                }
            }
            for (var cell : new BlockPos[]{root, top}) {
                var state = level.getBlockState(cell);
                h.assertTrue(state.is(ModBlocks.CLASSIC_LAMP.get()) && state.getValue(finish) == expected
                        && state.getValue(MapDecorStaticBlock.FACING) == facing && state.getValue(Light.FLAME) == 0,
                        "Placement preserves shade color and facing, with the manual switch off");
            }
            var target = expected == 0 ? top : root;
            var hit = new BlockHitResult(target.getCenter(), Direction.NORTH, target, false);
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(target), level, buyer, hit);
            h.assertTrue(level.getBlockState(top).getLightEmission(level, top) == 13, "Switch on from either cell");
            buyer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PAINTBRUSH.get()));
            h.assertTrue(buyer.gameMode.useItemOn(buyer, level, buyer.getMainHandItem(), InteractionHand.MAIN_HAND, hit).consumesAction(),
                    "Open the shade palette from either cell");
            var selection = new ApplySofaColorPayload(target, expected == 0 ? 2 : -1);
            ApplySofaColorPayload.handle(selection, PortPayloadContext.serverPlay(buyer.connection.connection, buyer));
            expected = selection.colorIndex() + 1;
            h.assertTrue(level.getBlockState(top).getValue(finish) == expected && level.getBlockState(root).getValue(finish) == expected
                    && level.getBlockState(top).getValue(Light.FLAME) == 1, "Recoloring a lit shade keeps the switch on");
            buyer.gameMode.destroyBlock(target);
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(2), e -> e.getItem().is(item));
            h.assertTrue(level.isEmptyBlock(root) && level.isEmptyBlock(top) && drops.size() == 1
                    && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1 && UpholsteredChairBlock.itemFinish(com.stardew.craft.port.PortJava.getFirst(drops).getItem()) == expected,
                    "Removal of either cell returns one lamp with the chosen finish");
            buyer.setItemInHand(InteractionHand.MAIN_HAND, com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy());
            com.stardew.craft.port.PortJava.getFirst(drops).discard();
        }
        h.succeed();
    }
}
