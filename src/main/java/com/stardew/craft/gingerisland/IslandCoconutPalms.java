package com.stardew.craft.gingerisland;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.book.BookPowerEffects;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.fishpond.service.FishPondQualifiedItemService;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.quality.QualityHelper;
import com.stardew.craft.manager.ArtifactDropService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.ProfessionType;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.AddReloadListenerEvent;

/** The lower trunks of a builder-authored palm share a single daily seed roll. */
@EventBusSubscriber(modid = "stardewcraft")
public final class IslandCoconutPalms {
    private record Tree(BlockPos root, BlockPos fruit, List<BlockPos> bunch) {}
    private static volatile List<Tree> trees = List.of();
    private static volatile Map<BlockPos, Tree> trunks = Map.of();

    @SubscribeEvent
    public static void register(AddReloadListenerEvent event) {
        event.addListener(new SimpleJsonResourceReloadListener(
                new Gson(), "island_coconut_palms") {
            @Override protected void apply(Map<ResourceLocation, JsonElement> files,
                    ResourceManager resources, ProfilerFiller profiler) {
                var next = new HashMap<BlockPos, Tree>();
                for (var file : files.values()) read(file.getAsJsonObject(), next);
                trunks = Map.copyOf(next);
                trees = next.values().stream().distinct().toList();
            }
        });
    }

    private static void read(JsonObject catalog, Map<BlockPos, Tree> sites) {
        var patterns = catalog.getAsJsonArray("trunks");
        for (var entry : catalog.getAsJsonArray("trees")) {
            var site = entry.getAsJsonObject();
            var root = pos(site.getAsJsonArray("root"));
            var fruit = pos(site.getAsJsonArray("fruit"));
            var bunch = new ArrayList<BlockPos>();
            bunch.add(fruit);
            if (site.has("other_fruit"))
                for (var cell : site.getAsJsonArray("other_fruit")) bunch.add(pos(cell.getAsJsonArray()));
            var tree = new Tree(root, fruit, List.copyOf(bunch));
            for (var cell : patterns.get(site.get("trunk").getAsInt()).getAsJsonArray()) {
                var hit = root.offset(pos(cell.getAsJsonArray()));
                if (sites.put(hit, tree) != null) throw new IllegalArgumentException("Overlapping palm at " + hit);
            }
        }
    }

    private static BlockPos pos(JsonArray xyz) {
        return new BlockPos(xyz.get(0).getAsInt(), xyz.get(1).getAsInt(), xyz.get(2).getAsInt());
    }

    private static ResourceLocation harvestKey(UUID farm) {
        return new ResourceLocation("stardewcraft", "coconut_palms/" + farm);
    }

    private static StardewDeterministicRandom roll(ServerLevel level, Tree tree, UUID farm, int day) {
        return StardewDeterministicRandom.create(day, level.getSeed() / 2, tree.root.asLong(),
                farm.getMostSignificantBits(), farm.getLeastSignificantBits());
    }

    private static boolean island(ServerLevel level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !island(level)
                || level.players().isEmpty() || level.getGameTime() % 20 != 0) return;
        // Each visited island copy is refreshed once, with the offset of its reserved site.
        var sites = new java.util.LinkedHashSet<BlockPos>();
        for (var player : level.players()) sites.add(IslandInstanceSlots.translation(level, player.blockPosition()));
        for (var offset : sites) for (var tree : trees) {
            var root = tree.root.offset(offset);
            if (!level.hasChunkAt(root) || !level.hasNearbyAlivePlayer(root.getX() + .5,
                    root.getY(), root.getZ() + .5, 96)) continue;
            refresh(level, tree, offset);
        }
    }

    static void refreshAt(ServerLevel level, BlockPos root) {
        var offset = IslandInstanceSlots.translation(level, root);
        var tree = trunks.get(root.subtract(offset));
        if (tree != null) refresh(level, tree, offset);
    }

    private static void refresh(ServerLevel level, Tree tree, BlockPos offset) {
        if (!level.getBlockState(tree.root.offset(offset)).is(ModBlocks.PALM_WOOD.get())) return;
        var host = IslandWeather.host(level, tree.root.offset(offset));
        if (host.isEmpty()) return;
        var farm = host.get();
        int day = StardewTimeManager.get().getAbsoluteDay();
        var stored = level.getServer().getCommandStorage().get(harvestKey(farm));
        String stem = Long.toString(tree.root.asLong());
        boolean bare = stored.contains(stem) && stored.getInt(stem) == day || roll(level, tree, farm, day).nextDouble() >= .15;
        showBunch(level, tree, offset, bare);
    }

    private static void showBunch(ServerLevel level, Tree tree, BlockPos offset, boolean bare) {
        for (var authored : tree.bunch) {
            var pos = authored.offset(offset);
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (state.is(ModBlocks.PALM_COCONUT_BLOCK.get()) && state.getValue(PalmCoconutBlock.DORMANT) != bare)
                level.setBlock(pos, state.setValue(PalmCoconutBlock.DORMANT, bare), Block.UPDATE_CLIENTS);
        }
    }

    public static boolean canShake(ServerPlayer player, BlockPos hit) {
        var level = player.serverLevel();
        if (!island(level) || !player.getMainHandItem().isEmpty() || player.isSpectator()) return false;
        var offset = IslandInstanceSlots.translation(level, hit);
        Tree tree = trunks.get(hit.subtract(offset));
        if (tree == null) return false;
        var root = tree.root.offset(offset);
        var fruit = tree.fruit.offset(offset);
        return level.getBlockState(hit).is(ModBlocks.PALM_WOOD.get())
                && level.getBlockState(root).is(ModBlocks.PALM_WOOD.get()) && level.hasChunkAt(fruit)
                && level.getBlockState(fruit).is(ModBlocks.PALM_COCONUT_BLOCK.get())
                && IslandWeather.host(level, root).map(id -> IslandContext.canModify(player, id)).orElse(false);
    }

    public static boolean shake(ServerPlayer player, BlockPos hit) {
        if (!canShake(player, hit)) return false;
        var level = player.serverLevel();
        var offset = IslandInstanceSlots.translation(level, hit);
        Tree tree = trunks.get(hit.subtract(offset));
        var fruit = tree.fruit.offset(offset);
        var farm = IslandWeather.host(level, tree.root.offset(offset)).orElseThrow();
        int day = StardewTimeManager.get().getAbsoluteDay();
        var storage = player.server.getCommandStorage();
        var key = harvestKey(farm);
        var harvested = storage.get(key);
        String stem = Long.toString(tree.root.asLong());
        var roll = roll(level, tree, farm, day);
        if ((!harvested.contains(stem) || harvested.getInt(stem) != day) && roll.nextDouble() < .15
                && (player.server.isDedicatedServer() || player.server.isPublished()
                || PlayerStardewDataAPI.getSkillLevel(player, SkillType.FORAGING) >= 1)) {
            var updated = harvested.copy();
            updated.putInt(stem, day);
            storage.set(key, updated);
            showBunch(level, tree, offset, true);
            var dropAt = dropPosition(player, hit, fruit);
            var coconut = FishPondQualifiedItemService.createItemStack("(O)88", 1);
            if (PlayerStardewDataAPI.hasProfession(player, ProfessionType.BOTANIST)) {
                QualityHelper.setQuality(coconut, QualityHelper.IRIDIUM);
            }
            drop(player, dropAt, coconut);
            if (roll.nextDouble() < .10) drop(player, dropAt, FishPondQualifiedItemService.createItemStack("(O)791", 1));
            var host = FarmInstanceRegistry.get(player.server).getFarmByInstanceId(farm);
            var data = PlayerDataManager.getPlayerData(player);
            var random = level.random;
            if (host != null && PlayerDataManager.getPlayerData(host.getOwnerUUID()).hasMailFlag("sawQiPlane")
                    && random.nextDouble() < BookPowerEffects.applyMysteryBoxChance(data, .03)) {
                drop(player, dropAt, new ItemStack(data.hasMastery(SkillType.FORAGING)
                        ? ModItems.GOLDEN_MYSTERY_BOX.get() : ModItems.MYSTERY_BOX.get()));
            }
            if (data.hasMastery(SkillType.FARMING) && random.nextDouble() < .002 * (1 + IslandContext.onlineFarmers(player.server, java.util.Optional.of(farm)).stream()
                    .mapToDouble(PlayerStardewDataAPI::getDailyLuck).average().orElse(0)))
                drop(player, dropAt, new ItemStack(ModItems.GOLDEN_ANIMAL_CRACKER.get()));
            if (day > 2 && random.nextDouble() < .004) drop(player, dropAt, ArtifactDropService.rollCosmetic(random));
            if (day > 2 && random.nextDouble() < .0012)
                drop(player, dropAt, new ItemStack(ModItems.BOOKS.get("skill_book_" + random.nextInt(5)).get()));
            if (PlayerStardewDataAPI.isSpecialOrderRuleActive(player, "DROP_QI_BEANS") && random.nextBoolean())
                drop(player, dropAt, com.stardew.craft.specialorder.QiChallengeBeans.beanStack(player, 1));
        }
        level.playSound(null, hit, SoundEvents.AZALEA_LEAVES_HIT, SoundSource.BLOCKS, .7f, 1);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.PALM_LEAVES.get().defaultBlockState()),
                fruit.getX() + .5, fruit.getY() + .5, fruit.getZ() + .5, 8, .6, .2, .6, .03);
        return true;
    }

    /** Start at the canopy on the picker's side, below any solid branch over the landing spot. */
    private static Vec3 dropPosition(ServerPlayer player, BlockPos hit, BlockPos fruit) {
        var level = player.serverLevel();
        Vec3 feet = player.position();
        Vec3 trunk = Vec3.atCenterOf(hit);
        double reach = Math.min(.65, feet.distanceTo(trunk));
        Vec3 towardTree = new Vec3(trunk.x - feet.x, 0, trunk.z - feet.z).normalize().scale(reach);
        double x = feet.x + towardTree.x, z = feet.z + towardTree.z;
        double y = feet.y + .8;
        if (!level.noCollision(new AABB(x - .16, feet.y + .1, z - .16, x + .16, feet.y + player.getBbHeight(), z + .16))) {
            x = feet.x;
            z = feet.z;
        }
        while (y + .5 <= fruit.getY() + .5 && level.noCollision(
                new AABB(x - .16, y, z - .16, x + .16, y + .8, z + .16))) y += .5;
        return new Vec3(x, y, z);
    }

    private static void drop(ServerPlayer player, Vec3 at, ItemStack stack) {
        if (stack.isEmpty()) return;
        var item = new ItemEntity(player.serverLevel(), at.x, at.y, at.z, stack);
        item.setDeltaMovement(0, -.04, 0);
        item.setDefaultPickUpDelay();
        player.serverLevel().addFreshEntity(item);
    }

    private IslandCoconutPalms() {}
}
