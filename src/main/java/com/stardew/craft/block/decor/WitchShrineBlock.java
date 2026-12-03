package com.stardew.craft.block.decor;

import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

public final class WitchShrineBlock extends MapDecorStaticBlock {
    public static final BooleanProperty UPPER = BooleanProperty.create("upper");

    public enum Shrine {
        MEMORY("memory", Shapes.or(Block.box(0, 0, -6, 16, 6, 21),
                Block.box(2, 6, 8, 14, 31, 19), Block.box(-11, 13, 10, 27, 19, 15))),
        SELFISHNESS("selfishness", Shapes.or(Block.box(0, 0, -6, 16, 6, 21),
                Block.box(2, 6, 8, 14, 31, 19), Block.box(-6, 19, 8, 2, 29, 12),
                Block.box(7, 31, 12, 12, 36, 16))),
        NIGHT_TERRORS("night_terrors", Shapes.or(Block.box(0, 0, -6, 16, 6, 21),
                Block.box(2, 6, 8, 14, 31, 19), Block.box(13, 17, 8, 21, 23, 13),
                Block.box(18.5, 22, 9, 20, 40, 11)));

        private final String id;
        private final VoxelShape stone;

        Shrine(String id, VoxelShape stone) {
            this.id = id;
            this.stone = stone.optimize();
        }
    }

    private final Shrine shrine;

    public WitchShrineBlock(Properties properties, Shrine shrine) {
        super(properties, "stardewcraft:block/witch_hut/" + shrine.id + "_shrine/"
                + (shrine == Shrine.MEMORY ? "shrine" : "base"));
        this.shrine = shrine;
        registerDefaultState(defaultBlockState().setValue(UPPER, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPPER);
    }

    @Override
    protected BlockState extensionState(BlockState main, BlockPos offset) {
        return super.extensionState(main, offset).setValue(UPPER, offset.equals(BlockPos.ZERO.above()));
    }

    @Override
    protected VoxelShape canonicalShape() {
        return shrine.stone;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (player.isSpectator()) return InteractionResult.PASS;
        if (shrine == Shrine.NIGHT_TERRORS) {
            if (player instanceof ServerPlayer reader)
                com.stardew.craft.world.NightTerrorsShrine.ask(reader, pos);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player instanceof ServerPlayer reader) {
            if (shrine == Shrine.MEMORY && NpcFriendshipDataManager.get(reader.serverLevel()).hasDivorced(reader.getUUID())) {
                com.stardew.craft.npc.runtime.MarriageMemoryShrine.ask(reader, pos);
                return InteractionResult.SUCCESS;
            }
            if (shrine == Shrine.SELFISHNESS && com.stardew.craft.npc.runtime.ChildrenShrine.ask(reader,pos))
                return InteractionResult.SUCCESS;
            ObjectDialogueService.show(reader, "stardewcraft.witch_hut." + shrine.id + "_shrine_inactive");
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of();
    }
}
