package com.stardew.craft.festival;

import com.stardew.craft.floor.SurfaceFloorData.Cover;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;

public record FestivalMapPatchEntry(
    BlockPos relativePos,
    BlockState baseState,
    BlockState festivalState,
    CompoundTag baseBlockEntityTag,
    CompoundTag festivalBlockEntityTag,
    Cover festivalFloor
) {
    public FestivalMapPatchEntry(BlockPos relativePos, BlockState baseState, BlockState festivalState,
                                 CompoundTag baseBlockEntityTag, CompoundTag festivalBlockEntityTag) {
        this(relativePos, baseState, festivalState, baseBlockEntityTag, festivalBlockEntityTag, null);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putIntArray("Pos", new int[] { relativePos.getX(), relativePos.getY(), relativePos.getZ() });
        tag.putString("BaseState", SchematicSnapshot.formatBlockState(baseState));
        tag.putString("FestivalState", SchematicSnapshot.formatBlockState(festivalState));
        if (baseBlockEntityTag != null && !baseBlockEntityTag.isEmpty()) {
            tag.put("BaseBlockEntity", baseBlockEntityTag.copy());
        }
        if (festivalBlockEntityTag != null && !festivalBlockEntityTag.isEmpty()) {
            tag.put("FestivalBlockEntity", festivalBlockEntityTag.copy());
        }
        if (festivalFloor != null) tag.put("FestivalFloor", festivalFloor.save());
        return tag;
    }

    static FestivalMapPatchEntry load(CompoundTag tag) {
        int[] pos = tag.getIntArray("Pos");
        if (pos.length != 3) {
            throw new IllegalArgumentException("Missing patch entry coordinates");
        }
        BlockPos relativePos = new BlockPos(pos[0], pos[1], pos[2]);
        CompoundTag baseBlockEntity = tag.contains("BaseBlockEntity", Tag.TAG_COMPOUND) ? tag.getCompound("BaseBlockEntity") : null;
        CompoundTag festivalBlockEntity = tag.contains("FestivalBlockEntity", Tag.TAG_COMPOUND) ? tag.getCompound("FestivalBlockEntity") : null;
        return new FestivalMapPatchEntry(
            relativePos,
            savedBlockState(tag.getString("BaseState")),
            savedBlockState(tag.getString("FestivalState")),
            baseBlockEntity,
            festivalBlockEntity,
            tag.contains("FestivalFloor") ? Cover.readRequired(tag.getCompound("FestivalFloor")) : null
        );
    }

    private static BlockState savedBlockState(String value) {
        // Snapshots saved before the plaza and furniture trees gained separate sizes.
        if (value.startsWith("stardewcraft:winter_star_tree[facing=")) {
            value = value.replace("[facing=", "[centerpiece=false,facing=");
        }
        if (value.equals("stardewcraft:forage_coral") || value.equals("stardewcraft:forage_sea_urchin")) {
            value += "[waterlogged=false]";
        }
        BlockState state = SchematicSnapshot.parseBlockState(value);
        // Persisted snapshots are written by formatBlockState. A missing block or
        // property otherwise silently decodes as air or the block's default.
        if (!SchematicSnapshot.formatBlockState(state).equals(value)) {
            throw new IllegalArgumentException("Unavailable saved block state " + value);
        }
        return state;
    }
}