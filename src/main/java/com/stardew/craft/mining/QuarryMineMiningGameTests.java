package com.stardew.craft.mining;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.mine.MineStoneBlock;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A farm whose bridge is repaired mines quarry stones with a pickaxe, not only with bombs. */
@GameTestHolder("stardewcraft_quarry_reaper")
@PrefixGameTestTemplate(false)
public final class QuarryMineMiningGameTests {
    private static ServerPlayer miner(ServerLevel level) {
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "QuarryMiner"),
                ClientInformation.createDefault());
        player.connection = new ServerGamePacketListenerImpl(level.getServer(),
                new Connection(PacketFlow.SERVERBOUND), player, CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) {}
        };
        PlayerDataManager.getPlayerData(player).addMailFlag(CCStoryFlags.CC_CRAFTS_ROOM);
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PICKAXE.get()));
        return player;
    }

    private static String why(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        return pos.toShortString() + " " + level.getBlockState(pos).getBlock()
                + " open=" + com.stardew.craft.communitycenter.quarry.QuarryBridge.open(player)
                + " node=" + QuarryMine.node(level, pos) + " canModify=" + FarmAreaProtectionEvents.canModifyAt(player, pos)
                + " protects=" + com.stardew.craft.building.runtime.BuildingProtection.protects(level, pos);
    }

    @GameTest(template = "ring_utilities", timeoutTicks = 400)
    public static void repairedFarmMinesSurfaceAndCaveStonesWithAPickaxe(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        h.assertTrue(level != null, "Missing valley");
        var player = miner(level);
        var failures = new ArrayList<String>();
        for (int x = 160; x <= 190; x += 5) for (int z = -136; z <= -105; z += 5) {
            BlockPos stone = null;
            for (int y = 82; y >= 70 && stone == null; y--) {
                var p = new BlockPos(x, y, z);
                level.getChunk(p);
                if (level.getBlockState(p).isAir() && !level.getBlockState(p.below()).isAir()) stone = p;
            }
            if (stone == null) continue;
            var saved = level.getBlockState(stone);
            level.setBlockAndUpdate(stone, com.stardew.craft.block.ModBlocks.MINE_STONE_32.get().defaultBlockState());
            player.setPos(stone.above().getBottomCenter());
            if (!(player.gameMode.destroyBlock(stone) && level.getBlockState(stone).isAir())) failures.add("surface " + why(player, stone));
            level.setBlockAndUpdate(stone, saved);
        }
        var mine = QuarryMine.get(level);
        for (int cx = 7; cx <= 12; cx++) for (int cz = -16; cz <= -9; cz++) level.getChunk(cx, cz);
        mine.ensurePopulation(level);
        int tried = 0;
        var nodes = mine.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess())
                .getList("nodes", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (var value : nodes) {
            var cell = (net.minecraft.nbt.CompoundTag) value;
            var p = BlockPos.of(cell.getLong("pos"));
            var node = net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(net.minecraft.core.registries.Registries.BLOCK), cell.getCompound("node"));
            if (tried >= 8 || !(node.getBlock() instanceof MineStoneBlock)) continue;
            if (level.getBlockState(p) != node) level.setBlock(p, node, 2);
            if (!QuarryMine.node(level, p)) { failures.add("unowned " + why(player, p)); continue; }
            tried++;
            player.setPos(p.above().getBottomCenter());
            if (!(player.gameMode.destroyBlock(p) && level.getBlockState(p).isAir())) failures.add("cave " + why(player, p));
        }
        if (tried == 0) {
            var sample = new ArrayList<String>();
            for (int i = 0; i < Math.min(4, nodes.size()); i++) {
                var p = BlockPos.of(nodes.getCompound(i).getLong("pos"));
                sample.add(why(player, p));
            }
            failures.add("no cave stones among " + nodes.size() + " nodes " + sample);
        }
        h.assertTrue(failures.isEmpty(), "Pickaxe could not mine quarry stones: " + failures);
        h.succeed();
    }
}
