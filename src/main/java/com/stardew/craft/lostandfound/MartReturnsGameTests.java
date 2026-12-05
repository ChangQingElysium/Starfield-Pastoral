package com.stardew.craft.lostandfound;

import com.stardew.craft.port.PortItemData;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.communitycenter.state.FarmTownHistory;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("stardewcraft_joja_membership")
@PrefixGameTestTemplate(false)
public final class MartReturnsGameTests {
    private static void place(ServerPlayer player, BlockPos pos, Block block) {
        var level = player.serverLevel();
        var before = BlockSnapshot.create(level.dimension(), level, pos);
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        MinecraftForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(before, level.getBlockState(pos.below()), player));
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void publicStoreReturnsOnlyAttributedProperty(GameTestHelper h) {
        var level = java.util.Objects.requireNonNull(h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY));
        var registry = FarmInstanceRegistry.get(level.getServer());
        UUID home = UUID.randomUUID(), other = UUID.randomUUID(), successor = UUID.randomUUID();
        var buyer = FakePlayerFactory.get(level, new GameProfile(home, "MartBuyer"));
        var guest = FakePlayerFactory.get(level, new GameProfile(other, "MartGuest"));
        var data = LostAndFoundData.get(level);
        var rule = level.getGameRules().getRule(com.stardew.craft.core.ModGameRules.RULE_STARDEW_ALLOW_PUBLIC_BUILDING);
        boolean original = rule.get();
        var a = new BlockPos(106,45,-24);
        var b = a.east();
        var c = b.east();
        var d = c.east();
        var e = d.east();
        var left = a.south();
        var right = left.east();
        var positions = java.util.List.of(a,b,c,d,e,left,right);
        for (var pos : positions) h.assertTrue(level.isEmptyBlock(pos), "Occupied test spot " + pos);
        registry.createFarm(home, "MartBuyer", "Home", FarmType.STANDARD);
        registry.createFarm(other, "MartGuest", "Other", FarmType.STANDARD);
        try {
            rule.set(true, level.getServer());
            place(buyer, a, ModBlocks.WOODEN_CHEST.get());
            var gift = new ItemStack(Items.EMERALD, 43);
            PortItemData.set(gift, DataComponents.CUSTOM_NAME, Component.literal("Mart test"));
            ((Container)level.getBlockEntity(a)).setItem(0, gift.copy());
            place(guest, b, Blocks.BARREL);
            place(buyer, c, Blocks.CHEST);
            MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(guest, InteractionHand.MAIN_HAND, c,
                    new BlockHitResult(c.getCenter(), net.minecraft.core.Direction.UP, c, false)));
            place(buyer, d, Blocks.OAK_PLANKS);
            level.removeBlock(d, false);
            level.setBlockAndUpdate(d, Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(e, Blocks.CHEST.defaultBlockState());
            place(buyer, left, Blocks.CHEST);
            place(guest, right, Blocks.CHEST);
            level.setBlock(left, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.LEFT), 2);
            level.setBlock(right, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.RIGHT), 2);
            var saved = data.save(new CompoundTag());
            var restored = new java.util.HashMap<BlockPos, MartReturns.Placement>();
            MartReturns.load(restored, saved.getList("MartPlacements", 10));
            h.assertTrue(restored.containsKey(a) && restored.containsKey(b) && restored.get(c).shared()
                    && !restored.containsKey(d) && !restored.containsKey(e), "Placement history or replacement mismatch");
            MartReturns.onNewDay(level);
            h.assertTrue(!level.isEmptyBlock(a), "Collected before closure");
            FarmTownHistory.record(CommunityCenterSavedData.get(level), home, FarmTownHistory.REOPENED,
                    StardewTimeManager.get().getAbsoluteDay());
            MartReturns.onNewDay(level);
            MartReturns.onNewDay(level);
            h.assertTrue(level.isEmptyBlock(a) && !level.isEmptyBlock(b) && !level.isEmptyBlock(c)
                    && !level.isEmptyBlock(d) && !level.isEmptyBlock(e), "Wrong store objects moved");
            h.assertTrue(level.getBlockState(left).is(Blocks.CHEST) && level.getBlockState(right).is(Blocks.CHEST),
                    "Separated a double chest belonging to two farms");
            var items = data.returnsIfPresent(home).items();
            h.assertTrue(items.stream().filter(r -> ItemStack.isSameItemSameTags(gift, r.stack()))
                    .mapToInt(r -> r.stack().getCount()).sum() == 43, "Lost or duplicated named contents");
            h.assertTrue(items.stream().filter(r -> r.stack().is(ModBlocks.WOODEN_CHEST.get().asItem())).count() == 1,
                    "Chest missing or duplicated");
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(a).inflate(1)).isEmpty(), "Items also dropped on the floor");
            var source = level.getServer().createCommandSourceStack();
            h.assertTrue(MartReturns.recoverLegacy(source, buyer, b) == 0
                    && MartReturns.recoverLegacy(source, buyer, e) == 1
                    && MartReturns.recoverLegacy(source, buyer, e) == 0, "Legacy recovery not isolated or repeatable");
            String oldMenu = LostAndFoundService.SHOP_ID_PREFIX + home + ":" + data.returnsIfPresent(home).revision();
            h.assertTrue(registry.transferFarm(home, successor, "Successor"), "Transfer failed");
            h.assertTrue(data.returnsIfPresent(home) == null && data.returnsIfPresent(successor).items().size() == items.size(),
                    "Unclaimed returns did not follow farm");
            var heir = FakePlayerFactory.get(level, new GameProfile(successor, "MartHeir"));
            var returns = data.returnsIfPresent(successor);
            int slot = 0;
            while (!returns.items().get(slot).stack().is(Items.EMERALD)) slot++;
            int count = returns.items().get(slot).stack().getCount();
            String menu = LostAndFoundService.SHOP_ID_PREFIX + successor + ":" + returns.revision();
            LostAndFoundService.claim(heir, oldMenu, slot, "minecraft:emerald");
            LostAndFoundService.claim(guest, menu, slot, "minecraft:emerald");
            h.assertTrue(heir.getInventory().isEmpty() && guest.getInventory().isEmpty(), "Stale or foreign menu claimed items");
            LostAndFoundService.claim(heir, menu, slot, "minecraft:emerald");
            LostAndFoundService.claim(heir, menu, slot, "minecraft:emerald");
            h.assertTrue(heir.getInventory().countItem(Items.EMERALD) == count
                    && heir.getInventory().contains(gift), "Claim lost components or replayed");
        } finally {
            for (var pos : positions) level.removeBlock(pos, false);
            rule.set(original, level.getServer());
            data.removeFarm(home);
            data.removeFarm(successor);
            registry.deleteFarm(registry.getFarm(successor) == null ? home : successor);
            registry.deleteFarm(other);
        }
        h.succeed();
    }
}
