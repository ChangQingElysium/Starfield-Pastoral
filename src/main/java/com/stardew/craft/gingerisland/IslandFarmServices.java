package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.MailboxBlock;
import com.stardew.craft.blockentity.MailboxBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mail.MailService;
import com.stardew.craft.warp.ObeliskWarpService;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/** Fixed facilities on the west side of the authored island. */
public final class IslandFarmServices {
    public static final BlockPos MAILBOX = new BlockPos(138, 60, 1878);
    public static final BlockPos OBELISK = new BlockPos(126, 60, 1876);
    private static final UUID BUILDER_MAILBOX = UUID.fromString("a33a08dd-d119-47a8-84e8-2106effebd79");

    private static MapDecorStaticBlock block(boolean mail) {
        return mail ? (MapDecorStaticBlock) ModBlocks.MAILBOX.get()
                : (MapDecorStaticBlock) GingerIslandBlocks.get("ginger_farm_return_obelisk");
    }

    static boolean ready(ServerLevel level, boolean mail) {
        return ready(level, BlockPos.ZERO, mail);
    }

    /** {@code offset} is the island instance site translation (zero for the authored copy). */
    static boolean ready(ServerLevel level, BlockPos offset, boolean mail) {
        var block = block(mail);
        var base = (mail ? MAILBOX : OBELISK).offset(offset);
        if (!level.getBlockState(base.below()).is(ModBlocks.GRASS_BLOCK.get())) return false;
        if (mail && level.getBlockEntity(base) instanceof MailboxBlockEntity box) {
            return level.getBlockState(base).is(block)
                    && level.getBlockState(base).getValue(MapDecorStaticBlock.FACING) == Direction.SOUTH
                    && BUILDER_MAILBOX.equals(box.getOwnerUUID()) && !box.isSystemBlock();
        }
        for (BlockPos cell : block.placementPositions(base, mail ? Direction.SOUTH : Direction.NORTH)) {
            if (!level.hasChunkAt(cell) || !level.isEmptyBlock(cell)
                    || !level.getEntities((Entity) null, new AABB(cell), e -> e.isAlive() && !e.isSpectator()
                    && e.blocksBuilding).isEmpty()) return false;
        }
        return true;
    }

    static void stowAuthoredMailbox(ServerLevel level) {
        stowAuthoredMailbox(level, BlockPos.ZERO);
    }

    static void stowAuthoredMailbox(ServerLevel level, BlockPos offset) {
        var mailbox = MAILBOX.offset(offset);
        if (!level.hasChunkAt(mailbox) || !(level.getBlockEntity(mailbox) instanceof MailboxBlockEntity box)) return;
        var state = level.getBlockState(mailbox);
        if (state.is(block(true)) && state.getValue(MapDecorStaticBlock.FACING) == Direction.SOUTH
                && BUILDER_MAILBOX.equals(box.getOwnerUUID()) && !box.isSystemBlock()) {
            MapDecorStaticBlock.runWithDropsSuppressed(() -> level.removeBlock(mailbox, false));
        }
    }

    static boolean finish(ServerLevel level, FarmInstance host, boolean mail) {
        return finish(level, BlockPos.ZERO, host, mail);
    }

    static boolean finish(ServerLevel level, BlockPos offset, FarmInstance host, boolean mail) {
        if (!ready(level, offset, mail) || !install(level, offset, host, mail)) return false;
        if (!mail) Block.popResource(level, OBELISK.offset(offset).south(2), new ItemStack(ModItems.WARP_TOTEM_ISLAND.get()));
        return true;
    }

    /** Restore a facility from an older progress flag without repeating its purchase reward. */
    static boolean install(ServerLevel level, FarmInstance host, boolean mail) {
        return install(level, BlockPos.ZERO, host, mail);
    }

    static boolean install(ServerLevel level, BlockPos offset, FarmInstance host, boolean mail) {
        var block = block(mail);
        var base = (mail ? MAILBOX : OBELISK).offset(offset);
        var facing = mail ? Direction.SOUTH : Direction.NORTH;
        var existing = level.getBlockState(base);
        boolean newRoot = !existing.is(block);
        if (newRoot && !ready(level, offset, mail)) return false;
        if (!newRoot && (existing.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN
                || existing.getValue(MapDecorStaticBlock.FACING) != facing)) return false;
        if (mail && !newRoot && !(level.getBlockEntity(base) instanceof MailboxBlockEntity box
                && (BUILDER_MAILBOX.equals(box.getOwnerUUID()) || box.isSystemBlock()
                && host.getOwnerUUID().equals(box.getOwnerUUID())))) return false;
        var state = block.defaultBlockState().setValue(MapDecorStaticBlock.FACING, facing);
        if (mail) state = state.setValue(MailboxBlock.SHARED_ISLAND, true);
        for (BlockPos cell : block.placementPositions(base, facing)) {
            if (!level.hasChunkAt(cell)) return false;
            var part = level.getBlockState(cell);
            if (part.isAir()) {
                if (!level.getEntities((Entity) null, new AABB(cell), e -> e.isAlive() && e.blocksBuilding).isEmpty()) return false;
            } else if (!part.is(block) || !base.equals(block.findMainPos(level, cell, part))) return false;
        }
        if (newRoot && !level.setBlock(base, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) return false;
        if (!block.placeExtensions(level, base, state)) {
            if (newRoot) MapDecorStaticBlock.runWithDropsSuppressed(() -> level.removeBlock(base, false));
            return false;
        }
        if (mail && level.getBlockEntity(base) instanceof MailboxBlockEntity box) {
            box.setOwnerRaw(host.getOwnerUUID(), host.getFarmName());
            box.setSystemBlock(true);
            var current = level.getBlockState(base);
            if (current != state) level.setBlock(base, state, Block.UPDATE_CLIENTS);
            level.sendBlockUpdated(base, current, state, Block.UPDATE_CLIENTS);
        }
        return true;
    }

    static boolean use(ServerPlayer player, BlockPos clicked) {
        ServerLevel level = player.serverLevel();
        if (level.dimension() != ModDimensions.STARDEW_VALLEY && level.dimension() != IslandInstanceSlots.DIMENSION) return false;
        var state = level.getBlockState(clicked);
        boolean mail = state.is(block(true));
        if (!mail && !state.is(block(false))) return false;
        var base = (mail ? MAILBOX : OBELISK).offset(IslandInstanceSlots.translation(level, clicked));
        if (!base.equals(block(mail).findMainPos(level, clicked, state))) return false;
        var service = mail ? IslandParrotWorks.MAILBOX : IslandParrotWorks.OBELISK;
        var farm = service.farmAt(level, base).orElse(null);
        if (mail) {
            if (!(level.getBlockEntity(base) instanceof MailboxBlockEntity box)) return false;
            boolean placeholder = !box.isSystemBlock() && BUILDER_MAILBOX.equals(box.getOwnerUUID());
            boolean installed = box.isSystemBlock() && farm != null && farm.getOwnerUUID().equals(box.getOwnerUUID())
                    && level.getBlockState(base).getValue(MailboxBlock.SHARED_ISLAND);
            if (!placeholder && !installed) return false;
        }
        if (farm != null && service.completed(farm)) {
            if (mail) {
                if (farm.isFarmer(player.getUUID())) MailService.openNextMail(player);
            } else {
                ObeliskWarpService.beginFarmReturn(player);
            }
        }
        return true;
    }

    private IslandFarmServices() {}
}
