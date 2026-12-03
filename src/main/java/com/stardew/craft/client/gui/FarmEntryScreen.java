package com.stardew.craft.client.gui;

import com.stardew.craft.api.v1.farm.StardewFarmLayout;
import com.stardew.craft.api.v1.farm.StardewFarmLayouts;
import com.stardew.craft.client.gui.common.sdv.SdvMenuParts;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.network.payload.FarmEntryRequestPayload;
import com.stardew.craft.network.payload.FarmListSyncPayload;
import com.stardew.craft.network.payload.FarmListSyncPayload.FarmEntry;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Visiting an existing farm, laid out like FarmhandMenu / LoadGameMenu: dialogue box with a SpriteText
 * scroll title, a LooseSprites/textBox search field, one slot per farm (farm-type icon, name, owner and
 * access on the right), the OptionsPage scroll column and OptionsButton back / enter actions.
 * Sorting, search, selection identity and the entrance tag come from {@link FarmBrowserModel}; the server
 * stays authoritative for access. (The join flow keeps {@link FarmBrowserScreen}.)
 */
@SuppressWarnings("null")
public class FarmEntryScreen extends SdvFarmMenuScreen {
    private static final int WIDTH = 400;
    private final FarmBrowserModel model;
    private final String entryTag;
    private EditBox search;
    private boolean submitted, draggingThumb, searchFocused;
    private int cursor;

    public FarmEntryScreen(List<FarmListSyncPayload.FarmEntry> farms, String entryTag) {
        super(Component.translatable("gui.stardewcraft.farm_entry.title"), null);
        this.model = new FarmBrowserModel(farms, false);
        this.entryTag = entryTag;
    }

    private static Component tr(String key, Object... args) {
        return FarmBrowserScreen.tr(key, args);
    }

    private int rows() {
        return lineHeight() > 12 ? 3 : 4;
    }

    private int rowH() {
        return Math.max(26, lineHeight() * 2 + 8);
    }

    private int listY() {
        return y + 14 + 12 + 6;
    }

    private SdvMenuParts.ScrollBar bar() {
        return new SdvMenuParts.ScrollBar(x + w + 4, listY(), listY() + rows() * rowH());
    }

    @Override
    protected int preferredWidth() {
        return WIDTH;
    }

    @Override
    protected int preferredHeight() {
        return 14 + 12 + 6 + rows() * rowH() + 4 + lineHeight() + 6 + 16 + 14;
    }

    @Override
    protected int marginY() {
        return 24;
    }

    private Component state(FarmEntry farm) {
        if (farm.isMember()) return tr("member");
        return Component.translatable("gui.stardewcraft.farm_entry." + switch (farm.permission()) {
            case 2 -> "perm_full";
            case 1 -> "perm_visit";
            default -> "perm_none";
        });
    }

    private Component status() {
        var selected = model.selection();
        return selected == null ? tr("choose") : tr("selected", selected.farmName()).copy().append(" · ").append(state(selected));
    }

    @Override
    protected void layout() {
        int rx = x + 14, rw = w - 28;
        search = field(tr("search"), model.query, rx, y + 14, rw, 96);
        search.setHint(tr("search").copy().withStyle(style -> style.withColor(MUTED)));
        search.setResponder(value -> {
            cursor = search.getCursorPosition();
            model.search(value);
            searchFocused = true;
            relayout();
        });
        if (searchFocused) {
            setFocused(search);
            search.setFocused(true);
            search.setCursorPosition(Math.min(cursor, model.query.length()));
            search.setHighlightPos(search.getCursorPosition());
        }
        var shown = model.entries(rows());
        for (int i = 0; i < shown.size(); i++) {
            FarmEntry farm = shown.get(i);
            tile(Component.literal(farm.farmName()).append("\n").append(tr("owner", farm.ownerName())).append("\n").append(state(farm)),
                    rx, listY() + i * rowH(), rw, rowH() - 2, () -> {
                        model.selected = farm.ownerUUID();
                        searchFocused = false;
                        relayout();
                    }, (g, b) -> paintFarm(g, farm, b.getX(), b.getY(), b.getWidth(), b.getHeight(), b.isHovered()));
        }
        int by = y + h - 30, gap = 6, bw = (rw - gap) / 2;
        textButton(Component.translatable("gui.back"), rx, by, bw, 16, this::onClose);
        var enter = textButton(tr("enter"), rx + bw + gap, by, rw - bw - gap, 16, this::submit);
        enter.active = !submitted && model.canSubmit(false);
        disabledReason(enter, status());
    }

    private void paintFarm(GuiGraphics g, FarmEntry farm, int rx, int ry, int rw, int rh, boolean hovered) {
        boolean selected = farm.ownerUUID().equals(model.selected);
        SdvMenuParts.slot(g, rx, ry, rw, rh, selected || hovered);
        if (selected) SdvFarmArt.highlight(g, rx + 3, ry + 3, rw - 6, rh - 6);
        ResourceLocation id = ResourceLocation.tryParse(farm.farmTypeId());
        ResourceLocation icon = id == null ? FarmType.STANDARD.getIconTexture() : StardewFarmLayouts.find(id)
                .map(StardewFarmLayout::iconTexture).orElse(FarmType.STANDARD.getIconTexture());
        enableBlend();
        g.blit(icon, rx + 6, ry + (rh - 20) / 2, 0, 0, 22, 20, 22, 20);
        Component access = state(farm);
        int aw = Math.min(rw / 3, font.width(access));
        int lh = lineHeight(), ty = ry + (rh - lh * 2) / 2 + 1, tx = rx + 34;
        int color = farm.isMember() ? TEXT : farm.permission() == 2 ? GREEN : farm.permission() == 1 ? TEXT : RED;
        label(g, access, rx + rw - 8 - aw, ty + lh / 2, aw, color);
        label(g, Component.literal(farm.farmName()), tx, ty, rw - 50 - aw, TEXT);
        label(g, tr("owner", farm.ownerName()), tx, ty + lh, rw - 50 - aw, MUTED);
    }

    @Override
    protected void paint(GuiGraphics g) {
        SdvFarmArt.dialogueBox(g, x, y, w, h);
        SdvFarmArt.scrollTitleCentered(g, title, x + w / 2, y - 20, w);
        if (model.filtered().isEmpty())
            centered(g, model.farms.isEmpty() ? tr("empty") : tr("no_matches"), x + w / 2,
                    listY() + rows() * rowH() / 2 - lineHeight() / 2, w - 40, MUTED);
        int max = model.maxScroll(rows());
        if (max > 0) bar().draw(g, model.scrollOffset, max);
        label(g, status(), x + 16, listY() + rows() * rowH() + 4, w - 32, TEXT);
    }

    private void submit() {
        var selected = model.selection();
        if (submitted || !model.canSubmit(false)) {
            SdvUi.play(ModSounds.CANCEL.get());
            return;
        }
        submitted = true;
        PacketDistributor.sendToServer(new FarmEntryRequestPayload(selected.ownerUUID(), entryTag));
        minecraft.setScreen(null);
    }

    private void scrollTo(int offset) {
        int next = Math.max(0, Math.min(model.maxScroll(rows()), offset));
        if (next == model.scrollOffset) return;
        model.scrollOffset = next;
        SdvUi.play(ModSounds.SHWIP.get());
        relayout();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int max = model.maxScroll(rows());
        if (button == 0 && max > 0) {
            var bar = bar();
            if (bar.onUp(mx, my) || bar.onDown(mx, my)) {
                scrollTo(model.scrollOffset + (bar.onUp(mx, my) ? -1 : 1));
                return true;
            }
            if (bar.onRunner(mx, my)) {
                draggingThumb = true;
                scrollTo(bar.indexAt(my, max));
                return true;
            }
        }
        if (button == 0 && !SdvUi.inside(mx, my, x + 14, y + 14, w - 28, 12)) searchFocused = false;
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (draggingThumb) {
            scrollTo(bar().indexAt(my, model.maxScroll(rows())));
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        draggingThumb = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dy) {
        double dx = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        if (dy != 0 && model.maxScroll(rows()) > 0) {
            scrollTo(model.scrollOffset + (dy > 0 ? -1 : 1));
            return true;
        }
        return super.mouseScrolled(mx, my, dy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == 266 || key == 267) {
            scrollTo(model.scrollOffset + (key == 266 ? -rows() : rows()));
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
}
