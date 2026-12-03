package com.stardew.craft.communitycenter.reward;

import com.stardew.craft.api.v1.internal.communitycenter.StardewCommunityCenterRewardRegistry;
import com.stardew.craft.api.v1.internal.communitycenter.StardewCommunityCenterVariantRegistry;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.block.CommunityBulletinBoardBlock;
import com.stardew.craft.communitycenter.block.CommunityRewardsChestBlock;
import com.stardew.craft.communitycenter.data.BundleDefinition;
import com.stardew.craft.communitycenter.network.BundleClaimRewardPayload;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.interior.PlayerInteriorAllocator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import java.util.UUID;

/** SDV CommunityCenter.checkForMissedRewards: completed areas only; the saved reward owns its contents. */
public final class MissedRewardsService {
    private MissedRewardsService() {}
    // CommunityCenter.missedRewardsChestTile (22, 10), beside the Junimo hut on the hall floor.
    public static final List<BlockPos> OFFSETS = List.of(new BlockPos(22, 1, 10), new BlockPos(22, 1, 11), new BlockPos(22, 1, 9));
    private static final List<BlockPos> LEGACY_OFFSETS = List.of(new BlockPos(12, 3, 36), new BlockPos(12, 3, 39), new BlockPos(12, 3, 33));

    public static List<BundleDefinition> available(ServerPlayer player) {
        if (player == null) return List.of();
        return available(player.serverLevel(), player.getUUID());
    }
    public static List<BundleDefinition> available(ServerLevel level, UUID owner) {
        var data = CommunityCenterSavedData.get(level);
        return StardewCommunityCenterVariantRegistry.all(owner).stream()
                .filter(def -> def.areaId() >= 0 && def.areaId() <= 5 && data.isAreaComplete(owner,def.areaId())
                        && data.isRewardAvailable(owner,def.bundleId())).toList();
    }
    public static ItemStack rewardStack(ServerPlayer player, BundleDefinition definition) {
        if (player == null) return ItemStack.EMPTY;
        var data = CommunityCenterSavedData.get(player.serverLevel());
        if (!data.isRewardAvailable(player.getUUID(),definition.bundleId())) return ItemStack.EMPTY;
        if (data.hasRewardSnapshot(player.getUUID(),definition.bundleId()))
            return data.remainingReward(player.getUUID(),definition.bundleId(),player.level().registryAccess());
        var reward = StardewCommunityCenterRewardRegistry.resolve(player,definition.bundleId(),definition.rewardString(),
                BundleClaimRewardPayload.parseRewardString(definition.rewardString()));
        // Unknown/addon rewards remain unclaimed, rather than being erased as an empty stack.
        if (!reward.isEmpty()) data.storeRewardRemainder(player.getUUID(),definition.bundleId(),reward,player.level().registryAccess());
        return reward.copy();
    }
    public static void ensureForPlayer(ServerPlayer player) {
        var level = player.serverLevel();
        UUID owner = CommunityBulletinBoardBlock.owner(level,player.blockPosition());
        if (!com.stardew.craft.communitycenter.state.CommunityCenterOwnership.shares(player.getUUID(), owner)) return;
        ensure(level,owner,PlayerInteriorAllocator.get(level).getCCOrigin(owner));
    }
    public static void ensure(ServerLevel level, UUID owner, BlockPos origin) {
        // Previous room versions may still have a generated bag. Its contents live in farm progress.
        for (BlockPos offset : LEGACY_OFFSETS) {
            var pos = origin.offset(offset);
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (state.is(ModBlocks.COMMUNITY_REWARDS_CHEST.get()) && state.getValue(CommunityRewardsChestBlock.SCENE)) {
                level.removeBlock(pos, false);
            }
        }
        boolean needed = !available(level,owner).isEmpty();
        BlockPos existing = null;
        for (BlockPos offset : OFFSETS) {
            var pos = origin.offset(offset);
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (state.is(ModBlocks.COMMUNITY_REWARDS_CHEST.get()) && state.getValue(CommunityRewardsChestBlock.SCENE)) {
                if (!needed || existing != null) {
                    level.removeBlock(pos,false); sparkle(level,pos);
                } else existing = pos;
            }
        }
        if (!needed || existing != null) return;
        for (BlockPos offset : OFFSETS) {
            var pos = origin.offset(offset);
            if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos) || level.isOutsideBuildHeight(pos)) continue;
            if (!level.isEmptyBlock(pos) || !level.getFluidState(pos).isEmpty() || level.getBlockEntity(pos) != null
                    || !level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP)) continue;
            var state = ModBlocks.COMMUNITY_REWARDS_CHEST.get().defaultBlockState()
                    .setValue(CommunityRewardsChestBlock.SCENE,true).setValue(CommunityRewardsChestBlock.FACING,Direction.EAST);
            if (!level.isUnobstructed(state,pos,net.minecraft.world.phys.shapes.CollisionContext.empty())) continue;
            if (level.setBlock(pos,state,3)) sparkle(level,pos);
            return;
        }
    }
    private static void sparkle(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,pos.getX()+.5,pos.getY()+.4,pos.getZ()+.5,6,.25,.2,.25,0);
    }
}
