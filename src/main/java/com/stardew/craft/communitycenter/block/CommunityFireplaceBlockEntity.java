package com.stardew.craft.communitycenter.block;

import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.interior.PlayerInteriorAllocator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import java.util.UUID;
import javax.annotation.Nullable;

/** The built-in plaque uses the existing authoritative CC progress and star-placement suppression. */
public final class CommunityFireplaceBlockEntity extends StarPlaqueBlockEntity {
    public CommunityFireplaceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COMMUNITY_FIREPLACE.get(), pos, state);
    }

    @Override protected @Nullable UUID progressOwner(ServerLevel level) {
        // Ordinary furniture outside a CC never borrows the old global/legacy player's stars.
        return PlayerInteriorAllocator.get(level).findCCOwner(worldPosition);
    }

    public AABB getRenderBoundingBox() {
        var state = getBlockState();
        var last = worldPosition.offset(CommunityFireplaceBlock.rotateOffset(new BlockPos(3, 4, 0), state.getValue(CommunityFireplaceBlock.FACING)));
        return new AABB(Math.min(worldPosition.getX(), last.getX()), worldPosition.getY(), Math.min(worldPosition.getZ(), last.getZ()),
                Math.max(worldPosition.getX(), last.getX()) + 1, worldPosition.getY() + 5, Math.max(worldPosition.getZ(), last.getZ()) + 1);
    }
}
