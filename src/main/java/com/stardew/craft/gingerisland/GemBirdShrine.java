package com.stardew.craft.gingerisland;

import com.stardew.craft.blockentity.GingerIslandGemPedestalBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.gingerisland.GingerIslandStateDecorBlock.Gem;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.network.payload.MagicWarpFlashPayload;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** IslandShrine's four compass pedestals in the authored eastern grove. */
@EventBusSubscriber(modid = "stardewcraft")
public final class GemBirdShrine {
    public static final BlockPos SHRINE = new BlockPos(247, 63, 1849);
    public static final List<BlockPos> STANDS = List.of(new BlockPos(247, 63, 1851), new BlockPos(247, 63, 1855),
            new BlockPos(250, 63, 1853), new BlockPos(244, 63, 1853));
    public static final String REWARD = "IslandShrinePuzzle";

    private GemBirdShrine() {}

    public static boolean isStand(Level level, BlockPos pos) {
        return level != null && island(level) && STANDS.contains(pos.subtract(IslandInstanceSlots.translation(level, pos)));
    }

    static boolean isShrine(Level level, BlockPos pos) {
        return island(level) && SHRINE.equals(pos.subtract(IslandInstanceSlots.translation(level, pos)));
    }

    private static boolean island(Level level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }

    public static Gem[] combination(long seed) {
        Gem[] gems = {Gem.EMERALD, Gem.AQUAMARINE, Gem.RUBY, Gem.AMETHYST, Gem.TOPAZ};
        var random = StardewDeterministicRandom.createFromDoubles(seed, 0, 0, 0, 0);
        for (int i = gems.length - 1; i > 0; i--) {
            int swap = random.nextInt(i + 1);
            Gem gem = gems[i];
            gems[i] = gems[swap];
            gems[swap] = gem;
        }
        return gems;
    }

    static boolean locked(Level level, BlockPos pos) {
        return isStand(level, pos) && level instanceof ServerLevel server
                && IslandContext.farmInstance(level, pos)
                        .map(id -> GoldenWalnutData.get(server.getServer(), id).isCollected(REWARD)).orElse(true);
    }

    @SubscribeEvent public static void visit(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
        if (level.dimension() == ModDimensions.STARDEW_VALLEY) {
            if (level.hasNearbyAlivePlayer(247.5, 64, 1853.5, 14)) evaluate(level);
        } else if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            var seen = new java.util.HashSet<BlockPos>();
            for (var player : level.players()) {
                var offset = IslandInstanceSlots.translation(level, player.blockPosition());
                if (IslandInstanceSlots.get(level.getServer()).owner(player.blockPosition()).isEmpty() || !seen.add(offset)) continue;
                if (level.hasNearbyAlivePlayer(247.5 + offset.getX(), 64 + offset.getY(), 1853.5 + offset.getZ(), 14))
                    evaluate(level, offset);
            }
        }
    }

    static void evaluate(ServerLevel level) {
        evaluate(level, BlockPos.ZERO);
    }

    static void evaluate(ServerLevel level, BlockPos offset) {
        var shrine = SHRINE.offset(offset);
        if (!level.hasChunkAt(shrine)) return;
        var state = level.getBlockState(shrine);
        if (!state.is(GingerIslandBlocks.get("ginger_gem_shrine_assembly"))) return;
        var owner = IslandContext.farmInstance(level, shrine);
        if (owner.isEmpty()) return;
        AuthoredEastJungle.clearShrineCrown(level, offset);
        var data = GoldenWalnutData.get(level.getServer(), owner.get());
        var block = (GingerIslandStateDecorBlock) state.getBlock();
        if (data.isCollected(REWARD) && state.getValue(GingerIslandStateDecorBlock.SOLVED)) {
            data.flushShrineWalnuts(() -> WalnutDebris.tryReward(level, shrine.south().above(), 1, owner));
            return;
        }
        var pedestals = new GingerIslandGemPedestalBlockEntity[4];
        var gems = combination(level.getServer().overworld().getSeed());
        for (int i = 0; i < STANDS.size(); i++) {
            var pos = STANDS.get(i).offset(offset);
            if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof GingerIslandGemPedestalBlockEntity pedestal)
                    || !IslandContext.farmInstance(level, pos).equals(owner)) return;
            if (!data.isCollected(REWARD) && GingerIslandGemPedestalBlock.gemFor(pedestal.offering()) != gems[i]) return;
            pedestals[i] = pedestal;
        }
        var parts = block.placementPositions(shrine, state.getValue(GingerIslandStateDecorBlock.FACING));
        for (var pos : parts) if (!level.hasChunkAt(pos)) return;
        boolean first = data.finishGemShrine();
        for (var pedestal : pedestals) if (!pedestal.offering().isEmpty()) pedestal.clearOffering();
        for (var pos : parts) {
            var part = level.getBlockState(pos);
            if (part.is(block)) level.setBlock(pos, part.setValue(GingerIslandStateDecorBlock.SOLVED, true), 2);
        }
        if (first) {
            level.playSound(null, shrine, ModSounds.PARROT_WORK_COMPLETE.get(), SoundSource.BLOCKS, .85F, 1);
            level.playSound(null, shrine, ModSounds.SECRET1.get(), SoundSource.BLOCKS, 1, 1);
            for (var player : level.players()) if (shrine.closerToCenterThan(player.position(), 14))
                PacketDistributor.sendToPlayer(player, new MagicWarpFlashPayload((byte) 0));
        }
        data.flushShrineWalnuts(() -> WalnutDebris.tryReward(level, shrine.south().above(), 1, owner));
    }
}
