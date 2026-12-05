package com.stardew.craft.client;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.client.gui.common.BackpackSlotArt;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.shop.PierreCheckout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomModelData;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class PierreBackpackDisplay {
    // Offsets on the 16 x 14 display plinth from the Generic assembly, in model pixels.
    static final net.minecraft.client.resources.model.ModelResourceLocation LETTERING =
            new net.minecraft.client.resources.model.ModelResourceLocation(
                    new net.minecraft.resources.ResourceLocation("stardewcraft", "block/pierre/lettering"), "standalone");
    private static final double[] X = {2, 1.094, 2};
    private static final double[] Z = {3.725, 3.485, 1.925};
    private PierreBackpackDisplay() {}

    public static ItemStack stack(int tier) {
        var stack = ModItems.BACKPACK_UPGRADE.toStack();
        PortItemData.set(stack, DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(tier));
        PortItemData.set(stack, DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.translatable("stardewcraft.backpack.tier_" + tier));
        return stack;
    }

    @SubscribeEvent public static void inventorySlots(net.minecraftforge.client.event.ContainerScreenEvent.Render.Foreground event) {
        var screen = event.getContainerScreen();
        // These two screens position and scale their own player cells.
        if (screen instanceof com.stardew.craft.client.gui.menu.StardewGameMenuScreen
                || screen instanceof com.stardew.craft.client.gui.MiniForgeScreen) return;
        for (var slot : screen.getMenu().slots) {
            if (slot.container != Minecraft.getInstance().player.getInventory()) continue;
            BackpackSlotArt.draw(event.getGuiGraphics(), slot.getSlotIndex(), slot.x, slot.y, 16);
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        int tier = ClientPlayerDataCache.backpackTier;
        var pos = PierreCheckout.DISPLAY;
        var camera = event.getCamera().getPosition();
        if (tier >= 3 || mc.level == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY
                || pos.distToCenterSqr(camera) > 64 * 64 || !mc.level.getBlockState(pos).is(ModBlocks.PIERRE_CHECKOUT.get())) return;
        var model = mc.getItemRenderer().getModel(stack(tier + 1),mc.level,mc.player,0);
        var poses = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        var sheet = Sheets.cutoutBlockSheet();
        poses.pushPose();
        poses.translate(pos.getX() - camera.x,pos.getY() - camera.y,pos.getZ() - camera.z);
        var lettering = mc.getModelManager().getModel(LETTERING);
        int light = LevelRenderer.getLightColor(mc.level,pos.above());
        mc.getBlockRenderer().getModelRenderer().renderModel(poses.last(),buffers.getBuffer(sheet),null,lettering,1,1,1,light,OverlayTexture.NO_OVERLAY);
        poses.translate(X[tier]/16,18.0/16,Z[tier]/16);
        mc.getBlockRenderer().getModelRenderer().renderModel(poses.last(),buffers.getBuffer(sheet),null,model,1,1,1,
                LevelRenderer.getLightColor(mc.level,pos.above()), OverlayTexture.NO_OVERLAY);
        poses.popPose();
        buffers.endBatch(sheet);
    }
}
