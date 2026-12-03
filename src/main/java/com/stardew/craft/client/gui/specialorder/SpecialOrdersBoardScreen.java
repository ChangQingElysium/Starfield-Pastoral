package com.stardew.craft.client.gui.specialorder;

import com.stardew.craft.client.font.StardewFonts;

import com.stardew.craft.client.gui.common.StardewGuiViewport;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.StardewRenderMapping;
import com.stardew.craft.network.payload.AcceptSpecialOrderPayload;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.client.gui.common.GuiText;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@SuppressWarnings("null")
public class SpecialOrdersBoardScreen extends Screen {
    /** Unmodified LooseSprites/SpecialOrdersBoard (676x396): town (0,0), Qi (0,198), island halves (338,0)/(507,0). */
    private static final ResourceLocation BOARD =
        ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/special_orders/board_sheet.png");
    private static final ResourceLocation DUE =
        ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/special_orders/due_date_icon.png");
    private static final ResourceLocation CHECK =
        ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/special_orders/completed_check.png");
    private static final Pattern TOKEN = Pattern.compile("\\{([A-Za-z0-9_]+)(?::([A-Za-z0-9_]+))?}");

    private CompoundTag data;
    private final boolean qiBoard;
    private StardewRenderMapping mapping;
    private float s4;
    private int winX, winY, winW, winH;
    private int closeX, closeY, closeSize;
    private final ButtonBounds[] acceptButtons = new ButtonBounds[2];
    private String hoveredButton = "";

    public SpecialOrdersBoardScreen(CompoundTag data) {
        super(Component.translatable(data != null && data.getBoolean("OpenQiBoard")
                ? "ginger.qi.board" : "gui.stardewcraft.special_orders"));
        qiBoard = data != null && data.getBoolean("OpenQiBoard");
        this.data = data == null ? new CompoundTag() : qiBoard ? data.getCompound("QiBoard").copy() : data.copy();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        float guiScale = (float) StardewGuiViewport.REFERENCE_SCALE;
        mapping = new StardewRenderMapping(width, height, guiScale);
        s4 = mapping.s4();
        winW = Math.round(338 * s4);
        winH = Math.round(198 * s4);
        float fit = Math.min(1.0F, Math.min(width / (float) winW, height / (float) winH));
        if (fit < 1.0F) {
            s4 *= fit;
            winW = Math.round(338 * s4);
            winH = Math.round(198 * s4);
        }
        winX = (width - winW) / 2;
        winY = (height - winH) / 2;
        closeSize = u(48);
        closeX = winX + winW - u(20);
        closeY = winY;
    }

    @Override
    public void renderBackground(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xBF000000);
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        var latest = ClientSpecialOrderBoardData.snapshot();
        if (!latest.isEmpty()) data = qiBoard ? latest.getCompound("QiBoard") : latest;
        acceptButtons[0] = null;
        acceptButtons[1] = null;
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.blit(BOARD, winX, winY, winW, winH, 0, qiBoard ? 198 : 0, 338, 198, 676, 396);


        ListTag active = data.getList("Active", 10);
        ListTag available = data.getList("Available", 10);
        for (int side = 0; side < Math.min(2, available.size()); side++) {
            if (available.getCompound(side).getBoolean("IslandOrder")) {
                int left = side * (winW / 2);
                int right = side == 0 ? winW / 2 : winW;
                graphics.blit(BOARD, winX + left, winY, right - left, winH,
                        338 + side * 169, 0, 169, 198, 676, 396);
            }
        }
        CommonGuiTextures.drawCloseButton(graphics, closeX, closeY, s4);
        if (available.isEmpty()) {
            if (!active.isEmpty()) {
                drawOrder(graphics, active.getCompound(0), 0, mouseX, mouseY, false, true);
                return;
            }
            Component noneAvailable = Component.translatable("stardewcraft.special_orders.none_available");
            int centerX = winX + winW / 2;
            Font noneFont = SdvUi.fitting(noneAvailable, winW - u(64), textFont(), StardewFonts.small());
            Component shownNone = GuiText.ellipsize(noneFont, noneAvailable, winW - u(64));
            graphics.drawString(noneFont, shownNone, centerX - noneFont.width(shownNone) / 2,
                winY + u(96), qiBoard ? 0xFFFFFFFF : 0xFF422A15, false);
            return;
        }

        boolean hasAccepted = data.getBoolean("AcceptedThisRefresh") || !qiBoard && !active.isEmpty();
        if (!hasAccepted) {
            drawBanner(graphics, Component.translatable("stardewcraft.special_orders.choose_one"));
        }

        String activeId = !active.isEmpty() ? active.getCompound(0).getString("Id") : "";
        for (int i = 0; i < Math.min(2, available.size()); i++) {
            CompoundTag order = available.getCompound(i);
            boolean current = hasAccepted && order.getString("Id").equals(activeId);
            if (qiBoard && hasAccepted) {
                for (int j = 0; j < active.size(); j++) {
                    var running = active.getCompound(j);
                    if (!running.getString("Id").equals(order.getString("Id"))) continue;
                    order = running;
                    current = true;
                    break;
                }
            }
            boolean selected = current || qiBoard && order.getBoolean("Complete");
            drawOrder(graphics, order, i, mouseX, mouseY, !hasAccepted, !hasAccepted || selected);
        }
    }

    private void drawOrder(GuiGraphics graphics, CompoundTag order, int side, int mouseX, int mouseY, boolean showAcceptButton, boolean highlighted) {
        int cardX = winX + (side == 0 ? u(96) : u(736));
        int headerY = winY + u(128);
        int centerX = cardX + u(256);
        // DrawQuestDetails: Game1.textColor on the town board, Color.White on the Qi board; 25% when dimmed.
        int baseColor = qiBoard ? 0xFFFFFF : 0x5B5045;
        int textColor = (highlighted ? 0xFF000000 : 0x40000000) | baseColor;
        int bodyColor = textColor;
        if (!qiBoard && order.getBoolean("Island")) { // IsIslandOrder: island paper over that half
            int half = Math.round(169 * s4);
            graphics.blit(BOARD, winX + side * half, winY, half, winH, 338 + side * 169, 0, 169, 198, 676, 396);
        }
        float alpha = highlighted ? 1.0F : 0.25F;

        if (!qiBoard) {
            ResourceLocation requester = requesterTexture(order.getString("Requester"));
            graphics.setColor(1.0F, 1.0F, 1.0F, alpha);
            graphics.blit(requester, cardX, headerY, Math.round(9 * s4), Math.round(9 * s4), 0, 0, 9, 9, 9, 9);
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }

        // SpecialOrdersBoard.cs:298: order name in dialogueFont (smallFont for Korean), native size.
        Component title = Component.literal(resolve(I18n.get(order.getString("TitleKey")), order));
        Font titleFont = SdvUi.fitting(title, u(512), textFont(), StardewFonts.small());
        Component shownTitle = GuiText.ellipsize(titleFont, title, u(512));
        graphics.drawString(titleFont, shownTitle, centerX - titleFont.width(shownTitle) / 2, headerY, textColor, false);

        int descX = cardX;
        int descY = winY + u(192);
        int descW = u(512);
        Component desc = Component.literal(resolve(I18n.get(order.getString("TextKey")), order));
        drawDescription(graphics, desc, descX, descY, descW, bodyColor, highlighted);

        if (!highlighted) {
            return;
        }

        int dueY = winY + u(576);
        graphics.blit(DUE, descX, dueY, Math.round(9 * s4), Math.round(9 * s4), 0, 0, 9, 9, 9, 9);
        Component days = Component.translatable(order.getInt("DaysLeft") == 1
            ? "stardewcraft.special_orders.day_left.one"
            : "stardewcraft.special_orders.day_left.many", order.getInt("DaysLeft"));
        drawText(graphics, days, descX + u(48), dueY, textColor);
        if (qiBoard && order.getInt("QiGems") > 0) {
            int right = descX + descW;
            Component amount = Component.literal(Integer.toString(order.getInt("QiGems")));
            Component label = Component.translatable("gui.stardewcraft.quest_log.reward");
            int amountX = right - u(4) - textFont().width(amount);
            graphics.blit(com.stardew.craft.client.hud.QiGemDisplay.ICON, amountX - u(68), dueY - u(8),
                    u(60), u(60), 0, 1, 15, 15, 16, 16);
            drawText(graphics, amount, amountX, dueY, textColor);
            drawText(graphics, label, right + u(8) - textFont().width(label), dueY - u(60), 0x99FFFFFF);
        }
        if (qiBoard && order.getBoolean("Accepted") && !order.getBoolean("Complete")) {
            ListTag objectives = order.getList("Objectives", 10);
            if (objectives.size() == 1) {
                CompoundTag objective = objectives.getCompound(0);
                drawText(graphics, Component.literal(objective.getInt("Progress") + " / " + objective.getInt("Required")),
                        descX, winY + u(672), textColor);
            }
        }
        if (order.getBoolean("Complete")) {
            graphics.blit(CHECK, descX, winY + u(qiBoard ? 672 : 616), Math.round(11 * s4), Math.round(11 * s4), 0, 0, 11, 11, 11, 11);
        }

        if (showAcceptButton) {
            // SpecialOrdersBoard.cs:56/210: sized from and drawn with Game1.dialogueFont.
            int buttonW = StardewFonts.dialogue().width(I18n.get("stardewcraft.special_orders.accept")) + u(24);
            int buttonH = StardewFonts.lineHeight(StardewFonts.dialogue()) + u(24);
            int buttonX = winX + (side == 0 ? winW / 4 : winW * 3 / 4) - u(128);
            int buttonY = winY + winH - u(128);
            acceptButtons[side] = new ButtonBounds(buttonX, buttonY, buttonW, buttonH, order.getString("Id"));
            boolean hover = contains(mouseX, mouseY, buttonX, buttonY, buttonW, buttonH);
            if (hover) graphics.setColor(1.0F, 0.7F, 0.75F, 1.0F);
            CommonGuiTextures.drawBillboardAcceptBox(graphics, buttonX, buttonY, buttonW, buttonH, hover ? s4 * 1.5F : s4);
            if (hover) graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            Component label = Component.translatable("stardewcraft.special_orders.accept");
            graphics.drawString(StardewFonts.dialogue(), label, buttonX + u(12),
                buttonY + (buttonH - StardewFonts.lineHeight(StardewFonts.dialogue())) / 2, textColor, false);
        }
    }

    private ResourceLocation requesterTexture(String requester) {
        String id = requester == null || requester.isBlank() ? "unknown" : requester.toLowerCase(java.util.Locale.ROOT);
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/special_orders/requester_" + id + ".png");
    }

    private String resolve(String text, CompoundTag order) {
        String out = text == null ? "" : text;
        for (int i = 0; i < 4; i++) {
            String resolved = resolveOnce(out, order);
            if (resolved.equals(out)) {
                return resolved;
            }
            out = resolved;
        }
        return out;
    }

    private String resolveOnce(String text, CompoundTag order) {
        Map<String, Map<String, String>> randomValues = new LinkedHashMap<>();
        CompoundTag randomTag = order.getCompound("RandomValues");
        for (String element : randomTag.getAllKeys()) {
            CompoundTag values = randomTag.getCompound(element);
            Map<String, String> map = new LinkedHashMap<>();
            for (String key : values.getAllKeys()) {
                String value = values.getString(key);
                map.put(key, value.startsWith("stardewcraft.") || value.startsWith("item.") ? I18n.get(value) : value);
            }
            randomValues.put(element, map);
        }
        Matcher matcher = TOKEN.matcher(text);
        StringBuffer out = new StringBuffer();
        while (matcher.find()) {
            Map<String, String> values = randomValues.get(matcher.group(1));
            String field = matcher.group(2);
            if (field == null || field.isBlank()) {
                field = "Text";
            }
            String replacement = values == null ? "" : values.getOrDefault(field, values.getOrDefault(matcher.group(1), ""));
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            play(ModSounds.BIG_DESELECT.get());
            onClose();
            return true;
        }
        int mx = (int) mouseX;
        int my = (int) mouseY;
        if (contains(mx, my, closeX, closeY, closeSize, closeSize)) {
            play(ModSounds.BIG_DESELECT.get());
            onClose();
            return true;
        }
        if (!contains(mx, my, winX, winY, winW, winH)) {
            play(ModSounds.BIG_DESELECT.get());
            onClose();
            return true;
        }
        for (ButtonBounds bounds : acceptButtons) {
            if (bounds == null || !contains(mx, my, bounds.x, bounds.y, bounds.w, bounds.h)) continue;
            PacketDistributor.sendToServer(new AcceptSpecialOrderPayload(bounds.orderId));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            play(ModSounds.BIG_DESELECT.get());
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private boolean contains(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        super.mouseMoved(mouseX, mouseY);
        String hover = "";
        int mx = (int) mouseX;
        int my = (int) mouseY;
        for (ButtonBounds bounds : acceptButtons) {
            if (bounds != null && contains(mx, my, bounds.x, bounds.y, bounds.w, bounds.h)) {
                hover = bounds.orderId;
                break;
            }
        }
        updateHoverSound(hover);
    }

    private void updateHoverSound(String key) {
        if (key.isBlank()) {
            if (!hoveredButton.isBlank()) {
                hoveredButton = "";
            }
            return;
        }
        if (!key.equals(hoveredButton)) {
            hoveredButton = key;
            play(ModSounds.COWBOY_GUNSHOT.get());
        }
    }

    private void play(net.minecraft.sounds.SoundEvent sound) {
        if (minecraft != null && minecraft.getSoundManager() != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F, 1.0F));
        }
    }

    /** SpecialOrdersBoard.cs:195: SpriteText.drawStringWithScrollCenteredAt, width of text + "W". */
    private void drawBanner(GuiGraphics graphics, Component text) {
        Component banner = StardewFonts.bannerTitle(text);
        int textWidth = font.width(banner);
        int bannerWidth = textWidth + font.width(StardewFonts.bannerTitle(Component.literal("W")));
        int centerX = winX + winW / 2;
        int y = Math.max(10, winY - u(70));
        int x = centerX - bannerWidth / 2;
        CommonGuiTextures.drawScrollBanner(graphics, x, y - Math.round(3 * s4), bannerWidth, s4);
        graphics.drawString(font, banner, centerX - textWidth / 2, y, 0xFFFFFFFF, false);
    }

    private void drawDescription(GuiGraphics graphics, Component desc, int x, int y, int width, int color, boolean shadow) {
        // SpecialOrdersBoard.cs:305-315 shrinks dialogueFont fractionally past 400 px. Native size only here:
        // dialogueFont, then smallFont, then the lines that fit (the last one ellipsized).
        int maxHeight = u(400);
        Font descFont = textFont();
        List<FormattedCharSequence> lines = descFont.split(desc, width);
        if (lines.size() * StardewFonts.lineHeight(descFont) > maxHeight) {
            descFont = StardewFonts.small();
            lines = descFont.split(desc, width);
        }
        int lineStep = StardewFonts.lineHeight(descFont);
        int maxLines = Math.max(1, maxHeight / lineStep);
        int lineY = y;
        for (int i = 0; i < lines.size() && i < maxLines; i++) {
            FormattedCharSequence line = lines.get(i);
            if (i == maxLines - 1 && lines.size() > maxLines) {
                StringBuilder sb = new StringBuilder();
                line.accept((index, style, cp) -> { sb.appendCodePoint(cp); return true; });
                line = GuiText.ellipsize(descFont, Component.literal(sb + "…"), width).getVisualOrderText();
            }
            graphics.drawString(descFont, line, x, lineY, color, false);
            lineY += lineStep;
        }
    }

    /** SpecialOrdersBoard.cs:272: dialogueFont, smallFont for Korean. */
    private static Font textFont() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        boolean korean = mc != null && mc.getLanguageManager() != null
            && mc.getLanguageManager().getSelected().startsWith("ko");
        return korean ? StardewFonts.small() : StardewFonts.dialogue();
    }

    private void drawText(GuiGraphics graphics, Component text, int x, int y, int color) {
        graphics.drawString(textFont(), text, x, y, color, false);
    }

    private int u(int stardewPixels) {
        return Math.round(stardewPixels * s4 / 4.0F);
    }

    private record ButtonBounds(int x, int y, int w, int h, String orderId) {
    }
}
