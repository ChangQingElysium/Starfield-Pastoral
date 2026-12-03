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
        Visitor(ServerLevel level, String name) {
            super(level, new GameProfile(UUID.randomUUID(), name));
            connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND),
                    this) {
                @Override public void send(Packet<?> packet) {
                    if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket message
                            && message.payload() instanceof RaccoonStumpConfirmation.Open open) repair = open.id();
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
            PlayerDataManager.getPlayerData(first).addMailFlag("ccPantry");
            RaccoonStump.onNewDay(level,day);
            h.assertTrue(!RaccoonStump.interact(stranger,post), "Another farm inherited the windstorm");
            h.assertTrue(RaccoonStump.interact(first,post) && QuestManager.of(first).hasQuest("134"), "Missing giant stump journal entry");
            first.getInventory().setItem(0, new ItemStack(ModItems.WOOD_HARD.get(), 70));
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
            h.assertTrue(!RaccoonStump.family(server,stranger.getUUID()).contains("RepairDay"), "Unrelated farm repaired");
        } finally {
            level.setBlockAndUpdate(post, previous);
            farms.deleteFarm(key);
            farms.deleteFarm(stranger.getUUID());
        }
        h.succeed();
    }
}
