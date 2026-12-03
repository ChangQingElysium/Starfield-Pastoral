package com.stardew.craft.world;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.WitchShrineBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.MapDecorWallThinBlock;
import net.minecraft.world.level.block.Block;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.PowerSpecialItem;
import com.stardew.craft.item.PowerSpecialItemService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.common.util.TriState;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Maintains the hut shrines and handles the per-player Magic Ink reward. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class WitchAreaService {
    public static final BlockPos MAGIC_INK_TABLE_POS = new BlockPos(48, 40, -245);

    public static final BlockPos INKWELL_POS = MAGIC_INK_TABLE_POS.above();
    public static final BlockPos NIGHT_SHRINE = new BlockPos(56, 40, -250);
    public static final BlockPos SELFISHNESS_SHRINE = new BlockPos(46, 40, -250);
    public static final BlockPos MEMORY_SHRINE = new BlockPos(51, 40, -251);
    public static final String PICKED_UP_MAGIC_INK_FLAG = "hasPickedUpMagicInk";
    private static final BlockPos HANGING_HERBS = new BlockPos(55, 43, -254);
    private static final java.util.List<BlockPos> BACK_WALL_LAMPS = java.util.List.of(
            new BlockPos(46, 43, -254), new BlockPos(51, 43, -254), new BlockPos(56, 43, -254));
    private static final int MAINTENANCE_INTERVAL = 40;

    private WitchAreaService() {
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !ModDimensions.STARDEW_VALLEY.equals(level.dimension())) {
            return;
        }
        if (level.getGameTime() % MAINTENANCE_INTERVAL == 0L) {
            ensureInstalled(level);
        }
    }

    public static boolean hasClaimedMagicInk(ServerPlayer player) {
        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        return data.hasMailFlag(PICKED_UP_MAGIC_INK_FLAG)
                || data.hasMailFlag(PowerSpecialItemService.MAGIC_INK_FLAG)
                || data.hasSpecialItem(PowerSpecialItemService.MAGIC_INK_ID);
    }

    public static boolean isMagicInkInteraction(
            ServerPlayer player,
            BlockPos pos
    ) {
        return player != null && !player.isSpectator() && isInkSite(player.serverLevel(), pos)
                && !hasClaimedMagicInk(player);
    }

    private static boolean isInkSite(ServerLevel level, BlockPos pos) {
        if (!ModDimensions.STARDEW_VALLEY.equals(level.dimension())
                || (!MAGIC_INK_TABLE_POS.equals(pos) && !INKWELL_POS.equals(pos))
                || !level.getBlockState(MAGIC_INK_TABLE_POS).is(ModBlocks.SPRUCE_TABLE.get())) return false;
        if (level.getBlockState(INKWELL_POS).is(ModBlocks.WITCH_INKWELL.get())) return true;
        // An obstructed legacy table keeps its original personal reward until the space clears.
        return MAGIC_INK_TABLE_POS.equals(pos)
                && level.getBlockEntity(pos) instanceof TableDisplayBlockEntity table
                && table.getDisplayItem().is(ModItems.MAGIC_INK.get());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !ModDimensions.STARDEW_VALLEY.equals(player.serverLevel().dimension())) return;
        var level = player.serverLevel();
        var pos = event.getPos();
        if (MAGIC_INK_TABLE_POS.equals(pos) && !level.getBlockState(INKWELL_POS).is(ModBlocks.WITCH_INKWELL.get())) {
            ensureMagicInkDisplay(level);
        }
        if (!isInkSite(level, pos)) return;
        if (com.stardew.craft.festival.ActiveFestivalHandlers.isParticipant(player)) return;

        if (event.getHand() == InteractionHand.MAIN_HAND && !player.isSpectator() && !hasClaimedMagicInk(player)) {
            grantMagicInk(player);
        }
        event.setUseBlock(TriState.FALSE.toResult());
        event.setUseItem(TriState.FALSE.toResult());
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level
                && ModDimensions.STARDEW_VALLEY.equals(level.dimension())
                && MAGIC_INK_TABLE_POS.equals(event.getPos())) {
            event.setCanceled(true);
        }
    }

    private static void ensureInstalled(ServerLevel level) {
        installShrine(level, MEMORY_SHRINE, MEMORY_SHRINE.offset(-1, 0, -1), MEMORY_SHRINE.east(),
                Blocks.GREEN_CARPET, Direction.SOUTH, (WitchShrineBlock) ModBlocks.WITCH_MEMORY_SHRINE.get());
        installShrine(level, SELFISHNESS_SHRINE, SELFISHNESS_SHRINE.north(), SELFISHNESS_SHRINE.east(),
                Blocks.YELLOW_CARPET, Direction.EAST, (WitchShrineBlock) ModBlocks.WITCH_SELFISHNESS_SHRINE.get());
        installShrine(level, NIGHT_SHRINE, NIGHT_SHRINE.offset(-1, 0, -1), NIGHT_SHRINE,
                Blocks.BLUE_CARPET, Direction.WEST, (WitchShrineBlock) ModBlocks.WITCH_NIGHT_TERRORS_SHRINE.get());
        for (BlockPos pos : BACK_WALL_LAMPS) {
            if (!level.hasChunkAt(pos)) continue;
            var old = level.getBlockState(pos);
            if (old.is(ModBlocks.LIGHT_1.get())
                    && old.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN
                    && old.getValue(MapDecorStaticBlock.FACING) == Direction.SOUTH) {
                var lamp = ModBlocks.WITCH_GREEN_SCONCE.get().defaultBlockState()
                        .setValue(MapDecorWallThinBlock.FACING, Direction.SOUTH);
                if (lamp.canSurvive(level, pos)) level.setBlockAndUpdate(pos, lamp);
            }
        }
        ModBlocks.WITCH_POTION_TABLE.get().installAtHut(level);
        ModBlocks.WITCH_SPELLBOOK.get().installAtHut(level);
        ModBlocks.WITCH_WALL_BROOM.get().installAtHut(level);
        if (level.hasChunkAt(HANGING_HERBS) && level.getBlockState(HANGING_HERBS)
                .is(ModBlocks.NEW_TREE_BUILDING_BLOCKS.get("oak_checkerboard_planks_fence").get())
                && level.getFluidState(HANGING_HERBS).isEmpty()) {
            var herbs = ModBlocks.WITCH_HANGING_HERBS.get().defaultBlockState()
                    .setValue(MapDecorWallThinBlock.FACING, Direction.SOUTH);
            if (herbs.canSurvive(level, HANGING_HERBS)) level.setBlockAndUpdate(HANGING_HERBS, herbs);
        }
        ModBlocks.WITCH_CAULDRON.get().installAtHut(level);
        ensureMagicInkDisplay(level);
    }

    private static void installShrine(ServerLevel level, BlockPos main, BlockPos from, BlockPos to,
                                     Block carpet, Direction facing, WitchShrineBlock shrine) {
        if (!level.hasChunkAt(main) || !level.getBlockState(main).is(carpet)) {
            return;
        }
        // Only migrate the original carpet footprint on the hut's wooden floor.
        var carpets = BlockPos.betweenClosedStream(from, to)
                .map(BlockPos::immutable).toList();
        for (BlockPos cell : carpets) {
            if (!level.hasChunkAt(cell) || !level.getBlockState(cell).is(carpet)
                    || !level.getBlockState(cell.below()).is(Blocks.SPRUCE_PLANKS)) return;
        }
        var state = shrine.defaultBlockState().setValue(WitchShrineBlock.FACING, facing);
        for (BlockPos cell : shrine.placementPositions(main, facing)) {
            if (!level.hasChunkAt(cell) || (!carpets.contains(cell) && !level.isEmptyBlock(cell))) return;
        }
        for (BlockPos cell : carpets) level.setBlock(cell, Blocks.AIR.defaultBlockState(), 2);
        if (!level.setBlock(main, state, 2) || !shrine.placeExtensions(level, main, state)) {
            for (BlockPos cell : carpets) level.setBlock(cell, carpet.defaultBlockState(), 2);
        }
    }

    private static void ensureMagicInkDisplay(ServerLevel level) {
        if (!level.hasChunkAt(MAGIC_INK_TABLE_POS)
                || !level.getBlockState(MAGIC_INK_TABLE_POS).is(ModBlocks.SPRUCE_TABLE.get())
                || !(level.getBlockEntity(MAGIC_INK_TABLE_POS) instanceof TableDisplayBlockEntity table)) {
            return;
        }
        boolean legacy = table.getDisplayItem().is(ModItems.MAGIC_INK.get());
        if (table.hasDisplayItem() && !legacy) return;
        if (level.isEmptyBlock(INKWELL_POS)) {
            level.setBlockAndUpdate(INKWELL_POS, ModBlocks.WITCH_INKWELL.get().defaultBlockState());
        }
        if (legacy && level.getBlockState(INKWELL_POS).is(ModBlocks.WITCH_INKWELL.get())) {
            table.setDisplayItem(ItemStack.EMPTY);
        }
    }

    private static void grantMagicInk(ServerPlayer player) {
        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        data.addMailFlag(PICKED_UP_MAGIC_INK_FLAG);

        ItemStack reward = new ItemStack(ModItems.MAGIC_INK.get());
        boolean received = player.getInventory().add(reward.copy());
        player.getInventory().setChanged();

        if (ModItems.MAGIC_INK.get() instanceof PowerSpecialItem item) {
            PowerSpecialItemService.grantFromItem(player, item);
        }
        player.containerMenu.broadcastChanges();
        if (received) {
            com.stardew.craft.network.payload.HoldUpItemPayload.sendTo(player, reward);
        } else {
            var overflow = new net.minecraft.world.SimpleMenuProvider((id, inventory, viewer) ->
                    new com.stardew.craft.gingerisland.ParcelOverflowMenu(id, inventory, reward), reward.getHoverName());
            if (player.openMenu(overflow).isEmpty()) player.drop(reward, false);
        }
    }
}
