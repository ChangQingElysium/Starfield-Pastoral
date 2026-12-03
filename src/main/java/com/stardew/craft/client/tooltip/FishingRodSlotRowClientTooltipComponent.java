package com.stardew.craft.client.tooltip;

import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.sdv.SdvHoverText;
import com.stardew.craft.tooltip.FishingRodSlotRowTooltipComponent;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** One FishingRod.drawAttachments row: MenuTiles slot 10, or 36 (bait) / 37 (tackle) while empty. */
public final class FishingRodSlotRowClientTooltipComponent implements ClientTooltipComponent {
	/** 64 px menu tile = 16 art units; slots are 68 px apart. */
	private static final int SLOT_SIZE = 16;
	private static final int SLOT_GAP = 1;
	private static final int LABEL_GAP = 4;
	private static final int ROW_BOTTOM_PADDING = 1;

	private static final Component BAIT_LABEL = Component.translatable("tooltip.stardewcraft.fishing.bait");
	private static final Component TACKLE_LABEL = Component.translatable("tooltip.stardewcraft.fishing.tackle");

	private final FishingRodSlotRowTooltipComponent.RowType type;
	private final int sharedLabelWidth;
	private final int slotCount;
	private final ItemStack slot1;
	private final ItemStack slot2;

	public FishingRodSlotRowClientTooltipComponent(FishingRodSlotRowTooltipComponent component) {
		this.type = component.type();
		this.sharedLabelWidth = Math.max(0, component.sharedLabelWidth());
		this.slotCount = Mth.clamp(component.slotCount(), 0, 2);
		this.slot1 = component.slot1();
		this.slot2 = component.slot2();
	}

	@Override
	public int getHeight() {
		return SLOT_SIZE + ROW_BOTTOM_PADDING;
	}

	@Override
	public int getWidth(@SuppressWarnings("null") Font font) {
		if (slotCount <= 0) {
			return 0;
		}
		int slotsWidth = slotCount * SLOT_SIZE + (slotCount - 1) * SLOT_GAP;
		return Math.max(sharedLabelWidth, font.width(label())) + LABEL_GAP + slotsWidth;
	}

	private Component label() {
		return type == FishingRodSlotRowTooltipComponent.RowType.TACKLE ? TACKLE_LABEL : BAIT_LABEL;
	}

	@SuppressWarnings("null")
	@Override
	public void renderImage(@SuppressWarnings("null") Font font, int x, int y, @SuppressWarnings("null") GuiGraphics graphics) {
		if (slotCount <= 0) {
			return;
		}
		Component label = label();
		int labelWidth = Math.max(sharedLabelWidth, font.width(label));
		int slotsX = x + labelWidth + LABEL_GAP;
		int labelY = y + (SLOT_SIZE - StardewFonts.lineHeight(font)) / 2;
		SdvHoverText.text(graphics, font, label.getVisualOrderText(), x + labelWidth - font.width(label), labelY, 1);
		int emptyTile = type == FishingRodSlotRowTooltipComponent.RowType.TACKLE ? 37 : 36;
		for (int i = 0; i < slotCount; i++) {
			ItemStack stack = i == 0 ? slot1 : slot2;
			int sx = slotsX + i * (SLOT_SIZE + SLOT_GAP);
			boolean occupied = stack != null && !stack.isEmpty();
			SdvHoverText.menuTile(graphics, sx, y, occupied ? 10 : emptyTile, 1);
			if (occupied) {
				graphics.renderItem(stack, sx, y);
				graphics.renderItemDecorations(font, stack, sx, y);
			}
		}
	}
}
