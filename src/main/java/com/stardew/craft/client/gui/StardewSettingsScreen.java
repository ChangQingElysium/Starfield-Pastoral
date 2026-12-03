package com.stardew.craft.client.gui;

import com.stardew.craft.Config;
import com.stardew.craft.client.gui.common.StardewGuiContentSize;
import com.stardew.craft.client.gui.common.sdv.SdvOption;
import com.stardew.craft.client.gui.common.sdv.SdvOptionsButton;
import com.stardew.craft.client.gui.common.sdv.SdvOptionsCheckbox;
import com.stardew.craft.client.gui.common.sdv.SdvOptionsList;
import com.stardew.craft.client.gui.common.sdv.SdvOptionsTextEntry;
import com.stardew.craft.client.gui.common.sdv.SdvTextBox;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.client.hud.StardewHudLayoutEditorScreen;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Mod settings laid out as the original OptionsPage inside the GameMenu frame: checkboxes, buttons and an
 * OptionsTextEntry, seven slots with the original arrows and scroll bar, and the upper-right close button.
 * Our behaviour is unchanged: client options save immediately, server options only appear in single player,
 * and the clock speed keeps its typed draft and only applies values in 0.1–100.
 */
public final class StardewSettingsScreen extends Screen implements StardewGuiContentSize, com.stardew.craft.port.PortScreen {
    // GameMenu: (800 + borderWidth * 2) x (700 + borderWidth * 2) as in StardewGameMenuScreen, divided by four.
    private static final int MENU_W = 220, MENU_H = 195;
    private final Screen parent;
    private final SdvOptionsList list = new SdvOptionsList();
    private SdvTextBox clockInput;
    private String clockDraft;
    private int x, y;

    public StardewSettingsScreen(Screen parent) {
        super(Component.translatable("stardewcraft.settings.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int keep = list.scrollIndex();
        list.clear();
        list.add(SdvOption.header(title));
        toggle("config.stardewcraft.client.weapon_special_effects", Config.ENABLE_WEAPON_SPECIAL_EFFECTS::get, Config.ENABLE_WEAPON_SPECIAL_EFFECTS::set, Config.CLIENT_SPEC::save);
        toggle("config.stardewcraft.client.weapon_post_effects", Config.ENABLE_WEAPON_POST_EFFECTS::get, Config.ENABLE_WEAPON_POST_EFFECTS::set, Config.CLIENT_SPEC::save);
        toggle("config.stardewcraft.client.show_monster_hp_bar", Config.SHOW_MONSTER_HP_BAR::get, Config.SHOW_MONSTER_HP_BAR::set, Config.CLIENT_SPEC::save);
        toggle("config.stardewcraft.client.use_legacy_player_bars", Config.USE_LEGACY_PLAYER_BARS::get, Config.USE_LEGACY_PLAYER_BARS::set, Config.CLIENT_SPEC::save);
        toggle("config.stardewcraft.client.enable_stardew_fonts", Config.ENABLE_STARDEW_FONTS::get, Config.ENABLE_STARDEW_FONTS::set, Config.CLIENT_SPEC::save);
        list.add(new SdvOptionsButton(Component.translatable("config.stardewcraft.client.reading_text_scale"),
                () -> minecraft.setScreen(new ReadingTextSettingsScreen(this))));
        list.add(new SdvOptionsButton(Component.translatable("stardewcraft.settings.hud_layout"),
                () -> minecraft.setScreen(new StardewHudLayoutEditorScreen(this))));
        list.add(new SdvOptionsButton(Component.translatable("stardewcraft.settings.key_bindings"),
                () -> minecraft.setScreen(new KeyBindsScreen(this, minecraft.options))));
        clockInput = null;
        if (Config.SERVER_SPEC.isLoaded() && minecraft.getSingleplayerServer() != null) {
            toggle("config.stardewcraft.server.enable_fishing_minigame", Config.ENABLE_FISHING_MINIGAME::get, Config.ENABLE_FISHING_MINIGAME::set, Config.SERVER_SPEC::save);
            toggle("config.stardewcraft.server.enable_update_checks", Config.ENABLE_UPDATE_CHECKS::get, Config.ENABLE_UPDATE_CHECKS::set, Config.SERVER_SPEC::save);
            toggle("config.stardewcraft.server.show_community_announcement", Config.SHOW_COMMUNITY_ANNOUNCEMENT::get, Config.SHOW_COMMUNITY_ANNOUNCEMENT::set, Config.SERVER_SPEC::save);
            if (clockDraft == null) clockDraft = Double.toString(Config.TIME_SPEED_MULTIPLIER.get());
            Component label = Component.translatable("config.stardewcraft.server.time_speed_multiplier");
            clockInput = new SdvTextBox(SdvTextBox.Style.TEXTURED, 0, 0, 80, label);
            clockInput.setMaxLength(12);
            clockInput.setValue(clockDraft);
            clockInput.color(validSpeed(clockDraft) ? SdvUi.TEXT : SdvUi.RED);
            clockInput.setResponder(this::updateClock);
            list.add(new SdvOptionsTextEntry(label, clockInput));
        }
        x = width / 2 - MENU_W / 2;
        y = height / 2 - MENU_H / 2;
        list.layout(x, y, MENU_W, MENU_H, height);
        list.setScrollIndex(keep);
    }

    private void toggle(String key, BooleanSupplier getter, Consumer<Boolean> setter, Runnable save) {
        list.add(new SdvOptionsCheckbox(Component.translatable(key), getter, value -> {
            setter.accept(value);
            save.run();
        }));
    }

    private static boolean validSpeed(String value) {
        try {
            double n = Double.parseDouble(value);
            return Double.isFinite(n) && n >= .1 && n <= 100;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private void updateClock(String value) {
        clockDraft = value;
        boolean valid = validSpeed(value);
        clockInput.color(valid ? SdvUi.TEXT : SdvUi.RED);
        if (valid) {
            Config.TIME_SPEED_MULTIPLIER.set(Double.parseDouble(value));
            Config.SERVER_SPEC.save();
        }
    }

    // upperRightCloseButton: (x + width - 36, y - 8, 48, 48), Cursors (337,494,12,12) at zoom 4.
    private int closeX() { return x + MENU_W - 9; }
    private int closeY() { return y + 14; } // no tabs here: sit on the visible frame top (y + 16)

    @Override public int minimumCanvasWidth() { return 480; }
    @Override public int minimumCanvasHeight() { return 270; }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) { }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        SdvUi.fade(g, width, height, 0.4F);
        SdvUi.dialogueBox(g, x, y, MENU_W, MENU_H);
        Component tooltip = list.render(g, mx, my);
        SdvUi.cursors(g, closeX(), closeY(), 337, 494, 12, 12);
        super.render(g, mx, my, pt);
        if (tooltip != null) setTooltipForNextRenderPass(tooltip);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            if (SdvUi.inside(mx, my, closeX(), closeY(), 12, 12)) {
                SdvUi.play(ModSounds.BIG_DESELECT.get());
                onClose();
                return true;
            }
            if (list.mouseClicked(mx, my)) return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return button == 0 && list.mouseDragged(mx, my) || super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        return button == 0 && list.mouseReleased(mx, my) || super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dy) {
        double dx = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        return list.mouseScrolled(mx, my, dy) || super.mouseScrolled(mx, my, dy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (list.keyPressed(key, scan, modifiers)) return true;
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        return list.charTyped(c, modifiers) || super.charTyped(c, modifiers);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public void removed() { Config.CLIENT_SPEC.save(); super.removed(); }
    @Override public boolean isPauseScreen() { return true; }
}
