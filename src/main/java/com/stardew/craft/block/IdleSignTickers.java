package com.stardew.craft.block;

import com.stardew.craft.mixin.LevelChunkTickerInvoker;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Vanilla's sign ticker does nothing unless the sign has a player allowed to edit it: it then clears that player once
 * they leave or move out of reach. The editor is never saved and is only set while the sign is in a loaded chunk, so
 * registering the ticker only while an editor exists runs exactly the same ticks that do anything.
 */
public final class IdleSignTickers {
    private static final Set<Class<?>> VANILLA_TICKER_OWNERS = Set.of(SignBlock.class, CeilingHangingSignBlock.class, WallHangingSignBlock.class);
    private static final Map<Class<?>, Boolean> VANILLA_TICKER = new ConcurrentHashMap<>();

    private IdleSignTickers() {}

    /** True when this block entity is a sign with no editor whose block uses vanilla's sign ticker. */
    public static boolean idle(BlockEntity blockEntity, BlockState state) {
        return blockEntity instanceof SignBlockEntity sign
                && sign.getPlayerWhoMayEdit() == null
                && (sign.getType() == BlockEntityType.SIGN || sign.getType() == BlockEntityType.HANGING_SIGN)
                && VANILLA_TICKER.computeIfAbsent(state.getBlock().getClass(), IdleSignTickers::usesVanillaTicker);
    }

    /** Re-evaluates the ticker of a sign that sits in its loaded chunk. */
    public static void refresh(SignBlockEntity sign) {
        Level level = sign.getLevel();
        if (level == null || sign.isRemoved()) return;
        var pos = sign.getBlockPos();
        if (level.getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false) instanceof LevelChunk chunk
                && chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK) == sign) {
            ((LevelChunkTickerInvoker) chunk).stardewcraft$updateBlockEntityTicker(sign);
        }
    }

    private static boolean usesVanillaTicker(Class<?> blockClass) {
        if (!SignBlock.class.isAssignableFrom(blockClass)) return false;
        for (Class<?> type = blockClass; type != null && type != Block.class; type = type.getSuperclass()) {
            for (var method : type.getDeclaredMethods()) {
                if (method.getName().equals("getTicker") && method.getParameterCount() == 3) {
                    return VANILLA_TICKER_OWNERS.contains(type);
                }
            }
        }
        return false;
    }
}
