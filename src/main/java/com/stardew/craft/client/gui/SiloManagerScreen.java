package com.stardew.craft.client.gui;

import com.stardew.craft.item.ModItems;
import com.stardew.craft.menu.SiloManagerMenu;
import com.stardew.craft.sound.ModSounds;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The original silo only answers with a hay message box ("Hay: x / y"). Here that message is a
 * question dialogue whose answers are our silo actions (move controller, demolish, build), each
 * destructive answer asking again. All state is the server's menu snapshot.
 */
@SuppressWarnings("null")
public class SiloManagerScreen extends AbstractContainerScreen<SiloManagerMenu> implements com.stardew.craft.port.PortContainerScreen {
    private enum Confirm { NONE, DEMOLISH, RELOCATE }

    private record Answer(Component label, boolean action, Runnable run) {}

    private Confirm confirm = Confirm.NONE;
    private int cooldown;
    private boolean opened;
    private final ItemStack hay = new ItemStack(ModItems.HAY.get());
    private final List<Button> actions = new ArrayList<>();
    private List<Object> lastState = List.of();
    private List<Component> question = List.of();
    private List<Integer> colors = List.of();

    public SiloManagerScreen(SiloManagerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    private Component tr(String key, Object... args) {
        return Component.translatable("gui.stardew_craft.silo_manager." + key, args);
    }

    @Override
    protected void init() {
        super.init();
        font = SdvFarmArt.font();
        rebuild();
        if (!opened) {
            opened = true;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.SMALL_SELECT.get(), 1f, .25f));
        }
    }

    private List<Answer> answers() {
        var list = new ArrayList<Answer>();
        if (confirm != Confirm.NONE) {
            list.add(new Answer(tr(confirm == Confirm.DEMOLISH ? "demolish" : "relocate"), true, this::submitConfirm));
            list.add(new Answer(tr("dialog.back"), false, () -> switchConfirm(Confirm.NONE)));
        } else if (menu.isFormed()) {
            list.add(new Answer(tr("relocate"), true, () -> switchConfirm(Confirm.RELOCATE)));
            list.add(new Answer(tr("demolish"), true, () -> switchConfirm(Confirm.DEMOLISH)));
            list.add(new Answer(Component.translatable("gui.done"), false, this::onClose));
        } else {
            list.add(new Answer(tr("build"), true, () -> submit(SiloManagerMenu.ACTION_BUILD)));
            list.add(new Answer(Component.translatable("gui.done"), false, this::onClose));
        }
        return list;
    }

    private void buildQuestion() {
        var lines = new ArrayList<Component>();
        var tints = new ArrayList<Integer>();
        if (confirm != Confirm.NONE) {
            String stem = "dialog." + (confirm == Confirm.DEMOLISH ? "demolish" : "relocate") + ".";
            lines.add(tr(stem + "title"));
            tints.add(null);
            lines.add(tr(stem + "line1"));
            tints.add(null);
            lines.add(tr(stem + "line2"));
            tints.add(confirm == Confirm.DEMOLISH ? SdvFarmArt.RED : SdvFarmArt.MUTED);
        } else if (menu.isFormed()) {
            lines.add(tr("hay", menu.getHayAmount(), menu.getHayCapacity()));
            tints.add(null);
            lines.add(tr("shared_hint"));
            tints.add(SdvFarmArt.MUTED);
            if (!menu.canManage()) {
                lines.add(Component.translatable("message.stardew_craft.manager.relocate_owner_mismatch"));
                tints.add(SdvFarmArt.RED);
            }
        } else {
            lines.add(tr("stage.unformed"));
            tints.add(SdvFarmArt.MUTED);
            lines.add(tr("build_hint"));
            tints.add(null);
            lines.add(tr(menu.canBuild() ? "ready" : "not_ready"));
            tints.add(menu.canBuild() ? SdvFarmArt.GREEN : SdvFarmArt.RED);
        }
        question = lines;
        colors = tints;
    }

    private boolean icon() {
        return confirm == Confirm.NONE && menu.isFormed();
    }

    private void rebuild() {
        clearWidgets();
        actions.clear();
        setFocused(null);
        buildQuestion();
        var answers = answers();
        var labels = answers.stream().map(Answer::label).toList();
        imageWidth = SdvQuestionPanel.WIDTH;
        imageHeight = SdvQuestionPanel.height(question, labels, icon());
        leftPos = (width - imageWidth) / 2;
        topPos = Math.max(4, height - imageHeight - 16);
        for (int i = 0; i < answers.size(); i++) {
            var answer = answers.get(i);
            int ay = SdvQuestionPanel.answerY(question, labels, icon(), topPos, i);
            int aw = imageWidth - SdvQuestionPanel.ANSWER_INDENT * 2;
            var button = addRenderableWidget(new Button(leftPos + SdvQuestionPanel.ANSWER_INDENT, ay, aw,
                    SdvQuestionPanel.answerHeight(answer.label()), answer.label(), b -> answer.run().run(), s -> s.get()) {
                @Override
                protected void renderWidget(GuiGraphics g, int mx, int my, float tick) {
                    SdvQuestionPanel.paintAnswer(g, getMessage(), getX(), getY(), getWidth(), getHeight(), isHoveredOrFocused(), active);
                }

                @Override
                public void playDownSound(SoundManager manager) {
                    manager.play(SimpleSoundInstance.forUI(ModSounds.SMALL_SELECT.get(), 1f, .25f));
                }
            });
            if (answer.action()) actions.add(button);
            if (i == answers.size() - 1 && confirm != Confirm.NONE) setInitialFocus(button);
        }
        updateActions();
        lastState = snapshot();
    }

    private List<Object> snapshot() {
        return List.of(menu.isFormed(), menu.canBuild(), menu.canManage(), menu.getHayAmount(), menu.getHayCapacity());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (cooldown > 0) cooldown--;
        if (!snapshot().equals(lastState)) {
            if (!menu.isFormed() || !menu.canManage()) confirm = Confirm.NONE;
            rebuild();
        }
        updateActions();
    }

    private void updateActions() {
        for (Button b : actions) b.active = cooldown == 0 && (menu.isFormed() ? menu.canManage() : menu.canBuild());
    }

    private void switchConfirm(Confirm value) {
        confirm = value;
        rebuild();
    }

    private void submit(int action) {
        if (cooldown > 0 || minecraft.gameMode == null) return;
        if (action == SiloManagerMenu.ACTION_BUILD ? menu.isFormed() || !menu.canBuild() : !menu.isFormed() || !menu.canManage())
            return;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action);
        cooldown = 8;
        updateActions();
    }

    private void submitConfirm() {
        if (confirm == Confirm.NONE || !menu.canManage() || cooldown > 0) return;
        submit(confirm == Confirm.DEMOLISH ? SiloManagerMenu.ACTION_DEMOLISH : SiloManagerMenu.ACTION_RELOCATE);
        switchConfirm(Confirm.NONE);
    }

    /** Question dialogues draw over the world without the blurred menu backdrop; renderBg still runs here. */
    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float tick) {
        renderBg(g, tick, mx, my);
    }

    @Override
    protected void renderBg(GuiGraphics g, float tick, int mx, int my) {
        SdvQuestionPanel.paint(g, question, colors, icon(), leftPos, topPos, imageHeight);
        if (icon()) g.renderItem(hay, leftPos + SdvQuestionPanel.PAD + 8, topPos + SdvQuestionPanel.PAD + 8);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int x, int y) {}

    @Override
    public void render(GuiGraphics g, int mx, int my, float tick) {
        super.render(g, mx, my, tick);
        int ix = leftPos + SdvQuestionPanel.PAD + 8, iy = topPos + SdvQuestionPanel.PAD + 8;
        if (icon() && mx >= ix && mx < ix + 16 && my >= iy && my < iy + 16) g.renderTooltip(minecraft.font, hay, mx, my);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 256 && confirm != Confirm.NONE) {
            switchConfirm(Confirm.NONE);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
