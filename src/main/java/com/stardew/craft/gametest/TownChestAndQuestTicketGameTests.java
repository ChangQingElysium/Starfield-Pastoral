package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.core.ModGameRules;
import com.stardew.craft.inventory.FarmBackpack;
import com.stardew.craft.inventory.TownChestPlacement;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ItemPickupHudPacket;
import com.stardew.craft.quest.StardewQuest;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder("stardewcraft_town_storage")
@PrefixGameTestTemplate(false)
public final class TownChestAndQuestTicketGameTests {
    private TownChestAndQuestTicketGameTests() {}

    @GameTest(templateNamespace = "stardewcraft_guild_regressions", template = "empty", timeoutTicks = 200)
    public static void thirdRequestAwardsOneTicketAndOnlyShowsPickupWhenStored(GameTestHelper h) {
        ServerLevel level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var packets = new ArrayList<ItemPickupHudPacket>();
        ServerPlayer farmer = player(level, "TicketTester", packets);
        farmer.setPos(new BlockPos(29, 84, -28).getBottomCenter());
        var chunk = new ChunkPos(farmer.blockPosition());
        boolean forced = level.setChunkForced(chunk.x, chunk.z, true);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(level.isNaturalSpawningAllowed(farmer.blockPosition()), "Ticket drop chunk is not ready"))
                .thenExecute(() -> {
                    try {
                        verifyTicketAward(h, level, farmer, packets);
                    } finally {
                        if (forced) level.setChunkForced(chunk.x, chunk.z, false);
                    }
                }).thenSucceed();
    }

    private static void verifyTicketAward(GameTestHelper h, ServerLevel level, ServerPlayer farmer, List<ItemPickupHudPacket> packets) {
        var inventory = farmer.getInventory();
        int capacity = FarmBackpack.capacity(farmer);
        h.assertTrue(capacity == 9, "Expected the starter backpack");
        var ticket = ModItems.PRIZE_TICKET.get();

        completeRequests(farmer, 2);
        h.assertTrue(inventory.countItem(ticket) == 0 && packets.isEmpty(), "Awarded a ticket before request three");
        completeRequests(farmer, 1);
        h.assertTrue(inventory.countItem(ticket) == 1 && packets.size() == 1, "Request three did not add one ticket and one pickup notification");

        for (int slot = 0; slot < capacity; slot++) inventory.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        h.assertTrue(inventory.getFreeSlot() == -1, "Starter backpack is not full");
        var drops = new ArrayList<ItemEntity>();
        Consumer<EntityJoinLevelEvent> observeDrop = event -> {
            if (event.getLevel() == level && !event.loadedFromDisk() && event.getEntity() instanceof ItemEntity drop
                    && drop.getItem().is(ticket) && drop.distanceToSqr(farmer) < 9) drops.add(drop);
        };
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, observeDrop);
        try {
            completeRequests(farmer, 3);
            h.assertTrue(inventory.countItem(ticket) == 0 && inventory.getItem(capacity).isEmpty() && packets.size() == 1,
                    "Overflow used a sealed slot or appeared as an inventory pickup");
            h.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1, "Expected one new ticket drop nearby, got " + drops.size());
        } finally {
            NeoForge.EVENT_BUS.unregister(observeDrop);
            drops.forEach(ItemEntity::discard);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_guild_regressions", template = "empty")
    public static void protectedTownAllowsNormalChestStorageAndOwnerRemoval(GameTestHelper h) {
        ServerLevel level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var publicBuilding = level.getGameRules().getRule(ModGameRules.RULE_STARDEW_ALLOW_PUBLIC_BUILDING);
        boolean previousRule = publicBuilding.get();
        publicBuilding.set(false, level.getServer());
        ServerPlayer owner = player(level, "TownStorageOwner", new ArrayList<>());
        ServerPlayer visitor = player(level, "TownStorageGuest", new ArrayList<>());
        var pos = new BlockPos(29, 83, -36);
        try {
            prepareSite(level, pos.east());
            for (Block chest : List.of(ModBlocks.WOODEN_CHEST.get(), ModBlocks.STONE_CHEST.get(),
                    ModBlocks.BIG_CHEST.get(), ModBlocks.BIG_STONE_CHEST.get(), Blocks.CHEST)) {
                prepareSite(level, pos);
                ItemStack held = place(owner, pos, chest);
                h.assertTrue(held.isEmpty() && level.getBlockState(pos).is(chest) && TownChestPlacement.isOwnedBy(owner, pos),
                        "Town rejected chest " + chest);
                var placed = level.getBlockEntity(pos);
                var reloaded = BlockEntity.loadStatic(pos, placed.getBlockState(), placed.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
                h.assertTrue(reloaded != null, "Town chest could not be read from disk data");
                level.setBlockEntity(reloaded);
                h.assertTrue(TownChestPlacement.isOwnedBy(owner, pos), "Town chest ownership was lost on reload");

                use(visitor, pos, ItemStack.EMPTY);
                h.assertTrue(visitor.containerMenu != visitor.inventoryMenu, "Town chest could not be opened by a second player");
                visitor.closeContainer();
                use(owner, pos, ItemStack.EMPTY);
                var menu = owner.containerMenu;
                h.assertTrue(menu != owner.inventoryMenu, "Owner could not open a placed town chest");
                int firstHotbar = menu.slots.size() - 9;
                owner.getInventory().clearContent();
                owner.getInventory().setItem(0, new ItemStack(Items.APPLE));
                menu.clicked(firstHotbar, 0, ClickType.QUICK_MOVE, owner);
                h.assertTrue(owner.getInventory().getItem(0).isEmpty() && menu.getSlot(0).getItem().is(Items.APPLE),
                        "Starter backpack could not deposit an item into " + chest);
                menu.clicked(0, 0, ClickType.QUICK_MOVE, owner);
                h.assertTrue(menu.getSlot(0).getItem().isEmpty()
                                && FarmBackpack.availableItems(owner.getInventory()).stream().anyMatch(stack -> stack.is(Items.APPLE)),
                        "Starter backpack could not withdraw the item from " + chest);
                owner.closeContainer();
                h.assertTrue(!visitor.gameMode.destroyBlock(pos) && owner.gameMode.destroyBlock(pos),
                        "Town chest removal did not respect the placer");
            }

            prepareSite(level, pos);
            h.assertTrue(!place(owner, pos, Blocks.COBBLESTONE).isEmpty() && level.isEmptyBlock(pos), "Town accepted a non-chest block");
            var elsewhere = new BlockPos(29, 83, 26);
            prepareSite(level, elsewhere);
            h.assertTrue(!place(owner, elsewhere, ModBlocks.WOODEN_CHEST.get()).isEmpty() && level.isEmptyBlock(elsewhere),
                    "Chest exception leaked outside town");

            level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
            h.assertTrue(!owner.gameMode.destroyBlock(pos), "Map chest became removable");
            // A normal placement aimed beside a compatible vanilla chest must not attach to a map fixture.
            prepareSite(level, pos.east());
            h.assertTrue(!place(owner, pos.east(), Blocks.CHEST).isEmpty() && level.isEmptyBlock(pos.east())
                    && level.getBlockState(pos).getValue(ChestBlock.TYPE) == ChestType.SINGLE,
                    "Town placement attached a new chest to a map fixture");
            level.removeBlock(pos, false);
            h.assertTrue(place(owner, pos, Blocks.CHEST).isEmpty() && place(owner, pos.east(), Blocks.CHEST).isEmpty()
                    && level.getBlockState(pos).getValue(ChestBlock.TYPE) != ChestType.SINGLE
                    && TownChestPlacement.isOwnedBy(owner, pos.east()), "Player could not join their own pair of town chests");
        } finally {
            level.removeBlock(pos, false);
            level.removeBlock(pos.east(), false);
            publicBuilding.set(previousRule, level.getServer());
        }
        h.succeed();
    }

    private static void completeRequests(ServerPlayer farmer, int count) {
        for (int request = 0; request < count; request++) {
            var quest = new StardewQuest();
            quest.setDailyQuest(true);
            quest.questComplete(farmer);
            quest.questComplete(farmer);
        }
    }

    private static void prepareSite(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
    }

    private static ItemStack place(ServerPlayer player, BlockPos pos, Block block) {
        var held = new ItemStack(block);
        use(player, pos.below(), held);
        return held;
    }

    private static void use(ServerPlayer player, BlockPos clicked, ItemStack stack) {
        player.setPos(clicked.south(2).getBottomCenter());
        player.setYRot(Direction.NORTH.toYRot());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(clicked.getCenter().add(0, 0.5, 0), Direction.UP, clicked, false);
        player.gameMode.useItemOn(player, player.serverLevel(), stack, InteractionHand.MAIN_HAND, hit);
    }

    private static ServerPlayer player(ServerLevel level, String name, List<ItemPickupHudPacket> packets) {
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), name), ClientInformation.createDefault());
        var transport = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(transport);
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), transport,
                player, CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) {
                if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof ItemPickupHudPacket pickup) {
                    packets.add(pickup);
                }
            }
        };
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return player;
    }
}
