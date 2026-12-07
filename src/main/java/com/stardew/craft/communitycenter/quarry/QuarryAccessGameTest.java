package com.stardew.craft.communitycenter.quarry;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.player.PlayerDataManager;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_quarry_reaper")
@PrefixGameTestTemplate(false)
public final class QuarryAccessGameTest {
    @GameTest(template = "ring_utilities")
    public static void accessAndRightClickUseEachFarmsBridge(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        h.assertTrue(level != null, "Missing valley");
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "QuarryTest"),
                ClientInformation.createDefault());
        var updates = new ArrayList<ClientboundBlockUpdatePacket>();
        player.connection = new ServerGamePacketListenerImpl(level.getServer(),
                new Connection(PacketFlow.SERVERBOUND), player, CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) {
                if (packet instanceof ClientboundBlockUpdatePacket update) updates.add(update);
            }
        };
        var approach = new BlockPos(134, 80, -117);
        var gap = approach.east();
        var edge = new BlockPos(144, 81, -117);
        var station = new BlockPos(187, 81, -141);
        var original = level.getBlockState(gap);
        var support = level.getBlockState(approach);
        var plank = Blocks.OAK_PLANKS.defaultBlockState();
        try {
            level.setBlockAndUpdate(gap, plank);
            level.setBlockAndUpdate(approach, plank);
            h.assertTrue(QuarryAccessManager.blocksMovement(player, edge)
                    && !QuarryAccessManager.blocksMovement(player, edge.west())
                    && QuarryAccessManager.deniesAccess(player, station)
                    && !FarmAreaProtectionEvents.canModifyAt(player, station), "Locked farm can enter or modify the quarry");
            player.setPos(station.getBottomCenter());
            QuarryAccessManager.enforce(player);
            h.assertTrue(player.getBlockX() < edge.getX(), "Player already inside was not returned to the west bank");
            player.setPos(approach.above().getBottomCenter());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            var hit = new BlockHitResult(approach.getCenter().add(.5, 0, 0), Direction.EAST, approach, false);
            player.connection.handleUseItemOn(new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND, hit, 1));
            h.assertTrue(updates.stream().anyMatch(p -> p.getPos().equals(gap) && p.getBlockState().isAir()),
                    "Right clicking adjacent to the missing plank exposed the shared bridge");
            h.assertTrue(level.getBlockState(gap) == plank, "The personal view modified a shared map block");

            PlayerDataManager.getPlayerData(player).addMailFlag(CCStoryFlags.CC_CRAFTS_ROOM);
            h.assertTrue(!QuarryAccessManager.blocksMovement(player, edge)
                    && !QuarryAccessManager.deniesAccess(player, station), "Repaired farm is still locked out");
            updates.clear();
            player.connection.handleUseItemOn(new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND, hit, 2));
            h.assertTrue(updates.stream().anyMatch(p -> p.getPos().equals(gap) && p.getBlockState() == plank),
                    "Repaired farm sees a missing plank");
        } finally {
            level.setBlockAndUpdate(gap, original);
            level.setBlockAndUpdate(approach, support);
        }
        h.succeed();
    }
}
