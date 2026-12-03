package com.stardew.craft.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.client.gui.common.StardewGuiContentSize;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.menu.FishPondManagerMenu;
import com.stardew.craft.sound.ModSounds;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * PondQueryMenu: name box over the dialogue box, population line and fish slots (missing fish as
 * 35 % silhouettes), golden cracker, status text, the "Please bring" request under a partition,
 * and the icon column (empty pond, demolish, building management, OK). Before the pond is built
 * the box lists our building requirements instead. Everything is the server's menu snapshot.
 */
@SuppressWarnings("null")
public class FishPondManagerScreen extends AbstractContainerScreen<FishPondManagerMenu> implements StardewGuiContentSize, com.stardew.craft.port.PortContainerScreen {
    private enum Confirm { NONE, CLEAR, DEMOLISH }

    private static final int WIDTH = 128, BOX_TOP = 46, TEXT_W = WIDTH - 24;
    private Confirm confirm = Confirm.NONE;
    private int cooldown, mx, my;
    private boolean opened;
    private final List<Button> actions = new ArrayList<>();
    private List<Object> lastState = List.of();
    private ItemStack hoverItem = ItemStack.EMPTY;
    private Component hoverText;

    public FishPondManagerScreen(FishPondManagerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    private Component tr(String key, Object... args) {
        return Component.translatable("gui.stardew_craft.fish_pond_manager." + key, args);
    }

    private int menuHeight() {
        return Math.max(BOX_TOP + 92, body(null, 0, 0) + 10);
    }

    @Override
    public int minimumCanvasWidth() {
        return WIDTH + 80;
    }

    @Override
    public int minimumCanvasHeight() {
        return menuHeight() + 40;
    }

    @Override
    protected void init() {
        font = SdvFarmArt.font();
        imageWidth = WIDTH;
        imageHeight = menuHeight();
        super.init();
        rebuild();
        if (!opened) {
            opened = true;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.SMALL_SELECT.get(), 1f, .25f));
        }
    }

    private void rebuild() {
        setFocused(null);
        clearWidgets();
        actions.clear();
        imageHeight = menuHeight();
        leftPos = (width - imageWidth) / 2;
        topPos = (height - imageHeight) / 2;
        int column = leftPos + WIDTH + 1, bottom = topPos + imageHeight;
        if (confirm != Confirm.NONE) {
            int[] box = confirmBox();
            int by = box[1] + box[3] + 12;
            actions.add(icon(tr(confirm == Confirm.CLEAR ? "clear" : "demolish"), width / 2 - 17, by, SdvFarmArt.OK, this::submitConfirm));
            setInitialFocus(icon(tr("dialog.back"), width / 2 + 1, by, SdvFarmArt.CANCEL, () -> switchConfirm(Confirm.NONE)));
        } else if (menu.isFormed()) {
            actions.add(icon(tr("clear"), column, bottom - 80, SdvFarmArt.POND_EMPTY, () -> switchConfirm(Confirm.CLEAR)));
            actions.add(icon(tr("demolish"), column, bottom - 63, SdvFarmArt.DEMOLISH, () -> switchConfirm(Confirm.DEMOLISH)));
            actions.add(icon(Component.translatable("building.stardewcraft.manage_building"), column, bottom - 45,
                    SdvFarmArt.BUILD, () -> submit(FishPondManagerMenu.ACTION_BUILD_OR_REFRESH)));
        } else
            actions.add(icon(tr("build"), column, bottom - 45, SdvFarmArt.BUILD, () -> submit(FishPondManagerMenu.ACTION_BUILD_OR_REFRESH)));
        if (confirm == Confirm.NONE) icon(Component.translatable("gui.done"), column, bottom - 26, SdvFarmArt.OK, this::onClose);
        updateActions();
        lastState = snapshot();
    }

    private Button icon(Component tooltip, int x, int y, SdvFarmArt.Sprite sprite, Runnable action) {
        return addRenderableWidget(new Button(x, y, sprite.drawWidth(), sprite.drawHeight(), tooltip, b -> action.run(), s -> s.get()) {
            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float tick) {
                if (active) sprite.draw(g, getX(), getY());
                else sprite.draw(g, getX(), getY(), 0.5F, 0.5F, 0.5F, 0.8F);
                if (isFocused() && !isHovered()) SdvFarmArt.highlight(g, getX() - 2, getY() - 2, getWidth() + 4, getHeight() + 4);
                if (isHoveredOrFocused()) hoverText = getMessage();
            }

            @Override
            public void playDownSound(SoundManager manager) {
                manager.play(SimpleSoundInstance.forUI(ModSounds.SMALL_SELECT.get(), 1f, .25f));
            }
        });
    }

    private Component pondName() {
        ItemStack fish = menu.getFishPreviewStack();
        return !menu.isFormed() ? tr("unformed") : fish.isEmpty() ? tr("no_fish") : fish.getHoverName();
    }

    // ── Body: one pass measures (g == null) or paints ───────────────────────

    private int paragraph(GuiGraphics g, Component text, int x, int y, int w, int color, boolean centre) {
        int lh = SdvFarmArt.lineHeight();
        var font = SdvFarmArt.font();
        for (var line : font.split(text, Math.max(16, w))) {
            if (g != null) {
                int lx = centre ? x + (w - font.width(line)) / 2 : x;
                if (color == SdvFarmArt.TEXT) g.drawString(font, line, lx - 1, y + 1, SdvFarmArt.SHADOW, false);
                g.drawString(font, line, lx, y, color, false);
            }
            y += lh;
        }
        return y;
    }

    private void item(GuiGraphics g, ItemStack stack, int x, int y, float alpha, boolean silhouette) {
        if (g == null || stack.isEmpty()) return;
        if (silhouette) {
            RenderSystem.setShaderColor(0, 0, 0, alpha);
            g.renderItem(stack, x, y);
            RenderSystem.setShaderColor(1, 1, 1, 1);
        } else {
            g.renderItem(stack, x, y);
            if (mx >= x && mx < x + 16 && my >= y && my < y + 16) hoverItem = stack;
        }
    }

    private int body(GuiGraphics g, int x, int y) {
        int tx = x + 12, cy = y + BOX_TOP + 10;
        ItemStack fish = menu.getFishPreviewStack();
        if (menu.isFormed()) {
            if (!fish.isEmpty()) {
                cy = paragraph(g, tr("population", menu.getCurrentPopulation(), menu.getMaxPopulation()), tx, cy, TEXT_W, SdvFarmArt.TEXT, true) + 3;
                int slots = Math.max(0, menu.getMaxPopulation()), perRow = Math.min(5, Math.max(1, slots));
                int start = x + (WIDTH - perRow * 17) / 2;
                for (int i = 0; i < slots; i++)
                    item(g, fish, start + i % 5 * 17, cy + i / 5 * 17, 0.35F, i >= menu.getCurrentPopulation());
                cy += (slots + 4) / 5 * 17 + 4;
            } else cy = paragraph(g, tr("status_no_fish"), tx, cy, TEXT_W, SdvFarmArt.TEXT, true) + 4;
            if (menu.hasGoldenAnimalCracker())
                item(g, new ItemStack(ModItems.GOLDEN_ANIMAL_CRACKER.get()), x + WIDTH - 28, y + BOX_TOP + 6, 1, false);
            if (menu.isOwnerMismatch()) cy = paragraph(g, tr("owner_mismatch"), tx, cy, TEXT_W, SdvFarmArt.RED, true) + 4;
            cy = paragraph(g, menu.getStatusText(), tx, cy, TEXT_W, SdvFarmArt.TEXT, true) + 4;
            if (menu.hasCompletedRequest()) cy = paragraph(g, tr("request_complete"), tx, cy, TEXT_W, SdvFarmArt.GREEN, true) + 4;
            if (menu.hasUnresolvedRequest()) {
                if (g != null) SdvFarmArt.partition(g, x, cy - 4, WIDTH);
                cy += 8;
                if (g != null) SdvFarmArt.REQUEST_ARROW.draw(g, x + 14, cy + 3);
                int bringEnd = paragraph(g, tr("request_bring"), x + 22, cy, TEXT_W - 30, SdvFarmArt.TEXT, false);
                ItemStack needed = menu.getNeededItemPreviewStack();
                int iy = bringEnd + 2;
                item(g, needed.isEmpty() ? new ItemStack(Items.PAPER) : needed, x + 22, iy, 1, false);
                if (g != null && menu.getNeededItemCount() > 1)
                    g.renderItemDecorations(minecraft.font, needed.copyWithCount(menu.getNeededItemCount()), x + 22, iy);
                int nameEnd = paragraph(g, needed.isEmpty() ? tr("status_unknown_item") : needed.getHoverName(), x + 42, iy, TEXT_W - 34, SdvFarmArt.TEXT, false);
                nameEnd = paragraph(g, tr("request_needed", menu.getNeededItemCount()), x + 42, nameEnd, TEXT_W - 34, SdvFarmArt.MUTED, false);
                cy = Math.max(iy + 18, nameEnd) + 2;
            }
        } else {
            if (menu.isOwnerMismatch()) cy = paragraph(g, tr("owner_mismatch"), tx, cy, TEXT_W, SdvFarmArt.RED, false) + 4;
            cy = paragraph(g, tr("requirements"), tx, cy, TEXT_W, SdvFarmArt.TEXT, false) + 4;
            boolean waterMet = menu.getWaterCellCount() >= menu.getRequiredWaterCells()
                    && menu.getCurrentWaterWidth() >= menu.getRequiredWaterWidth()
                    && menu.getCurrentWaterLength() >= menu.getRequiredWaterLength();
            cy = requirement(g, new ItemStack(Items.WATER_BUCKET), tr("need.water", menu.getCurrentWaterWidth(), menu.getCurrentWaterLength(),
                    menu.getRequiredWaterWidth(), menu.getRequiredWaterLength()), menu.getWaterCellCount(), menu.getRequiredWaterCells(), waterMet, tx, cy);
            cy = requirement(g, new ItemStack(ModItems.FISH_NET.get()), tr("need.net"), menu.getNetCount(), menu.getRequiredNetCount(),
                    menu.getNetCount() >= menu.getRequiredNetCount(), tx, cy);
            cy = requirement(g, new ItemStack(ModItems.FISH_POND_BUCKET.get()), tr("need.bucket"), menu.getCurrentBucketCount(),
                    menu.getRequiredBucketCount(), menu.getCurrentBucketCount() == menu.getRequiredBucketCount(), tx, cy);
            cy = paragraph(g, tr(menu.canBuild() ? "ready" : "not_ready"), tx, cy + 2, TEXT_W,
                    menu.canBuild() ? SdvFarmArt.GREEN : SdvFarmArt.RED, false) + 2;
        }
        return cy - y;
    }

    /** Requirement row: item, wrapped label, count and the OptionsCheckbox state. */
    private int requirement(GuiGraphics g, ItemStack icon, Component label, int current, int needed, boolean met, int x, int y) {
        item(g, icon, x, y, 1, false);
        Component count = Component.literal(current + " / " + needed);
        int labelEnd = paragraph(g, label, x + 20, y, TEXT_W - 20, SdvFarmArt.TEXT, false);
        if (g != null) {
            g.drawString(font, count, x + 20, labelEnd, met ? SdvFarmArt.TEXT : SdvFarmArt.RED, false);
            (met ? SdvFarmArt.CHECKBOX_ON : SdvFarmArt.CHECKBOX_OFF).draw(g, x + TEXT_W - 10, labelEnd);
        }
        return Math.max(y + 18, labelEnd + SdvFarmArt.lineHeight()) + 3;
    }

    /** PondQueryMenu confirmation box (Game1.DrawBox around the text), centred. */
    private int[] confirmBox() {
        String stem = "dialog." + (confirm == Confirm.CLEAR ? "clear" : "demolish") + ".";
        int w = 176, textH = 0;
        for (String key : List.of("title", "line1", "line2"))
            textH += SdvFarmArt.font().split(tr(stem + key), w).size() * SdvFarmArt.lineHeight() + 3;
        return new int[] {(width - w) / 2, (height - textH) / 2 - 12, w, textH};
    }

    private void paintConfirm(GuiGraphics g) {
        g.fill(0, 0, width, height, 0xBF000000);
        int[] box = confirmBox();
        SdvFarmArt.box(g, box[0] - 4, box[1] - 4, box[2] + 8, box[3] + 8);
        String stem = "dialog." + (confirm == Confirm.CLEAR ? "clear" : "demolish") + ".";
        int cy = paragraph(g, tr(stem + "title"), box[0], box[1], box[2], SdvFarmArt.TEXT, true) + 3;
        cy = paragraph(g, tr(stem + "line1"), box[0], cy, box[2], SdvFarmArt.TEXT, true) + 3;
        paragraph(g, tr(stem + "line2"), box[0], cy, box[2], confirm == Confirm.DEMOLISH ? SdvFarmArt.RED : SdvFarmArt.MUTED, true);
    }

    private void switchConfirm(Confirm value) {
        confirm = value;
        rebuild();
    }

    private void updateActions() {
        boolean allowed = cooldown == 0 && (menu.isFormed() ? menu.canManagePond() : menu.canBuild() && !menu.isOwnerMismatch());
        for (Button b : actions) b.active = allowed;
    }

    private void submit(int action) {
        updateActions();
        boolean allowed = action == FishPondManagerMenu.ACTION_BUILD_OR_REFRESH
                ? (menu.isFormed() ? menu.canManagePond() : menu.canBuild() && !menu.isOwnerMismatch())
                : menu.canManagePond();
        if (!allowed || cooldown > 0 || minecraft.gameMode == null) return;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action);
        cooldown = 8;
        updateActions();
    }

    private void submitConfirm() {
        if (confirm == Confirm.NONE || !menu.canManagePond() || cooldown > 0) return;
        submit(confirm == Confirm.CLEAR ? FishPondManagerMenu.ACTION_CLEAR_POND : FishPondManagerMenu.ACTION_DEMOLISH);
        switchConfirm(Confirm.NONE);
    }

    private List<Object> snapshot() {
        return List.of(menu.isFormed(), menu.isOwnerMismatch(), menu.getFishPreviewStack().getItem(), menu.getCurrentPopulation(),
                menu.getMaxPopulation(), menu.getNeededItemPreviewStack().getItem(), menu.getNeededItemCount(), menu.hasCompletedRequest(),
                menu.hasUnresolvedRequest(), menu.hasGoldenAnimalCracker(), menu.canBuild(), menu.getWaterCellCount(), menu.getNetCount(),
                menu.getCurrentBucketCount(), menu.getCurrentWaterWidth(), menu.getCurrentWaterLength(), menu.getRequiredWaterCells(),
                menu.getRequiredWaterWidth(), menu.getRequiredWaterLength(), menu.getRequiredNetCount(), menu.getRequiredBucketCount(),
                menu.getStatusText().getString());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (cooldown > 0) cooldown--;
        if (!snapshot().equals(lastState)) {
            if (!menu.canManagePond()) confirm = Confirm.NONE;
            rebuild();
        }
        updateActions();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float tick) {
        g.fill(0, 0, width, height, 0xBF000000);
        renderBg(g, tick, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float tick, int mouseX, int mouseY) {
        Component name = SdvFarmArt.ellipsize(pondName(), WIDTH + 40);
        int tw = font.width(name), cx = leftPos + WIDTH / 2;
        SdvFarmArt.box(g, cx - tw / 2 - 8, topPos + 28, tw + 16, 12);
        SdvFarmArt.dialogueBox(g, leftPos, topPos + BOX_TOP, WIDTH, imageHeight - BOX_TOP);
        g.drawString(font, name, cx - tw / 2, topPos + 30, 0xFF000000, false);
        if (name != pondName() && mouseX >= cx - tw / 2 && mouseX < cx + tw / 2 && mouseY >= topPos + 28 && mouseY < topPos + 40)
            hoverText = pondName();
        body(g, leftPos, topPos);
        if (confirm != Confirm.NONE) {
            int column = leftPos + WIDTH + 1, bottom = topPos + imageHeight;
            SdvFarmArt.OK.draw(g, column, bottom - 26);
            paintConfirm(g);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int x, int y) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float tick) {
        hoverItem = ItemStack.EMPTY;
        hoverText = null;
        mx = confirm == Confirm.NONE ? mouseX : -10000;
        my = confirm == Confirm.NONE ? mouseY : -10000;
        super.render(g, mouseX, mouseY, tick);
        if (!hoverItem.isEmpty()) g.renderTooltip(minecraft.font, hoverItem, mouseX, mouseY);
        else if (hoverText != null) g.renderTooltip(font, font.split(hoverText, Math.min(200, width - 24)), mouseX, mouseY);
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
