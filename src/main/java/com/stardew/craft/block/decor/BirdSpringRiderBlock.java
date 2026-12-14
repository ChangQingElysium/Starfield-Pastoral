package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.blockentity.PlaygroundBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import javax.annotation.Nullable;

public final class BirdSpringRiderBlock extends PlaygroundBlock {
    public enum Finish {
        PURPLE, CORAL, JADE, GOLD;

        private static final Finish[] ORDER = values();

        public static Finish fromId(int id) {
            return id >= 0 && id < ORDER.length ? ORDER[id] : PURPLE;
        }

        public Finish next() {
            return ORDER[(ordinal() + 1) % ORDER.length];
        }
    }

    public BirdSpringRiderBlock(Properties properties) {
        super(properties, "bird_spring_rider");
    }

    public InteractionResult brush(Level level, BlockPos pos, BlockState state, Player player) {
        var root = findMainPos(level, pos, state);
        if (root == null) return InteractionResult.FAIL;
        if (player instanceof ServerPlayer serverPlayer) {
            if (!canPaintFurniture(serverPlayer, root)
                    || !(level.getBlockEntity(root) instanceof PlaygroundBlockEntity bird)) return InteractionResult.FAIL;
            bird.setRiderFinish(bird.riderFinish().next());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof PlaygroundBlockEntity bird) {
            var data = PortItemData.getOrDefault(stack, DataComponents.CUSTOM_MODEL_DATA, CustomModelData.DEFAULT);
            bird.setRiderFinish(Finish.fromId(data.value()));
        }
    }

    private ItemStack packed(@Nullable BlockEntity entity) {
        ItemStack stack = new ItemStack(this);
        if (entity instanceof PlaygroundBlockEntity bird && bird.riderFinish() != Finish.PURPLE)
            PortItemData.set(stack, DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(bird.riderFinish().ordinal()));
        return stack;
    }

    @Override
    public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos main = findMainPos(level, pos, state);
        return packed(main == null ? null : level.getBlockEntity(main));
    }

    @Override
    protected ItemStack extensionRemovalDrop(Level level, BlockPos mainPos) {
        return packed(level.getBlockEntity(mainPos));
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN
                ? List.of(packed(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY))) : List.of();
    }
}
