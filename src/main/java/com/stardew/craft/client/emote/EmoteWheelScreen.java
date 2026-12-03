package com.stardew.craft.client.emote;

import com.stardew.craft.client.gui.common.StardewGuiContentSize;
import com.stardew.craft.client.gui.common.sdv.SdvUi;

import java.util.List;

import com.stardew.craft.emote.EmoteCatalog;
import com.stardew.craft.emote.EmoteType;
import com.stardew.craft.network.payload.EmoteUsePayload;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;


/**
 * Original EmoteMenu on the design canvas (1 unit = 1 source pixel): 16-unit square icons from
 * LooseSprites/EmoteMenu (i % 4 * 16, i / 4 * 16) on a ring whose radius grows to 24 units over 200 ms while
 * the icons fade in, starting at the right and running counter-clockwise; the hovered emote gets the
 * EmoteSelector red frame (83, 0, 18, 18) and its name on the SpriteText scroll below the ring.
 * Our selection by sector (no need to land on the icon) and release-to-confirm stay.
 */
@SuppressWarnings("null")
public final class EmoteWheelScreen extends Screen implements com.stardew.craft.client.gui.StardewRealtimeScreen,
		StardewGuiContentSize, com.stardew.craft.port.PortScreen {

	private static final ResourceLocation EMOTE_MENU = new ResourceLocation("stardewcraft", "textures/gui/emote_menu.png");
	private static final int TEX_W = 144;
	private static final int TEX_H = 96;
	private static final int ICON_SIZE = 16;
	/** _expandedButtonRadius = 24, applied as (int)(cos * r) * 4 px = r units. */
	private static final int RADIUS = 24;
	/** EmoteMenu.width / height = 256 px. */
	private static final int MENU_SIZE = 64;
	private static final int OPEN_ANIM_MS = 200;

	private int selectedIndex = -1;
	private long openedAtMs;
	private boolean scanCodeHeld = true;

	public EmoteWheelScreen() {
		super(Component.empty());
	}

	@Override
	public int minimumCanvasWidth() {
		return 2 * (ringRadius(EmoteCatalog.WHEEL_ITEMS.size()) + ICON_SIZE) + 32;
	}

	@Override
	public int minimumCanvasHeight() {
		return 2 * (ringRadius(EmoteCatalog.WHEEL_ITEMS.size()) + ICON_SIZE + SdvUi.SCROLL_HEIGHT) + 16;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return true;
	}

	@Override
	protected void init() {
		super.init();
		openedAtMs = Util.getMillis();
	}

	@Override
	public void tick() {
		super.tick();
		if (minecraft == null || minecraft.player == null || minecraft.level == null || !minecraft.isWindowActive()) {
			onClose();
			return;
		}
		if (!EmoteWheelClient.isWheelKeyHeld()) {
			confirmAndClose();
		}
	}

	boolean isScanCodeHeld() {
		return scanCodeHeld;
	}

	@Override
	public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
		if (com.stardew.craft.client.ModKeyMappings.EMOTE_WHEEL.matches(keyCode, scanCode)) {
			scanCodeHeld = false;
		}
		return super.keyReleased(keyCode, scanCode, modifiers);
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		int centerX = width / 2;
		int centerY = height / 2;
		float progress = getOpenProgress();
		List<EmoteType> wheelItems = EmoteCatalog.WHEEL_ITEMS;
		int count = wheelItems.size();
		if (count == 0) return;
		int fullRadius = ringRadius(count);
		int radius = (int) (progress * fullRadius);
		selectedIndex = computeSelectedIndex(mouseX, mouseY, centerX, centerY, count);

		for (int i = 0; i < count; i++) {
			int x = buttonX(i, count, radius, centerX);
			int y = buttonY(i, count, radius, centerY);
			if (i == selectedIndex) {
				sprite(guiGraphics, x - 1, y - 1, 83, 0, 18, 18, progress);
			}
			int index = Math.max(0, EmoteCatalog.ALL.indexOf(wheelItems.get(i))); // Farmer.EMOTES order
			sprite(guiGraphics, x, y,
					index % 4 * 16, index / 4 * 16, ICON_SIZE, ICON_SIZE, progress);
		}

		if (selectedIndex >= 0 && selectedIndex < count) {
			EmoteType selected = wheelItems.get(selectedIndex);
			Component label = Component.translatable("stardewcraft.emote." + selected.id());
			// SpriteText.drawStringWithScrollCenteredAt(..., x + width / 2, y + height)
			SdvUi.scrollTitle(guiGraphics, label, centerX, centerY + Math.max(MENU_SIZE / 2, fullRadius + ICON_SIZE / 2 + 2), width - 16);
		}
	}

	private static void sprite(GuiGraphics g, int x, int y, int u, int v, int w, int h, float alpha) {
		if (alpha <= 0) return;
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		g.setColor(1, 1, 1, alpha);
		g.blit(EMOTE_MENU, x, y, u, v, w, h, TEX_W, TEX_H);
		g.setColor(1, 1, 1, 1);
	}

	/**
	 * The original ring is sized for the player's favourites; our wheel always shows all twelve emotes, so the
	 * radius grows (in whole units) until neighbouring 16-unit icons no longer overlap.
	 */
	private static int ringRadius(int count) {
		return Math.max(RADIUS, (int) Math.ceil(count * (ICON_SIZE + 1) / (Math.PI * 2D)));
	}

	/** Button centre on the ring: radians = i / count * 2pi, x = cos, y = -sin, then the 16-unit icon is centred. */
	private static int buttonX(int i, int count, int radius, int centerX) {
		double radians = Math.PI * 2D * i / count;
		return centerX + (int) (Math.cos(radians) * radius) - ICON_SIZE / 2;
	}

	private static int buttonY(int i, int count, int radius, int centerY) {
		double radians = Math.PI * 2D * i / count;
		return centerY + (int) (-Math.sin(radians) * radius) - ICON_SIZE / 2;
	}

	public void confirmAndClose() {
		if (minecraft == null || minecraft.screen != this) {
			return;
		}
		if (selectedIndex >= 0 && selectedIndex < EmoteCatalog.WHEEL_ITEMS.size()) {
			EmoteType emote = EmoteCatalog.WHEEL_ITEMS.get(selectedIndex);
			PacketDistributor.sendToServer(new EmoteUsePayload(emote.id()));
		}
		onClose();
	}

	@Override
	public void onClose() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.screen == this) {
			mc.setScreen(null);
		}
	}

	/** Sector under the cursor; sectors are centred on the buttons, which start at 0 rad and run counter-clockwise. */
	private static int computeSelectedIndex(int mouseX, int mouseY, int centerX, int centerY, int count) {
		double dx = mouseX - centerX;
		double dy = mouseY - centerY;
		if (dx * dx + dy * dy < 8 * 8) {
			return -1;
		}
		double step = (Math.PI * 2D) / count;
		double normalized = Math.atan2(-dy, dx) + step * 0.5D;
		while (normalized < 0D) {
			normalized += Math.PI * 2D;
		}
		while (normalized >= Math.PI * 2D) {
			normalized -= Math.PI * 2D;
		}
		return Mth.clamp(Mth.floor(normalized / step), 0, count - 1);
	}

	private float getOpenProgress() {
		if (openedAtMs <= 0L) {
			return 1.0F;
		}
		long elapsed = Util.getMillis() - openedAtMs;
		return Mth.clamp(elapsed / (float) OPEN_ANIM_MS, 0.0F, 1.0F);
	}
}
