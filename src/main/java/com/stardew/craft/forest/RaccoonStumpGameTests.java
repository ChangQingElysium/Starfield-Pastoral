package com.stardew.craft.forest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.gametest.PetRefinementGameTests;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.quest.QuestManager;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import com.stardew.craft.port.net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("stardewcraft_utility_facing")
@PrefixGameTestTemplate(false)
public final class RaccoonStumpGameTests {
    static final class Visitor extends FakePlayer {
        UUID repair;
        UUID dialogue;
        RaccoonStumpLayout layout;
        boolean receivedBuildingSection;
        // PORT(1.20.1): NeoForge-only ServerPlayer#openMenu(provider, writer); unused on Forge.
        public java.util.OptionalInt openMenu(net.minecraft.world.MenuProvider provider,
                java.util.function.Consumer<com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf> writer) {
            var buffer = new com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level().registryAccess());
            try {
                writer.accept(buffer);
                var view = RaccoonMenu.fromNetwork(1, getInventory(), buffer);
                containerMenu = provider.createMenu(1, getInventory(), this);
                if (!(containerMenu instanceof RaccoonMenu menu) || view.kind != menu.kind || !view.request.equals(menu.request))
                    throw new AssertionError("Client request differs from server");
            } finally { buffer.release(); }
            return java.util.OptionalInt.of(1);
        }
        Visitor(ServerLevel level, String name) {
            super(level, new GameProfile(UUID.randomUUID(), name));
            connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND),
                    this) {
                @Override public void send(Packet<?> packet) {
                    if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket response
                            && response.payload() instanceof RaccoonDialogue.Open open) dialogue = open.id();
                    if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket message
                            && message.payload() instanceof RaccoonStumpConfirmation.Open open) repair = open.id();
                    if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket message
                            && message.payload() instanceof RaccoonStumpViewPayload view) layout = view.layout();
                    if (packet instanceof net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket update)
                        update.runUpdates((pos, state) -> {
                            if (pos.equals(new net.minecraft.core.BlockPos(-125, 72, 10))) receivedBuildingSection = true;
                        });
                }
            };
        }
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = "ring_utilities")
    public static void twoFarmersRepairTheGiantStumpOnce(GameTestHelper h) throws Exception {
        var level = h.getLevel();
        var server = level.getServer();
        var farms = FarmInstanceRegistry.get(server);
        var first = new Visitor(level, "StumpOwner");
        var second = new Visitor(level, "StumpHelper");
        var stranger = new Visitor(level, "StumpVisitor");
        var key = first.getUUID();
        farms.createFarm(key, "StumpOwner", "Oak", FarmType.STANDARD);
        farms.addMember(key, second.getUUID());
        farms.createFarm(stranger.getUUID(), "StumpVisitor", "Ash", FarmType.STANDARD);
        var post = RaccoonStump.WEST;
        var previous = level.getBlockState(post);
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            level.setBlockAndUpdate(post, Blocks.SPRUCE_WOOD.defaultBlockState());
            first.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(post.south()));
            second.setPos(first.position());
            stranger.setPos(first.position());
            int day = 2;
            while (!RaccoonStump.treeFalls(server.overworld().getSeed(), day)) day++;
            RaccoonStump.onNewDay(level, day);
            h.assertTrue(!RaccoonStump.interact(first, post), "Stump opened before the pantry was repaired");
            var smoke = new net.minecraft.core.BlockPos(-125, 72, 10);
            var highBranch = new net.minecraft.core.BlockPos(-126, 87, 6);
            h.assertTrue(RaccoonStumpView.within(highBranch), "Canopy extends outside the view hook");
            var dormant = RaccoonStumpLayout.STANDING_WINTER.project(highBranch, Blocks.AIR.defaultBlockState());
            h.assertTrue(dormant.getOptionalValue(com.stardew.craft.block.tree.StardewLeavesBlock.DORMANT).orElse(false),
                    "Winter tree retained its summer canopy");
            var chimney = Blocks.CAMPFIRE.defaultBlockState();
            h.assertTrue(RaccoonStumpView.resolve(first).project(highBranch, Blocks.AIR.defaultBlockState())
                    .is(net.minecraft.tags.BlockTags.LEAVES), "Unfallen tree lost its crown");
            PlayerDataManager.getPlayerData(stranger).addMailFlag("ccPantry");
            var town = com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(level);
            com.stardew.craft.communitycenter.state.FarmTownHistory.record(town, second.getUUID(), "ccPantry", day + 1);
            h.assertTrue(!RaccoonStump.settleNight(level, farms.getFarm(key), day), "Tomorrow's pantry triggered a storm early");
            com.stardew.craft.communitycenter.state.FarmTownHistory.record(town, second.getUUID(), "ccPantry", day);
            RaccoonStump.onNewDay(level,day);
            h.assertTrue(!RaccoonStump.family(server,stranger.getUUID()).contains("FallenDay"), "A stale personal pantry letter unlocked another farm");
            h.assertTrue(!RaccoonStump.interact(stranger,post), "Another farm inherited the windstorm");
            var chunk = level.getChunkAt(post);
            RaccoonStumpView.watch(new net.minecraftforge.event.level.ChunkWatchEvent.Watch(second, chunk, level));
            h.assertTrue(second.layout == RaccoonStumpLayout.FALLEN && second.receivedBuildingSection,
                    "Tracking the stump did not send the farm stage and block changes");
            h.assertTrue(RaccoonStumpView.collision(second, smoke, chimney).isAir()
                    && RaccoonStumpView.resolve(second).project(highBranch, Blocks.AIR.defaultBlockState()).isAir(),
                    "Fallen stump retained the chimney or treetop");
            h.assertTrue(RaccoonStumpView.resolve(second).project(smoke, Blocks.GOLD_BLOCK.defaultBlockState()).is(Blocks.GOLD_BLOCK),
                    "The stump replaced a builder edit");
            h.assertTrue(RaccoonStump.interact(first,post) && QuestManager.of(first).hasQuest("134"), "Missing giant stump journal entry");
            var extra = farms.createDebugFarm(first.getUUID(), "StumpOwner", "Other Town", FarmType.STANDARD);
            h.assertTrue(!QuestManager.of(first).hasQuest("134")
                    && !PlayerDataManager.getPlayerData(first).hasMailFlag("checkedRaccoonStump")
                    && RaccoonStumpView.resolve(first) != RaccoonStumpLayout.FALLEN, "New town inherited the repair journal or stump");
            h.assertTrue(farms.selectFarm(key, farms.getFarm(key).getInstanceId()), "Could not return to original farm");
            RaccoonStump.login(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(first));
            h.assertTrue(QuestManager.of(first).hasQuest("134")
                    && PlayerDataManager.getPlayerData(first).hasMailFlag("checkedRaccoonStump"), "Returning farmer lost their original journal");
            farms.deleteDebugFarm(key, extra.getInstanceId());
            first.getInventory().setItem(0, new ItemStack(ModItems.WOOD_HARD.get(), 60));
            first.getInventory().setItem(35, new ItemStack(ModItems.WOOD_HARD.get(), 40));
            RaccoonStump.interact(first, post);
            h.assertTrue(first.repair == null && first.getInventory().getItem(35).getCount() == 40,
                    "Sealed backpack slots were accepted for repairs");
            first.getInventory().setItem(35, ItemStack.EMPTY);
            first.getInventory().setItem(1, new ItemStack(ModItems.WOOD_HARD.get(), 10));
            first.getInventory().offhand.set(0, new ItemStack(ModItems.WOOD_HARD.get(), 30));
            second.getInventory().setItem(0, new ItemStack(ModItems.WOOD_HARD.get(), 100));
            RaccoonStump.interact(first,post);
            RaccoonStump.answer(first,first.repair,false);
            h.assertTrue(first.getInventory().countItem(ModItems.WOOD_HARD.get())==100, "Cancel consumed wood");
            RaccoonStump.interact(first,post);
            RaccoonStump.interact(second,post);
            RaccoonStump.answer(first, first.repair,true);
            RaccoonStump.answer(second, second.repair,true);
            h.assertTrue(first.getInventory().countItem(ModItems.WOOD_HARD.get())==0
                    && second.getInventory().countItem(ModItems.WOOD_HARD.get())==100, "Repair charged the wrong farm member or charged twice");
            h.assertTrue(!QuestManager.of(first).hasQuest("134") && RaccoonStump.family(server,key).contains("RepairDay"),
                    "Repair did not persist or close the quest");
            h.assertTrue(RaccoonStumpView.resolve(second).project(smoke, chimney) == chimney
                    && RaccoonStumpView.resolve(stranger).project(smoke, chimney).is(Blocks.STRIPPED_SPRUCE_WOOD),
                    "Repair did not restore the original building exclusively for its farm");
            h.assertTrue(!RaccoonStump.family(server,stranger.getUUID()).contains("RepairDay"), "Unrelated farm repaired");
            h.assertTrue(farms.transferFarm(key, second.getUUID(), "StumpHelper"), "Could not transfer the farm");
            h.assertTrue(RaccoonStump.family(server, second.getUUID()).contains("RepairDay")
                    && com.stardew.craft.communitycenter.state.FarmTownHistory.pantryEffective(level, farms.getFarm(second.getUUID()), day)
                    && RaccoonStumpView.resolve(first) == RaccoonStumpLayout.REPAIRED, "Succession lost the house or pantry");
        } finally {
            level.setBlockAndUpdate(post, previous);
            farms.deleteFarm(key);
            farms.deleteFarm(second.getUUID());
            farms.deleteFarm(stranger.getUUID());
        }
        h.succeed();
    }
}
