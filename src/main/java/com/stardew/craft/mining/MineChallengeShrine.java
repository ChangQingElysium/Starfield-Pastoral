package com.stardew.craft.mining;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.mine.SkullLobbyAssemblyBlock;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.MineShrineConfirmation;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** The shrine and its blue fires belong to one farm's physical bottom room. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class MineChallengeShrine {
    public static final int FLOOR = 120;
    public static final String TEXT = "ginger.qi.mine_shrine.";
    private static final Direction FACING = Direction.SOUTH;
    private static final Map<UUID, Prompt> prompts = new HashMap<>();

    private record Prompt(UUID id, BlockPos target, MineFloorAddress room, int day, Action action) {}
    enum Action { LOCKED, QI_CHALLENGE, PENDING, ASK_TO_ENABLE, ASK_TO_DISABLE }

    private MineChallengeShrine() {}

    static Action action(DangerousMineData.Mine mine, int day) {
        if (mine == null || !mine.shrineRevealed()) return Action.LOCKED;
        if (mine.inChallenge(day)) return Action.QI_CHALLENGE;
        if (!mine.shrineUnlocked(day)) return Action.LOCKED;
        if (mine.shrinePending(day)) return Action.PENDING;
        return mine.shrineOn(day) ? Action.ASK_TO_DISABLE : Action.ASK_TO_ENABLE;
    }

    static boolean lit(DangerousMineData.Mine mine, int day) {
        return mine.shrineOn(day) ^ mine.shrinePending(day);
    }

    static BlockPos root(OrdinaryMineLayout layout, MineFloorAddress room) {
        return layout.position(room, 10, 6);
    }

    static boolean isPart(OrdinaryMineLayout layout, MineFloorAddress room, BlockPos pos) {
        if (room.number() != FLOOR || room.wing() == 0) return false;
        BlockPos root = root(layout, room);
        return root.getZ() == pos.getZ() && Math.abs(root.getX() - pos.getX()) <= 1
                && pos.getY() >= root.getY() && pos.getY() <= root.getY() + 1;
    }

    static void refresh(ServerLevel level, MineFloorAddress room) {
        if (room.number() != FLOOR || room.wing() == 0) return;
        var registry = DangerousMineData.get(level.getServer());
        var farm = registry.farm(registry.owner(room.wing()));
        if (farm != null) refresh(level, room, farm.mines());
    }

    static void refresh(ServerLevel level, MineFloorAddress room, DangerousMineData.Mine mine) {
        if (!mine.shrineRevealed()) return;
        var altar = ModBlocks.MINE_CHALLENGE_SHRINE.get();
        var root = root(OrdinaryMineLayout.load(level, room), room);
        var base = altar.defaultBlockState().setValue(SkullLobbyAssemblyBlock.FACING, FACING)
                .setValue(SkullLobbyAssemblyBlock.LIT, lit(mine, StardewTimeManager.get().getAbsoluteDay()));
        for (int section = 0; section < altar.sectionCount(); section++) {
            var pos = altar.sectionAt(root, FACING, section);
            var old = level.getBlockState(pos);
            if (!old.isAir() && (!old.is(altar) || !altar.anchor(old, pos).equals(root))) {
                StardewCraft.LOGGER.warn("Occupied mine challenge shrine section at {} in {}", pos, room);
                return;
            }
        }
        for (int section = 0; section < altar.sectionCount(); section++) {
            var pos = altar.sectionAt(root, FACING, section);
            var next = base.setValue(SkullLobbyAssemblyBlock.SECTION, section);
            if (level.getBlockState(pos) != next) level.setBlock(pos, next, Block.UPDATE_CLIENTS);
        }
    }

    private static DangerousMineData.Mine reachable(ServerPlayer player, BlockPos pos, MineFloorAddress room) {
        if (player.level().dimension() != ModMiningDimensions.STARDEW_MINING || !player.isAlive() || player.isSpectator()
                || !PortEntities.canInteractWithBlock(player, pos, 0) || room.number() != FLOOR
                || !MineFloorAddress.at(pos).equals(room) || !DangerousMines.canUseRoom(player, room)) return null;
        var farm = DangerousMines.stateFor(player);
        if (farm == null || farm.wing() != room.wing()) return null;
        var level = player.serverLevel();
        var state = level.getBlockState(pos);
        var altar = ModBlocks.MINE_CHALLENGE_SHRINE.get();
        var layout = OrdinaryMineLayout.load(level, room);
        if (!state.is(altar) || state.getValue(SkullLobbyAssemblyBlock.FACING) != FACING
                || !isPart(layout, room, pos) || !altar.anchor(state, pos).equals(root(layout, room))) return null;
        return farm.mines();
    }

    public static boolean use(ServerPlayer player, BlockPos pos) {
        var room = MineFloorAddress.at(player.blockPosition());
        var mine = reachable(player, pos, room);
        if (mine == null) return false;
        int day = StardewTimeManager.get().getAbsoluteDay();
        var action = action(mine, day);
        switch (action) {
            case LOCKED, QI_CHALLENGE -> ObjectDialogueService.show(player, TEXT + "locked");
            case PENDING -> ObjectDialogueService.show(player, TEXT + "pending");
            case ASK_TO_ENABLE, ASK_TO_DISABLE -> {
                var prompt = new Prompt(UUID.randomUUID(), pos.immutable(), room, day, action);
                prompts.put(player.getUUID(), prompt);
                PacketDistributor.sendToPlayer(player, new MineShrineConfirmation.Open(prompt.id(), action == Action.ASK_TO_ENABLE));
            }
        }
        return true;
    }

    public static void confirm(ServerPlayer player, UUID id, boolean accepted) {
        var prompt = prompts.get(player.getUUID());
        if (prompt == null || !prompt.id().equals(id)) return;
        prompts.remove(player.getUUID());
        int day = StardewTimeManager.get().getAbsoluteDay();
        if (!accepted || day != prompt.day() || !prompt.room().equals(MineFloorAddress.at(player.blockPosition()))) return;
        var mine = reachable(player, prompt.target(), prompt.room());
        if (mine == null || action(mine, day) != prompt.action() || !mine.toggleTomorrow(day)) return;
        DangerousMineData.get(player.server).setDirty();
        refresh(player.serverLevel(), prompt.room(), mine);
        player.serverLevel().playSound(null, prompt.target(), ModSounds.FIREBALL.get(), SoundSource.BLOCKS, 1, 1);
        ObjectDialogueService.show(player, TEXT + "queued");
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        prompts.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        prompts.remove(event.getEntity().getUUID());
    }
}
