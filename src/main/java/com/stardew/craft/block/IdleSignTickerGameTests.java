package com.stardew.craft.block;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Signs keep a ticker only while a player may edit them. The editor must still be cleared on the first tick the
 * player is gone or out of reach, and kept while they stay close, as with vanilla's always-on ticker.
 */
@GameTestHolder("stardewcraft_perf_bench")
@PrefixGameTestTemplate(false)
public final class IdleSignTickerGameTests {
    private IdleSignTickerGameTests() {}

    @GameTest(templateNamespace = "stardewcraft_farmhouse_exterior", template = "empty", timeoutTicks = 200)
    public static void signTickerFollowsItsEditor(GameTestHelper helper) {
        BlockPos standing = new BlockPos(1, 2, 1);
        BlockPos hanging = new BlockPos(3, 2, 1);
        helper.setBlock(standing, Blocks.OAK_SIGN);
        helper.setBlock(hanging.above(), Blocks.STONE);
        helper.setBlock(hanging, Blocks.OAK_HANGING_SIGN);
        var signs = List.of(sign(helper, standing), sign(helper, hanging));
        for (var sign : signs) helper.assertFalse(hasLiveTicker(helper.getLevel(), sign), "Sign without an editor kept a ticker");

        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "sign_editor"));
        helper.getLevel().addNewPlayer(player);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(2, 2, 2))));
        UUID absent = UUID.randomUUID();
        signs.get(0).setAllowedPlayerEditor(player.getUUID());
        signs.get(1).setAllowedPlayerEditor(absent);
        for (var sign : signs) helper.assertTrue(hasLiveTicker(helper.getLevel(), sign), "Sign with an editor got no ticker");

        helper.startSequence()
                .thenIdle(1)
                .thenExecute(() -> {
                    helper.assertTrue(player.getUUID().equals(signs.get(0).getPlayerWhoMayEdit()), "Nearby editor was cleared");
                    helper.assertTrue(signs.get(1).getPlayerWhoMayEdit() == null, "Absent editor survived a tick");
                    helper.assertFalse(hasLiveTicker(helper.getLevel(), signs.get(1)), "Cleared sign kept its ticker");
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(player.getUUID().equals(signs.get(0).getPlayerWhoMayEdit()), "Nearby editor was cleared later");
                    player.setPos(player.position().add(0, 0, 40));
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    helper.assertTrue(signs.get(0).getPlayerWhoMayEdit() == null, "Distant editor survived a tick");
                    helper.assertFalse(hasLiveTicker(helper.getLevel(), signs.get(0)), "Sign kept its ticker after its editor left");
                    signs.get(0).setAllowedPlayerEditor(player.getUUID());
                    helper.assertTrue(hasLiveTicker(helper.getLevel(), signs.get(0)), "Sign did not regain a ticker");
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    helper.assertTrue(signs.get(0).getPlayerWhoMayEdit() == null, "Out-of-reach editor survived a tick");
                    helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                })
                .thenSucceed();
    }

    private static SignBlockEntity sign(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof SignBlockEntity sign) return sign;
        throw new IllegalStateException("No sign at " + pos);
    }

    private static boolean hasLiveTicker(Level level, SignBlockEntity sign) {
        for (String name : new String[] {"blockEntityTickers", "pendingBlockEntityTickers"}) {
            for (Object entry : tickers(level, name)) {
                if (entry instanceof TickingBlockEntity ticker && !ticker.isRemoved() && ticker.getPos().equals(sign.getBlockPos())) return true;
            }
        }
        return false;
    }

    private static List<?> tickers(Level level, String name) {
        try {
            Field field = Level.class.getDeclaredField(name);
            field.setAccessible(true);
            return (List<?>) field.get(level);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
