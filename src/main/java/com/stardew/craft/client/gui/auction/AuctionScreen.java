package com.stardew.craft.client.gui.auction;

import com.stardew.craft.inventory.FarmBackpack;

import com.stardew.craft.client.gui.common.BackpackSlotArt;

import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.sdv.SdvMenuParts;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.client.gui.SdvFarmArt;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Shared viewport, native-size controls and final-pass tooltips for auction screens, drawn only with
 * original Stardew parts: dialogue box frame, SpriteText scroll title, small partitions, OptionsButton
 * buttons, LooseSprites/textBox fields, inventory slots and the OptionsPage scroll bar (outside the frame).
 */
@SuppressWarnings("null")
abstract class AuctionScreen extends Screen implements com.stardew.craft.port.PortScreen {
    protected int left, top, panelW, panelH, bodyTop, bodyBottom, contentW, line, controlH;
    protected int contentHeight, scroll;
    protected int mx, my;
    private int footerH;
    private boolean draggingScroll, opened;
    private Component hoverText;
    private ItemStack hoverItem = ItemStack.EMPTY;
    private final List<BodyWidget> bodyWidgets = new ArrayList<>();
    private final List<AbstractWidget> footerWidgets = new ArrayList<>();
    private record BodyWidget(AbstractWidget widget, int y) { }

    protected AuctionScreen(String titleKey) { super(Component.translatable(titleKey)); }
    protected Component tr(String suffix, Object... args) {
        return Component.translatable("stardewcraft.auction." + suffix, args);
    }
    protected int preferredWidth() { return 396; }
    protected int preferredHeight() { return 318; }
    protected Component heading() { return title; }
    protected abstract void layout();
    protected abstract void drawBody(GuiGraphics g, float partialTick);
    protected void updateState() { }

    @Override protected final void init() {
        font = StardewFonts.small();
        line = StardewFonts.lineHeight(font);
        controlH = line + 14;
        footerH = controlH + 8;
        // Keep room right of the frame for the OptionsPage scroll column.
        var viewport = AuctionLayout.viewport(width, height, Math.min(preferredWidth(), width - 40),
                preferredHeight(), line, footerH);
        panelW = viewport.width(); panelH = viewport.height();
        left = viewport.x(); top = viewport.y(); contentW = viewport.contentWidth();
        bodyTop = viewport.bodyTop(); bodyBottom = viewport.bodyBottom();
        if (getFocused() != null) getFocused().setFocused(false);
        setFocused(null);
        bodyWidgets.clear(); footerWidgets.clear(); clearWidgets();
        layout();
        bodyBottom = top + panelH - 12 - footerH;
        setScroll(scroll);
        if (!opened) {
            opened = true;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.BOOK_READ.get(), 1f, 0.35f));
        }
    }
    protected void rebuild() { init(); }
    protected void resetScroll() { scroll = 0; }
    protected <T extends AbstractWidget> T body(T widget, int y) {
        bodyWidgets.add(new BodyWidget(widget, y));
        addWidget(widget);
        return widget;
    }
    protected Button button(int x, int y, int w, Component label, Runnable action) {
        return body(new AuctionButton(left + 14 + x, bodyTop + y, w, buttonHeight(label, w), label, false, action), y);
    }
    protected Button actionArea(int x, int y, int w, int h, Component label, Runnable action,
                                java.util.function.BiConsumer<GuiGraphics, Button> painter) {
        return body(new Button(left + 14 + x, bodyTop + y, w, h, label, b -> action.run(), supplier -> supplier.get()) {
            @Override public void renderWidget(GuiGraphics g, int mx, int my, float tick) {
                painter.accept(g, this);
                if (isFocused() && !isHovered()) AuctionUi.highlight(g, getX(), getY(), getWidth(), getHeight());
            }
            @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) {
                manager.play(SimpleSoundInstance.forUI(ModSounds.SMALL_SELECT.get(), 1f, 0.3f));
            }
        }, y);
    }
    protected void tooltip(Component text) { hoverText = text; }
    /** Large figures use the original dialogue font at its own size instead of a scaled small font. */
    protected void number(GuiGraphics g, String text, int x, int y, int color) {
        SdvMenuParts.text(g, SdvUi.dialogue(), net.minecraft.network.chat.Component.literal(text), x, y, color);
    }
    protected int numberWidth(String text) { return SdvUi.dialogue().width(text); }
    protected int numberHeight() { return SdvUi.line(SdvUi.dialogue()); }
    protected Button inventoryButton(int slot, int x, int y, Runnable action) {
        Button b = new Button(left + 14 + x, bodyTop + y, 20, 20, inventory(slot).getHoverName(),
                pressed -> { if (!inventory(slot).isEmpty()) action.run(); }, supplier -> supplier.get()) {
            @Override public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                ItemStack stack = inventory(slot);
                active = !stack.isEmpty();
                setMessage(stack.isEmpty() ? tr("create.item_empty") : stack.getHoverName());
                CommonGuiTextures.drawItemSlot18(g, getX() + 1, getY() + 1, 1f);
                if (BackpackSlotArt.draw(g, slot, getX() + 2, getY() + 2, 16)) return;
                if (isHoveredOrFocused()) AuctionUi.highlight(g, getX(), getY(), 20, 20);
                g.renderItem(stack, getX() + 2, getY() + 2);
                g.renderItemDecorations(minecraft.font, stack, getX() + 2, getY() + 2);
                if (isHovered() && !stack.isEmpty()) hoverItem = stack;
            }
        };
        b.active = !inventory(slot).isEmpty();
        return body(b, y);
    }
    protected int buttonHeight(Component label, int w) {
        return Math.max(controlH, font.split(label, Math.max(1, w - 16)).size() * (line + 2) + 10);
    }
    protected Button footer(Component label, boolean primary, boolean right, Runnable action) {
        int backWidth = Math.min((contentW - 8) / 3, Math.max(56, font.width(tr("picker.cancel")) + 20));
        int w = right ? contentW - backWidth - 10 : backWidth;
        int h = buttonHeight(label, w);
        footerH = Math.max(footerH, h + 8);
        AuctionButton b = new AuctionButton(left + 14 + (right ? contentW - w : 0),
                top + panelH - 12 - h, w, h, label, primary, action);
        footerWidgets.add(b); addWidget(b);
        return b;
    }
    protected EditBox field(int x, int y, int w, Component label, String value, int max,
                            boolean numeric, Consumer<String> responder) {
        com.stardew.craft.port.PortEditBox box = new com.stardew.craft.port.PortEditBox(font, left + 14 + x + 7, bodyTop + y + 7, w - 14, line, label);
        box.setBordered(false); box.setTextShadow(false);
        box.setTextColor(AuctionUi.INK); box.setTextColorUneditable(AuctionUi.MUTED);
        box.setMaxLength(max);
        if (numeric) box.setFilter(s -> s.matches("[0-9]*"));
        box.setValue(value); box.setResponder(responder);
        body(box, y + 7);
        return box;
    }
    protected int wrappedHeight(Component text, int w) {
        return font.split(text, Math.max(1, w)).size() * (line + 3);
    }
    protected int paragraph(GuiGraphics g, Component text, int x, int y, int w, int color) {
        for (var entry : font.split(text, Math.max(1, w))) {
            SdvMenuParts.text(g, font, entry, x, y, color); y += line + 3;
        }
        return y;
    }
    protected void text(GuiGraphics g, Component text, int x, int y, int w, int color) {
        String raw = text.getString();
        boolean clipped = font.width(raw) > w;
        String shown = clipped ? font.plainSubstrByWidth(raw, Math.max(0, w - font.width("…"))) + "…" : raw;
        SdvMenuParts.text(g, font, net.minecraft.network.chat.Component.literal(shown), x, y, color);
        if (clipped && hit(x, y, w, line + 2)) hoverText = text;
    }
    protected void item(GuiGraphics g, ItemStack stack, int x, int y, int scale) {
        CommonGuiTextures.drawItem(g, stack, x, y, scale);
        if (hit(x, y, 16 * scale, 16 * scale) && !stack.isEmpty()) hoverItem = stack;
    }
    protected boolean hit(int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
    protected ItemStack inventory(int slot) {
        return minecraft.player != null && slot >= 0 && slot < FarmBackpack.capacity(minecraft.player)
                ? minecraft.player.getInventory().getItem(slot) : ItemStack.EMPTY;
    }
    protected int amount(String value) {
        try { return Math.max(0, Integer.parseInt(value)); }
        catch (NumberFormatException ex) { return 0; }
    }
    protected void cancelSound() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.CANCEL.get(), 1f, 0.3f));
    }
    @Override public final void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        updateState();
        if (minecraft.screen != this) return;
        g.fill(0, 0, width, height, 0xBF000000);
        AuctionUi.frame(g, left, top, panelW, panelH);
        Component head = heading();
        int hw = panelW - 40;
        boolean headClipped = SdvFarmArt.ellipsize(head, Math.max(8, hw - 24)) != head;
        int headY = top + Math.max(6, (bodyTop - 5 - top - SdvUi.SCROLL_HEIGHT) / 2);
        SdvFarmArt.scrollTitleCentered(g, head, left + panelW / 2, headY, hw);
        AuctionUi.rule(g, left + 14, bodyTop - 5, contentW);
        hoverText = null; hoverItem = ItemStack.EMPTY;
        boolean inBody = mouseY >= bodyTop && mouseY < bodyBottom;
        mx = inBody ? mouseX - left - 14 : -10000;
        my = inBody ? mouseY - bodyTop + scroll : -10000;
        g.enableScissor(left + 12, bodyTop, left + panelW - 12, bodyBottom);
        g.pose().pushPose(); g.pose().translate(left + 14, bodyTop - scroll, 0);
        drawBody(g, partialTick);
        g.pose().popPose();
        for (BodyWidget entry : bodyWidgets) {
            AbstractWidget widget = entry.widget;
            if (widget.getY() + widget.getHeight() <= bodyTop || widget.getY() >= bodyBottom) continue;
            if (widget instanceof EditBox field)
                AuctionUi.field(g, field.getX() - 7, field.getY() - 7, field.getWidth() + 14, line + 14);
            widget.render(g, inBody ? mouseX : -10000, inBody ? mouseY : -10000, partialTick);
        }
        g.disableScissor();
        AuctionUi.rule(g, left + 14, bodyBottom + 3, contentW);
        for (AbstractWidget widget : footerWidgets) widget.render(g, mouseX, mouseY, partialTick);
        if (maxScroll() > 0) scrollBar().draw(g, scroll, maxScroll());
        if (headClipped && mouseX >= left + 20 && mouseX < left + panelW - 20
                && mouseY >= headY && mouseY < headY + SdvUi.SCROLL_HEIGHT) hoverText = head;
        if (!hoverItem.isEmpty()) g.renderTooltip(minecraft.font, hoverItem, mouseX, mouseY);
        else if (hoverText != null) SdvMenuParts.hoverText(g, font, hoverText, mouseX, mouseY, width, height);
    }
    private int maxScroll() { return Math.max(0, contentHeight - (bodyBottom - bodyTop)); }
    /** OptionsPage scroll column just right of the frame, spanning the scrolling body. */
    private SdvMenuParts.ScrollBar scrollBar() {
        return new SdvMenuParts.ScrollBar(left + panelW + 4, bodyTop, Math.max(bodyTop + 36, bodyBottom));
    }
    protected void setScroll(int value) {
        scroll = Math.max(0, Math.min(value, maxScroll()));
        for (BodyWidget entry : bodyWidgets) entry.widget.setY(bodyTop + entry.y - scroll);
    }
    private void scrollFromMouse(double y) {
        setScroll(scrollBar().indexAt(y, maxScroll()));
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return false;
        if (maxScroll() > 0) {
            var bar = scrollBar();
            if (bar.onUp(x, y) || bar.onDown(x, y)) {
                setScroll(scroll + (bar.onUp(x, y) ? -1 : 1) * (line + 12));
                SdvUi.play(ModSounds.SHWIP.get());
                return true;
            }
            if (bar.onRunner(x, y)) { draggingScroll = true; scrollFromMouse(y); return true; }
        }
        List<AbstractWidget> targets = new ArrayList<>(footerWidgets);
        if (y >= bodyTop && y < bodyBottom) for (BodyWidget entry : bodyWidgets) targets.add(entry.widget);
        for (AbstractWidget widget : targets) {
            if (widget instanceof EditBox field && x >= field.getX() - 7 && x < field.getX() + field.getWidth() + 7
                    && y >= field.getY() - 7 && y < field.getY() + field.getHeight() + 7) {
                if (getFocused() != null) getFocused().setFocused(false);
                setFocused(field); field.setFocused(true);
                field.mouseClicked(x, Math.max(field.getY(), Math.min(y, field.getY() + field.getHeight() - 1)), button);
                setDragging(true); return true;
            }
            var previousFocus = getFocused();
            if (widget.mouseClicked(x, y, button)) {
                if (minecraft.screen == this && children().contains(widget) && getFocused() == previousFocus) {
                    if (getFocused() != null) getFocused().setFocused(false);
                    setFocused(widget); widget.setFocused(true); setDragging(true);
                }
                return true;
            }
        }
        return false;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (draggingScroll) { scrollFromMouse(y); return true; }
        return super.mouseDragged(x, y, button, dx, dy);
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        draggingScroll = false; return super.mouseReleased(x, y, button);
    }
    @Override public boolean mouseScrolled(double x, double y, double sy) {
        if (x >= left && x < left + panelW && y >= bodyTop && y < bodyBottom) {
            setScroll(scroll - (int) Math.signum(sy) * (line + 12)); return true;
        }
        return false;
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        boolean handled = super.keyPressed(key, scan, mods);
        if (key == 258 || key >= 262 && key <= 265) {
            for (BodyWidget entry : bodyWidgets) if (entry.widget == getFocused()) {
                if (entry.widget.getY() < bodyTop) setScroll(entry.y);
                else if (entry.widget.getY() + entry.widget.getHeight() > bodyBottom)
                    setScroll(entry.y + entry.widget.getHeight() - (bodyBottom - bodyTop));
            }
        }
        return handled;
    }

    private final class AuctionButton extends Button {
        private final boolean primary;
        AuctionButton(int x, int y, int w, int h, Component label, boolean primary, Runnable action) {
            super(x, y, w, h, label, b -> action.run(), DEFAULT_NARRATION);
            this.primary = primary;
        }
        @Override public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            AuctionUi.button(g, getX(), getY(), getWidth(), getHeight(), active, isHoveredOrFocused());
            var lines = font.split(getMessage(), Math.max(1, getWidth() - 16));
            int y = getY() + (getHeight() - lines.size() * (line + 2) + 2) / 2;
            for (var text : lines) {
                SdvMenuParts.text(g, font, text, getX() + (getWidth() - font.width(text)) / 2, y,
                        active ? AuctionUi.INK : AuctionUi.MUTED);
                y += line + 2;
            }
        }
        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) {
            manager.play(SimpleSoundInstance.forUI(ModSounds.SMALL_SELECT.get(), 1f, 0.3f));
        }
    }
}
