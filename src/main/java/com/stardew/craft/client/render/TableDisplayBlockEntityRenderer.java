package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.utility.OakTableBlock;
import com.stardew.craft.block.utility.KitchenCounterBlock;
import com.stardew.craft.block.utility.OakRoundTableBlock;
import com.stardew.craft.block.utility.SpruceCounterBlock;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import com.stardew.craft.client.festival.FairGrangeDisplayClientCache;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModTags;
import net.minecraft.world.item.BlockItem;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.world.WitchAreaService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.festival.FestivalTableSetting;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.data.ModelData;

import javax.annotation.Nonnull;
import java.util.EnumMap;
import java.util.List;
import java.util.stream.IntStream;

@SuppressWarnings("removal")
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class TableDisplayBlockEntityRenderer implements BlockEntityRenderer<TableDisplayBlockEntity> , com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<TableDisplayBlockEntity> {
    private static final EnumMap<FestivalTableSetting, List<ModelResourceLocation>> SETTINGS = new EnumMap<>(FestivalTableSetting.class);

    static {
        for (var setting : FestivalTableSetting.values()) {
            SETTINGS.put(setting, IntStream.range(0, setting.sections()).mapToObj(i -> new ModelResourceLocation(
                    new ResourceLocation(StardewCraft.MODID, "block/festival/table_settings/" + setting.id() + "_" + i),
                    "standalone")).toList());
        }
    }

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        SETTINGS.values().forEach(parts -> parts.forEach(event::register));
    }

    @Override
    public AABB getRenderBoundingBox(TableDisplayBlockEntity table) {
        if (uprightTallDecor(table.getDisplayItem()) != null)
            return new AABB(table.getBlockPos()).inflate(.75, 0, .75).expandTowards(0, 2, 0);
        if (table.getBlockState().getBlock() instanceof com.stardew.craft.block.decor.WinterDiningTableBlock)
            return new AABB(table.getBlockPos()).inflate(.6, 0, .6).expandTowards(0, 1, 0);
        if (isInkTable(table)) return new AABB(table.getBlockPos()).expandTowards(0, 1, 0);
        if (table.getFestivalSetting() == null) return com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension.super.getRenderBoundingBox(table);
        return new AABB(table.getBlockPos()).inflate(.75, 0, .75).expandTowards(0, 1, 0);
    }

    private static MapDecorStaticBlock uprightTallDecor(ItemStack item) {
        return item.is(ModTags.Items.UPRIGHT_TABLE_DECOR) && item.getItem() instanceof BlockItem blockItem
                && blockItem.getBlock() instanceof MapDecorStaticBlock decor && decor.hasSingleUpperExtension() ? decor : null;
    }

    private static boolean isInkTable(TableDisplayBlockEntity table) {
        return WitchAreaService.MAGIC_INK_TABLE_POS.equals(table.getBlockPos()) && table.getLevel() != null
                && table.getLevel().dimension() == ModDimensions.STARDEW_VALLEY
                && table.getBlockState().is(ModBlocks.SPRUCE_TABLE.get());
    }

    private static void renderPierreName(PoseStack pose, MultiBufferSource buffers, int light) {
        var font = Minecraft.getInstance().font;
        var name = net.minecraft.network.chat.Component.translatable("stardewcraft.fair.grange.pierre_sign");
        int width = font.width(name);
        if (width == 0) return;
        float scale = Math.min(1.96F / width, .37F / font.lineHeight);
        pose.pushPose();
        pose.translate(.5, 9.5 / 16, 1.002);
        pose.scale(scale, -scale, scale);
        font.drawInBatch(name, -width / 2F, -font.lineHeight / 2F, 0xFFFFBB55, false,
                pose.last().pose(), buffers, net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, light);
        pose.popPose();
    }

    public TableDisplayBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @SuppressWarnings("null")
    @Override
    public void render(@Nonnull TableDisplayBlockEntity be, float partialTick, @Nonnull PoseStack poseStack, @Nonnull MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (isInkTable(be)) {
            var pos = WitchAreaService.INKWELL_POS;
            var ink = be.getLevel().getBlockState(pos);
            if (ink.is(ModBlocks.WITCH_INKWELL.get())) {
                if (!ClientPlayerDataCache.hasClaimedWitchInk()) {
                    var renderer = Minecraft.getInstance().getBlockRenderer();
                    poseStack.pushPose();
                    poseStack.translate(0, 1, 0);
                    renderer.getModelRenderer().renderModel(poseStack.last(), buffer.getBuffer(Sheets.cutoutBlockSheet()),
                            ink, renderer.getBlockModel(ink), 1, 1, 1,
                            net.minecraft.client.renderer.LevelRenderer.getLightColor(be.getLevel(), pos),
                            packedOverlay, ModelData.EMPTY, RenderType.cutout());
                    poseStack.popPose();
                }
                return;
            }
            if (be.getDisplayItem().is(com.stardew.craft.item.ModItems.MAGIC_INK.get())
                    && ClientPlayerDataCache.hasClaimedWitchInk()) return;
        }
        ItemStack display = be.getDisplayItem();
        float yawDegrees = be.getDisplayYawDegrees();
        var fairOverride = FairGrangeDisplayClientCache.get(be.getBlockPos());
        if (fairOverride.isPresent() && be.getLevel() != null
                && be.getLevel().dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY) {
            display = fairOverride.get().stack();
            yawDegrees = fairOverride.get().yawDegrees();
        }
        if (display.isEmpty() && be.getFestivalSetting() == null) {
            return;
        }

        float y = 16.02f / 16.0f;
        BlockState state = be.getBlockState();
        if (state.getBlock() instanceof com.stardew.craft.block.utility.OutdoorTableBlock) {
            y = (com.stardew.craft.client.model.terrain.TerrainSeasonTextures.at(be) == 3 ? 17.02f : 16.02f) / 16.0f;
        } else if (state.getBlock() instanceof com.stardew.craft.block.decor.FairGrangeStandBlock) {
            y = 12.35f / 16.0f;
        } else if (state.getBlock() instanceof OakTableBlock tableBlock) {
            y = tableBlock.getDisplayItemY(state);
        } else if (state.getBlock() instanceof SpruceCounterBlock) {
            y = 16.02f / 16.0f;
        } else if (state.getBlock() instanceof OakRoundTableBlock) {
            y = 16.02f / 16.0f;
        } else if (state.getBlock() instanceof KitchenCounterBlock) {
            y = 16.02f / 16.0f;
        }

        var setting = be.getFestivalSetting();
        if (setting != null) {
            var client = Minecraft.getInstance();
            var id = SETTINGS.get(setting).get(be.getFestivalSection());
            int tint = setting == FestivalTableSetting.ROUND_CLOTH ? FestivalTableSetting.MINT_CLOTH : 0xFFFFFFFF;
            poseStack.pushPose();
            if (state.getBlock() instanceof com.stardew.craft.block.decor.FairGrangeStandBlock) {
                var facing = state.getOptionalValue(com.stardew.craft.block.decor.FairGrangeStandBlock.FACING)
                        .orElse(net.minecraft.core.Direction.NORTH);
                poseStack.translate(.5, 0, .5);
                poseStack.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
                poseStack.translate(-.5, 0, -.5);
                if (setting == FestivalTableSetting.PIERRE_HARVEST && be.getFestivalSection() == 7) {
                    renderPierreName(poseStack, buffer, packedLight);
                }
                poseStack.translate(0, 12 / 16F, 0);
            } else {
                poseStack.translate(0, y, 0);
            }
            client.getBlockRenderer().getModelRenderer().renderModel(poseStack.last(), buffer.getBuffer(Sheets.cutoutBlockSheet()),
                    state, client.getModelManager().getModel(id), ((tint >> 16) & 255) / 255f, ((tint >> 8) & 255) / 255f,
                    (tint & 255) / 255f, packedLight, packedOverlay, ModelData.EMPTY, RenderType.cutout());
            poseStack.popPose();
        }
        if (display.isEmpty()) return;

        if (fairOverride.isPresent() && state.getBlock() instanceof com.stardew.craft.block.decor.FairGrangeStandBlock) {
            var renderer = Minecraft.getInstance().getItemRenderer();
            var model = renderer.getModel(display, be.getLevel(), null, 0);
            var box = DisplayedItemBounds.fixed(model);
            float scale = (float)(.68 / Math.max(.01, Math.max(box.getXsize(), Math.max(box.getYsize(), box.getZsize()))));
            // Flat produce and fish lean toward the visitor; solid items stand on their base.
            float tilt = model.isGui3d() ? 0 : 52;
            double angle = Math.toRadians(tilt);
            double halfHeight = (box.getYsize()*Math.cos(angle) + box.getZsize()*Math.sin(angle)) * scale / 2;
            poseStack.pushPose();
            poseStack.translate(.5, y + halfHeight, .5);
            poseStack.mulPose(Axis.YP.rotationDegrees(-yawDegrees));
            poseStack.mulPose(Axis.XP.rotationDegrees(tilt));
            poseStack.scale(scale, scale, scale);
            var center = box.getCenter();
            poseStack.translate(-center.x, -center.y, -center.z);
            renderer.renderStatic(display, ItemDisplayContext.FIXED, packedLight, OverlayTexture.NO_OVERLAY, poseStack, buffer, be.getLevel(), 0);
            poseStack.popPose();
            return;
        }

        double centerX = .5, centerZ = .5;
        if (state.getBlock() instanceof com.stardew.craft.block.decor.WinterDiningTableBlock table) {
            var center = table.displayCenter(state.getValue(com.stardew.craft.block.decor.WinterDiningTableBlock.FACING));
            y = (float) center.y + 0.02f / 16;
            centerX = center.x;
            centerZ = center.z;
        }
        var tall = uprightTallDecor(display);
        if (tall != null) {
            var blocks = Minecraft.getInstance().getBlockRenderer();
            poseStack.pushPose();
            poseStack.translate(centerX, y, centerZ);
            poseStack.mulPose(Axis.YP.rotationDegrees(-yawDegrees));
            poseStack.translate(-.5, 0, -.5);
            if (tall instanceof com.stardew.craft.block.decor.PaintedBookcaseBlock
                    && com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(display) > 0) {
                // Two-cell display items store both halves at half scale. The item override
                // applies the saved tint only to the paintable faces.
                poseStack.translate(.5, 1, .5);
                poseStack.scale(2, 2, 2);
                var renderer = Minecraft.getInstance().getItemRenderer();
                renderer.render(display, ItemDisplayContext.NONE, false, poseStack, buffer, packedLight,
                        packedOverlay, renderer.getModel(display, be.getLevel(), null, 0));
                poseStack.popPose();
                return;
            }
            blocks.renderSingleBlock(tall.defaultBlockState(), poseStack, buffer, packedLight, packedOverlay);
            poseStack.translate(0, 1, 0);
            blocks.renderSingleBlock(tall.upperDisplayState(), poseStack, buffer, packedLight, packedOverlay);
            poseStack.popPose();
            return;
        }
        BlockState displayState = null;
        if (display.getItem() instanceof com.stardew.craft.item.artisan.PlaceableArtisanDrinkItem drink) {
            displayState = ModBlocks.getPlacedCookingFoodBlock(drink.getPlacedBlockId()).get().defaultBlockState();
        } else if (display.is(com.stardew.craft.item.ModItems.MAGIC_INK.get())) {
            displayState = ModBlocks.WITCH_INKWELL.get().defaultBlockState();
        } else if (display.is(com.stardew.craft.core.ModTags.Items.UPRIGHT_TABLE_DECOR)
                && display.getItem() instanceof net.minecraft.world.item.BlockItem ornament) {
            displayState = ornament.getBlock().defaultBlockState();
            if (ornament.getBlock() instanceof com.stardew.craft.block.decor.SmallJunimoPlushBlock) {
                var toy = com.stardew.craft.block.decor.SmallJunimoPlushBlock.STYLE;
                displayState = displayState.setValue(toy, com.stardew.craft.block.decor.SmallJunimoPlushBlock.style(display));
            }
        }
        if (displayState != null) {
            // The item renderer queries quads without a block state. Resolve the saved finish
            // through the ornament's item override so multipart models keep their painted parts.
            var displayModel = displayState.getBlock() instanceof com.stardew.craft.block.decor.PaintedFloorClutterBlock
                    ? Minecraft.getInstance().getItemRenderer().getModel(display, be.getLevel(), null, 0)
                    : Minecraft.getInstance().getBlockRenderer().getBlockModel(displayState);
            poseStack.pushPose();
            poseStack.translate(centerX, y + 0.5F, centerZ);
            poseStack.mulPose(Axis.YP.rotationDegrees(-yawDegrees));
            Minecraft.getInstance().getItemRenderer().render(display, ItemDisplayContext.NONE, false,
                    poseStack, buffer, packedLight, packedOverlay, displayModel);
            poseStack.popPose();
            return;
        }

        poseStack.pushPose();
        poseStack.translate(centerX, y, centerZ);
        poseStack.mulPose(Axis.YP.rotationDegrees(-yawDegrees));
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0f));
        poseStack.scale(0.62f, 0.62f, 0.62f);

        Minecraft.getInstance().getItemRenderer().renderStatic(
            display,
            ItemDisplayContext.FIXED,
            packedLight,
            OverlayTexture.NO_OVERLAY,
            poseStack,
            buffer,
            be.getLevel(),
            0
        );

        poseStack.popPose();
    }
}
