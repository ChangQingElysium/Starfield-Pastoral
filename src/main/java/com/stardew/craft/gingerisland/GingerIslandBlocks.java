package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.item.StardewBlockItem;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredBlock;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredItem;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredRegister;

/** Stable IDs for the complete authored catalog; variants are recorded by the export ledger. */
public final class GingerIslandBlocks {
    public static final String DWARF_SHOP_LANTERN = "ginger_volcano_dwarf_lantern";

    private GingerIslandBlocks() {}

    public static Map<String, DeferredBlock<Block>> registerBlocks(DeferredRegister.Blocks registry) {
        Map<String, DeferredBlock<Block>> blocks = new LinkedHashMap<>();
        for (var asset : GingerIslandAssets.blocks()) {
            blocks.put(asset.id(), registry.register(asset.id(), () -> create(asset)));
        }
        return Collections.unmodifiableMap(blocks);
    }

    private static Block create(GingerIslandAssets.BlockAsset asset) {
        var props = Block.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(1.5F).sound(SoundType.WOOD);
        if (asset.id().equals(IslandHopperBlock.ID)) return new IslandHopperBlock(props.noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), asset.model());
        if (asset.id().equals("ginger_island_flute_block"))
            return new IslandFluteBlock(props.noOcclusion(),asset.model());
        if (asset.id().equals("ginger_sand_duggy_hole"))
            return new MapDecorStaticBlock(props.noOcclusion().mapColor(MapColor.SAND).sound(SoundType.SAND)
                    .strength(.5F), asset.model(), 0, 0, 0, 16, 16, 16);
        if (asset.id().equals("ginger_volcano_photo") || asset.id().equals("ginger_foliage_print")
                || asset.id().equals("ginger_physics_101") || asset.id().equals("ginger_lifesaver"))
            return new IslandWallHangingBlock(asset.id().equals("ginger_lifesaver")
                    ? props.noOcclusion().mapColor(MapColor.COLOR_ORANGE).strength(.8F).sound(SoundType.WOOL)
                    : props.noOcclusion(), asset.model());
        if (asset.id().equals("ginger_tropical_chair"))
            return new com.stardew.craft.block.utility.UpholsteredChairBlock(props.noOcclusion(),
                    asset.model(), 12.0 / 16.0);
        if (asset.id().equals("ginger_south_palm")) return new RetiredPalmBlock(props);
        if (asset.id().equals(PerfectionTracker.CAT))
            return new PerfectionTrackerBlock(props.noOcclusion().sound(SoundType.METAL).strength(2F, 6F)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), asset.model());
        if (asset.id().equals("ginger_qi_computer_desk") || asset.id().equals("ginger_qi_challenge_board"))
            return new QiRoomPropBlock(props.noOcclusion().sound(SoundType.METAL).strength(2F, 6F)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), asset.model(),
                    asset.id().equals("ginger_qi_computer_desk"));
        if (asset.id().equals("ginger_south_palm_cliff"))
            return new CliffPalmBlock(props.strength(2F, 3F).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), asset.model());
        if (asset.id().equals("ginger_volcano_canister_174"))
            return new VolcanoCanisterBlock(props.noOcclusion().sound(SoundType.METAL).strength(2F),asset);
        if (asset.id().equals("ginger_volcano_dragon_skull"))
            return new MapDecorStaticBlock(props.noOcclusion().mapColor(MapColor.QUARTZ).sound(SoundType.BONE_BLOCK)
                    .strength(3F), asset.model());
        if (asset.id().equals(DWARF_SHOP_LANTERN))
            return new MapDecorStaticBlock(props.noOcclusion().sound(SoundType.LANTERN).mapColor(MapColor.METAL)
                    .lightLevel(state -> state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN ? 12 : 0), asset.model());
        if (asset.id().equals("ginger_volcano_vent_brick"))
            props.lightLevel(state -> state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN ? 12 : 0);
        if (asset.id().equals("ginger_basic_window"))
            props.lightLevel(state -> state.getValue(GingerIslandStateDecorBlock.NIGHT) ? 4 : 14);
        if (asset.passable()) props.noCollission();
        if (asset.type().equals("natural_rock")) {
            props.mapColor(MapColor.STONE).strength(3F).sound(SoundType.STONE);
        } else if (asset.type().equals("natural_ground")) {
            props.mapColor(MapColor.DIRT).strength(.5F).sound(SoundType.GRAVEL);
        } else if (asset.type().equals("natural_grass") || asset.type().equals("natural_flower")
                || asset.type().equals("natural_aquatic") || asset.type().equals("forage")) {
            props.mapColor(MapColor.PLANT).strength(.2F).sound(SoundType.GRASS);
        }
        if (asset.legacyAlias()) return new GingerIslandLegacyAliasBlock(props.noOcclusion(), asset);
        if (asset.id().equals("ginger_north_cliff_block"))
            return new GingerIslandSurfaceBlock(props, 3, 100);
        if (asset.id().startsWith("ginger_north_cliff_"))
            return new IslandExteriorRockBlock(props, asset);
        if (asset.id().equals("ginger_willy_boat")) return new WillyBoatBlock(props.noOcclusion(), asset);
        if (asset.id().equals("ginger_pirate_cove_rowboat")) return new GingerIslandRowboatBlock(props.noOcclusion(), asset.model());
        if (asset.id().equals("ginger_gourmand_hanging_globe"))
            return new GourmandHangingLightBlock(props.sound(SoundType.GLASS).strength(.3F).noCollission()
                    .noOcclusion().lightLevel(state -> state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN ? 12 : 0)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY), asset);
        if (asset.id().equals("ginger_gourmand_cave_plant"))
            return new GourmandCavePlantBlock(props.noCollission().noOcclusion().strength(.2F).sound(SoundType.GRASS)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY), asset.model());
        if (asset.id().equals("ginger_gourmand_incense_burner"))
            return new GourmandIncenseBlock(props.sound(SoundType.METAL).strength(1.5F, 6F).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), asset.model());
        if (asset.id().equals("ginger_island_parrot_platform"))
            return new ParrotPlatformBlock(props.strength(2F, 3F).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), asset.model());
        if (asset.id().equals("ginger_island_yellowgreen_leaf_clump"))
            return new ShortleafClumpBlock(props.noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), asset.model());
        if (asset.id().equals("ginger_banana_altar_assembly"))
            return new BananaShrineBlock(props.noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), asset.model());
        if (asset.id().equals("ginger_crystal_cave_statue"))
            return new CrystalCaveStatueBlock(props.noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), asset);
        if (asset.id().equals("ginger_music_crystal"))
            return new MusicCrystalBlock(props.noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), asset.model());
        return switch (asset.kind()) {
            case "volcano_floor" -> new GingerIslandSurfaceBlock(props.sound(SoundType.STONE).strength(3F), asset.variant_count(), 75);
            case "caldera_floor" -> new GingerIslandSurfaceBlock(props.sound(SoundType.STONE).strength(3F), asset.variant_count(), 80);
            case "cube" -> new Block(asset.id().equals("ginger_field_office_canvas_floor")
                    ? props.sound(SoundType.WOOL).strength(.8F) : asset.type().equals("natural_ground")
                    ? props : props.sound(SoundType.STONE).strength(3F));
            case "cooled_lava" -> new CooledLavaBlock(props.sound(SoundType.STONE).strength(-1F, 3600000F).noOcclusion().noLootTable());
            case "volcano_switch" -> new VolcanoFloorSwitchBlock(props.sound(SoundType.METAL).strength(-1F, 3600000F).noOcclusion());
            case "bed" -> new TropicalBedBlock(props.noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), true);
            case "kitchen" -> new IslandWorkstationBlock(props.sound(SoundType.METAL).noOcclusion(), asset.model(), IslandWorkstationBlock.Kind.KITCHEN);
            case "forge" -> new IslandWorkstationBlock(props.sound(SoundType.STONE).strength(-1F, 3600000F).noOcclusion(), asset.model(), IslandWorkstationBlock.Kind.FORGE);
            case "tv" -> new com.stardew.craft.block.tv.TVBlock(props.noOcclusion(), asset.model());
            case "heavy_tapper" -> new HeavyTapperBlock(props.sound(SoundType.METAL).noOcclusion(), asset.model());
            case "ostrich_incubator" -> new OstrichIncubatorBlock(props.sound(SoundType.METAL).noOcclusion());
            case "fireplace" -> new IslandStoveBlock(props.sound(SoundType.METAL).strength(1.5F).noOcclusion(), asset.model());
            case "altar_torch" -> new IslandFlameBlock(props.noOcclusion(), asset.model(), false,
                    new net.minecraft.world.phys.Vec3(.5, 25.0 / 16, .5));
            case "jungle_torch" -> new IslandFlameBlock(props.noOcclusion(), asset.model(), true,
                    new net.minecraft.world.phys.Vec3(.5, 30.0 / 16, .5));
            case "puzzle_brazier" -> new IslandFlameBlock(props.sound(SoundType.STONE).noOcclusion(), asset.model(), false,
                    new net.minecraft.world.phys.Vec3(.5, 32.0 / 16, .5));
            case "chair" -> new com.stardew.craft.block.utility.ChairBlock(props.noOcclusion(), asset.model(), 10.0 / 16.0);
            case "beach_chair" -> new com.stardew.craft.block.utility.ChairBlock(props.noOcclusion(), asset.model(), 9.0 / 16.0);
            case "decor" -> new MapDecorStaticBlock(props.noOcclusion(), asset.model());
            case "state_decor" -> GingerIslandStateDecorBlock.create(props.noOcclusion(), asset);
            default -> throw new IllegalArgumentException("Unknown Ginger Island behavior: " + asset.kind());
        };
    }

    public static Map<String, DeferredItem<Item>> registerItems(DeferredRegister.Items registry) {
        Map<String, DeferredItem<Item>> items = new LinkedHashMap<>();
        for (var asset : GingerIslandAssets.blocks()) {
            if (GingerIslandAssets.hasInventoryForm(asset.id())) {
                items.put(asset.id(), registry.register(asset.id(), () -> createItem(asset)));
            }
        }
        return Collections.unmodifiableMap(items);
    }

    private static Item createItem(GingerIslandAssets.BlockAsset asset) {
        Block block = get(asset.id());
        Item.Properties properties = new Item.Properties().stacksTo(999);
        String type = "stardewcraft.type." + GingerIslandAssets.inventoryType(asset.id());
        String pickupFlag = switch (asset.id()) {
            case "ginger_physics_101" -> "CalderaPainting";
            case "ginger_foliage_print" -> "gotSecretIslandNPainting";
            case "ginger_squirrel_figurine" -> "gotSecretIslandNSquirrel";
            default -> null;
        };
        if (pickupFlag != null) return new CalderaPaintingItem(block, type, properties, asset.placement_mode(), pickupFlag);
        if (asset.kind().equals("heavy_tapper")) return new com.stardew.craft.item.TapperItem(block, properties);
        if (block instanceof MapDecorStaticBlock)
            return new GingerIslandDecorBlockItem(block, type, -1, properties, asset.placement_mode());
        return new StardewBlockItem(block, type, -1, properties);
    }

    /** Navigation and physical stepping share the same surface for low island furnishings. */
    public static double matSurface(net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof MapDecorStaticBlock)
                || !(state.is(get("ginger_bamboo_mat")) || state.is(get("ginger_gourmand_woven_mat"))
                    || state.is(get("ginger_resort_towel_green"))
                    || state.is(get("ginger_hut_grass_bedding")))
                || !state.getFluidState().isEmpty()
                || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP))
            return Double.NaN;
        var shape = state.getCollisionShape(level, pos);
        return shape.isEmpty() ? Double.NaN : pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
    }

    public static Block get(String id) {
        var block = ModBlocks.GINGER_ISLAND.get(id);
        if (block == null) throw new IllegalArgumentException("Unknown Ginger Island block: " + id);
        return block.get();
    }
}
