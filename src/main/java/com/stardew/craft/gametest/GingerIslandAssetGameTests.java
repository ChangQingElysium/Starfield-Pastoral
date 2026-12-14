package com.stardew.craft.gametest;

import com.stardew.craft.port.PortItemData;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.TapperBlock;
import com.stardew.craft.blockentity.TapperBlockEntity;
import com.stardew.craft.gingerisland.CooledLavaBlock;
import com.stardew.craft.gingerisland.GingerIslandAssets;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.GingerIslandStateDecorBlock;
import com.stardew.craft.gingerisland.HeavyTapperBlock;
import com.stardew.craft.gingerisland.IslandContext;
import com.stardew.craft.gingerisland.IslandFlameBlock;
import com.stardew.craft.gingerisland.OstrichIncubatorBlock;
import com.stardew.craft.gingerisland.TropicalBedBlock;
import com.stardew.craft.gingerisland.VolcanoCooling;
import com.stardew.craft.gingerisland.VolcanoFloorSwitchBlock;
import com.stardew.craft.gingerisland.WalnutDebris;
import com.stardew.craft.interior.InteriorRegionRegistry;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.menu.MiniForgeMenu;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.tree.WildTrees;
import com.stardew.craft.tree.prefab.PrefabTreeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.capabilities.Capabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_ginger_assets")
@PrefixGameTestTemplate(false)
public final class GingerIslandAssetGameTests {
    // Even the small behavioral tests write at relative (5..9, 3, 5..9).
    // Keep them inside a real 20x10x20 fixture instead of the legacy 1x1x1 file.
    private static final String NS = "stardewcraft_ginger_collision";

    @GameTest(templateNamespace = NS, template = "empty")
    public static void objectStatesShareOneRegistrationAndPreservePicking(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(5, 3, 5));
        var pedestal = (GingerIslandStateDecorBlock) GingerIslandBlocks.get("ginger_gem_pedestal");
        var ruby = pedestal.defaultBlockState().setValue(GingerIslandStateDecorBlock.GEM,
                GingerIslandStateDecorBlock.Gem.RUBY);
        level.setBlock(pos, ruby, 3);
        h.assertTrue(pedestal.modelForState(ruby).endsWith("/gem_pedestal_ruby"), "Gem state selects the wrong model");
        var picked = pedestal.getCloneItemStack(level, pos, ruby);
        h.assertTrue(ItemStack.isSameItemSameTags(picked, new ItemStack(pedestal))
                        && !PortItemData.has(picked, DataComponents.BLOCK_STATE),
                "Picking a pedestal leaked its offering as an item state or created a second item");
        var ids = GingerIslandAssets.blocks().stream().map(GingerIslandAssets.BlockAsset::id).toList();
        h.assertTrue(ids.stream().filter(id -> id.startsWith("ginger_gem_pedestal")).count() == 1,
                "Gem variations are still registered as independent blocks");
        h.assertTrue(!ids.contains("ginger_basic_window_night") && !ids.contains("ginger_crystal_cave_statue_active")
                && !ids.contains("ginger_construction_chip_3d"), "State/effect pieces still pollute the item catalog");
        for (var asset : GingerIslandAssets.blocks()) {
            if (!asset.kind().equals("state_decor") || GingerIslandBlocks.get(asset.id()) instanceof com.stardew.craft.gingerisland.RetiredPalmBlock) continue;
            var registered = GingerIslandBlocks.get(asset.id());
            if (registered instanceof com.stardew.craft.gingerisland.GingerIslandSurfaceBlock surface) {
                h.assertTrue(surface.variantCount() == asset.state_models().size(), "Lost surface variants: " + asset.id());
                for (int i = 0; i < surface.variantCount(); i++)
                    h.assertTrue(surface.defaultBlockState().setValue(com.stardew.craft.gingerisland.GingerIslandSurfaceBlock.VARIANT, i)
                            .isCollisionShapeFullBlock(level, pos), "Missing solid cliff face: " + i);
                continue;
            }
            var block = (GingerIslandStateDecorBlock) registered;
            for (var choice : asset.state_models().entrySet()) {
                var state = new com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties(
                        java.util.Map.of(asset.state_property(), choice.getKey())).apply(block.defaultBlockState());
                h.assertTrue(block.modelForState(state).equals(choice.getValue()), "Unresolved state: " + asset.id());
                h.assertTrue(!state.getShape(level, pos).isEmpty(), "State has no collision: " + asset.id());
            }
        }
        h.succeed();
    }

    @GameTest(templateNamespace = NS, template = "empty")
    public static void volcanoSwitchLatchesOnlyForGroundedPlayers(GameTestHelper h) {
        var level = h.getLevel();
        var button = (VolcanoFloorSwitchBlock) GingerIslandBlocks.get("ginger_volcano_floor_switch");
        var pos = h.absolutePos(new BlockPos(6, 3, 6));
        var other = pos.east(3);
        level.setBlock(pos, button.defaultBlockState(), 3);
        level.setBlock(other, button.defaultBlockState(), 3);
        var drop = new net.minecraft.world.entity.item.ItemEntity(level, pos.getX() + .5, pos.getY() + .25,
                pos.getZ() + .5, new ItemStack(net.minecraft.world.item.Items.STONE));
        button.stepOn(level, pos, level.getBlockState(pos), drop);
        h.assertTrue(!level.getBlockState(pos).getValue(VolcanoFloorSwitchBlock.PRESSED), "Item pressed a player-only switch");
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Volcano switch test"));
        player.setPos(Vec3.atBottomCenterOf(pos).add(0, .25, 0));
        player.setOnGround(false);
        button.stepOn(level, pos, level.getBlockState(pos), player);
        h.assertTrue(!level.getBlockState(pos).getValue(VolcanoFloorSwitchBlock.PRESSED), "Flying player pressed a switch");
        player.setOnGround(true);
        button.stepOn(level, pos, level.getBlockState(pos), player);
        h.assertTrue(level.getBlockState(pos).getValue(VolcanoFloorSwitchBlock.PRESSED), "Grounded player could not press switch");
        h.assertTrue(!level.getBlockState(other).getValue(VolcanoFloorSwitchBlock.PRESSED), "Unrelated switch changed");
        var shape = level.getBlockState(pos).getCollisionShape(level, pos);
        h.assertTrue(shape.toAabbs().size() == 1 && shape.max(Direction.Axis.Y) == 2.0 / 16,
                "Pressed switch must use one low AABB");
        player.setPos(Vec3.atBottomCenterOf(other));
        h.runAfterDelay(30, () -> {
            h.assertTrue(level.getBlockState(pos).getValue(VolcanoFloorSwitchBlock.PRESSED), "Switch released after player left");
            h.assertTrue(!level.getBlockState(other).getValue(VolcanoFloorSwitchBlock.PRESSED), "Other island position changed");
            h.succeed();
        });
    }

    @GameTest(templateNamespace = NS, template = "empty")
    public static void registeredResourcesAndFunctionalTypes(GameTestHelper h) {
        var level = h.getLevel();
        for (var asset : GingerIslandAssets.blocks()) {
            var block = GingerIslandBlocks.get(asset.id());
            h.assertTrue((block.asItem() != net.minecraft.world.item.Items.AIR) == GingerIslandAssets.hasInventoryForm(asset.id()), "Unexpected inventory form: " + asset.id());
            String path = "/assets/stardewcraft/models/" + asset.model().split(":", 2)[1] + ".json";
            h.assertTrue(GingerIslandAssets.class.getResource(path) != null, "Missing packaged model: " + asset.id());
            if (!asset.kind().equals("cube")) {
                h.assertTrue(!block.defaultBlockState().getShape(level, h.absolutePos(new BlockPos(4, 4, 4))).isEmpty(),
                        "Missing authored collision: " + asset.id());
            }
        }
        h.assertTrue(GingerIslandBlocks.get("ginger_tropical_bed") instanceof TropicalBedBlock, "Bed is inert decoration");
        h.assertTrue(GingerIslandBlocks.get("ginger_heavy_tapper") instanceof HeavyTapperBlock, "Tapper is inert decoration");
        h.assertTrue(GingerIslandBlocks.get("ginger_tropical_tv") instanceof com.stardew.craft.block.tv.TVBlock, "TV is inert decoration");
        h.assertTrue(GingerIslandBlocks.get("ginger_ostrich_incubator_empty") instanceof OstrichIncubatorBlock, "Incubator is inert decoration");
        h.succeed();
    }

    @GameTest(templateNamespace = NS, template = "empty")
    public static void retiredWreckStatesRemainReadableWithoutItems(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        var blocks = registries.registryOrThrow(net.minecraft.core.registries.Registries.BLOCK);
        for (String name : java.util.List.of("ginger_captain_cabin_shell", "ginger_island_shipwreck")) {
            var id = new net.minecraft.resources.ResourceLocation("stardewcraft", name);
            var block = blocks.get(id);
            h.assertTrue(block instanceof com.stardew.craft.gingerisland.LegacyCaptainRoomBlock, "Missing old state " + id);
            h.assertTrue(block.asItem() == net.minecraft.world.item.Items.AIR, "Retired item " + id);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = NS, template = "empty")
    public static void ostrichIncubatorOneReceiptReadyAppearanceAndUpperAccess(GameTestHelper h) {
        var level = h.getLevel();
        var block = (OstrichIncubatorBlock) GingerIslandBlocks.get("ginger_ostrich_incubator_empty");
        var pos = h.absolutePos(new BlockPos(5, 3, 5));
        var state = block.defaultBlockState();
        level.setBlock(pos, state, 3);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        h.assertTrue(level.getBlockEntity(pos.above()) instanceof com.stardew.craft.port.PortMachineExtensions.ExtensionBlockEntity,
                "Upper cell must only have an inventory-free Forge capability proxy");
        var be = (com.stardew.craft.blockentity.IncubatorBlockEntity) level.getBlockEntity(pos);
        h.assertTrue(com.stardew.craft.port.PortCapabilities.getCapability(level, Capabilities.ItemHandler.BLOCK, pos.above(), Direction.UP) == be.getAutomationItemHandler(),
                "Upper cell does not forward to its single incubation input");
        var tag = new CompoundTag();
        tag.put("Input", com.stardew.craft.port.PortItemStacks.save(new ItemStack(ModItems.OSTRICH_EGG.get()), level.registryAccess()));
        tag.putBoolean("Ready", true); tag.putLong("ReadyAt", 0); tag.putUUID("NewbornReceipt", UUID.randomUUID());
        be.load(tag);
        h.assertTrue(be.isReady() && be.hasInput() && !be.isWorking(), "Ready egg state was lost");
        h.assertTrue(!be.canApplyFairyDust(), "Source machine forbids fairy dust");
        h.assertTrue(OstrichIncubatorBlock.completionMorning(0, 9000) == 9600
                && OstrichIncubatorBlock.completionMorning(1000, 4500) == 6400
                && OstrichIncubatorBlock.completionMorning(0, 9600) == 9600,
                "Incubation must finish overnight, including profession-adjusted durations");
        h.runAfterDelay(25, () -> {
            h.assertTrue(level.getBlockState(pos).getValue(OstrichIncubatorBlock.LOADED)
                    && level.getBlockState(pos.above()).getValue(OstrichIncubatorBlock.LOADED),
                    "Ready egg must remain visible even when working is false");
            level.removeBlock(pos, false);
            h.assertTrue(level.isEmptyBlock(pos.above()), "Upper incubator survived removing main");
            h.succeed();
        });
    }

    @GameTest(templateNamespace = NS, template = "empty")
    public static void fireplaceStateLightingAndExtensionInteraction(GameTestHelper h) {
        var level = h.getLevel();
        var fireplace = (IslandFlameBlock) GingerIslandBlocks.get("ginger_stove_fireplace");
        var pos = h.absolutePos(new BlockPos(6, 3, 6));
        var state = fireplace.defaultBlockState();
        level.setBlock(pos, state, 2 | 16);
        h.assertTrue(fireplace.placeExtensions(level, pos, state), "Fireplace placement failed");
        h.assertTrue(!fireplace.placementPositions(pos,Direction.NORTH).contains(pos.above(4).east()),
                "Narrow chimney reserved its empty neighboring cell");
        var window=GingerIslandBlocks.get("ginger_basic_window");
        for (var part : MapDecorStaticBlock.Part.values()) {
            var day=window.defaultBlockState().setValue(MapDecorStaticBlock.PART,part);
            h.assertTrue(day.getLightEmission(level,pos)==14 && day.setValue(
                    com.stardew.craft.gingerisland.GingerIslandStateDecorBlock.NIGHT,true).getLightEmission(level,pos)==4,
                    "Both halves of the window must illuminate without a backing lamp");
        }
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Fireplace test"));
        var extension = pos.above();
        h.assertTrue(level.getBlockState(extension).is(fireplace), "Missing interactive chimney cell");
        var hit = new BlockHitResult(Vec3.atCenterOf(extension), Direction.NORTH, extension, false);
        h.assertTrue(PortBlockInteraction.stateUseWithoutItem(level.getBlockState(extension), level, player, hit).consumesAction(), "Extension click was ignored");
        h.assertTrue(level.getBlockState(pos).getValue(IslandFlameBlock.LIT)
                && level.getBlockState(extension).getValue(IslandFlameBlock.LIT), "Lit state did not propagate");
        h.assertTrue(fireplace.getLightEmission(level.getBlockState(pos), level, pos) == 15, "Lit fireplace emits no light");
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(extension), level, player, hit);
        h.assertTrue(!level.getBlockState(pos).getValue(IslandFlameBlock.LIT)
                && fireplace.getLightEmission(level.getBlockState(pos), level, pos) == 0, "Extinguished fireplace still lights");
        h.succeed();
    }

    private static BlockPos rotate(BlockPos offset, Direction facing) {
        return switch (facing) {
            case NORTH -> offset;
            case EAST -> new BlockPos(-offset.getZ(), offset.getY(), offset.getX());
            case SOUTH -> new BlockPos(-offset.getX(), offset.getY(), -offset.getZ());
            case WEST -> new BlockPos(offset.getZ(), offset.getY(), -offset.getX());
            default -> throw new IllegalArgumentException();
        };
    }

    private static String extensionPlacementFailure(ServerLevel level, MapDecorStaticBlock block,
                                                    BlockPos main, BlockState state) {
        var shape = state.getShape(level, main);
        var cells = new LinkedHashSet<BlockPos>();
        shape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> {
            for (int x = (int) Math.floor(minX + 1.0E-7); x < Math.ceil(maxX - 1.0E-7); x++)
                for (int y = (int) Math.floor(minY + 1.0E-7); y < Math.ceil(maxY - 1.0E-7); y++)
                    for (int z = (int) Math.floor(minZ + 1.0E-7); z < Math.ceil(maxZ - 1.0E-7); z++)
                        cells.add(main.offset(x, y, z));
        });
        var rejected = new ArrayList<String>();
        for (var cell : cells) {
            if (cell.equals(main)) continue;
            var current = level.getBlockState(cell);
            boolean replaceable = current.canBeReplaced();
            boolean ownedExtension = current.is(block) && current.getValue(MapDecorStaticBlock.PART)
                    == MapDecorStaticBlock.Part.EXTENSION && main.equals(block.findMainPos(level, cell, current));
            boolean inHeight = !level.isOutsideBuildHeight(cell);
            boolean inBorder = level.getWorldBorder().isWithinBounds(cell);
            boolean loaded = level.hasChunkAt(cell);
            boolean protectedWrite = com.stardew.craft.building.runtime.BuildingProtection.deniesReplacement(
                    level, cell, state.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION));
            if ((!replaceable && !ownedExtension) || !inHeight || !inBorder || !loaded || protectedWrite) {
                rejected.add(cell.subtract(main) + "=" + current + "/replace=" + replaceable
                        + "/owned=" + ownedExtension + "/height=" + inHeight + "/border=" + inBorder
                        + "/loaded=" + loaded + "/protected=" + protectedWrite);
            }
        }
        return "main=" + main + ", state=" + level.getBlockState(main) + ", wanted=" + state
                + ", bounds=" + (shape.isEmpty() ? "empty" : shape.bounds())
                + ", occupiedCells=" + cells.size() + ", rejectedCells=" + rejected;
    }

    @GameTest(templateNamespace = "stardewcraft_ginger_placement", template = "large_empty")
    public static void tropicalBedTwoLanesAllFacingsAndCleanup(GameTestHelper h) {
        prepareAssemblySpace(h);
        var level = h.getLevel();
        var bed = (TropicalBedBlock) GingerIslandBlocks.get("ginger_tropical_bed");
        BlockPos main = h.absolutePos(new BlockPos(40, 4, 40)).above(bed.placementAnchorYOffset());
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            assertFootprintInside(h, bed, main, facing);
            var cells=bed.placementPositions(main,facing);
            h.assertTrue(cells.size()==10 && !cells.contains(main.above().offset(rotate(new BlockPos(0,0,1),facing))),
                    "Bed reserved the aisle or the air over the mattress: "+facing);
            var state = bed.defaultBlockState().setValue(MapDecorStaticBlock.FACING, facing);
            level.setBlock(main, state, 2 | 16);
            boolean placed = bed.placeExtensions(level, main, state);
            h.assertTrue(placed, "Bed footprint failed: " + facing
                    + (placed ? "" : "; " + extensionPlacementFailure(level, bed, main, state)));
            for (int lane = 0; lane < 2; lane++) {
                BlockPos foot = main.offset(rotate(new BlockPos(lane, 0, 0), facing));
                BlockPos head = main.offset(rotate(new BlockPos(lane, 0, 2), facing));
                h.assertTrue(level.getBlockState(head).is(bed) && bed.sleepAnchor(level, foot, level.getBlockState(foot)).equals(head),
                        "Wrong lane/head position: " + facing + "/" + lane);
                h.assertTrue(bed.sleepAnchor(level, head, level.getBlockState(head)).equals(head), "Head must resolve its own lane");
            }
            h.assertTrue(bed.sleepYOffset() == 15.0 / 16.0, "Sleeper does not match authored blanket height");
            MapDecorStaticBlock.runWithDropsSuppressed(() -> level.removeBlock(main, false));
            for (BlockPos pos : BlockPos.betweenClosed(main.offset(-5, -1, -5), main.offset(5, 3, 5))) {
                h.assertTrue(!level.getBlockState(pos).is(bed), "Bed extension remained after removal: " + facing + " " + pos);
            }
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_ginger_placement", template = "large_empty")
    public static void exoticBedTwoSleepersAndSupport(GameTestHelper h) {
        prepareAssemblySpace(h);
        var level = h.getLevel();
        var bed = com.stardew.craft.block.ModBlocks.EXOTIC_DOUBLE_BED.get();
        var main = h.absolutePos(new BlockPos(7, 3, 7));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var left = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Left sleeper"));
            var right = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Right sleeper"));
            var stack = new net.minecraft.world.item.ItemStack(bed);
            left.setPos(Vec3.atBottomCenterOf(main.above(4)));
            left.setYRot(facing.getOpposite().toYRot());
            left.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
            for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++)
                level.setBlockAndUpdate(main.offset(rotate(new BlockPos(x, -1, z), facing)), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            var missing = main.offset(rotate(new BlockPos(2, -1, 2), facing));
            var ctx = new net.minecraft.world.item.context.BlockPlaceContext(left, net.minecraft.world.InteractionHand.MAIN_HAND,
                    stack, new BlockHitResult(Vec3.atBottomCenterOf(main), Direction.UP, main.below(), false));
            level.removeBlock(missing, false);
            h.assertTrue(bed.getStateForPlacement(ctx) == null, "Missing corner support " + facing);
            level.setBlockAndUpdate(missing, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            h.assertTrue(((net.minecraft.world.item.BlockItem) stack.getItem()).place(ctx).consumesAction(), "Placement " + facing);
            var leftHead = main.offset(rotate(new BlockPos(0,0,2), facing));
            var rightHead = main.offset(rotate(new BlockPos(2,0,2), facing));
            var rightFoot = main.offset(rotate(new BlockPos(2,0,0), facing));
            h.assertTrue(bed.sleepAnchor(level,main,level.getBlockState(main)).equals(leftHead)
                    && bed.sleepAnchor(level,rightFoot,level.getBlockState(rightFoot)).equals(rightHead), "Pillow selection " + facing);
            h.assertTrue(level.isEmptyBlock(main.offset(rotate(new BlockPos(1,1,1), facing))), "Air over the quilt was reserved");
            left.startSleeping(leftHead);
            right.startSleeping(rightHead);
            h.assertTrue(left.isSleeping() && right.isSleeping() && left.distanceToSqr(right) == 4.0
                    && left.getY() == main.getY() + 14.0/16 && right.getY() == left.getY(), "Two sleepers failed to align " + facing);
            left.stopSleeping();
            right.stopSleeping();
            MapDecorStaticBlock.runWithDropsSuppressed(() -> level.removeBlock(rightHead.above(), false));
            for (var cell : bed.placementPositions(main, facing))
                h.assertTrue(!level.getBlockState(cell).is(bed), "Orphan bed cell " + cell);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = NS, template = "empty")
    public static void heavyTapperOneJobRoundedDaysAndUpperAutomation(GameTestHelper h) {
        var level = h.getLevel();
        var registry = PrefabTreeRegistry.get(level);
        var def = WildTrees.OAK;
        BlockPos root = h.absolutePos(new BlockPos(6, 3, 6)), log = root.above(), pos = root.south();
        level.setBlock(root, def.modernRoot().get().defaultBlockState(), 2);
        level.setBlock(log, def.modernLog().get().defaultBlockState(), 2);
        registry.register(root, def.id(), 1, Set.of(root, log));
        try {
            var heavy = (HeavyTapperBlock) GingerIslandBlocks.get("ginger_heavy_tapper");
            var state = heavy.defaultBlockState().setValue(TapperBlock.FACING, Direction.NORTH);
            level.setBlock(pos, state, 3);
            heavy.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
            h.assertTrue(level.getBlockState(pos.above()).getValue(HeavyTapperBlock.UPPER), "Upper part not installed");
            h.assertTrue(level.getBlockEntity(pos.above()) instanceof com.stardew.craft.port.PortMachineExtensions.ExtensionBlockEntity,
                    "Upper part must only have an inventory-free Forge capability proxy");
            var be = (TapperBlockEntity) level.getBlockEntity(pos);
            be.ensureCycleStarted(state);
            h.assertTrue(be.hasProduct() && be.isProductionSiteValid(), "Heavy tapper did not produce");
            h.assertTrue(TapperBlock.attachedTappers(level, Set.of(root, log)).equals(Set.of(pos)), "Upper half counted as another tapper");
            h.assertTrue(com.stardew.craft.port.PortCapabilities.getCapability(level, Capabilities.ItemHandler.BLOCK, pos.above(), Direction.UP) == be.getAutomationItemHandler(),
                    "Upper automation must resolve the main job");
            long heavyTime = be.getRemainingAbsMinutes();
            var client = new TapperBlockEntity(pos, state);
            be.advanceDays(7);
            var ripe = (net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket) be.getUpdatePacket();
            client.load(ripe.getTag());
            h.assertTrue(client.isReady() && client.hasProduct(), "Mature tapper packet must show the bubble");
            h.assertTrue(!be.harvestOne().isEmpty(), "Heavy tapper should deliver the resin");
            var next = (net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket) be.getUpdatePacket();
            client.load(next.getTag());
            h.assertTrue(!client.isReady() && client.hasProduct(), "Next cycle must clear the previous bubble");
            level.removeBlock(pos, false);
            h.assertTrue(level.isEmptyBlock(pos.above()), "Upper part survived main removal");
            var ordinary = ModBlocks.TAPPER.get();
            var normalState = ordinary.defaultBlockState().setValue(TapperBlock.FACING, Direction.NORTH);
            level.setBlock(pos, normalState, 3);
            ordinary.setPlacedBy(level, pos, normalState, null, ItemStack.EMPTY);
            var normal = (TapperBlockEntity) level.getBlockEntity(pos);
            normal.ensureCycleStarted(normalState);
            h.assertTrue(normal.getRemainingAbsMinutes() - heavyTime == 4L * 1600,
                    "Oak must round 7 days to 3 mornings, rather than halve the remaining minutes");
        } finally {
            level.removeBlock(pos, false);
            registry.unregister(registry.getByRoot(root));
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_ginger_placement", template = "large_empty")
    public static void forgeExtensionOpensSameMenuAndTracksWorkstation(GameTestHelper h) {
        prepareAssemblySpace(h);
        var level = h.getLevel();
        var forge = (MapDecorStaticBlock) GingerIslandBlocks.get("ginger_caldera_forge");
        var pos = h.absolutePos(new BlockPos(40, 4, 40)).above(forge.placementAnchorYOffset());
        assertFootprintInside(h, forge, pos, Direction.NORTH);
        var state = forge.defaultBlockState();
        level.setBlock(pos, state, 2 | 16);
        h.assertTrue(forge.placeExtensions(level, pos, state), "Forge footprint failed");
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Forge test")) {
            @Override public OptionalInt openMenu(MenuProvider provider) {
                containerMenu = provider.createMenu(1, getInventory(), this);
                return OptionalInt.of(1);
            }
        };
        BlockPos cell = BlockPos.betweenClosed(pos.offset(-4, 0, -4), pos.offset(4, 4, 4)).iterator().next();
        for (BlockPos candidate : BlockPos.betweenClosed(pos.offset(-4, 0, -4), pos.offset(4, 4, 4))) {
            if (level.getBlockState(candidate).is(forge) && !candidate.equals(pos)) { cell = candidate.immutable(); break; }
        }
        h.assertTrue(!cell.equals(pos) && level.getBlockState(cell).is(forge), "No interactive forge extension");
        player.setPos(Vec3.atCenterOf(cell));
        var result = PortBlockInteraction.stateUseWithoutItem(level.getBlockState(cell), level, player, new BlockHitResult(Vec3.atCenterOf(cell), Direction.NORTH, cell, false));
        h.assertTrue(result.consumesAction() && player.containerMenu instanceof MiniForgeMenu, "Extension did not open forge rules");
        h.assertTrue(player.containerMenu.stillValid(player), "Nearby user rejected");
        player.setPos(Vec3.atCenterOf(cell).add(30, 0, 0));
        h.assertTrue(!player.containerMenu.stillValid(player), "Menu survived walking away");
        player.setPos(Vec3.atCenterOf(cell));
        level.removeBlock(pos, false);
        h.assertTrue(!player.containerMenu.stillValid(player), "Menu survived destroying workstation");
        player.containerMenu.removed(player);
        h.succeed();
    }

    private static void prepareAssemblySpace(GameTestHelper h) {
        var level = h.getLevel();
        for (BlockPos relative : BlockPos.betweenClosed(10, 3, 10, 69, 23, 69)) {
            BlockPos pos = h.absolutePos(relative);
            h.assertTrue(com.stardew.craft.port.PortGameTests.getBounds(h).contains(Vec3.atCenterOf(pos)), "Assembly setup escaped the real fixture");
            level.setBlock(pos, relative.getY() == 3 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 18);
        }
    }

    private static void assertFootprintInside(GameTestHelper h, MapDecorStaticBlock block, BlockPos main, Direction facing) {
        for (BlockPos cell : block.placementPositions(main, facing)) {
            h.assertTrue(com.stardew.craft.port.PortGameTests.getBounds(h).contains(Vec3.atCenterOf(cell)), "Assembly footprint escaped the real fixture: " + cell);
        }
    }

    @GameTest(templateNamespace = NS, template = "empty")
    public static void walnutFarmIsolationPersistenceAndDebrisIdentity(GameTestHelper h) {
        var level = h.getLevel();
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        var a = GoldenWalnutData.get(level.getServer(), first);
        var b = GoldenWalnutData.get(level.getServer(), second);
        h.assertTrue(a == GoldenWalnutData.get(level.getServer(), first) && a != b, "Farm members must share only their farm's wallet");
        h.assertTrue(a.markCollectedNut("BananaShrine") && !a.markCollectedNut("BananaShrine"), "Puzzle debris may be issued twice");
        a.discover(3);
        h.assertTrue(a.spend(2) && !a.spend(2) && a.balance() == 1 && a.found() == 3, "Spending changed discovery or overspent");
        for (int i = 0; i < 5; i++) h.assertTrue(a.reserveLimitedDrop("Fishing", 5), "Premature quota exhaustion");
        h.assertTrue(!a.reserveLimitedDrop("Fishing", 5) && b.markCollectedNut("BananaShrine") && b.limitedDrops("Fishing") == 0,
                "Reward quota leaked across farms");
        var restored = GoldenWalnutData.load(a.save(new CompoundTag()), level.registryAccess());
        h.assertTrue(restored.balance() == 1 && restored.found() == 3 && restored.isCollected("BananaShrine")
                && !restored.reserveLimitedDrop("Fishing", 5), "Reward state did not persist");
        ItemStack x = new ItemStack(ModItems.GOLDEN_WALNUT.get()), y = x.copy();
        CustomData.update(DataComponents.CUSTOM_DATA, x, tag -> tag.putUUID(WalnutDebris.FARM_ID, first));
        CustomData.update(DataComponents.CUSTOM_DATA, y, tag -> tag.putUUID(WalnutDebris.FARM_ID, second));
        h.assertTrue(!ItemStack.isSameItemSameTags(x, y) && WalnutDebris.owner(x).orElseThrow().equals(first),
                "Vanilla merging could combine different farms' walnut rewards");
        h.succeed();
    }

    private static String location(GameTestHelper h, BlockPos pos, String ledger, String farm, String floor) {
        JsonObject root = JsonParser.parseString(InteriorRegionRegistry.getCachedJson()).getAsJsonObject();
        JsonObject entry = new JsonObject(), properties = new JsonObject();
        entry.addProperty("dimension", h.getLevel().dimension().location().toString());
        entry.addProperty("ledger_id", ledger);
        entry.addProperty("priority", 1000000);
        JsonArray min = new JsonArray(), max = new JsonArray();
        for (int value : new int[]{pos.getX() - 2, pos.getY() - 2, pos.getZ() - 2}) min.add(value);
        for (int value : new int[]{pos.getX() + 2, pos.getY() + 2, pos.getZ() + 2}) max.add(value);
        entry.add("min", min); entry.add("max", max);
        if (farm != null) properties.addProperty(IslandContext.FARM_INSTANCE.toString(), farm);
        if (floor != null) properties.addProperty(IslandContext.VOLCANO_FLOOR.toString(), floor);
        entry.add("properties", properties);
        root.add("stardewcraft:ginger_test_region", entry);
        return root.toString();
    }

    @GameTest(templateNamespace = NS, template = "empty")
    public static void coolingConnectionsAndProtectedLocations(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(6, 3, 6));
        String previous = InteriorRegionRegistry.getCachedJson();
        try {
            level.setBlock(pos, Blocks.LAVA.defaultBlockState(), 2 | 16);
            InteriorRegionRegistry.applyFromJson(location(h, pos, "Caldera", null, null));
            h.assertTrue(!VolcanoCooling.canCool(level, pos), "Caldera should only steam");
            InteriorRegionRegistry.applyFromJson(location(h, pos, "VolcanoDungeon", null, "5"));
            h.assertTrue(!VolcanoCooling.canCool(level, pos), "Fifth floor may not cool");
            InteriorRegionRegistry.applyFromJson(location(h, pos, "VolcanoDungeon", null, "4"));
            var top = pos.above();
            var source = Blocks.LAVA.defaultBlockState();
            level.setBlock(pos.below(), source, 2 | 16);
            h.assertTrue(!VolcanoCooling.cool(level, pos.below()), "Submerged lava accepted watering");
            h.assertTrue(VolcanoCooling.cool(level, pos), "Dungeon lava did not cool");
            var stone = level.getBlockState(top);
            h.assertTrue(stone.getValue(CooledLavaBlock.SURFACE)
                    && stone.getCollisionShape(level, top).max(Direction.Axis.Y) == 1.0 / 16.0,
                    "Surface stone must be walkable just above the liquid");
            h.assertTrue(level.getBlockState(pos) == source && level.getBlockState(pos.below()) == source
                    && !VolcanoCooling.cool(level, pos), "Cooling disturbed the liquid column or repeated");
            level.setBlock(pos.east(), source, 2 | 16);
            h.assertTrue(VolcanoCooling.cool(level, pos.east()), "Adjacent tile did not cool");
            h.assertTrue(level.getBlockState(top).getValue(CooledLavaBlock.NEIGHBORS) == 2
                    && level.getBlockState(top.east()).getValue(CooledLavaBlock.NEIGHBORS) == 8, "Shared edge masks did not update");
            level.setBlockAndUpdate(pos.east(), Blocks.AIR.defaultBlockState());
            h.assertTrue(level.isEmptyBlock(top.east()) && level.getBlockState(top).getValue(CooledLavaBlock.NEIGHBORS) == 0,
                    "Draining a source must drop its overlay and update its neighbor");
            var legacy = stone.getBlock().defaultBlockState();
            level.setBlockAndUpdate(pos.west(), legacy);
            h.assertTrue(level.getBlockState(top).getValue(CooledLavaBlock.NEIGHBORS) == 8
                    && level.getBlockState(pos.west()).getValue(CooledLavaBlock.NEIGHBORS) == 2, "Old save seam failed");
            level.setBlockAndUpdate(top, Blocks.AIR.defaultBlockState());
            h.assertTrue(level.getBlockState(pos.west()).getValue(CooledLavaBlock.NEIGHBORS) == 0
                    && level.getBlockState(pos) == source, "Removing the surface disturbed its source or legacy seam");
            InteriorRegionRegistry.applyFromJson(location(h, pos, "VolcanoDungeon", "invalid-farm", "4"));
            var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Island visitor"));
            h.assertTrue(IslandContext.isBound(level, pos) && !IslandContext.canModifyAt(player, pos), "Malformed ownership allowed mutation");
        } finally { InteriorRegionRegistry.applyFromJson(previous); }
        h.succeed();
    }
}
