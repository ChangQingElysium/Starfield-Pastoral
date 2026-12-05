package com.stardew.craft.client;

import com.stardew.craft.StardewCraft;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;

@SuppressWarnings("removal")
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ModClientModels {
    private ModClientModels() {}

    @SubscribeEvent
    public static void onRegisterGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "crop_geometry"),
            com.stardew.craft.client.model.CropModelGeometry.LOADER);
        event.register(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "geometry"),
            com.stardew.craft.client.model.ImportedModelGeometry.LOADER);
    }

    @SubscribeEvent
    public static void onRegisterAdditional(ModelEvent.RegisterAdditional event) {
        event.register(PierreBackpackDisplay.LETTERING);
        @SuppressWarnings("null")
        ModelResourceLocation model = new ModelResourceLocation(
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "entity/special_effect/ice_spine"),
            "standalone"
        );
        event.register(model);

        for (String name : new String[]{"cream_body", "cream_lid", "red_body", "red_lid"})
            registerStandalone(event, "event/george_gifts/" + name);
        registerStandalone(event, "block/community_center/clock/hour");
        registerStandalone(event, "block/community_center/clock/minute");
        com.stardew.craft.client.render.MermaidStageCurtain.register(event);
        registerStandalone(event, "festival/night_market/cabin_window");
        registerStandalone(event, "festival/night_market/cabin_console");
        registerStandalone(event, "festival/night_market/cabin_rim");
        registerStandalone(event, "festival/night_market/cabin_coral");
        registerStandalone(event, "festival/night_market/shutter_port");
        registerStandalone(event, "festival/night_market/shutter_starboard");
        for (String part : new String[]{"frame", "marker", "lamp_off", "lamp_red", "lamp_green"}) {
            registerStandalone(event, "festival/night_market/pilot_" + part);
        }
        registerStandalone(event, "event/haley/lost_bracelet");
        registerStandalone(event, "event/abigail/grave_sword");
        registerStandalone(event, "event/abigail/spirit_board");
        registerStandalone(event, "event/abigail/spirit_stand");
        registerStandalone(event, "event/abigail/planchette");
        registerStandalone(event, "event/abigail/wood_flute");
        registerStandalone(event, "event/abigail/mini_harp");
        registerStandalone(event, "event/abigail/console_pad");
        registerStandalone(event, "item/cinema_hummus_tray");
        registerStandalone(event, "item/cinema_hummus_stick");
        registerStandalone(event, "item/cinema_stardrop_sorbet_cup");
        registerStandalone(event, "item/cinema_stardrop_sorbet_spoon");
        registerStandalone(event, "item/cinema_stardrop_sorbet_bite");
        registerStandalone(event, "item/cinema_mousse_cake_plate");
        registerStandalone(event, "item/cinema_mousse_cake_fork");
        registerStandalone(event, "item/cinema_mousse_cake_bite");
        registerStandalone(event, "item/cinema_panzanella_bowl");
        registerStandalone(event, "item/cinema_panzanella_fork");
        registerStandalone(event, "item/cinema_panzanella_bread");
        registerStandalone(event, "item/cinema_black_licorice_pair");
        registerStandalone(event, "item/cinema_black_licorice_tip");
        registerStandalone(event, "item/cinema_sour_slimes_bag");
        registerStandalone(event, "item/cinema_sour_slimes_berry");
        registerStandalone(event, "item/cinema_truffle_popcorn_carton");
        registerStandalone(event, "item/cinema_truffle_popcorn_kernel");
        registerStandalone(event, "event/maru/wrench");
        registerStandalone(event, "cutscene/sebastian_motorcycle");
        registerStandalone(event, "cutscene/solarion_card");
        registerStandalone(event, "cutscene/rain_umbrella_red");
        registerStandalone(event, "cutscene/rain_umbrella_coral");
        registerStandalone(event, "cutscene/rain_umbrella_rib");
        registerStandalone(event, "cutscene/rain_umbrella_stem");
        registerStandalone(event, "event/haley/box_camera");
        registerStandalone(event, "event/haley/enlarger");
        registerStandalone(event, "event/haley/hand_camera");
        registerStandalone(event, "event/haley/jar");
        registerStandalone(event, "event/haley/lid");
        for (String name : new String[]{"plane", "propeller"})
            registerStandalone(event, "event/harvey/" + name);
        for (String cell : new String[]{"0_0_0", "0_1_0", "0_2_0", "0_3_0", "1_2_0", "2_2_0", "3_2_0", "4_0_0", "4_1_0", "4_2_0", "4_3_0"})
            registerStandalone(event, "block/community_center/joja_completion_banner/" + cell);
        registerStandalone(event, "event/community_ceremony/cord");
        for (String color : com.stardew.craft.client.cutscene.TownCeremonyBalloons.COLORS)
            registerStandalone(event, "event/community_ceremony/balloon_" + color);
        registerStandalone(event, "event/wedding/ceremony_arbor");
        registerStandalone(event, "event/wedding/ceremony_flowers");
        registerStandalone(event, "event/pam/open_juice_bottle");
        registerStandalone(event, "event/clint/beer");
        registerStandalone(event, "event/shane/pier_can");
        registerStandalone(event, "event/shane/watering_can");
        registerStandalone(event, "event/shane/bunny_jewel_slippers");
        registerStandalone(event, "event/shane/camcorder");
        registerStandalone(event, "event/shane/fallen_can");
        registerStandalone(event, "event/leah/gallery_plinth");
        for (var painting : java.util.List.of("first_painting", "marnie_classic_held", "marnie_pop", "marnie_modern")) {
            registerStandalone(event, "event/leah/painting/" + painting);
        }
        registerStandalone(event, "event/leah/painting/easel_working");
        registerStandalone(event, "event/leah/painting/easel_empty");
        registerStandalone(event, "block/farmhouse/leah_paints_0");
        registerStandalone(event, "event/leah/picnic_table");
        registerStandalone(event, "block/utility/stool_item");
        registerStandalone(event, "block/ginger_island/pirate_square_stool");
        registerStandalone(event, "event/haley/cakewalk_rug");
        registerStandalone(event, "event/haley/cakewalk_sign");
        registerStandalone(event, "block/cooking/cookie");
        registerStandalone(event, "block/cooking/blueberry_tart");
        registerStandalone(event, "block/cooking/rhubarb_pie");
        registerStandalone(event, "block/cooking/pink_cake");
        registerStandalone(event, "block/cooking/chocolate_cake");
        registerStandalone(event, "block/cooking/salad");
        registerStandalone(event, "block/cooking/vegetable_medley");
        registerStandalone(event, "event/leah/picnic_bottle");
        registerStandalone(event, "event/leah/laptop");
        registerStandalone(event, "event/linus/shore_leaf_tunic");
        registerStandalone(event, "event/penny/field_trip_tray");
        registerStandalone(event, "decor/common/scattered_papers");
        registerStandalone(event, "event/penny/field_trip_cloth");
        registerStandalone(event, "block/cooking/bread");
        registerStandalone(event, "block/festival/table_settings/cup_0");
        registerStandalone(event, "block/cooking/pancakes");
        registerStandalone(event, "event/penny/dirty_dishes");
        registerStandalone(event, "event/penny/red_and_white");
        registerStandalone(event, "event/penny/orange_garment");
        registerStandalone(event, "event/leah/gallery_figure_lower");
        registerStandalone(event, "event/leah/gallery_figure_upper");
        registerStandalone(event, "event/leah/gallery_nullspace_lower");
        registerStandalone(event, "event/leah/gallery_nullspace_upper");
        registerStandalone(event, "event/leah/egg_heads_lower_0");
        registerStandalone(event, "event/leah/egg_heads_lower_2");
        for (int frame = 0; frame < 4; frame++) {
            registerStandalone(event, "event/leah/egg_heads_upper_" + frame);
        }
        registerStandalone(event, "decor/common/leah_sculpture");
        registerStandalone(event, "event/elliott/rowboat_hull");
        registerStandalone(event, "event/elliott/rowboat_oar_port");
        registerStandalone(event, "event/elliott/rowboat_oar_starboard");
        registerStandalone(event, "event/elliott/wine_cup");
        for (String part : java.util.List.of("basket", "lower", "upper")) {
            registerStandalone(event, "event/qi_cavern/serpent_" + part);
        }
        registerStandalone(event, "decor/common/stool");
        registerStandalone(event, "decor/festival/fair_wheel_pointer");
        registerStandalone(event, "event/willy/pipe");
        registerStandalone(event, "block/decor/house/blue_flowerpot/winter/blue_flowerpot");
        registerStandalone(event, "block/crop3d/fairy_rose/phase_04_mature_04");
        registerStandalone(event, "event/demetrius/tomato_bag");
        registerStandalone(event, "event/gus/pot");
        registerStandalone(event, "event/gus/spoon");
        registerStandalone(event, "event/sam/composer_letter");
        registerStandalone(event, "event/sam/acoustic_guitar");
        registerStandalone(event, "event/gus/giant_omelet");
        registerStandalone(event, "block/cooking/omelet");
        registerStandalone(event, "block/crop3d/forage_leek/mature");
        registerStandalone(event, "event/emily_camp/tent_closed");
        registerStandalone(event, "event/emily_camp/tent_open");
        registerStandalone(event, "event/emily_camp/tent_flap");
        registerStandalone(event, "event/emily_camp/bedroll");
        registerStandalone(event, "event/emily_camp/hearth");
        registerStandalone(event, "event/sam_ten_hearts/occupied_quilt");
        registerStandalone(event, "decor/common/bed_1_occupied_quilt");
        registerStandalone(event, "decor/common/bed_1_occupied_quilt_tinted");
        registerStandalone(event, "decor/common/bed_2_occupied_quilt");
        registerStandalone(event, "decor/common/starry_double_bed_occupied_quilt");
        registerStandalone(event, "decor/common/starry_double_bed_occupied_quilt_tinted");
        registerStandalone(event, "decor/common/strawberry_double_bed_occupied_quilt");
        registerStandalone(event, "decor/common/strawberry_double_bed_occupied_quilt_tinted");
        registerStandalone(event, "decor/common/pirate_double_bed_occupied_quilt");
        registerStandalone(event, "decor/common/pirate_double_bed_occupied_quilt_tinted");
        registerStandalone(event, "decor/common/bed_2_occupied_quilt_tinted");
        registerStandalone(event, "block/utility/incubator_egg");
        registerStandalone(event, "block/ginger_island/ostrich_incubator_empty");
        registerStandalone(event, "block/ginger_island/ostrich_incubator_loaded");
        registerStandalone(event, "block/utility/fridge_door");
        registerStandalone(event, "block/ginger_island/hopper_lid");
        registerStandalone(event, "block/utility/incubator_straw_front");
        registerStandalone(event, "block/utility/incubator_straw_back");

        registerStandalone(event, "block/ginger_island/construction_chunk_3d");
        registerStandalone(event, "block/ginger_island/construction_chip_3d");
        registerStandalone(event, "block/ginger_island/construction_wood_3d");
        for (int pose = 0; pose < 3; pose++) registerStandalone(event, "block/utility/mailbox_bird_" + pose);
        registerStandalone(event, "entity/minecart/empty");
        registerStandalone(event, "entity/minecart/loaded");

        // 炸弹实体 3D 模型
        registerStandalone(event, "entity/bomb/cherry_bomb");
        registerStandalone(event, "entity/bomb/bomb");
        registerStandalone(event, "entity/bomb/mega_bomb");

        for (var id : BuiltInRegistries.ITEM.keySet()) {
            if (!StardewCraft.MODID.equals(id.getNamespace())) {
                continue;
            }
            String path = id.getPath();
            if (!path.startsWith("smoked_")) {
                continue;
            }
            registerSmokedBase(event, path + "_base");
            registerSmokedBase(event, path + "_base_silver");
            registerSmokedBase(event, path + "_base_gold");
            registerSmokedBase(event, path + "_base_iridium");
        }
    }

    private static void registerSmokedBase(ModelEvent.RegisterAdditional event, String path) {
        registerStandalone(event, "item/" + path);
    }

    @SuppressWarnings("null")
    private static void registerStandalone(ModelEvent.RegisterAdditional event, String path) {
        ModelResourceLocation model = new ModelResourceLocation(
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, path),
            "standalone"
        );
        event.register(model);
    }
}
