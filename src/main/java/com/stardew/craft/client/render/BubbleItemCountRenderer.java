package com.stardew.craft.client.render;

import com.stardew.craft.client.font.StardewFonts;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nonnull;

public final class BubbleItemCountRenderer {
	private BubbleItemCountRenderer() {
	}

	@SuppressWarnings("null")
	public static void renderCount(PoseStack poseStack, MultiBufferSource buffer, int packedLight, ItemStack stack, float iconLeft, float iconTop, float px) {
		renderCount(poseStack, buffer, packedLight, stack.getCount(), iconLeft, iconTop, px);
	}

	@SuppressWarnings("null")
	public static void renderCount(PoseStack poseStack, MultiBufferSource buffer, int packedLight, int count, float iconLeft, float iconTop, float px) {
		if (count <= 1) {
			return;
		}

		renderCountInternal(poseStack, buffer, packedLight, count, iconLeft, iconTop, px);
	}

	@SuppressWarnings("null")
	public static void renderCountAlways(PoseStack poseStack, MultiBufferSource buffer, int packedLight, int count, float iconLeft, float iconTop, float px) {
		if (count <= 0) {
			return;
		}

		renderCountInternal(poseStack, buffer, packedLight, count, iconLeft, iconTop, px);
	}

	@SuppressWarnings("null")
	private static void renderCountInternal(PoseStack poseStack, MultiBufferSource buffer, int packedLight, int count, float iconLeft, float iconTop, float px) {
		Font font = StardewFonts.tiny();
		@Nonnull String label = String.valueOf(count);
		int width = Math.max(1, font.width(label));
		int height = StardewFonts.lineHeight(font);
		float scale = Math.min(6f / height, 12f / width);

		// The billboard grows upward, while font glyphs grow downward. Keep the
		// count facing the camera and aligned with the lower right of the item.
		poseStack.pushPose();
		poseStack.translate(iconLeft + (14 - width * scale) * px, iconTop - (14 - height * scale) * px, .01f);
		poseStack.scale(px * scale, -px * scale, .001f);
		font.drawInBatch(label, 1, 1, 0xFF000000, false, poseStack.last().pose(), buffer, Font.DisplayMode.NORMAL, 0, packedLight);
		poseStack.translate(0, 0, 1);
		font.drawInBatch(label, 0, 0, 0xFFFFFFFF, false, poseStack.last().pose(), buffer, Font.DisplayMode.NORMAL, 0, packedLight);

		poseStack.popPose();
	}
}
