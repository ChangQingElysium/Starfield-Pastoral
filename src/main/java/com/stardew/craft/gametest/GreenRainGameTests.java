package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.tree.TreeMoss;
import com.stardew.craft.tree.prefab.PrefabTreeRegistry;
import com.stardew.craft.weather.ecology.GreenRainWeedsBlock;
import com.stardew.craft.weather.ecology.GreenRainClumpBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Set;
import java.util.UUID;

@GameTestHolder("stardewcraft_green_rain")
@PrefixGameTestTemplate(false)
public final class GreenRainGameTests {
    private GreenRainGameTests() {}

    @GameTest(templateNamespace="stardewcraft_green_rain", template="fern", batch="green_rain_axe")
    public static void fernBaseAcceptsSurvivalAxe(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        var root = new BlockPos(-172, 64, 20);
        var registry = PrefabTreeRegistry.get(level);
        var def = com.stardew.craft.tree.WildTrees.GREEN_12;
        h.assertTrue(com.stardew.craft.tree.prefab.PrefabTreeManager.place(level, root, def, 1, true), "Public fern placement failed");
        var tree = registry.getByRoot(root);
        registry.trackConversion(tree, 47, 1, false);
        var members = new java.util.HashSet<>(tree.members());
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "FernAxe"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(root.getX() + .5, root.getY(), root.getZ() + 3.5);
        var base = root.south();
        var high = members.stream().filter(pos -> pos.getY() > root.getY() + 1).findFirst().orElseThrow();
        var permission = new BlockEvent.BreakEvent(level, base, level.getBlockState(base), player);
        com.stardew.craft.event.FarmAreaProtectionEvents.onBlockBreak(permission);
        h.assertTrue(!permission.isCanceled(), "Public fern blocked by building protection");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, base, level.getBlockState(base), player));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_AXE));
        MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, high, level.getBlockState(high), player));
        h.assertTrue(!tree.felled() && !level.isEmptyBlock(high), "Wrong tool or high frond felled fern");
        MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, base, level.getBlockState(base), player));
        h.assertTrue(tree.felled() && tree.members().size() == 12, "Outer stalk did not leave the full stump");
        var area = new AABB(root).inflate(20);
        var falling = level.getEntitiesOfClass(com.stardew.craft.entity.FallenPrefabTreeEntity.class, area);
        h.assertTrue(falling.size() == 1, "Expected one falling fern");
        var fern = com.stardew.craft.port.PortJava.getFirst(falling);
        members.addAll(tree.members());
        // The impact is in a different chunk from the root. Observe spawns even without a player ticking that chunk.
        var item = com.stardew.craft.item.ModItems.VANILLA_CATEGORY_ITEMS.get("fiddlehead_fern").get();
        var drops = new java.util.concurrent.atomic.AtomicInteger();
        java.util.function.Consumer<EntityJoinLevelEvent> observe = event -> {
            if (event.getLevel() == level && !event.loadedFromDisk() && event.getEntity() instanceof ItemEntity entity
                    && area.contains(entity.position()) && entity.getItem().is(item)) drops.addAndGet(entity.getItem().getCount());
        };
        MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.NORMAL, false, EntityJoinLevelEvent.class, observe);
        try {
            fern.tickCount = fern.getDurationTicks();
            fern.tick();
            h.assertTrue(drops.get() == 5, "Expected five fiddleheads at impact, got " + drops.get());
            var side = root.east();
            var stump = new BlockEvent.BreakEvent(level, side, level.getBlockState(side), player);
            com.stardew.craft.event.FarmAreaProtectionEvents.onBlockBreak(stump);
            h.assertTrue(!stump.isCanceled(), "Public stump blocked by building protection");
            MinecraftForge.EVENT_BUS.post(stump);
            h.assertTrue(drops.get() == 6, "Expected one more fiddlehead from stump, total " + drops.get());
        } finally {
            MinecraftForge.EVENT_BUS.unregister(observe);
        }
        h.assertTrue(registry.getByRoot(root) == null && members.stream().allMatch(pos ->
                level.isEmptyBlock(pos) && registry.getByMember(pos) == null), "Orphaned fern blocks or ownership");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_green_rain", template="fern", batch="autumn_tree_growth")
    public static void treeMaturingInAutumnUsesBareBranchesImmediately(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(8, 1, 8));
        var def = com.stardew.craft.tree.WildTrees.GREEN_10;
        var time = com.stardew.craft.time.StardewTimeManager.get();
        int oldSeason = time.getCurrentSeason();
        try {
            time.setCurrentSeason(2);
            h.assertTrue(com.stardew.craft.tree.prefab.PrefabTreeManager.place(level, root, def, 1, true), "Autumn placement failed");
            var registry = PrefabTreeRegistry.get(level);
            var tree = registry.getByRoot(root);
            h.assertTrue(level.getBlockState(root).getValue(com.stardew.craft.weather.ecology.GreenRainTreeBlocks.DeciduousRoot.BARE)
                    && tree.members().stream().anyMatch(p -> level.getBlockState(p).is(ModBlocks.GREEN_RAIN_TREE_10_BARE_BRANCH.get())),
                    "Autumn growth used a summer canopy");
            registry.reconcileTreeSeason(level, 0, null);
            h.assertTrue(tree.members().stream().anyMatch(p -> level.getBlockState(p).is(ModBlocks.OAK_LEAVES.get())),
                    "Spring missed an oak that had matured in autumn");
        } finally {
            time.setCurrentSeason(oldSeason);
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_green_rain", template="fern", batch="green_oak_seasons")
    public static void leaflessOakKeepsItsIdentityAndPlayerStorage(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(8, 1, 8));
        var def = com.stardew.craft.tree.WildTrees.GREEN_10;
        var registry = PrefabTreeRegistry.get(level);
        var time = com.stardew.craft.time.StardewTimeManager.get();
        int oldSeason = time.getCurrentSeason();
        try {
            time.setCurrentSeason(1);
            h.assertTrue(com.stardew.craft.tree.prefab.PrefabTreeManager.place(level, root, def, 1, true), "Summer oak missing");
            var tree = registry.getByRoot(root);
            var summer = Set.copyOf(tree.members());
            var marker = (com.stardew.craft.blockentity.NewTreePartBlockEntity)level.getBlockEntity(root);
            var id = marker.getGeneratedTreeId();
            var storage = summer.stream().filter(pos -> level.getBlockState(pos).is(ModBlocks.OAK_LEAVES.get())).findFirst().orElseThrow();
            level.setBlockAndUpdate(storage, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(storage);
            chest.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 3));
            registry.reconcileTreeSeason(level, 2, null);
            var bare = Set.copyOf(tree.members());
            h.assertTrue(tree == registry.getByRoot(root) && !bare.contains(storage), "Season change replaced the tree or claimed storage");
            h.assertTrue(bare.stream().anyMatch(pos -> level.getBlockState(pos).is(ModBlocks.GREEN_RAIN_TREE_10_BARE_BRANCH.get()))
                    && bare.stream().noneMatch(pos -> level.getBlockState(pos).is(ModBlocks.OAK_LEAVES.get())), "Foliage survived leaf fall");
            h.assertTrue(marker == level.getBlockEntity(root) && id.equals(marker.getGeneratedTreeId()), "Autumn replaced tree marker");
            var reload = PrefabTreeRegistry.load(registry.save(new CompoundTag()), level.registryAccess());
            reload.reconcileTreeSeason(level, 3, null);
            h.assertTrue(reload.getByRoot(root).members().equals(bare), "Reload changed winter ownership");
            reload.reconcileTreeSeason(level, 0, null);
            var after = reload.getByRoot(root).members();
            h.assertTrue(after.size() == summer.size()-1 && summer.containsAll(after), "Original canopy failed to return");
            h.assertTrue(level.getBlockEntity(storage) == chest && chest.getItem(0).getCount() == 3 && !after.contains(storage),
                    "Spring modified player storage");
            h.assertTrue(marker == level.getBlockEntity(root) && id.equals(marker.getGeneratedTreeId()), "Spring replaced tree marker");
        } finally {
            time.setCurrentSeason(oldSeason);
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_green_rain", template="fern", batch="fern_tapper")
    public static void tapperMountsOnPermanentFernButNotSummerBloom(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(8, 1, 8));
        var def = com.stardew.craft.tree.WildTrees.GREEN_12;
        h.assertTrue(com.stardew.craft.tree.prefab.PrefabTreeManager.place(level, root, def, 1, true), "Missing fern");
        var registry = PrefabTreeRegistry.get(level);
        var tree = registry.getByRoot(root);
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "FernTapper"));
        var item = com.stardew.craft.item.ModItems.TAPPER.get();
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(item, 2));
        var support = root.east();
        player.setPos(support.getX()+2.5, root.getY(), support.getZ()+.5);
        var shape = level.getBlockState(support).getShape(level, support);
        var point = shape.bounds().getCenter().add(net.minecraft.world.phys.Vec3.atLowerCornerOf(support));
        var hit = level.clip(new net.minecraft.world.level.ClipContext(player.getEyePosition(), point,
                net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
        var context = new net.minecraft.world.item.context.UseOnContext(player, hand, hit);
        var time = com.stardew.craft.time.StardewTimeManager.get();
        int previous = time.getCurrentSeason();
        try {
            time.setCurrentSeason(1);
            registry.trackConversion(tree, 45, 1, false);
            h.assertTrue(!item.useOn(context).consumesAction(), "Summer temporary fern accepted a tapper");
            var tag = registry.save(new CompoundTag());
            h.assertTrue(PrefabTreeRegistry.load(tag,level.registryAccess()).getByRoot(root).isTemporaryGreenRainTree(),
                    "Temporary fern lost status on reload");
            registry.unregister(tree);
            registry.register(root, def.id(), 1, Set.copyOf(tree.members()));
            h.assertTrue(item.useOn(context).consumesAction(), "Hand could not mount tapper on permanent fern");
            var mounted = com.stardew.craft.block.utility.TapperBlock.attachedTappers(level, tree.members());
            h.assertTrue(mounted.size() == 1, "Expected one mounted tapper");
            var pos = mounted.iterator().next();
            h.assertTrue(com.stardew.craft.block.utility.TapperBlock.findValidProductionDef(level, pos, level.getBlockState(pos)) == def,
                    "Mounted tapper cannot produce fern");
            h.assertTrue(!item.useOn(context).consumesAction(), "Duplicate tapper");
            var tapper = level.getBlockEntity(pos);
            time.setCurrentSeason(3);
            registry.reconcileTreeSeason(level, 3, null);
            var tapperState = level.getBlockState(pos);
            h.assertTrue(tapperState.canSurvive(level, pos) && level.getBlockEntity(pos) == tapper, "Winter dislodged the tapper");
            h.assertTrue(com.stardew.craft.block.utility.TapperBlock.findValidProductionDef(level, pos, tapperState) == def,
                    "Winter harvest lost its support");
            time.setCurrentSeason(0);
            registry.reconcileTreeSeason(level, 0, null);
            h.assertTrue(level.getBlockEntity(pos) == tapper && level.getBlockState(pos).canSurvive(level, pos), "Spring displaced the tapper");
        } finally {
            time.setCurrentSeason(previous);
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_green_rain", template="fern", batch="weather_tree_recovery")
    public static void originalOakVariantReturnsAroundPlayerStorage(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(8, 1, 8));
        var oak = com.stardew.craft.tree.WildTrees.OAK;
        var registry = PrefabTreeRegistry.get(level);
        h.assertTrue(com.stardew.craft.tree.prefab.PrefabTreeManager.place(level, root, oak, 2, true), "Ordinary oak missing");
        var before = Set.copyOf(registry.getByRoot(root).members());
        registry.trackConversion(registry.getByRoot(root), 47, 2, false);
        registry.reconcileGreenRain(level, 47, null);
        var changing = registry.getByRoot(root);
        h.assertTrue(changing.species().equals("green_rain_tree_10"), "Oak did not change on its rain day");
        var storage = before.stream().filter(pos -> !changing.members().contains(pos)).findFirst().orElseThrow();
        level.setBlockAndUpdate(storage, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
        var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(storage);
        chest.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 3));
        registry.reconcileGreenRain(level, 0, null);
        var restored = registry.getByRoot(root);
        h.assertTrue(restored != null && restored.species().equals("oak") && restored.variant() == 2, "Changed the original variant");
        h.assertTrue(registry.getByMember(storage) == null && level.getBlockEntity(storage) == chest && chest.getItem(0).getCount() == 3,
                "Restoration took ownership of player storage");
        registry.reconcileGreenRain(level, 0, null);
        h.assertTrue(restored == registry.getByRoot(root), "Ordinary tree restored twice");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_green_rain", template="fern", batch="green_rain_felling")
    public static void fernLeavesItsPaintedStumpAndNeverRegrowsLoot(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(8, 1, 8));
        var def = com.stardew.craft.tree.WildTrees.GREEN_12;
        h.assertTrue(com.stardew.craft.tree.prefab.PrefabTreeManager.place(level, root, def, 1, true), "Fern did not fit its fixture");
        var registry = PrefabTreeRegistry.get(level);
        var tree = registry.getByRoot(root);
        h.assertTrue(tree != null && tree.members().size() == 71, "Missing baked fern sections");
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "FernHarvester"));
        com.stardew.craft.tree.prefab.PrefabTreeChopHandler.explode(level, tree, player, 10);
        h.assertTrue(tree.felled() && tree.members().size() == 12, "Only the root survived instead of the full stump");
        h.assertTrue(level.getBlockState(root).getValue(com.stardew.craft.weather.ecology.GreenRainTreeBlocks.FernRoot.FELLED), "Adult face after felling");
        var copy = PrefabTreeRegistry.load(registry.save(new CompoundTag()), level.registryAccess());
        for (var pos : tree.members()) h.assertTrue(copy.getByMember(pos).felled(), "Unowned stump section after reload");
        var stump = Set.copyOf(tree.members());
        com.stardew.craft.tree.prefab.PrefabTreeChopHandler.explode(level, tree, player, 5);
        for (var pos : stump) h.assertTrue(level.isEmptyBlock(pos) && registry.getByMember(pos) == null, "Orphaned stump cell");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_green_rain", template="fern", batch="green_rain_winter")
    public static void seasonalFernStumpSurvivesReloadAndOpensInSpring(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(8, 1, 8));
        var def = com.stardew.craft.tree.WildTrees.GREEN_12;
        var registry = PrefabTreeRegistry.get(level);
        h.assertTrue(com.stardew.craft.tree.prefab.PrefabTreeManager.place(level, root, def, 1, true), "Missing summer fern");
        var summer = Set.copyOf(registry.getByRoot(root).members());
        registry.reconcileTreeSeason(level, 3, null);
        var stump = registry.getByRoot(root);
        h.assertTrue(stump.felled() && stump.members().size() == 12, "Winter silhouette");
        var storage = summer.stream().filter(p -> !stump.members().contains(p)).findFirst().orElseThrow();
        level.setBlockAndUpdate(storage, net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
        var reload = PrefabTreeRegistry.load(registry.save(new CompoundTag()), level.registryAccess());
        reload.reconcileTreeSeason(level, 0, null);
        var awake = reload.getByRoot(root);
        h.assertTrue(!awake.felled() && awake.members().size() == summer.size() - 1, "Fern failed to return after winter");
        h.assertTrue(level.getBlockState(storage).is(net.minecraft.world.level.block.Blocks.BARREL)
                && reload.getByMember(storage) == null, "Fern reclaimed player storage");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_green_rain", template="fern", batch="green_rain_seeds")
    public static void mossySeedChoosesTreeOnlyAfterSuccessfulPlanting(GameTestHelper h) {
        var level = h.getLevel();
        var ground = h.absolutePos(new BlockPos(8, 1, 8));
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "RainPlanter"));
        var seed = com.stardew.craft.item.ModItems.MOSSY_SEED.get();
        var stack = new net.minecraft.world.item.ItemStack(seed, 2);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        var point = new net.minecraft.world.phys.BlockHitResult(ground.getCenter(), net.minecraft.core.Direction.UP, ground, false);
        var ctx = new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, point);
        level.setBlockAndUpdate(ground, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        h.assertTrue(!seed.useOn(ctx).consumesAction() && stack.getCount() == 2, "Rejected planting consumed a seed");
        level.setBlockAndUpdate(ground, ModBlocks.DIRT.get().defaultBlockState());
        h.assertTrue(seed.useOn(ctx).consumesAction() && stack.getCount() == 1, "Seed was not planted on soil");
        var def = com.stardew.craft.tree.WildTrees.findBySapling(level.getBlockState(ground.above()));
        int expected = 10 + com.stardew.craft.util.StardewDeterministicRandom.createFromDoubles(level.getSeed(), 1, 0, 0, 0).nextInt(3);
        h.assertTrue(def != null && def.id().equals("green_rain_tree_" + expected), "Wrong saved species");
        h.assertTrue(com.stardew.craft.player.PlayerStardewDataAPI.getStat(player, "wildtreesplanted") == 1, "Planting counter advanced twice");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_green_rain", template="ring_utilities", batch="expired_green_rain")
    public static void firstLoadAfterTheRainPreservesPlayerChanges(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(3, 2, 3));
        if ((root.getX() & 15) > 11) root = root.west(3);
        if ((root.getZ() & 15) > 13) root = root.north(2);
        var weed = ModBlocks.GREEN_RAIN_WEEDS.get().defaultBlockState();
        for (var pos : new BlockPos[]{root, root.east(), root.south(), root.east().south(), root.east(2)})
            level.setBlock(pos, weed, Block.UPDATE_CLIENTS);
        h.assertTrue(GreenRainClumpBlock.assemble(level, root, false), "Patch missing before dawn");
        var replacement = root.east(3);
        level.setBlock(replacement, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(replacement);
        chest.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 7));
        var ordinary = root.east(2).south();
        level.setBlock(ordinary, ModBlocks.WILD_WEEDS.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        var chunk = level.getChunkAt(root);
        var stamp = com.stardew.craft.weather.ecology.GreenRainVegetation.BLOOM_DAY;
        com.stardew.craft.port.PortAttachments.setData(chunk, stamp, 40);
        com.stardew.craft.weather.ecology.GreenRainVegetation.loaded(level, chunk);
        h.assertTrue(!com.stardew.craft.port.PortAttachments.hasData(chunk, stamp), "Old flush left the chunk marked");
        for (var pos : new BlockPos[]{root, root.east(), root.south(), root.east().south(), root.east(2)})
            h.assertTrue(level.isEmptyBlock(pos), "Rain debris survived cleanup");
        h.assertTrue(level.getBlockState(ordinary).is(ModBlocks.WILD_WEEDS.get()), "Ordinary weed disappeared");
        h.assertTrue(level.getBlockEntity(replacement) == chest && chest.getItem(0).getCount() == 7, "Player chest was cleared");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_green_rain", template="ring_utilities")
    public static void fourPlantsShareOneClumpHarvest(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(3, 2, 3));
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "BushHarvester"));
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_AXE));
        var missing = root.east().south();
        for (var pos : new BlockPos[]{root, root.east(), root.south()})
            level.setBlock(pos, ModBlocks.GREEN_RAIN_WEEDS.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        h.assertTrue(!GreenRainClumpBlock.assemble(level, root, true), "Three weeds made a full bush");
        level.setBlock(missing, ModBlocks.WILD_WEEDS.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        h.assertTrue(GreenRainClumpBlock.assemble(level, root, true), "Complete patch did not merge");
        for (int swing = 0; swing < 4; swing++) {
            int i = swing;
            h.runAfterDelay(1 + 4 * swing, () -> {
                h.assertTrue(GreenRainClumpBlock.hit(level, root.offset(i % 2, 0, i / 2), player), "Missed footprint hit " + i);
                h.assertTrue(!GreenRainClumpBlock.hit(level, root, player), "One swing hit multiple cells");
                if (i == 3) {
                    for (var pos : new BlockPos[]{root, root.east(), root.south(), missing})
                        h.assertTrue(level.isEmptyBlock(pos), "Orphan bush cell " + pos);
                    var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(root).inflate(2));
                    for (var item : java.util.List.of(com.stardew.craft.item.ModItems.MOSS.get(), com.stardew.craft.item.ModItems.FIBER.get())) {
                        int count = drops.stream().filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
                        h.assertTrue(count >= 2 && count <= 3, "Incorrect bush yield " + item + " " + count);
                    }
                    h.succeed();
                }
            });
        }
    }

    @GameTest(templateNamespace="stardewcraft_green_rain", template="ring_utilities")
    public static void toughWeedRejectsOverlappingHarvests(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3,2,3));
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "RainHarvester"));
        for (int variant : new int[]{2,3,7}) {
            // Each plant uses its own position and hit timer.
            var plant = pos.offset(variant,0,0);
            level.setBlock(plant, ModBlocks.GREEN_RAIN_WEEDS.get().defaultBlockState()
                    .setValue(GreenRainWeedsBlock.VARIANT, variant), Block.UPDATE_CLIENTS);
            h.assertTrue(GreenRainWeedsBlock.cut(level,plant,player,null), "First hit failed");
            h.assertTrue(level.getBlockState(plant).getValue(GreenRainWeedsBlock.DAMAGED), "First hit removed a tough weed");
            h.assertTrue(!GreenRainWeedsBlock.cut(level,plant,player,null), "Same swing removed a two-hit weed");
        }
        h.runAfterDelay(5, () -> {
            for (int variant : new int[]{2,3,7}) {
                var plant=pos.offset(variant,0,0);
                h.assertTrue(GreenRainWeedsBlock.cut(level,plant,player,null), "Second swing did not harvest weed");
                h.assertTrue(!GreenRainWeedsBlock.cut(level,plant,player,null), "Raced harvest succeeded twice");
            }
            h.succeed();
        });
    }

    @GameTest(templateNamespace="stardewcraft_green_rain", template="ring_utilities")
    public static void oneTreeOwnsTheMossOnAllOfItsLogs(GameTestHelper h) {
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(4,2,4));
        var stem=root.above();
        level.setBlock(root,ModBlocks.OAK_ROOT.get().defaultBlockState().setValue(TreeMoss.MOSSY,true),2);
        level.setBlock(stem,ModBlocks.OAK_LOG.get().defaultBlockState().setValue(TreeMoss.MOSSY,true),2);
        var seed=new PrefabTreeRegistry();
        seed.register(root,"oak",1,Set.of(root,stem));
        var tag=seed.save(new CompoundTag());
        tag.getList("Trees",10).getCompound(0).putBoolean("Moss",true);
        var registry=PrefabTreeRegistry.load(tag,level.registryAccess());
        h.assertTrue(registry.takeMoss(level,stem,2),"Marked tree had no moss");
        h.assertTrue(!registry.takeMoss(level,root,1),"Another member yielded the same moss");
        h.assertTrue(!level.getBlockState(root).getValue(TreeMoss.MOSSY) && !level.getBlockState(stem).getValue(TreeMoss.MOSSY),"Partial coating survived");
        var saved = registry.save(new CompoundTag());
        h.assertTrue(saved.getList("Trees",10).getCompound(0).getInt("GrowthStage")==10, "Moss regrowth stage was not retained");
        var reload=PrefabTreeRegistry.load(saved,level.registryAccess());
        h.assertTrue(!reload.takeMoss(level,root,1), "Reload restored harvested moss");
        h.succeed();
    }
}
