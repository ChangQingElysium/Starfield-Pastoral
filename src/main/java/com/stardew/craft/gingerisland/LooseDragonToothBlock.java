package com.stardew.craft.gingerisland;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.ForagingProfessionRules;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.SkillType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The spawned object (O)852 has normal quality even for a Botanist. */
public final class LooseDragonToothBlock extends Block {
    public LooseDragonToothBlock(Properties properties) { super(properties); }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return ModelVoxelShapeCache.requiredShape("stardewcraft:block/ginger_island/volcano_dragon_tooth");
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer visitor) {
            if (!visitor.isAlive() || visitor.isSpectator() || !IslandContext.canModifyAt(visitor,pos)) {
                return InteractionResult.PASS;
            }
            var inventory = visitor.getInventory();
            var tooth = new ItemStack(ModItems.DRAGON_TOOTH.get());
            if (inventory.getFreeSlot() < 0 && inventory.getSlotWithRemainingSpace(tooth) < 0) return InteractionResult.FAIL;
            if (!inventory.add(tooth)) return InteractionResult.FAIL;
            level.removeBlock(pos,false);
            if (ForagingProfessionRules.applyGatherer(visitor,1,level.random.nextDouble()) > 1
                    && inventory.add(new ItemStack(ModItems.DRAGON_TOOTH.get()))) {
                PlayerStardewDataAPI.addExperience(visitor,SkillType.FORAGING,7);
            }
            level.playSound(null,pos,SoundEvents.ITEM_PICKUP,SoundSource.PLAYERS,.7F,1F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
