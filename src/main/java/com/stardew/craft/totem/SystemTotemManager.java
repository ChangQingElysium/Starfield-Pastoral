package com.stardew.craft.totem;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.terrain.TerrainWorldUpgrade;
import com.stardew.craft.block.utility.totem.TotemPoleBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.totem.TotemType;
import com.stardew.craft.blockentity.TotemPoleBlockEntity;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.LevelEvent;

/**
 * 系统图腾柱管理器 — 在星露谷维度加载时确保主地图系统柱存在。
 */
@EventBusSubscriber(modid = StardewCraft.MODID)
public class SystemTotemManager {

    /** 旧版农场系统柱：农场现在是玩家实例，不再属于主地图固定系统柱。 */
    private static final int OLD_SYSTEM_ID_FARM = 0;
    private static final BlockPos OLD_POS_FARM = new BlockPos(135, -12, 136);

    /** 系统柱固定ID：1=Mountain, 2=Beach, 3=Desert */
    private static final int SYSTEM_ID_MOUNTAIN = 1;
    private static final int SYSTEM_ID_BEACH = 2;
    private static final int SYSTEM_ID_DESERT = 3;

    /** 山区系统柱的历史坐标；加载时迁移清除。 */
    private static final BlockPos[] OLD_POS_MOUNTAIN = {
            new BlockPos(-290, -14, 256),
            new BlockPos(75, 81, -105),
            new BlockPos(52, 88, -128)
    };

    /** 系统柱坐标 */
    /** Authored MAIN block in the bundled r.0.-1.mca, not a runtime placement site. */
    public static final BlockPos MOUNTAIN_POLE_POS = new BlockPos(56, 85, -128);
    public static final BlockPos BEACH_POLE_POS = new BlockPos(44, 60, 93);
    private static final BlockPos OLD_BEACH_POLE_POS = new BlockPos(-189, -14, -142);
    private static final BlockPos OLD_DESERT_POLE_POS = new BlockPos(-270, -41, 1389);
    public static final BlockPos DESERT_POLE_POS = new BlockPos(-203, 64, -157);

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!level.dimension().equals(ModDimensions.STARDEW_VALLEY)) return;

        removeOldFarmSystemPole(level);
        ensureMountainSystemPole(level);
        ensureBeachSystemPole(level);
        ensureDesertSystemPole(level);
    }

    private static void ensureMountainSystemPole(ServerLevel level) {
        BlockState existing = level.getBlockState(MOUNTAIN_POLE_POS);
        if (!existing.is(ModBlocks.TOTEM_POLE_MOUNTAIN.get())
                || existing.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN
                || !(level.getBlockEntity(MOUNTAIN_POLE_POS) instanceof TotemPoleBlockEntity)) {
            StardewCraft.LOGGER.warn("Authored mountain totem pole is missing at {}; keeping the site unchanged", MOUNTAIN_POLE_POS);
            return;
        }
        removeOldMountainSystemPoles(level);
        ensureSystemPole(level, MOUNTAIN_POLE_POS, TotemType.MOUNTAIN,
                ModBlocks.TOTEM_POLE_MOUNTAIN, SYSTEM_ID_MOUNTAIN, existing.getValue(MapDecorStaticBlock.FACING));
    }

    private static void ensureBeachSystemPole(ServerLevel level) {
        ensureSouthFacingSystemPole(level, BEACH_POLE_POS, TotemType.BEACH, ModBlocks.TOTEM_POLE_BEACH,
                SYSTEM_ID_BEACH, OLD_BEACH_POLE_POS);
    }

    private static void ensureDesertSystemPole(ServerLevel level) {
        ensureSouthFacingSystemPole(level, DESERT_POLE_POS, TotemType.DESERT, ModBlocks.TOTEM_POLE_DESERT,
                SYSTEM_ID_DESERT, OLD_DESERT_POLE_POS);
    }

    private static void ensureSouthFacingSystemPole(ServerLevel level, BlockPos pos, TotemType type,
            com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredBlock<Block> blockHolder, int systemId, BlockPos old) {
        var block = (TotemPoleBlock) blockHolder.get();
        var base = level.getBlockState(pos);
        var upper = level.getBlockState(pos.above());
        boolean existingSystem = base.is(block) && base.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN
                && level.getBlockEntity(pos) instanceof TotemPoleBlockEntity pole && pole.isSystemPole();
        boolean linkedUpper = upper.is(block) && pos.equals(block.findMainPos(level, pos.above(), upper));
        if ((!base.isAir() && !existingSystem) || (!upper.isAir() && !linkedUpper)
                || (!existingSystem && !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP))) {
            StardewCraft.LOGGER.warn("{} system pole site is occupied or unsupported at {}; preserving the site", type.getId(), pos);
            return;
        }
        // Older north-facing poles already owned the upper cell before the root turns south.
        if (linkedUpper && upper.getValue(MapDecorStaticBlock.FACING) != Direction.SOUTH) {
            level.setBlock(pos.above(), upper.setValue(MapDecorStaticBlock.FACING, Direction.SOUTH),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        ensureSystemPole(level, pos, type, blockHolder, systemId, Direction.SOUTH);

        if (level.getBlockState(old).is(block) && level.getBlockEntity(old) instanceof TotemPoleBlockEntity pole
                && pole.isSystemPole() && pole.getPoleId() == systemId) {
            var oldUpper = level.getBlockState(old.above());
            boolean restoreUpper = oldUpper.is(block) && old.equals(block.findMainPos(level, old.above(), oldUpper));
            var dirt = ModBlocks.DIRT.get().defaultBlockState();
            MapDecorStaticBlock.runWithDropsSuppressed(() -> {
                level.setBlock(old, TerrainWorldUpgrade.varied(dirt, level.getSeed(), old), Block.UPDATE_ALL);
                if (restoreUpper) level.setBlock(old.above(), TerrainWorldUpgrade.varied(dirt, level.getSeed(), old.above()), Block.UPDATE_ALL);
            });
        }
    }

    private static void removeOldFarmSystemPole(ServerLevel level) {
        BlockState existing = level.getBlockState(OLD_POS_FARM);
        if (!(existing.getBlock() instanceof TotemPoleBlock existingPole)
                || existingPole.getTotemType() != TotemType.FARM) {
            return;
        }

        if (level.getBlockEntity(OLD_POS_FARM) instanceof TotemPoleBlockEntity pole
                && pole.isSystemPole()
                && pole.getPoleId() == OLD_SYSTEM_ID_FARM) {
            TotemPoleTracker.get(level).unregister(OLD_SYSTEM_ID_FARM);
            level.setBlock(OLD_POS_FARM, Blocks.AIR.defaultBlockState(), 35);
            StardewCraft.LOGGER.info("Removed old main-map farm system totem pole at {}", OLD_POS_FARM);
        }
    }

    private static void removeOldMountainSystemPoles(ServerLevel level) {
        TotemPoleTracker tracker = TotemPoleTracker.get(level);
        for (BlockPos oldPos : OLD_POS_MOUNTAIN) {
            BlockState existing = level.getBlockState(oldPos);
            if (existing.getBlock() instanceof TotemPoleBlock existingPole
                    && existingPole.getTotemType() == TotemType.MOUNTAIN) {
                if (level.getBlockEntity(oldPos) instanceof TotemPoleBlockEntity pole
                        && pole.isSystemPole() && pole.getPoleId() == SYSTEM_ID_MOUNTAIN) {
                    // Only undo our generated pole. Restore the authored terrain it
                    // overwrote; player-named/non-system poles are left alone.
                    BlockState restored = oldPos.equals(new BlockPos(52, 88, -128))
                            ? ModBlocks.GRASS_BLOCK.get().defaultBlockState()
                            : oldPos.equals(new BlockPos(-290, -14, 256))
                                    ? ModBlocks.DIRT.get().defaultBlockState() : Blocks.AIR.defaultBlockState();
                    MapDecorStaticBlock.runWithDropsSuppressed(() -> level.setBlock(oldPos, restored, 35));
                    StardewCraft.LOGGER.info("Removed old mountain system totem pole at {}", oldPos);
                }
            }

            TotemPoleTracker.PoleEntry tracked = tracker.getPole(SYSTEM_ID_MOUNTAIN);
            if (tracked != null && tracked.pos().equals(oldPos)) {
                tracker.unregister(SYSTEM_ID_MOUNTAIN);
            }
        }
    }

    @SuppressWarnings("null")
    private static void ensureSystemPole(ServerLevel level, BlockPos pos, TotemType type,
                                         com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredBlock<Block> blockHolder,
                                         int systemId, Direction facing) {
        String name = type.getDefaultNameKey();
        // 如果已经是该图腾柱，跳过
        BlockState existing = level.getBlockState(pos);
        if (existing.getBlock() instanceof TotemPoleBlock existingPole
                && existingPole.getTotemType() == type) {
            BlockState activated = existing.setValue(MapDecorStaticBlock.FACING, facing)
                    .setValue(TotemPoleBlock.ACTIVATED, true);
            if (existing != activated) level.setBlock(pos, activated, 3);
            if (!existingPole.placeExtensions(level, pos, activated)) {
                StardewCraft.LOGGER.warn("System totem pole extension space is obstructed at {}", pos);
            }
            // 确保 BE 存在且为系统柱
            if (level.getBlockEntity(pos) instanceof TotemPoleBlockEntity pole) {
                TotemPoleTracker.PoleEntry tracked = TotemPoleTracker.get(level).getPole(systemId);
                if (!pole.isSystemPole()
                        || pole.getPoleId() != systemId
                        || !pole.isActivated()
                        || !name.equals(pole.getPoleName())
                        || tracked == null
                        || !tracked.systemPole()
                        || tracked.type() != type
                        || !tracked.pos().equals(pos)) {
                    pole.initSystemPole(level, systemId, name);
                }
            }
            return;
        }

        // 放置主块
        Block block = blockHolder.get();
        BlockState mainState = block.defaultBlockState()
                .setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.MAIN)
                .setValue(MapDecorStaticBlock.FACING, facing)
                .setValue(TotemPoleBlock.ACTIVATED, true);
        level.setBlock(pos, mainState, 3);

        // 触发 setPlacedBy 以放置扩展块（图腾柱是多格高，自动处理）
        block.setPlacedBy(level, pos, mainState, null, net.minecraft.world.item.ItemStack.EMPTY);

        // 初始化 BlockEntity 为系统柱
        if (level.getBlockEntity(pos) instanceof TotemPoleBlockEntity pole) {
            pole.initSystemPole(level, systemId, name);
        }

        StardewCraft.LOGGER.info("Placed system totem pole: {} at {}", type.getId(), pos);
    }
}
