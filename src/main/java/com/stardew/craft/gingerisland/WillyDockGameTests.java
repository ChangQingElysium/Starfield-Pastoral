package com.stardew.craft.gingerisland;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;

@GameTestHolder("stardewcraft_willy_dock")
@PrefixGameTestTemplate(false)
public final class WillyDockGameTests {
    @GameTest(templateNamespace = "stardewcraft_willy_dock", template = "empty")
    public static void installDockOnLegacyMap(GameTestHelper h) {
        var level = h.getLevel().getServer().overworld();
        var oldMap = WillyDockView.read(level, "pregen_before");
        oldMap.put(WillyDockRooms.DOOR, Blocks.IRON_DOOR.defaultBlockState());
        oldMap.put(WillyDockRooms.DOOR.above(), Blocks.IRON_DOOR.defaultBlockState().setValue(
                net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        var original = new java.util.HashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        var entities = new java.util.HashMap<BlockPos, net.minecraft.nbt.CompoundTag>();
        int flags = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
        oldMap.keySet().forEach(pos -> {
            original.put(pos, level.getBlockState(pos));
            var entity = level.getBlockEntity(pos);
            if (entity != null)
                entities.put(pos, entity.saveWithFullMetadata(level.registryAccess()));
        });
        try {
            oldMap.forEach((pos, state) -> level.setBlock(pos, state, flags));
            var edit = new BlockPos(59, 28, 125);
            h.assertTrue(oldMap.containsKey(edit), "Expected a historical boat timber at the edited position");
            level.setBlock(edit, Blocks.DIAMOND_BLOCK.defaultBlockState(), flags);
            WillyDockRooms.installInitialDock(level);
            WillyDockRooms.installInitialDock(level);
            h.assertTrue(level.getBlockState(edit).is(Blocks.DIAMOND_BLOCK), "Dock installation overwrote an edit");
            h.assertTrue(WillyDockRooms.door(level, WillyDockRooms.DOOR)
                    && WillyDockRooms.door(level, WillyDockRooms.DOOR.above()), "Initial dock door is not bound");
            h.assertTrue(WillyDockService.partAt(level, WillyDockService.HULL) == WillyDockService.Part.HULL,
                    "Initial ship has no hardwood donation point");
            for (var pos : java.util.List.of(WillyDockService.MACHINE, WillyDockService.MACHINE.above()))
                h.assertTrue(WillyDockService.partAt(level, pos) == WillyDockService.Part.MACHINE, "Missing ticket machine at " + pos);
            for (var pos : java.util.List.of(WillyDockService.ANCHOR, WillyDockService.ANCHOR.below()))
                h.assertTrue(WillyDockService.partAt(level, pos) == WillyDockService.Part.ANCHOR, "Missing anchor at " + pos);
            h.succeed();
        } finally {
            original.forEach((pos, state) -> level.setBlock(pos, state, flags));
            entities.forEach((pos, tag) -> level.getBlockEntity(pos).loadWithComponents(tag, level.registryAccess()));
        }
    }

    @GameTest(templateNamespace = "stardewcraft_willy_dock", template = "empty", timeoutTicks = 200)
    public static void twoFarmsAndOneCrew(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = server.overworld();
        UUID owner = UUID.randomUUID(), mate = UUID.randomUUID(), other = UUID.randomUUID();
        var registry = FarmInstanceRegistry.get(server);
        var farm = registry.createFarm(owner, "WillyA", "Dock A", FarmType.STANDARD);
        var outsider = registry.createFarm(other, "WillyB", "Dock B", FarmType.STANDARD);
        var time = StardewTimeManager.get();
        int today = time.getCurrentDay();
        int previousTime = time.getCurrentTime();
        var change = new BlockPos(59, 28, 125);
        var saved = level.getBlockState(change);
        try {
            var floor = h.absolutePos(new BlockPos(1, 2, 1));
            var previous = level.getBlockState(floor);
            try {
                level.setBlock(floor, Blocks.AIR.defaultBlockState(), 2);
                h.assertTrue(!WillyRepairNight.safeFeet(level, floor.above()), "Accepted void as a return point");
                level.setBlock(floor, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                h.assertTrue(WillyRepairNight.safeFeet(level, floor.above()), "Rejected clear farm grass");
            } finally { level.setBlock(floor, previous, 2); }
            time.setCurrentDay(10);
            h.assertTrue(registry.addMember(owner, mate), "Cannot add crew member");
            UUID a = farm.getInstanceId(), b = outsider.getInstanceId();
            var hull = WillyDockService.HULL;
            level.setBlock(change, Blocks.AIR.defaultBlockState(), 2);
            var captain = FakePlayerFactory.get(level, new GameProfile(owner, "WillyA"));
            var crew = FakePlayerFactory.get(level, new GameProfile(mate, "WillyMate"));
            var visitor = FakePlayerFactory.get(level, new GameProfile(other, "WillyB"));
            for (var player : new net.minecraft.server.level.ServerPlayer[]{captain, crew, visitor})
                player.setPos(hull.getX()+.5, hull.getY(), hull.getZ()+.5);
            for (var player : new net.minecraft.server.level.ServerPlayer[]{captain, crew}) {
                var visit = new net.minecraft.nbt.CompoundTag();
                visit.putUUID("Farm", a);
                visit.putString("Source", level.dimension().location().toString());
                player.getPersistentData().put("stardewcraft_willy_dock_visit", visit);
            }
            captain.getInventory().setItem(0, new ItemStack(ModItems.WOOD_HARD.get(), 110));
            captain.getInventory().setItem(1, new ItemStack(ModItems.WOOD_HARD.get(), 100));
            crew.getInventory().setItem(0, new ItemStack(ModItems.WOOD_HARD.get(), 200));
            crew.getInventory().setItem(1, new ItemStack(ModItems.BATTERY_PACK.get(), 5));
            visitor.getInventory().setItem(0, new ItemStack(ModItems.IRIDIUM_BAR.get(), 5));
            h.assertTrue(WillyDockService.donate(captain,a,WillyDockService.Part.HULL)==1
                    && captain.getInventory().countItem(ModItems.WOOD_HARD.get())==10, "Split-stack donation");
            h.assertTrue(WillyDockService.donate(crew,a,WillyDockService.Part.HULL)<0
                    && crew.getInventory().countItem(ModItems.WOOD_HARD.get())==200, "Duplicate debit");
            h.assertTrue(WillyDockService.donate(crew,a,WillyDockService.Part.MACHINE)==3, "Crew progress not shared");
            h.assertTrue(WillyDockService.donate(visitor,b,WillyDockService.Part.ANCHOR)<0
                    && visitor.getInventory().countItem(ModItems.IRIDIUM_BAR.get())==5, "Foreign room accepted donation");
            captain.getInventory().setItem(2,new ItemStack(ModItems.IRIDIUM_BAR.get(),5));
            h.assertTrue(WillyDockService.donate(captain,a,WillyDockService.Part.ANCHOR)==7
                    && !WillyDockService.fixed(crew), "Completed before overnight repair");
            time.setCurrentDay(11);
            h.assertTrue(WillyDockService.fixed(crew) && !WillyDockService.fixed(visitor), "Farm repair leaked");
            int morning = time.getAbsoluteDay();
            h.assertTrue(WillyDockService.isRepairMorning(captain, morning)
                    && WillyDockService.isRepairMorning(crew, morning)
                    && !WillyDockService.isRepairMorning(visitor, morning)
                    && !WillyDockService.isRepairMorning(crew, morning + 1), "Wrong night or farm for film");
            var reader = com.stardew.craft.player.PlayerDataManager.getPlayerData(crew);
            time.setCurrentTime(480);
            h.assertTrue(com.stardew.craft.shop.ShopHoursService.closedPortalReason(crew, "fish_shop_enter") != null,
                    "8 AM entry before receiving the hours letter");
            com.stardew.craft.mail.MailService.flushOnLogin(crew);
            com.stardew.craft.mail.MailService.flushOnLogin(crew);
            com.stardew.craft.mail.MailService.flushOnLogin(visitor);
            h.assertTrue(reader.getMailbox().stream().filter("willyHours"::equals).count() == 1
                    && !com.stardew.craft.player.PlayerDataManager.getPlayerData(visitor).getMailbox().contains("willyHours"),
                    "Offline catch-up duplicated the hours letter or sent it to another farm");
            com.stardew.craft.mail.MailService.openNextMail(crew);
            h.assertTrue(reader.hasMailFlag("willyHours") && com.stardew.craft.shop.ShopHoursService.closedPortalReason(crew, "fish_shop_enter") == null,
                    "Reading Willy's hours did not open the shop at 8 AM");
            time.setCurrentTime(479);
            h.assertTrue(com.stardew.craft.shop.ShopHoursService.closedPortalReason(crew, "fish_shop_enter") != null,
                    "Fish shop reopened before 8 AM");
            var worldBlock = level.getBlockState(change);
            // The same position in the same world can gain collision for A while B still sees the hole.
            WillyDockView.sync(crew, true);
            WillyDockView.sync(visitor, false);
            var broken = Blocks.AIR.defaultBlockState();
            h.assertTrue(WillyDockView.collision(crew, change, broken).is(Blocks.STRIPPED_MANGROVE_WOOD)
                    && WillyDockView.collision(visitor, change, broken).isAir()
                    && level.getBlockState(change) == worldBlock, "Farm view overwrote the world or leaked across farms");
            var probe = new net.minecraft.world.phys.AABB(change).deflate(.2);
            h.assertTrue(level.getBlockCollisions(crew, probe).iterator().hasNext()
                    && !level.getBlockCollisions(visitor, probe).iterator().hasNext(), "Movement disagrees with the displayed hull");
            var builderEdit = Blocks.DIAMOND_BLOCK.defaultBlockState();
            h.assertTrue(WillyDockView.collision(crew, change, builderEdit) == builderEdit, "Overrode a builder edit");
            h.succeed();
        } finally {
            level.setBlock(change, saved, 2);
            WillyDockView.logout(mate); WillyDockView.logout(other);
            time.setCurrentTime(previousTime);
            time.setCurrentDay(today);
            for (var id : java.util.List.of(owner, mate, other)) com.stardew.craft.player.PlayerDataManager.get().removePlayerData(id);
            registry.deleteFarm(owner); registry.deleteFarm(other);
        }
    }
}
