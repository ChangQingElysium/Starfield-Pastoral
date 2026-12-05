package com.stardew.craft.shop;

import com.stardew.craft.port.PortItemData;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.WoodenChestBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.inventory.FarmBackpack;
import com.stardew.craft.money.SharedMoneyService;
import com.stardew.craft.network.payload.HoldUpItemPayload;
import com.stardew.craft.network.payload.OpenDesertFestivalQuestionPayload;
import com.stardew.craft.player.PlayerDataManager;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_pierre_checkout")
@PrefixGameTestTemplate(false)
public final class PierreBackpackGameTests {
    private static final class Buyer extends FakePlayer {
        int offered = -1, receipts;
        Buyer(ServerLevel level) {
            super(level,new GameProfile(UUID.randomUUID(),"BagTester"));
            connection = new ServerGamePacketListenerImpl(level.getServer(),new Connection(PacketFlow.SERVERBOUND),
                    this) {
                @Override public void send(Packet<?> packet) {
                    if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket custom) {
                        if (custom.payload() instanceof OpenDesertFestivalQuestionPayload q) offered=q.questionIndex();
                        if (custom.payload() instanceof HoldUpItemPayload) receipts++;
                    }
                }
            };
        }
    }

    @GameTest(templateNamespace="stardewcraft_pierre_checkout",template="empty")
    public static void sealedContainerTransfers(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var player = new Buyer(level);
        var inv = player.getInventory();
        for (int i = 0; i < 9; i++) inv.setItem(i, new ItemStack(Items.BRICK, 64));
        var storage = new net.minecraft.world.SimpleContainer(27);
        storage.setItem(0, new ItemStack(Items.APPLE, 2));
        inv.setItem(9, new ItemStack(Items.APPLE, 3));
        var menu = net.minecraft.world.inventory.ChestMenu.threeRows(1, inv, storage);
        menu.quickMoveStack(player, 0);
        h.assertTrue(storage.getItem(0).getCount() == 2 && inv.getItem(9).getCount() == 3, "Shift-click merged into sealed stack");
        menu.clicked(27, 0, net.minecraft.world.inventory.ClickType.SWAP, player);
        menu.clicked(27, 1, net.minecraft.world.inventory.ClickType.THROW, player);
        h.assertTrue(inv.getItem(9).getCount() == 3 && inv.getItem(0).is(Items.BRICK), "Swap or throw reached sealed slot");
        var brush = new ItemStack(Items.BRUSH);
        menu.setCarried(brush);
        menu.clicked(27, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
        h.assertTrue(menu.getCarried() == brush && inv.getItem(9).is(Items.APPLE), "Click changed sealed slot");
        menu.clicked(-999, 0, net.minecraft.world.inventory.ClickType.QUICK_CRAFT, player);
        menu.clicked(28, 1, net.minecraft.world.inventory.ClickType.QUICK_CRAFT, player);
        menu.clicked(-999, 2, net.minecraft.world.inventory.ClickType.QUICK_CRAFT, player);
        h.assertTrue(menu.getCarried() == brush && inv.getItem(10).isEmpty(), "Drag reached sealed slot");
        h.assertTrue(inv.findSlotMatchingItem(new ItemStack(Items.APPLE)) == -1, "Pick block found hidden stack");
        com.stardew.craft.inventory.ChestMenuActions.fillStacks(storage, 27, inv);
        h.assertTrue(storage.getItem(0).getCount() == 2, "Fill stacks withdrew hidden items");
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        player.connection.handleSetCreativeModeSlot(new net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket(
                10, new ItemStack(Items.DIAMOND)));
        h.assertTrue(inv.getItem(10).isEmpty(), "Creative update overwrote a sealed slot");
        PlayerDataManager.getPlayerData(player).upgradeBackpack();
        player.connection.handleSetCreativeModeSlot(new net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket(
                10, new ItemStack(Items.DIAMOND)));
        h.assertTrue(inv.getItem(10).is(Items.DIAMOND), "Creative update refused unlocked slot");
        menu.quickMoveStack(player, 0);
        h.assertTrue(inv.getItem(9).getCount() == 5 && storage.getItem(0).isEmpty(), "Unlocked row rejected transfer");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_pierre_checkout",template="empty")
    public static void delayedFarmKeepsOverflowThroughUpgrade(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var player = new Buyer(level);
        var gift = new ItemStack(Items.EMERALD, 11);
        PortItemData.set(gift, DataComponents.CUSTOM_NAME, Component.literal("Arrival"));
        player.getInventory().setItem(9, gift);
        FarmBackpack.storeOverflow(player);
        PlayerDataManager.getPlayerData(player).upgradeBackpack();
        h.assertTrue(player.getInventory().getItem(9).isEmpty(), "Upgrade exposed a sealed arrival stack");
        var farm = FarmInstanceRegistry.get().createFarm(player.getUUID(),"Late","Arrival",FarmType.STANDARD);
        var origin = farm.getSpawnPoint().south();
        for (var cell : BlockPos.betweenClosed(origin.west(1), origin.east(1))) {
            level.setBlockAndUpdate(cell.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(cell.above(), Blocks.AIR.defaultBlockState());
        }
        FarmBackpack.storeOverflow(player);
        FarmBackpack.storeOverflow(player);
        var pos = PlayerDataManager.getPlayerData(player).getStarterChest();
        h.assertTrue(pos != null && level.getBlockEntity(pos) instanceof WoodenChestBlockEntity chest
                && chest.countItem(Items.EMERALD) == 11 && chest.getItem(0).getHoverName().getString().equals("Arrival"),
                "Missing or duplicated named stack after delayed farm assignment");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_pierre_checkout",template="empty")
    public static void checkoutAndThreePersonalUpgrades(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var root=PierreCheckout.ROOT;
        // Stage a legacy shop even when the test dimension has already installed the new pregen.
        for (var cell : BlockPos.betweenClosed(root.west(2).north(2),root.east(5).above())) {
            if (level.getBlockState(cell).is(ModBlocks.PIERRE_CHECKOUT.get())) level.removeBlock(cell,false);
        }
        // Use the actual legacy fixtures, including their normal multiblock placement.
        var old=java.util.List.of(ModBlocks.SHOP_COUNTER_1.get(),ModBlocks.SHOP_COUNTER_2.get(),ModBlocks.SHOP_COUNTER_3.get());
        var roots=java.util.List.of(root.west(),root.east(2),PierreCheckout.DISPLAY.north());
        for (int n=0;n<3;n++) {
            var block=(com.stardew.craft.block.decor.MapDecorStaticBlock)old.get(n);
            var state=block.defaultBlockState().setValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING,Direction.SOUTH);
            level.setBlockAndUpdate(roots.get(n),state);
            block.placeExtensions(level,roots.get(n),state);
        }
        PierreCheckout.install(level);
        h.assertTrue(level.getBlockState(root.east(5).north(2)).is(ModBlocks.PIERRE_CHECKOUT.get()),"Missing corner return");
        var buyer=new Buyer(level);
        var other=new Buyer(level);
        var pos=PierreCheckout.DISPLAY;
        buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos).add(0,0,1.5));
        var hit=new BlockHitResult(pos.getCenter(),Direction.SOUTH,pos,false);
        var state=level.getBlockState(pos);
        SharedMoneyService.setMoney(buyer,0);
        PortBlockInteraction.stateUseWithoutItem(state, level,buyer,hit);
        PierreCheckout.answer(buyer,0,"yes");
        h.assertTrue(FarmBackpack.capacity(buyer)==9 && buyer.receipts==0,"Insufficient funds upgraded bag");
        SharedMoneyService.setMoney(buyer,17000);
        PortBlockInteraction.stateUseWithoutItem(state, level,buyer,hit);
        PierreCheckout.answer(buyer,0,"no");
        h.assertTrue(SharedMoneyService.getMoney(buyer)==17000,"Cancel consumed money");
        for(int tier=0;tier<3;tier++) {
            PortBlockInteraction.stateUseWithoutItem(state, level,buyer,hit);
            h.assertTrue(buyer.offered==tier,"Incorrect display offer at "+tier);
            PierreCheckout.answer(buyer,tier,"yes");
            PierreCheckout.answer(buyer,tier,"yes");
            h.assertTrue(FarmBackpack.capacity(buyer)==18+9*tier && buyer.receipts==tier+1,"Duplicate or missing upgrade");
        }
        h.assertTrue(SharedMoneyService.getMoney(buyer)==0 && FarmBackpack.capacity(other)==9,"Price or player isolation");
        h.assertTrue(PlayerDataManager.getPlayerData(buyer).toNBT().getInt("BackpackTier")==3,"Tier not saved");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_pierre_checkout",template="empty")
    public static void fullInventoryAndRepeatArrival(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var player=new Buyer(level);
        var farm=FarmInstanceRegistry.get().createFarm(player.getUUID(),"Tester","Backpacks",FarmType.STANDARD);
        var base=farm.getSpawnPoint().south();
        for(var floor:BlockPos.betweenClosed(base.offset(-2,-1,-2),base.offset(2,-1,2))) {
            level.setBlockAndUpdate(floor,Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(floor.above(),Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(floor.above(2),Blocks.AIR.defaultBlockState());
        }
        level.setBlockAndUpdate(base,Blocks.DIAMOND_BLOCK.defaultBlockState());
        var inv=player.getInventory();
        for(int i=0;i<36;i++) {
            var stack=new ItemStack(Items.PAPER,i+1);
            PortItemData.set(stack, DataComponents.CUSTOM_NAME,Component.literal("bag-"+i));
            inv.setItem(i,stack);
        }
        var gift=new ItemStack(Items.IRON_AXE);
        h.assertTrue(FarmBackpack.deliverStarter(player,new ItemStack[]{gift},false),"No arrival chest");
        var pos=PlayerDataManager.getPlayerData(player).getStarterChest();
        var chest=(WoodenChestBlockEntity)level.getBlockEntity(pos);
        h.assertTrue(!base.equals(pos) && level.getBlockState(base).is(Blocks.DIAMOND_BLOCK),"Replaced farm block");
        h.assertTrue(chest.getItem(0).is(Items.IRON_AXE),"Missing gift");
        for(int i=9;i<36;i++) {
            var saved=chest.getItem(i-8);
            h.assertTrue(saved.getCount()==i+1 && saved.getHoverName().getString().equals("bag-"+i) && inv.getItem(i).isEmpty(),"Lost stack "+i);
        }
        FarmBackpack.storeOverflow(player);
        h.assertTrue(chest.getItem(28).isEmpty() && inv.getFreeSlot()==-1,"Repeat arrival or pickup used locked slot");
        h.assertTrue(!new Slot(inv,9,0,0).mayPlace(new ItemStack(Items.APPLE)) && inv.getItem(8).getCount()==9,"Slot lock affected hotbar");
        for (int i=28;i<chest.getContainerSize();i++) chest.setItem(i,new ItemStack(Items.STONE));
        inv.setItem(35,new ItemStack(Items.DIAMOND,12));
        FarmBackpack.storeOverflow(player);
        int overflowDiamonds=0;
        for (var cell:BlockPos.withinManhattan(base,5,1,5)) {
            if (level.getBlockEntity(cell) instanceof WoodenChestBlockEntity extra && extra != chest) {
                overflowDiamonds += extra.countItem(Items.DIAMOND);
            }
        }
        h.assertTrue(overflowDiamonds==12 && inv.getItem(35).isEmpty() && chest.getItem(35).is(Items.STONE),"Overflow chest lost or overwrote inventory");
        var storage = FarmBackpack.storageChests(player, farm.getSpawnPoint());
        h.assertTrue(com.stardew.craft.port.PortJava.getFirst(storage) == chest && storage.stream().filter(c -> c == chest).count() == 1
                && storage.stream().mapToInt(c -> c.countItem(Items.DIAMOND)).sum() == 12,
                "Storage lookup must include overflow chests without duplicating the primary chest");
        h.assertTrue(FarmBackpack.storageChests(new Buyer(level), farm.getSpawnPoint()).isEmpty(),
                "Another farmer must not see the owner's stored documents");
        h.assertTrue(FarmBackpack.capacity(new Buyer(h.getLevel()))==36,"Ordinary dimension lost storage");
        h.succeed();
    }
}
