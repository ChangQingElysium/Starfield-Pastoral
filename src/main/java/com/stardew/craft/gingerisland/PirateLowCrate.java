package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.ChairBlock;
import com.stardew.craft.entity.seat.SofaSeatEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Buildings tile 45. The east bank exchanges one crate for a stool and clears a second site. */
public final class PirateLowCrate extends MapDecorStaticBlock {
    private static final BlockPos SOUTH_CRATE = new BlockPos(268, 50, 1913);
    private static final BlockPos SWAP_SITE = new BlockPos(265, 50, 1903);
    private static final BlockPos QUIET_SITE = new BlockPos(268, 50, 1907);

    private static Properties sceneWood() {
        return Properties.of().noOcclusion().sound(SoundType.WOOD).strength(-1, 3600000)
                .noLootTable().pushReaction(PushReaction.BLOCK);
    }

    public PirateLowCrate() {
        super(sceneWood(), "stardewcraft:block/ginger_island/pirate_low_crate");
    }

    public static ChairBlock sceneStool() {
        return new ChairBlock(sceneWood(), "stardewcraft:block/ginger_island/pirate_square_stool", 10.0 / 16) {
            @Override public String getDescriptionId() {
                return GingerIslandBlocks.get("ginger_pirate_square_stool").getDescriptionId();
            }
        };
    }

    void updateRoom(ServerLevel level, boolean party) {
        updateRoom(level, BlockPos.ZERO, party);
    }

    void updateRoom(ServerLevel level, BlockPos offset, boolean party) {
        // This permanent crate identifies a template with the two authored sites. Older coves retain their layout.
        var southCrate = SOUTH_CRATE.offset(offset);
        if (!level.hasChunkAt(southCrate) || !level.isPositionEntityTicking(southCrate) || !level.getBlockState(southCrate).is(this)) return;
        var crate = defaultBlockState().setValue(FACING, Direction.EAST);
        var stool = ModBlocks.PIRATE_BANK_STOOL.get().defaultBlockState().setValue(FACING, Direction.EAST);
        var air = Blocks.AIR.defaultBlockState();
        swap(level, SWAP_SITE.offset(offset), party ? stool : crate, party ? crate : stool);
        swap(level, QUIET_SITE.offset(offset), party ? crate : air, party ? air : crate);
    }

    private static void swap(ServerLevel level, BlockPos pos, BlockState expected, BlockState next) {
        if (!level.hasChunkAt(pos) || !level.isPositionEntityTicking(pos) || level.getBlockState(pos) != expected) return;
        if (!next.isAir() && (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                || !level.isUnobstructed(next, pos, CollisionContext.empty()))) return;
        if (expected.is(ModBlocks.PIRATE_BANK_STOOL.get()) && !level.getEntitiesOfClass(SofaSeatEntity.class,
                new AABB(pos).inflate(.4), seat -> seat.isVehicle() && seat.getSofaPos().equals(pos)).isEmpty()) return;
        level.setBlockAndUpdate(pos, next);
    }
}
