package com.stardew.craft.desert;

import com.google.gson.Gson;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.festival.FestivalMapOverlayManager;
import com.stardew.craft.festival.desert.DesertFestivalSceneryBlock;
import com.stardew.craft.fishpond.service.FishPondQualifiedItemService;
import com.stardew.craft.item.quality.QualityHelper;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.ProfessionType;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Normal desert planting is persistent. The festival overlay owns its temporary replacements. */
@EventBusSubscriber(modid = "stardewcraft")
public final class DesertVegetation {
    private static final ResourceLocation PLANTED = new ResourceLocation("stardewcraft", "desert_planting");
    private static final ResourceLocation SHAKEN = new ResourceLocation("stardewcraft", "desert_coconuts");
    private static final String OVERLAY = "DesertFestival";
    private record Cell(BlockPos pos, int part) {}
    private record Plant(BlockPos root, int column, boolean ordinary, boolean festival,
                         List<Cell> cells, BlockPos fruit, int bare, int ripe) {}
    private record Source(int[] root, int column, boolean ordinary, boolean festival, int[][] cells, int[] fruit) {}
    private static final List<Plant> PLANTS = read();

    private DesertVegetation() {}

    private static BlockPos pos(int[] v) { return new BlockPos(v[0], v[1], v[2]); }

    private static List<Plant> read() {
        try (var reader = new InputStreamReader(Objects.requireNonNull(DesertVegetation.class.getResourceAsStream(
                "/data/stardewcraft/desert_festival/vegetation.json")), StandardCharsets.UTF_8)) {
            return java.util.Arrays.stream(new Gson().fromJson(reader, Source[].class)).map(s -> {
                var cells = java.util.Arrays.stream(s.cells).map(c -> new Cell(pos(c), c[3])).toList();
                return new Plant(pos(s.root), s.column, s.ordinary, s.festival, cells,
                        s.fruit == null ? null : pos(s.fruit), s.fruit == null ? -1 : s.fruit[3],
                        s.fruit == null ? -1 : s.fruit[4]);
            }).toList();
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Cannot read desert vegetation", e);
        }
    }

    private static BlockState state(int part) {
        return ModBlocks.DESERT_FESTIVAL_SCENERY.get().defaultBlockState().setValue(DesertFestivalSceneryBlock.PART, part);
    }

    private static boolean install(ServerLevel level, Plant plant) {
        if (!level.getBlockState(plant.root.below()).is(ModBlocks.SAND.get())) return false;
        // A missing original cactus may have been deliberately cleared in this save.
        for (int i = 0; i < plant.column; i++) {
            if (!level.getBlockState(plant.root.above(i)).is(Blocks.CACTUS)) return false;
        }
        for (Cell cell : plant.cells) {
            if (!level.hasChunkAt(cell.pos)) return false;
            var existing = level.getBlockState(cell.pos);
            if (!(existing.isAir() || existing.is(Blocks.DEAD_BUSH)
                    || existing.is(Blocks.CACTUS) && plant.column > 0 && cell.pos.getX() == plant.root.getX()
                    && cell.pos.getZ() == plant.root.getZ() && cell.pos.getY() < plant.root.getY() + plant.column))
                return false;
        }
        for (int i = plant.column - 1; i >= 0; i--)
            level.setBlock(plant.root.above(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (Cell cell : plant.cells) level.setBlock(cell.pos, state(cell.part), Block.UPDATE_CLIENTS);
        return true;
    }

    private static String key(Plant tree) { return Long.toString(tree.root.asLong()); }

    private static boolean hasCoconut(ServerLevel level, Plant tree, int day, CompoundTag shakes) {
        return (!shakes.contains(key(tree)) || shakes.getInt(key(tree)) != day)
                && StardewDeterministicRandom.create(day, level.getSeed() / 2, tree.root.asLong()).nextDouble() < .05;
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 20 != 0 || level.players().stream().noneMatch(
                        p -> DesertConstants.isInDesertRegion(p.blockPosition()))) return;
        boolean normal = FestivalMapOverlayManager.isRestored(level, OVERLAY);
        if (!normal && !FestivalMapOverlayManager.isApplied(level, OVERLAY)) return;
        var storage = level.getServer().getCommandStorage();
        var planted = storage.get(PLANTED).copy();
        var shakes = storage.get(SHAKEN);
        int day = StardewTimeManager.get().getAbsoluteDay();
        boolean changed = false;
        for (Plant plant : PLANTS) {
            if (!(normal ? plant.ordinary : plant.festival) || !level.hasChunkAt(plant.root)) continue;
            String key = key(plant);
            if (normal && !planted.getBoolean(key) && install(level, plant)) {
                planted.putBoolean(key, true);
                changed = true;
            }
            if (plant.fruit == null || !level.hasChunkAt(plant.fruit)) continue;
            var current = level.getBlockState(plant.fruit);
            var bare = state(plant.bare);
            var ripe = state(plant.ripe);
            if (current != bare && current != ripe) continue;
            var next = hasCoconut(level, plant, day, shakes) ? ripe : bare;
            if (current != next) level.setBlock(plant.fruit, next, Block.UPDATE_CLIENTS);
        }
        if (changed) storage.set(PLANTED, planted);
    }

    private static Plant palmAt(ServerPlayer player, BlockPos hit) {
        if (player.isSpectator() || !player.getMainHandItem().isEmpty()
                || !DesertConstants.isInDesertRegion(player.level().dimension(), hit)) return null;
        var level = player.serverLevel();
        var block = level.getBlockState(hit);
        if (!block.is(ModBlocks.DESERT_FESTIVAL_SCENERY.get())) return null;
        for (Plant plant : PLANTS) {
            if (plant.fruit == null || hit.getX() != plant.root.getX() || hit.getZ() != plant.root.getZ()
                    || hit.getY() < plant.root.getY() || hit.getY() > plant.root.getY()+2) continue;
            if (plant.cells.stream().anyMatch(c -> c.pos.equals(hit) && block == state(c.part))) return plant;
        }
        return null;
    }

    public static boolean canShake(ServerPlayer player, BlockPos hit) { return palmAt(player, hit) != null; }

    public static boolean shake(ServerPlayer player, BlockPos hit) {
        Plant tree = palmAt(player, hit);
        if (tree == null) return false;
        var level = player.serverLevel();
        var storage = player.server.getCommandStorage();
        int day = StardewTimeManager.get().getAbsoluteDay();
        var harvested = storage.get(SHAKEN);
        var canopy = level.getBlockState(tree.fruit);
        if ((canopy == state(tree.bare) || canopy == state(tree.ripe)) && hasCoconut(level, tree, day, harvested)
                && (player.server.isDedicatedServer() || player.server.isPublished()
                || PlayerStardewDataAPI.getSkillLevel(player, SkillType.FORAGING) >= 1)) {
            var next = harvested.copy();
            next.putInt(key(tree), day);
            storage.set(SHAKEN, next);
            level.setBlock(tree.fruit, state(tree.bare), Block.UPDATE_CLIENTS);
            var coconut = FishPondQualifiedItemService.createItemStack("(O)88", 1);
            if (PlayerStardewDataAPI.hasProfession(player, ProfessionType.BOTANIST))
                QualityHelper.setQuality(coconut, QualityHelper.IRIDIUM);
            var side = player.position().subtract(net.minecraft.world.phys.Vec3.atBottomCenterOf(tree.root));
            var offset = new net.minecraft.world.phys.Vec3(side.x, 0, side.z).normalize().scale(.85);
            var drop = new ItemEntity(level, tree.fruit.getX()+.5+offset.x, tree.fruit.getY()+.1,
                    tree.fruit.getZ()+.5+offset.z, coconut);
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        }
        level.playSound(null, hit, SoundEvents.AZALEA_LEAVES_HIT, SoundSource.BLOCKS, .7f, 1);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.PALM_LEAVES.get().defaultBlockState()),
                tree.fruit.getX()+.5, tree.fruit.getY()+.5, tree.fruit.getZ()+.5, 6, .5, .2, .5, .025);
        return true;
    }
}
