package com.stardew.craft.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stardew.craft.client.gui.common.GuiText;
import com.stardew.craft.client.gui.common.sdv.SdvMenuParts;
import com.stardew.craft.client.gui.common.sdv.SdvTextBox;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.network.payload.PlayerProfileSubmitPayload;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;

/**
 * Profile form after the Wizard's shrine and for saves that predate farmer profiles: a compact port of
 * CharacterCustomization (Source.Wizard). Daybg portrait with direction-style arrows on the left, text-box rows
 * with their labels beside them on the right, the two Cursors gender buttons with the tile-34 selection frame,
 * and the tile-46 OK button in the box's lower-right corner. Our logic is kept: the name stays editable, the
 * skin list is ours, and the same payloads are sent.
 */
@SuppressWarnings("null")
public class SdvProfileScreen extends Screen implements com.stardew.craft.port.PortScreen {
    private static final ResourceLocation DAYBG =
            new ResourceLocation("stardewcraft", "textures/gui/daybg.png");
    private static final int TEXT_BOX_W = 100, ROW = 20, SIDE = 14, PORTRAIT_W = 32, PORTRAIT_H = 48;

    private final UUID wizardVisit;
    private final FarmSetupDraft draft = new FarmSetupDraft(java.util.List.of(), java.util.List.of());
    private String wizardSkin = "";
    private SdvTextBox nameBox, favoriteBox;
    private Component error = Component.empty();
    private boolean submitted;
    private int boxW = TEXT_BOX_W;
    private int bx, by, bw, bh, labelW, rightX, rowsY, portraitX, portraitY;
    private java.util.List<net.minecraft.util.FormattedCharSequence> intro = java.util.List.of();

    /** Wizard shrine visit. */
    public SdvProfileScreen(UUID wizardVisit) {
        super(Component.translatable("block.stardewcraft.wizard_illusion_shrine"));
        this.wizardVisit = wizardVisit;
        draft.preferredName = com.stardew.craft.client.ClientPlayerDataCache.getPreferredName();
        draft.favoriteThing = com.stardew.craft.client.ClientPlayerDataCache.getFavoriteThing();
        draft.male = com.stardew.craft.client.ClientPlayerDataCache.isPlayerMale();
        var player = Minecraft.getInstance().player;
        if (player != null) wizardSkin = com.stardew.craft.client.WizardPlayerSkins.selected(player.getUUID());
    }

    /** One-time profile for a save that predates farmer profiles. */
    public SdvProfileScreen() {
        super(Component.translatable("gui.stardewcraft.player_profile.legacy_title"));
        this.wizardVisit = null;
    }

    private boolean wizard() { return wizardVisit != null; }

    private Font small() { return SdvUi.small(); }

    @Override
    protected void init() {
        Font font = small();
        if (draft.preferredName.isEmpty() && minecraft.player != null) draft.preferredName = minecraft.player.getName().getString();
        labelW = 0;
        for (String key : new String[]{"name", "favorite", "gender"})
            labelW = Math.max(labelW, font.width(FarmSelectionScreen.tr(key)));
        labelW += 6;
        int leftW = wizard() ? PORTRAIT_W + 22 : 0;
        int contentW = leftW + labelW + TEXT_BOX_W;
        // The scroll banner must hold the whole title (SpriteText is never clipped in the original).
        int titleW = Minecraft.getInstance().font.width(com.stardew.craft.client.font.StardewFonts.bannerTitle(title)) + 24;
        contentW = Math.max(contentW, titleW + 16 - SIDE * 2);
        boxW = contentW - leftW - labelW;
        intro = wizard() ? java.util.List.of()
                : font.split(Component.translatable("gui.stardewcraft.player_profile.legacy_intro"), contentW);
        int introH = intro.size() * SdvUi.line(font) + (intro.isEmpty() ? 0 : 6);
        int rowsH = 3 * ROW;
        int leftH = wizard() ? PORTRAIT_H + 34 : 0;
        int bodyH = introH + Math.max(rowsH, leftH);
        bw = contentW + SIDE * 2;
        bh = 16 + SIDE + bodyH + 16 + SIDE - 4;          // dialogue frame starts 16 below y; OK row; bottom border
        bx = (width - bw) / 2;
        by = (height - bh) / 2;
        int top = by + 16 + SIDE;
        portraitX = bx + SIDE + 8;
        portraitY = top + introH;
        rightX = bx + SIDE + leftW;
        rowsY = top + introH;

        clearWidgets();
        nameBox = textBox(rowsY, FarmSelectionScreen.tr("name"), 48, draft.preferredName, v -> draft.preferredName = v);
        favoriteBox = textBox(rowsY + ROW, FarmSelectionScreen.tr("favorite"), 64, draft.favoriteThing, v -> draft.favoriteThing = v);
        int gx = rightX + labelW;
        int gy = rowsY + 2 * ROW - 2;
        addRenderableWidget(new GenderButton(gx, gy, true));
        addRenderableWidget(new GenderButton(gx + 20, gy, false));
        if (wizard()) {
            var player = minecraft.player;
            var preview = new com.stardew.craft.port.PortPlayerSkinWidget(PORTRAIT_W, PORTRAIT_H - 2, minecraft.getEntityModels(),
                    () -> com.stardew.craft.client.WizardPlayerSkins.resolve(wizardSkin,
                            com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.account(minecraft.getSkinManager(), player.getGameProfile())));
            preview.setPosition(portraitX, portraitY + 1);
            addRenderableWidget(preview);
            addRenderableWidget(new Arrow(portraitX - 10, portraitY + PORTRAIT_H + 2, -1));
            addRenderableWidget(new Arrow(portraitX + PORTRAIT_W - 6, portraitY + PORTRAIT_H + 2, 1));
        }
        addRenderableWidget(new OkButton(bx + bw - SIDE - 16, by + bh - SIDE - 16));
        setInitialFocus(nameBox);
    }

    private SdvTextBox textBox(int y, Component label, int max, String value, java.util.function.Consumer<String> changed) {
        var box = new SdvTextBox(SdvTextBox.Style.TEXTURED, rightX + labelW, y - 1, boxW, 14, label);
        box.color(SdvMenuParts.TEXT);
        box.setMaxLength(max);
        box.setValue(value);
        box.setResponder(s -> { changed.accept(s); error = Component.empty(); });
        return addRenderableWidget(box);
    }

    private void cycleSkin(int step) {
        var skins = com.stardew.craft.player.WizardSkinSelection.OPTIONS;
        wizardSkin = skins.get(Math.floorMod(skins.indexOf(wizardSkin) + step, skins.size()));
        SdvUi.play(ModSounds.SMALL_SELECT.get());
    }

    private void submit() {
        if (submitted) return;
        String missing = draft.missingField(true);
        if (!missing.isEmpty()) {
            SdvTextBox box = missing.equals("name") ? nameBox : favoriteBox;
            error = FarmSelectionScreen.tr("required", FarmSelectionScreen.tr(missing.equals("name") ? "name" : "favorite"));
            setFocused(box);
            return;
        }
        submitted = true;
        SdvUi.play(ModSounds.YOBA.get());
        if (wizard()) {
            PacketDistributor.sendToServer(new com.stardew.craft.network.payload.WizardShrineWindow.Apply(wizardVisit,
                    draft.preferredName.trim(), draft.favoriteThing.trim(), draft.male, wizardSkin));
        } else {
            PacketDistributor.sendToServer(new PlayerProfileSubmitPayload(draft.preferredName.trim(), draft.favoriteThing.trim(), draft.male));
        }
        minecraft.setScreen(null);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == InputConstants.KEY_ESCAPE) return true;   // as before: the form is completed with OK
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) { submit(); return true; }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        Font font = small();
        SdvUi.fade(g, width, height, 0.75F);
        SdvUi.dialogueBox(g, bx, by, bw, bh);
        SdvUi.scrollTitle(g, title, bx + bw / 2, by + 10, bw - 16);
        int y = by + 16 + SIDE;
        for (var line : intro) {
            g.drawString(font, line, bx + SIDE, y, SdvMenuParts.TEXT, false);
            y += SdvUi.line(font);
        }
        if (wizard()) {
            SdvMenuParts.blend();
            g.blit(DAYBG, portraitX, portraitY, PORTRAIT_W, PORTRAIT_H, 0, 0, 128, 192, 128, 192);
            Component skin = wizardSkin.isEmpty() ? Component.translatable("stardewcraft.wizard_shrine.account")
                    : Component.literal(Character.toUpperCase(wizardSkin.charAt(0)) + wizardSkin.substring(1));
            Component shown = GuiText.ellipsize(font, skin, PORTRAIT_W + 24);
            g.drawString(font, shown, portraitX + PORTRAIT_W / 2 - font.width(shown) / 2,
                    portraitY + PORTRAIT_H + 22, SdvMenuParts.TEXT, false);
        }
        label(g, FarmSelectionScreen.tr("name"), rowsY);
        label(g, FarmSelectionScreen.tr("favorite"), rowsY + ROW);
        label(g, FarmSelectionScreen.tr("gender"), rowsY + 2 * ROW);
        if (!error.getString().isEmpty()) {
            Component shown = GuiText.ellipsize(font, error, bw - SIDE * 2 - 24);
            g.drawString(font, shown, bx + SIDE, by + bh - SIDE - 12, SdvMenuParts.RED, false);
        }
        super.render(g, mx, my, pt);
    }

    private void label(GuiGraphics g, Component text, int rowY) {
        Font font = small();
        Component shown = GuiText.ellipsize(font, text, labelW - 4);
        g.drawString(font, shown, rightX, rowY + (12 - SdvUi.line(font)) / 2 + 1, SdvMenuParts.TEXT, false);
    }

    /** Cursors (128,192) male / (144,192) female, with standard tile 34 framing the chosen one. */
    private final class GenderButton extends AbstractButton {
        private final boolean male;
        GenderButton(int x, int y, boolean male) {
            super(x, y, 16, 16, Component.translatable("gui.stardewcraft.player_profile.gender." + (male ? "male" : "female")));
            this.male = male;
            setTooltip(net.minecraft.client.gui.components.Tooltip.create(getMessage()));
        }
        @Override public void onPress() {
            if (draft.male == male) return;
            draft.male = male;
            SdvUi.play(ModSounds.SMALL_SELECT.get());
        }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            SdvUi.cursors(g, getX(), getY(), male ? 128 : 144, 192, 16, 16, isHoveredOrFocused() || draft.male == male ? 1F : 0.85F);
            if (draft.male == male) SdvUi.tile(g, getX(), getY(), 34, 1F);
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { }
    }

    /** Standard tiles 44 (left) / 33 (right), as CharacterCustomization's selection arrows. */
    private final class Arrow extends AbstractButton {
        private final int step;
        Arrow(int x, int y, int step) {
            super(x, y, 16, 16, FarmSelectionScreen.tr(step < 0 ? "previous" : "next"));
            this.step = step;
        }
        @Override public void onPress() { cycleSkin(step); }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            int dx = isHoveredOrFocused() ? (step < 0 ? -1 : 1) : 0;
            SdvUi.tile(g, getX() + dx, getY(), step < 0 ? 44 : 33, 1F);
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { }
    }

    private final class OkButton extends AbstractButton {
        OkButton(int x, int y) {
            super(x, y, 16, 16, Component.translatable("gui.stardewcraft.player_profile.confirm"));
            setTooltip(net.minecraft.client.gui.components.Tooltip.create(getMessage()));
        }
        @Override public void onPress() { submit(); }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            // ClickableTextureComponent hover: scale 1 -> 1.1 about the centre.
            g.pose().pushPose();
            if (isHoveredOrFocused()) {
                g.pose().translate(getX() + 8, getY() + 8, 0);
                g.pose().scale(1.1F, 1.1F, 1F);
                g.pose().translate(-getX() - 8, -getY() - 8, 0);
            }
            SdvUi.tile(g, getX(), getY(), SdvUi.TILE_OK, submitted ? 0.5F : 1F);
            g.pose().popPose();
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { }
    }
}
