package com.stardew.craft.client.hud;

import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.particle.QiGemPickupParticle;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.gui.common.sdv.SdvHoverText;
import com.stardew.craft.client.gui.common.sdv.SdvHudMessage;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGuiEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class StardewHudMessageManager {
	/** Hover-box corner messages wrap at this many art pixels; stack gap between corner boxes. */
	private static final int CORNER_MAX_TEXT_WIDTH = 160;
	private static final int CORNER_MIN_HEIGHT = 15;
	private static final int CORNER_LINE_GAP = 0;
	private static final int CORNER_STACK_GAP = 4;
	private static final float POP_START_MS = 3000f;
	private static final float POP_DURATION_MS = 900f;
	private static final float DEFAULT_TIME_MS = 3500f;
	private static final float FADE_STEP = 0.02f;
	private static final float BASE_FRAME_MS = 16.6667f;
	private static long lastUpdateNanos = System.nanoTime();

	private static final List<HudMessage> MESSAGES = new ArrayList<>();

	private StardewHudMessageManager() {
	}

	@SuppressWarnings("null")
	public static void showMissingItem(Item item, String itemId, int requiredCount) {
		String safeItemId = Objects.requireNonNullElse(itemId, "");
		Component itemName = item != null
			? new ItemStack(item).getHoverName().copy().withStyle(net.minecraft.ChatFormatting.WHITE)
			: Component.literal(safeItemId).withStyle(net.minecraft.ChatFormatting.WHITE);
		Component message = Component.translatable("stardewcraft.hud.requires_item", requiredCount, itemName);
		addErrorMessage(message);
		playCancelSound();
	}

	/** 错误/警告样式 messagebox（带取消音，和「好感度不够」等提示一致）。 */
	public static void showError(Component message) {
		addErrorMessage(message);
		playCancelSound();
	}

	/** SDV {@code Game1.showGlobalMessage}: lower-left, wrapped, iconless corner textbox. */
	public static void showGlobalMessage(Component message) {
		HudMessage hudMessage = new HudMessage(message, MessageKind.CORNER_TEXTBOX);
		hudMessage.timeLeftMs = 5250f;
		addMessage(hudMessage);
	}

	@SuppressWarnings("null")
	public static void showItemPickup(ItemStack stack, int count, boolean expensive) {
		if (stack.isEmpty() || count <= 0) return;
		HudMessage message = new HudMessage(stack.getHoverName(), MessageKind.ITEM_PICKUP);
		message.messageSubject = stack.copy();
		message.typeKey = "pickup_" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
		message.number = count;
		message.expensive = expensive;
		addMessage(message);
		if (stack.is(ModItems.QI_GEM.get())) {
			QiGemPickupParticle.show();
		} else {
			playPickupSound();
		}
	}

	public static void showHayHarvest(int deltaHay) {
		if (deltaHay <= 0) {
			return;
		}
		@SuppressWarnings("null")
		ItemStack hayStack = new ItemStack((ItemLike) ModItems.HAY.get());
		HudMessage message = new HudMessage(hayStack.getHoverName(), MessageKind.HAY_HARVEST);
		message.messageSubject = hayStack;
		message.typeKey = "hay";
		message.number = deltaHay;
		addMessage(message);
	}

	/**
	 * Routes StardewCraft's ordinary system/actionbar feedback through the SDV HUD. Stateful
	 * counters remain in the vanilla overlay because replacing them with timed messages would
	 * create a growing stack instead of one continuously updated value.
	 */
	@SubscribeEvent
	public static void onSystemMessage(ClientChatReceivedEvent.System event) {
		Component message = event.getMessage();
		if (!(message.getContents() instanceof TranslatableContents contents)) {
			return;
		}
		String key = contents.getKey();
		if (!isStardewFeedbackKey(key) || isExplicitChatOrLiveStatus(key)) {
			return;
		}
		event.setCanceled(true);
		if (isErrorFeedback(key)) {
			showError(message);
		} else {
			showGlobalMessage(message);
		}
	}

	private static boolean isStardewFeedbackKey(String key) {
		return key.startsWith("stardewcraft.")
			|| key.startsWith("message.stardewcraft.")
			|| key.startsWith("message.stardew_craft.");
	}

	private static boolean isExplicitChatOrLiveStatus(String key) {
		return key.contains(".command.")
			|| key.contains(".debug.")
			|| key.startsWith("stardewcraft.join_announcement.")
			|| key.equals("stardewcraft.emote.chat")
			|| key.equals("stardewcraft.strings_ui.chat_galaxy_sword")
			|| key.contains(".actionbar.")
			|| key.endsWith(".actionbar")
			|| key.equals("message.stardewcraft.festival.egg.hud")
			|| key.endsWith(".score")
			|| key.endsWith("_waiting")
			|| key.contains(".vote.progress")
			|| key.contains(".waiting.progress");
	}

	private static boolean isErrorFeedback(String key) {
		return key.contains("blocked")
			|| key.contains("cannot")
			|| key.contains("denied")
			|| key.contains("unavailable")
			|| key.contains("wrong")
			|| key.contains("empty")
			|| key.contains("exhausted")
			|| key.contains("requirement")
			|| key.contains("requires")
			|| key.contains("not_owner")
			|| key.contains("no_access")
			|| key.contains("no_farm")
			|| key.contains("fail")
			|| key.contains("closed")
			|| key.contains("inventory_full")
			|| key.contains("invalid")
			|| key.contains("protected")
			|| key.contains("not_found")
			|| key.endsWith(".setup")
			|| key.endsWith(".ended");
	}

	@SubscribeEvent
	public static void onRenderGui(RenderGuiEvent.Post event) {
		if (MESSAGES.isEmpty()) {
			return;
		}
		updateMessages();
		Minecraft mc = Minecraft.getInstance();
		if (mc.options.hideGui || mc.screen instanceof StardewHudLayoutEditorScreen
				|| (mc.player != null && mc.player.isSpectator())) {
			return;
		}
		GuiGraphics graphics = event.getGuiGraphics();
		renderNotifications(graphics, StardewFonts.small(), StardewFonts.dialogue());
	}

	/**
	 * Render every popup in one chronological stack and from one configurable anchor.
	 * The individual visual styles stay intact, but they can no longer overlap each
	 * other because each message contributes its real height to the shared stack.
	 * Everything below the placement is laid out in HUDMessage art pixels; the placement
	 * scale is snapped so one art pixel is a whole number of framebuffer pixels.
	 */
	private static void renderNotifications(GuiGraphics graphics, Font toastFont, Font cornerFont) {
		StardewHudLayout.Placement placement = StardewHudLayout.current(
			Config.HudElement.NOTIFICATIONS, graphics.guiWidth(), graphics.guiHeight());
		float art = placement.scale() * StardewHudLayout.artUnits(Config.HudElement.NOTIFICATIONS);
		graphics.pose().pushPose();
		graphics.pose().translate(placement.x(), placement.y(), 0.0F);
		graphics.pose().scale(art, art, 1.0F);
		int heightUsed = 0;
		for (int i = MESSAGES.size() - 1; i >= 0; i--) {
			HudMessage message = MESSAGES.get(i);
			if (i < MESSAGES.size() - 1) heightUsed += stackStepFor(cornerFont, message);
			if (message.kind == MessageKind.CORNER_TEXTBOX) {
				drawCornerTextbox(graphics, cornerFont, message, heightUsed);
			} else {
				drawToastMessage(graphics, toastFont, message, heightUsed);
			}
		}
		graphics.pose().popPose();
	}

	private static int stackStepFor(Font cornerFont, HudMessage message) {
		if (message.kind == MessageKind.CORNER_TEXTBOX) {
			return cornerBoxLayout(cornerFont, message.messageText).height() + CORNER_STACK_GAP;
		}
		return SdvHudMessage.STEP;
	}

	public static void renderNotificationPreview(GuiGraphics graphics, int x, int y, float scale) {
		ItemStack stack = new ItemStack(ModItems.HAY.get());
		HudMessage message = new HudMessage(stack.getHoverName(), MessageKind.ITEM_PICKUP);
		message.messageSubject = stack;
		message.number = 3;
		message.timeLeftMs = 2500.0F;
		message.transparency = 1.0F;
		float art = scale * StardewHudLayout.artUnits(Config.HudElement.NOTIFICATIONS);
		graphics.pose().pushPose();
		graphics.pose().translate(x, y, 0.0F);
		graphics.pose().scale(art, art, 1.0F);
		drawToastMessage(graphics, StardewFonts.small(), message, 0);
		graphics.pose().popPose();
	}

	private static void updateMessages() {
		long now = System.nanoTime();
		float deltaMs = (now - lastUpdateNanos) / 1_000_000f;
		lastUpdateNanos = now;
		if (deltaMs <= 0f) {
			return;
		}
		float frameFactor = deltaMs / BASE_FRAME_MS;
		Iterator<HudMessage> iterator = MESSAGES.iterator();
		while (iterator.hasNext()) {
			HudMessage message = iterator.next();
			if (message.update(deltaMs, frameFactor)) {
				iterator.remove();
			}
		}
	}

	private static void addErrorMessage(Component message) {
		HudMessage hudMessage = new HudMessage(message, MessageKind.ERROR);
		hudMessage.whatType = 3;
		addMessage(hudMessage);
	}

	private static void addMessage(HudMessage message) {
		for (HudMessage existing : MESSAGES) {
			if (message.typeKey != null && message.typeKey.equals(existing.typeKey)) {
				existing.number += Math.max(0, message.number);
				existing.timeLeftMs = DEFAULT_TIME_MS;
				existing.transparency = 1f;
				return;
			}
			if (message.whatType != 0 && message.whatType == existing.whatType && message.messageText.equals(existing.messageText)) {
				existing.reset();
				return;
			}
		}
		if (MESSAGES.isEmpty()) {
			lastUpdateNanos = System.nanoTime();
		}
		MESSAGES.add(message);
	}

	/** HUDMessage with noIcon: IClickableMenu.drawHoverText(message, dialogueFont) in the corner. */
	private static void drawCornerTextbox(GuiGraphics graphics, Font font,
			HudMessage message, int heightUsed) {
		CornerBoxLayout layout = cornerBoxLayout(font, message.messageText);
		int boxY = -heightUsed;
		float alpha = message.transparency;
		SdvHoverText.box(graphics, 0, boxY, layout.width(), layout.height(), true, alpha);
		int drawY = boxY + SdvHoverText.TEXT_TOP;
		int lineHeight = cornerLineHeight();
		for (FormattedCharSequence line : layout.lines()) {
			SdvHoverText.text(graphics, font, line, SdvHoverText.PAD, drawY, alpha);
			drawY += lineHeight + CORNER_LINE_GAP;
		}
	}

	private static CornerBoxLayout cornerBoxLayout(Font font, String text) {
		List<FormattedCharSequence> lines = font.split(Component.literal(text), CORNER_MAX_TEXT_WIDTH);
		if (lines.isEmpty()) {
			lines = List.of(FormattedCharSequence.EMPTY);
		}
		int textWidth = SdvHoverText.width(font, lines);
		int textHeight = lines.size() * cornerLineHeight()
			+ Math.max(0, lines.size() - 1) * CORNER_LINE_GAP;
		int width = textWidth + SdvHoverText.PAD * 2 + 1;
		int height = Math.max(CORNER_MIN_HEIGHT, textHeight + SdvHoverText.PAD * 2);
		return new CornerBoxLayout(lines, width, height, textHeight);
	}

	private static int cornerLineHeight() {
		return Math.max(1, (int) Math.ceil(StardewFonts.lineHeight(StardewFonts.Role.DIALOGUE)));
	}

	/** HUDMessage.draw: item box, stretched middle and cap, the popping item or icon, tiny digits, text. */
	private static void drawToastMessage(GuiGraphics graphics, Font font, HudMessage message, int heightUsed) {
		int boxY = -heightUsed;
		float alpha = message.transparency;
		int textWidth = font.width(message.messageText);
		SdvHudMessage.box(graphics, 0, boxY, textWidth, message.expensive, alpha);

		// HUDMessage pops the icon from 4 + (timeLeft - 3000) / 900 down to its pixelZoom of 4.
		float pop = 1.0F + Math.max(0f, (message.timeLeftMs - POP_START_MS) / POP_DURATION_MS);
		int iconCenterX = SdvHudMessage.ICON_X + 8;
		int iconCenterY = boxY + SdvHudMessage.ICON_Y + 8;
		if (message.messageSubject != null) {
			graphics.pose().pushPose();
			graphics.pose().translate(iconCenterX, iconCenterY, 0f);
			if (pop > 1.0F) graphics.pose().scale(pop, pop, 1f);
			graphics.renderItem(message.messageSubject, -8, -8);
			graphics.pose().popPose();
		} else if (message.whatType == 3) {
			graphics.pose().pushPose();
			graphics.pose().translate(iconCenterX, iconCenterY, 0f);
			if (pop > 1.0F) graphics.pose().scale(pop, pop, 1f);
			SdvHudMessage.errorIcon(graphics, -8 - SdvHudMessage.ICON_X, -8 - SdvHudMessage.ICON_Y, alpha);
			graphics.pose().popPose();
		}
		if (message.number > 1) {
			graphics.pose().pushPose();
			graphics.pose().translate(0, 0, 200);
			SdvHudMessage.tinyDigits(graphics, message.number, 0, boxY, alpha);
			graphics.pose().popPose();
		}
		SdvHudMessage.text(graphics, font, Component.literal(message.messageText).getVisualOrderText(),
			0, boxY, alpha);
	}

	private static void playCancelSound() {
		Minecraft mc = Minecraft.getInstance();
		var player = mc.player;
		if (player == null) {
			return;
		}
		var sound = ModSounds.CANCEL.get();
		if (sound == null) {
			return;
		}
		player.playSound(sound, 1.0f, 1.0f);
	}

	@SuppressWarnings("null")
	private static void playPickupSound() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			mc.player.playSound(net.minecraft.sounds.SoundEvents.ITEM_PICKUP, 0.4f, 1.0f);
		}
	}

	private record CornerBoxLayout(List<FormattedCharSequence> lines, int width, int height, int textHeight) {
	}

	private static final class HudMessage {
		private final String messageText;
		private final MessageKind kind;
		private String typeKey;
		private int number = -1;
		private int whatType;
		private ItemStack messageSubject;
		private float timeLeftMs = DEFAULT_TIME_MS;
		private float transparency = 1f;
		private boolean expensive;

		private HudMessage(Component message, MessageKind kind) {
			Objects.requireNonNull(message, "message");
			this.kind = Objects.requireNonNull(kind, "kind");
			String raw = message.getString();
			String stripped = net.minecraft.ChatFormatting.stripFormatting(raw);
			this.messageText = stripped != null ? stripped : raw;
		}

		private void reset() {
			this.timeLeftMs = DEFAULT_TIME_MS;
			this.transparency = 1f;
		}

		private boolean update(float deltaMs, float frameFactor) {
			timeLeftMs -= deltaMs;
			if (timeLeftMs < 0f) {
				transparency -= FADE_STEP * frameFactor;
				return transparency < 0f;
			}
			if (transparency < 1f) {
				transparency = Math.min(transparency + FADE_STEP * frameFactor, 1f);
			}
			return false;
		}
	}

	private enum MessageKind {
		ERROR,
		CORNER_TEXTBOX,
		HAY_HARVEST,
		ITEM_PICKUP
	}
}
