package com.stardew.craft.client.npcnative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.decor.BedDecorBlock;
import com.stardew.craft.block.utility.WoodenChestColorPalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.model.data.ModelData;

enum OccupiedBedQuilt {
    RANCH("bed_1", "skirt"),
    HALEY("bed_1", "qunzi"),
    SINGLE("bed_1", null),
    EMILY("bed_2", "dress_skirt"),
    CAROLINE("bed_2", "skirt"),
    DOUBLE_EAST("bed_2", null),
    DOUBLE_WEST("bed_2", null);

    final String skirtBone;
    private final ResourceLocation bed;
    private final QuiltModels models;

    private record QuiltModels(ModelResourceLocation original, ModelResourceLocation tinted) {
        static QuiltModels forBed(String id) {
            var quilt = ResourceLocation.fromNamespaceAndPath("stardewcraft", "decor/common/" + id + "_occupied_quilt");
            return new QuiltModels(new ModelResourceLocation(quilt, "standalone"),
                    new ModelResourceLocation(quilt.withSuffix("_tinted"), "standalone"));
        }
    }

    OccupiedBedQuilt(String bedId, String skirtBone) {
        this.skirtBone = skirtBone;
        bed = ResourceLocation.fromNamespaceAndPath("stardewcraft", bedId);
        models = QuiltModels.forBed(bedId);
    }

    static OccupiedBedQuilt forSleeper(Entity entity, CompoundTag event) {
        var quilt = com.stardew.craft.farm.FarmhouseInterior.BED.equals(event.getString("point")) ? DOUBLE_EAST : switch (event.getString("definition")) {
            case "marnie:sleep" -> RANCH;
            case "alex:sleep" -> SINGLE;
            case "harvey:sleep", "clint:sleep", "elliott:sleep", "leah:sleep", "lewis:sleep", "maru:sleep", "sebastian:sleep" -> SINGLE;
            case "haley:sleep" -> HALEY;
            case "emily:sleep" -> EMILY;
            case "caroline:sleep" -> CAROLINE;
            case "robin:sleep" -> DOUBLE_EAST;
            case "pierre:sleep", "demetrius:sleep" -> DOUBLE_WEST;
            default -> null;
        };
        if (quilt == null) return null;
        var state = entity.level().getBlockState(BlockPos.of(event.getLong("block")));
        if (quilt == SINGLE && state.is(com.stardew.craft.block.ModBlocks.TOWN_RED_BED.get())) return quilt;
        if (quilt == DOUBLE_EAST && themedModel(state.getBlock()) != null) return quilt;
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(quilt.bed) ? quilt : null;
    }

    private static final java.util.Map<String, QuiltModels> THEMED = java.util.stream.Stream
            .of("starry_double_bed", "strawberry_double_bed", "pirate_double_bed")
            .collect(java.util.stream.Collectors.toUnmodifiableMap(id -> id, QuiltModels::forBed));

    private static QuiltModels themedModel(net.minecraft.world.level.block.Block block) {
        var key = BuiltInRegistries.BLOCK.getKey(block);
        return key.getNamespace().equals("stardewcraft") ? THEMED.get(key.getPath()) : null;
    }

    // The stack is already at the activity origin. Keep the fabric anchored to its own bed.
    void render(Entity entity, CompoundTag event, double amount, PoseStack stack, MultiBufferSource buffers, int light) {
        var foot = BlockPos.of(event.getLong("block"));
        var state = entity.level().getBlockState(foot);
        boolean dyed = state.getValue(BedDecorBlock.DYED);
        var quilt = java.util.Objects.requireNonNullElse(themedModel(state.getBlock()), models);
        int rgb = dyed ? WoodenChestColorPalette.tintRgbAt(state.getValue(BedDecorBlock.COLOR),
                WoodenChestColorPalette.TintMaterial.BEDDING) : 0xffffff;
        var mc = Minecraft.getInstance();
        stack.pushPose();
        stack.translate(foot.getX()+.5-event.getDouble("x"), foot.getY()-event.getDouble("y"), foot.getZ()+.5-event.getDouble("z"));
        stack.mulPose(Axis.YP.rotationDegrees(180-event.getFloat("yaw")));
        stack.translate(-.5, .508, -.5);
        if (this == CAROLINE || this == DOUBLE_EAST || this == DOUBLE_WEST) {
            // The original double quilt is 18.3 pixels wide per sleeper. Share its
            // center seam across 16-pixel lanes while keeping each pillow centered.
            double pillowCenter = 9.5 / 16.0;
            stack.translate(pillowCenter - (this == DOUBLE_WEST ? 0 : 1), 0, 0);
            stack.scale(15.98F / 18.3F, 1, 1);
            stack.translate(-pillowCenter, 0, 0);
        }
        stack.scale(1, (float)(1.4*amount), 1);
        stack.translate(0, -.508, 0);
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                state, mc.getModelManager().getModel(dyed ? quilt.tinted() : quilt.original()), (rgb>>16&255)/255f,
                (rgb>>8&255)/255f, (rgb&255)/255f, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
        stack.popPose();
    }
}
