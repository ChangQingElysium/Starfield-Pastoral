package com.stardew.craft.client.tooltip;

import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.sdv.SdvHoverText;
import com.stardew.craft.tooltip.FishingRodSlotsTooltipComponent;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** FishingRod.drawAttachments: bait slot row, then tackle slots, on original MenuTiles slots. */
public final class FishingRodSlotsClientTooltipComponent implements ClientTooltipComponent {
	/** FishingRod.drawAttachments: 64 px menu tiles (16 art units), rows and slots 68 px apart. */
	private static final int SLOT_SIZE = 16;
	private static final int SLOT_GAP = 1;
	private static final int LABEL_GAP = 4;
	private static final int ROW_GAP = 1;

	private static final Component BAIT_LABEL = Component.translatable("tooltip.stardewcraft.fishing.bait");
	private static final Component TACKLE_LABEL = Component.translatable("tooltip.stardewcraft.fishing.tackle");

	private final boolean showBait;
	private final int tackleSlots;
	private final ItemStack bait;
	private final ItemStack tackle1;
	private final ItemStack tackle2;

	public FishingRodSlotsClientTooltipComponent(FishingRodSlotsTooltipComponent component) {
		this.showBait = component.showBait();
		this.tackleSlots = Mth.clamp(component.tackleSlots(), 0, 2);
		this.bait = component.bait();
		this.tackle1 = component.tackle1();
		this.tackle2 = component.tackle2();
	}

	private int rowCount() {
		int rows = 0;
		if (showBait) rows++;
		if (tackleSlots > 0) rows++;
		return Math.max(0, rows);
	}

	@Override
	public int getHeight() {
		int rows = rowCount();
		if (rows == 0) return 0;
		return rows * SLOT_SIZE + (rows - 1) * ROW_GAP;
	}

	@SuppressWarnings("null")
	@Override
	public int getWidth(@SuppressWarnings("null") Font font) {
		int rows = rowCount();
		if (rows == 0) return 0;

		int labelWidth = 0;
		if (showBait) labelWidth = Math.max(labelWidth, font.width(BAIT_LABEL));
		if (tackleSlots > 0) labelWidth = Math.max(labelWidth, font.width(TACKLE_LABEL));

		int maxSlots = 0;
		if (showBait) maxSlots = Math.max(maxSlots, 1);
		maxSlots = Math.max(maxSlots, tackleSlots);

		int slotsWidth = maxSlots * SLOT_SIZE + (maxSlots - 1) * SLOT_GAP;
		return labelWidth + LABEL_GAP + slotsWidth;
	}

	@SuppressWarnings("null")
	@Override
	public void renderImage(@SuppressWarnings("null") Font font, int x, int y, @SuppressWarnings("null") GuiGraphics graphics) {
		int rows = rowCount();
		if (rows == 0) return;

		int labelWidth = 0;
		if (showBait) labelWidth = Math.max(labelWidth, font.width(BAIT_LABEL));
		if (tackleSlots > 0) labelWidth = Math.max(labelWidth, font.width(TACKLE_LABEL));
		int slotsX = x + labelWidth + LABEL_GAP;

		int row = 0;
		if (showBait) {
			renderRow(font, graphics, x, y + row * (SLOT_SIZE + ROW_GAP), labelWidth, slotsX, BAIT_LABEL,
					new ItemStack[]{bait}, 36);
			row++;
		}
		if (tackleSlots > 0) {
			ItemStack[] tackles = tackleSlots == 2 ? new ItemStack[]{tackle1, tackle2} : new ItemStack[]{tackle1};
			renderRow(font, graphics, x, y + row * (SLOT_SIZE + ROW_GAP), labelWidth, slotsX, TACKLE_LABEL, tackles, 37);
		}
	}

	private void renderRow(Font font, GuiGraphics g, int x, int y, int labelWidth, int slotsX, Component label,
						   ItemStack[] stacks, int emptyTile) {
		int labelY = y + (SLOT_SIZE - StardewFonts.lineHeight(font)) / 2;
		SdvHoverText.text(g, font, label.getVisualOrderText(), x + (labelWidth - font.width(label)), labelY, 1);
		for (int i = 0; i < stacks.length; i++) {
			int sx = slotsX + i * (SLOT_SIZE + SLOT_GAP);
			ItemStack stack = stacks[i];
			boolean occupied = stack != null && !stack.isEmpty();
			SdvHoverText.menuTile(g, sx, y, occupied ? 10 : emptyTile, 1);
			if (occupied) {
				g.renderItem(stack, sx, y);
				g.renderItemDecorations(font, stack, sx, y);
			}
		}
	}
}
