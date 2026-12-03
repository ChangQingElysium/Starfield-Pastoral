package com.stardew.craft.world;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Upgrades the empty back row in saves that already contain the first basement layout. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class WizardBasementFurnishings extends SavedData {
    private static final BlockPos WEST_BARREL = WizardBasement.CIRCLE.offset(4, 0, -1);
    private static final BlockPos BACK_BOARDS = WEST_BARREL.east(2);
    private static final BlockPos FRONT_BOARDS = WizardBasement.CIRCLE.offset(2, 0, 1);
    private boolean barrelsChecked;
    private boolean lampChecked;
    private boolean relicsChecked;
    private boolean shrineChecked;
    private boolean boardsChecked;

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 40 != 0 || !level.hasChunkAt(WEST_BARREL)
                || !level.getBlockState(WizardBasement.CIRCLE).equals(WizardBasement.redCircle())) return;
        var progress = level.getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(WizardBasementFurnishings::new, WizardBasementFurnishings::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(WizardBasementFurnishings::new, WizardBasementFurnishings::load)), "stardewcraft_wizard_basement_furnishings");
        if (!progress.barrelsChecked && level.getEntitiesOfClass(Entity.class,
                new AABB(WEST_BARREL).expandTowards(1, 1, 0)).isEmpty()
                && installBarrel(level, WEST_BARREL) && installBarrel(level, WEST_BARREL.east())) {
            progress.barrelsChecked = true;
            progress.setDirty();
        }
        if (!progress.lampChecked) {
            var pos = WizardBasement.CIRCLE.offset(1, 3, -1);
            var old = level.getBlockState(pos);
            var lamp = ModBlocks.WIZARD_TWIN_SCONCE.get().defaultBlockState().setValue(
                    net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.SOUTH);
            if (old.is(Blocks.LANTERN) && old.getValue(net.minecraft.world.level.block.LanternBlock.HANGING)
                    && !old.getValue(net.minecraft.world.level.block.LanternBlock.WATERLOGGED) && lamp.canSurvive(level, pos)) {
                level.setBlockAndUpdate(pos, lamp);
            }
            progress.lampChecked = true;
            progress.setDirty();
        }
        if (!progress.relicsChecked
                && installRelic(level, WizardIllusions.ALTAR.west(2), ModBlocks.WIZARD_SHRINE_ORBS.get(), 1, 1)
                && installRelic(level, WizardIllusions.ALTAR.east(2), ModBlocks.WIZARD_SHRINE_ORBS.get(), 1, 1)
                && installRelic(level, ForestPylon.BASE, ModBlocks.WIZARD_FOREST_PYLON.get(), 2, 2)) {
            progress.relicsChecked = true;
            progress.setDirty();
        }
        if (!progress.shrineChecked && installShrine(level)) {
            progress.shrineChecked = true;
            progress.setDirty();
        }
        if (!progress.boardsChecked && installBoards(level, BACK_BOARDS) && installBoards(level, FRONT_BOARDS)) {
            progress.boardsChecked = true;
            progress.setDirty();
        }
    }

    private static boolean installRelic(ServerLevel level, BlockPos main, com.stardew.craft.block.decor.MapDecorStaticBlock block,
                                        int width, int height) {
        for (int x = 0; x < width; x++) {
            var foot = main.east(x);
            var ground = level.getBlockState(foot.below());
            if (!(ground.is(Blocks.SPRUCE_PLANKS) || ground.is(Blocks.COARSE_DIRT))) return true;
            for (int y = 0; y < height; y++) if (!level.isEmptyBlock(foot.above(y))) return true;
        }
        if (!level.getEntitiesOfClass(Entity.class, new AABB(main).expandTowards(width-1, height-1, 0)).isEmpty()) return false;
        var state = block.defaultBlockState();
        if (!level.setBlockAndUpdate(main, state)) return false;
        if (block.placeExtensions(level, main, state)) return true;
        level.removeBlock(main, false);
        return false;
    }

    private static boolean installShrine(ServerLevel level) {
        var altar = WizardIllusions.ALTAR;
        for (int x = -1; x <= 1; x++) {
            var foot = altar.offset(x, 0, 0);
            if (!level.getBlockState(foot.below()).is(Blocks.SPRUCE_PLANKS)) return true;
            for (int y = 0; y < 3; y++) if (!level.isEmptyBlock(foot.above(y))) return true;
        }
        if (!level.getEntitiesOfClass(Entity.class, new AABB(altar.west()).expandTowards(2, 2, 0)).isEmpty()) return false;
        var shrine = ModBlocks.WIZARD_ILLUSION_SHRINE.get();
        var state = shrine.defaultBlockState();
        if (!level.setBlockAndUpdate(altar, state)) return false;
        if (shrine.placeExtensions(level, altar, state)) return true;
        level.removeBlock(altar, false);
        return false;
    }

    private static boolean installBoards(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos.below()).is(Blocks.SPRUCE_PLANKS)
                || !level.getBlockState(pos.east().below()).is(Blocks.SPRUCE_PLANKS)
                || !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.east())) return true;
        if (!level.getEntitiesOfClass(Entity.class, new AABB(pos).expandTowards(1, 0, 0)).isEmpty()) return false;
        var boards = ModBlocks.WIZARD_BASEMENT_BOARDS.get();
        var main = boards.defaultBlockState();
        if (!level.setBlockAndUpdate(pos, main)) return false;
        if (boards.placeExtensions(level, pos, main)) return true;
        level.removeBlock(pos, false);
        return false;
    }

    private static boolean installBarrel(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos.below()).is(Blocks.SPRUCE_PLANKS)
                || !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())) return true;
        var barrel = ModBlocks.WIZARD_BASEMENT_BARREL.get();
        var main = barrel.defaultBlockState();
        if (!level.setBlockAndUpdate(pos, main)) return false;
        if (barrel.placeExtensions(level, pos, main)) return true;
        level.removeBlock(pos, false);
        return false;
    }

    private static WizardBasementFurnishings load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new WizardBasementFurnishings();
        data.barrelsChecked = tag.getBoolean("BarrelsChecked");
        data.relicsChecked = tag.getBoolean("ForestRelicsChecked");
        data.lampChecked = tag.getBoolean("TwinSconceChecked");
        data.shrineChecked = tag.getBoolean("IllusionShrineChecked");
        data.boardsChecked = tag.getBoolean("BoardsChecked");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putBoolean("BarrelsChecked", barrelsChecked);
        tag.putBoolean("ForestRelicsChecked", relicsChecked);
        tag.putBoolean("TwinSconceChecked", lampChecked);
        tag.putBoolean("IllusionShrineChecked", shrineChecked);
        tag.putBoolean("BoardsChecked", boardsChecked);
        return tag;
    }
}
