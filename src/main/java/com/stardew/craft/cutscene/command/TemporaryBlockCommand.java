package com.stardew.craft.cutscene.command;

import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Client-only cutscene prop placement. The original block state is restored at
 * event cleanup, so props can exist only during a scene.
 */
public class TemporaryBlockCommand implements EventCommand {

    private static final Map<String, SavedBlock> SAVED_BLOCKS = ServerScopedState.track("TemporaryBlockCommand.SAVED_BLOCKS", new LinkedHashMap<>());

    private final String id;
    private final String blockId;
    private final BlockPos pos;
    private final Direction facing;
    private final ResourceLocation replaces;
    private boolean done;

    public TemporaryBlockCommand(String id, String blockId, int x, int y, int z, Direction facing) {
        this(id, blockId, x, y, z, facing, null);
    }

    public TemporaryBlockCommand(String id, String blockId, int x, int y, int z, Direction facing, String replaces) {
        this.id = id;
        this.blockId = blockId;
        this.pos = new BlockPos(x, y, z);
        this.facing = facing == null ? Direction.NORTH : facing;
        this.replaces = replaces == null ? null : ResourceLocation.parse(replaces);
    }

    @Override
    public void start(EventPlayer player) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            done = true;
            return;
        }
        if (replaces != null && !replaces.equals(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()))) {
            done = true;
            return;
        }
        BlockState state = EventCommandFactory.sceneBlockState(blockId);
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        }
        if (!SAVED_BLOCKS.containsKey(id)) {
            SAVED_BLOCKS.put(id, new SavedBlock(level, pos, level.getBlockState(pos), replaces == null ? null : state));
        }
        level.setBlock(pos, state, 3);
        done = true;
    }

    @Override
    public void tick(EventPlayer player) {
    }

    @Override
    public boolean isComplete() {
        return done;
    }

    /** Use the existing door or hatch so its wood, hinge and facing match the room. */
    static void showDoor(BlockPos lower, boolean open) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        boolean hatch = level.getBlockState(lower).getBlock() instanceof TrapDoorBlock;
        for (var pos : hatch ? java.util.List.of(lower) : java.util.List.of(lower, lower.above())) {
            String key = "scene_door/" + pos.asLong();
            if (!open) {
                restore(key);
                continue;
            }
            var state = level.getBlockState(pos);
            if (!hatch && !(state.getBlock() instanceof DoorBlock)) continue;
            var opened = state.setValue(BlockStateProperties.OPEN, true);
            SAVED_BLOCKS.putIfAbsent(key, new SavedBlock(level, pos, state, opened));
            level.setBlock(pos, opened, 18);
        }
    }

    static boolean placeInAir(ClientLevel level, BlockPos pos, BlockState state) {
        var previous = level.getBlockState(pos);
        if (!previous.isAir()) return false;
        return showState(level, pos, state);
    }

    public static boolean showState(ClientLevel level, BlockPos pos, BlockState state) {
        SAVED_BLOCKS.putIfAbsent("scenery/" + pos.asLong(), new SavedBlock(level, pos, level.getBlockState(pos), state));
        return level.setBlock(pos, state, 18);
    }

    public static void restore(String id) {
        SavedBlock saved = SAVED_BLOCKS.remove(id);
        if (saved == null) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == saved.level() && level.hasChunkAt(saved.pos())
                && (saved.replacement() == null || level.getBlockState(saved.pos()) == saved.replacement())) {
            level.setBlock(saved.pos(), saved.state(), 3);
        }
    }

    public static void restoreAll() {
        for (String id : java.util.List.copyOf(SAVED_BLOCKS.keySet())) {
            restore(id);
        }
    }

    private record SavedBlock(ClientLevel level, BlockPos pos, BlockState state, BlockState replacement) {
    }
}
