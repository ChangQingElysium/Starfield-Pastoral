package com.stardew.craft.interior;

import com.google.gson.JsonElement;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.DaylightWindow;
import com.stardew.craft.block.decor.DesertPrizeFurniture;
import com.stardew.craft.block.decor.HaleyHouseBlock;
import com.stardew.craft.block.decor.InteriorCellBlock;
import com.stardew.craft.block.decor.LeahCottageBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.FlooringBlock;
import com.stardew.craft.block.utility.OakTableBlock;
import com.stardew.craft.blockentity.BookshelfGeoBlockEntity;
import com.stardew.craft.blockentity.DecorBlockEntity;
import com.stardew.craft.blockentity.FridgeBlockEntity;
import com.stardew.craft.blockentity.FurnitureStorageBlockEntity;
import com.stardew.craft.blockentity.LargeFireplaceBlockEntity;
import com.stardew.craft.blockentity.OfficeStoolBlockEntity;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import com.stardew.craft.blockentity.WardrobeBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.templates.TemplateBlockEntity;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/** Per-house upgrades of the embedded town. Never replay the town over a save. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class TownInterior {
    static final TownInterior LEAH = new TownInterior("leah_cottage", 2, new BlockPos(-90, 38, 45),
            ModBlocks.LEAH_COTTAGE, LeahCottageBlock.PIECE, new BlockPos(-78, 38, 45));
    static final TownInterior HALEY = new TownInterior("haley_house", 1, new BlockPos(0, 24, 0),
            ModBlocks.HALEY_HOUSE, HaleyHouseBlock.PIECE, new BlockPos(5, 24, 30));
    final int version;
    private final String name;
    private final BlockPos origin;
    private final BlockPos hearth;
    private final Supplier<Block> block;
    private final IntegerProperty piece;
    private final Plan plan;
    private final List<Pane> panes;

    private record Plan(String[] original, JsonElement[] targets, int[][] cells) {}
    private record Change(BlockPos pos, BlockState next) {}
    private record Pane(BlockPos pos, int day, int night) {}
    private TownInterior(String name, int version, BlockPos origin, Supplier<Block> block,
                         IntegerProperty piece, BlockPos hearth) {
        this.name = name;
        this.version = version;
        this.origin = origin;
        this.block = block;
        this.piece = piece;
        this.hearth = hearth;
        this.plan = InteriorCellBlock.load(name, Plan.class);
        var panes = new ArrayList<Pane>();
        for (int[] cell : plan.cells()) {
            var target = plan.targets()[cell[4]];
            if (!target.isJsonArray()) continue;
            var pair = target.getAsJsonArray();
            int day = pair.get(0).getAsInt(), night = pair.get(1).getAsInt();
            if (day != night) panes.add(new Pane(origin.offset(cell[0], cell[1], cell[2]), day, night));
        }
        this.panes = List.copyOf(panes);
    }

    @SubscribeEvent
    public static void updateWindows(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 20 != 0) return;
        LEAH.refresh(level);
        HALEY.refresh(level);
    }

    private void refresh(ServerLevel level) {
        boolean night = DaylightWindow.dark(level, origin);
        for (var pane : panes) {
            if (!level.hasChunkAt(pane.pos())) continue;
            var state = level.getBlockState(pane.pos());
            if (!state.is(block.get())) continue;
            if (state.getValue(piece) == (night ? pane.day() : pane.night())) {
                level.setBlock(pane.pos(), state.setValue(piece, night ? pane.night() : pane.day()),
                        Block.UPDATE_CLIENTS);
            }
        }
    }

    private static BlockState parse(String state) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), state, false).blockState();
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("Invalid town interior source state " + state, e);
        }
    }

    private BlockState target(JsonElement target, boolean night) {
        if (target.isJsonArray()) {
            return block.get().defaultBlockState().setValue(piece,
                    target.getAsJsonArray().get(night ? 1 : 0).getAsInt());
        }
        var key = target.getAsString();
        var part = MapDecorStaticBlock.PART;
        var main = MapDecorStaticBlock.Part.MAIN;
        var extension = MapDecorStaticBlock.Part.EXTENSION;
        if (key.startsWith("hearth_")) {
            int cell = Integer.parseInt(key.substring(7));
            return ModBlocks.TOWN_BRICK_HEARTH.get().defaultBlockState()
                    .setValue(MapDecorStaticBlock.FACING, Direction.SOUTH).setValue(part, cell == 0 ? main : extension)
                    .setValue(DesertPrizeFurniture.CELL, cell).setValue(DesertPrizeFurniture.Light.FLAME, 1);
        }
        return switch (key) {
            case "air" -> Blocks.AIR.defaultBlockState();
            case "back" -> Blocks.BLACK_CONCRETE.defaultBlockState();
            case "phone" -> ModBlocks.LEAH_TELEPHONE.get().defaultBlockState();
            case "bed", "bed_head" -> ModBlocks.TOWN_RED_BED.get().defaultBlockState()
                    .setValue(MapDecorStaticBlock.FACING, Direction.SOUTH).setValue(part, key.equals("bed") ? main : extension);
            default -> throw new IllegalArgumentException(key);
        };
    }

    private boolean original(ServerLevel level, BlockPos pos, BlockState expected, BlockState current) {
        // The previous one-time upgrade exchanged the little TV for a telephone.
        if (this == LEAH && expected.is(ModBlocks.TV_1.get()) && current.is(ModBlocks.LEAH_TELEPHONE.get())) return true;
        if (expected.is(ModBlocks.DIRT.get()) && current.is(expected.getBlock())) return true;
        if (expected.is(ModBlocks.SHOP_WINDOW_1.get()) && current.is(expected.getBlock()))
            expected = expected.setValue(DaylightWindow.NIGHT, current.getValue(DaylightWindow.NIGHT));
        if (current != expected) return false;
        var entity = level.getBlockEntity(pos);
        if (entity == null || entity instanceof LargeFireplaceBlockEntity) return true;
        if (this == HALEY) {
            if (entity instanceof BookshelfGeoBlockEntity) return true;
            if (entity instanceof OfficeStoolBlockEntity stool) return stool.getTopYawDegrees() == 180;
            if (entity instanceof WardrobeBlockEntity wardrobe) return wardrobe.itemCount() == 0;
            if (entity instanceof FridgeBlockEntity fridge) return fridge.isEmpty();
        }
        if (entity instanceof FurnitureStorageBlockEntity storage) return storage.isEmpty();
        if (entity instanceof TableDisplayBlockEntity table)
            return !table.hasDisplayItem() && table.getClothColor() == OakTableBlock.DEFAULT_CLOTH_COLOR;
        if (entity instanceof DecorBlockEntity floor)
            return floor.getSegmentOverride() < 0 && Integer.toString(expected.getValue(FlooringBlock.STYLE)).equals(floor.getStyleId());
        if (entity instanceof TemplateBlockEntity template)
            return template.fillMaterial() == null && template.material() != null
                    && template.material().is(this == HALEY || pos.getY() == 41 ? Blocks.SPRUCE_TRAPDOOR : Blocks.DARK_OAK_TRAPDOOR);
        return false;
    }

    boolean install(ServerLevel level, int previousVersion) {
        if (previousVersion < 1 && !installLayout(level)) return false;
        if (this == LEAH && previousVersion < 2) {
            // A backless stool faces away from its seated player. Preserve replacements and custom dyes.
            var pos = origin.offset(13, 0, 7);
            var stool = level.getBlockState(pos);
            if (stool == parse("stardewcraft:stool[color=4,facing=south,part=main]")) {
                level.setBlock(pos, stool.setValue(MapDecorStaticBlock.FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
            }
        }
        return true;
    }

    private boolean installLayout(ServerLevel level) {
        var sources = Arrays.stream(plan.original()).map(TownInterior::parse).toList();
        boolean dark = DaylightWindow.dark(level, origin);
        var changes = new ArrayList<Change>();
        // Validate the complete footprint first. Leave custom interiors, containers and modified tables alone.
        int conflicts = 0;
        for (var cell : plan.cells()) {
            var pos = origin.offset(cell[0], cell[1], cell[2]);
            var before = sources.get(cell[3]);
            var current = level.getBlockState(pos);
            var to = plan.targets()[cell[4]];
            var next = target(to, dark);
            if (current == next || (to.isJsonArray() && current == target(to, !dark))) continue;
            if (!original(level, pos, before, current)) {
                if (++conflicts <= 6) StardewCraft.LOGGER.warn("[{}] Changed cell {} expected {} found {}", name, pos, before, current);
                continue;
            }
            changes.add(new Change(pos, next));
        }
        if (conflicts > 0) {
            StardewCraft.LOGGER.warn("[{}] Preserved existing room ({} conflicts)", name, conflicts);
            return false;
        }
        MapDecorStaticBlock.runWithDropsSuppressed(() -> {
            for (var change : changes) MapDecorStaticBlock.replaceStructureCell(level, change.pos(), change.next(),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
        level.scheduleTick(hearth, ModBlocks.TOWN_BRICK_HEARTH.get(), 2);
        StardewCraft.LOGGER.info("[{}] Applied layout ({} cells)", name, changes.size());
        return true;
    }
}
