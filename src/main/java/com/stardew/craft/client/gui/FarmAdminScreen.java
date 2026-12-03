package com.stardew.craft.client.gui;

import com.stardew.craft.client.gui.common.sdv.SdvMenuParts;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.network.payload.FarmAdminPayload;
import com.stardew.craft.network.payload.FarmAdminSyncPayload;
import com.stardew.craft.network.payload.FarmAdminSyncPayload.FarmEntry;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.UUID;

/**
 * Operator farm list (opened by /stardew admin or {@link FarmAdminSyncPayload}) in the LoadGameMenu /
 * CoopMenu style: dialogue box with a SpriteText scroll title, one slot per farm, the OptionsPage scroll
 * column, OptionsButton actions for the selected farm and a LooseSprites/textBox for rename / transfer.
 * Deleting asks through {@link SdvConfirmScreen}. Payload action ids are unchanged
 * (0 refresh, 1 delete, 2 rename, 3 teleport, 4 transfer).
 */
@SuppressWarnings("null")
public class FarmAdminScreen extends SdvFarmMenuScreen {
    private static final int WIDTH = 400;

    private enum Action { NONE, RENAME, TRANSFER }

    private List<FarmEntry> farms;
    private int scroll;
    private UUID selected;
    private Action action = Action.NONE;
    private FarmEntry target;
    private EditBox input;
    private String draft = "";
    private boolean draggingThumb;

    public FarmAdminScreen(List<FarmEntry> farms) {
        super(Component.translatable("stardewcraft.farm.admin.title"), null);
        this.farms = farms;
    }

    public static void openFromPayload(FarmAdminSyncPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        FarmAdminScreen existing = mc.screen instanceof FarmAdminScreen admin ? admin
                : SdvFarmMenuScreen.parentOf(mc.screen) instanceof FarmAdminScreen admin ? admin : null;
        if (existing == null) {
            mc.setScreen(new FarmAdminScreen(payload.entries()));
            return;
        }
        existing.farms = payload.entries();
        existing.clearAction();
        if (existing.selection() == null) existing.selected = null;
        if (mc.screen == existing) existing.relayout();
    }

    private FarmEntry selection() {
        for (FarmEntry farm : farms) if (farm.ownerUUID().equals(selected)) return farm;
        return null;
    }

    private void clearAction() {
        action = Action.NONE;
        target = null;
        input = null;
        draft = "";
    }

    private int rows() {
        return lineHeight() > 12 ? 3 : 4;
    }

    private int rowH() {
        return lineHeight() * 2 + 10;
    }

    private int listY() {
        return y + 16 + lineHeight();
    }

    private int maxScroll() {
        return Math.max(0, farms.size() - rows());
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
        return 16 + lineHeight() + rows() * rowH() + 8 + lineHeight() + 4 + 16 + 14;
    }

    @Override
    protected int marginY() {
        return 24;
    }

    @Override
    protected void layout() {
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        int rx = x + 14, rw = w - 28;
        for (int i = 0; i < rows() && scroll + i < farms.size(); i++) {
            FarmEntry farm = farms.get(scroll + i);
            tile(Component.literal(farm.farmName()), rx, listY() + i * rowH(), rw, rowH() - 2, () -> {
                selected = farm.ownerUUID();
                clearAction();
                relayout();
            }, (g, b) -> paintFarm(g, farm, b.getX(), b.getY(), b.getWidth(), b.getHeight(), b.isHovered()));
        }
        int by = y + h - 30;
        FarmEntry farm = selection();
        if (action != Action.NONE && target != null) {
            Component label = Component.translatable(action == Action.RENAME
                    ? "stardewcraft.farm.admin.new_name" : "stardewcraft.farm.admin.target_player");
            input = field(label, draft, rx, by + 2, rw - 44, 48);
            input.setResponder(value -> draft = value);
            setInitialFocus(input);
            iconButton(Component.translatable("stardewcraft.dialog.confirm"), rx + rw - 38, by, SdvFarmArt.OK, this::confirmAction);
            iconButton(Component.translatable("stardewcraft.dialog.cancel"), rx + rw - 18, by, SdvFarmArt.CANCEL, () -> {
                clearAction();
                relayout();
            });
            return;
        }
        int gap = 6, bw = (rw - gap * 3) / 4;
        Component reason = Component.translatable("gui.stardewcraft.farm_browser.choose");
        var teleport = textButton(Component.translatable("stardewcraft.farm.admin.teleport"), rx, by, bw, 16, () -> {
            PacketDistributor.sendToServer(new FarmAdminPayload(3, farm.ownerUUID(), ""));
            minecraft.setScreen(null);
        });
        var rename = textButton(Component.translatable("stardewcraft.farm.admin.rename"), rx + (bw + gap), by, bw, 16,
                () -> start(Action.RENAME, farm));
        var transfer = textButton(Component.translatable("stardewcraft.farm.admin.transfer"), rx + (bw + gap) * 2, by, bw, 16,
                () -> start(Action.TRANSFER, farm));
        var delete = textButton(Component.translatable("stardewcraft.farm.admin.delete"), rx + (bw + gap) * 3, by,
                rw - (bw + gap) * 3, 16, () -> confirmDelete(farm));
        for (var button : List.of(teleport, rename, transfer, delete)) {
            button.active = farm != null;
            disabledReason(button, reason);
        }
    }

    private void start(Action next, FarmEntry farm) {
        action = next;
        target = farm;
        draft = next == Action.RENAME ? farm.farmName() : "";
        relayout();
    }

    private void confirmDelete(FarmEntry farm) {
        Component name = Component.translatable("stardewcraft.farm.admin.delete");
        minecraft.setScreen(new SdvConfirmScreen(this, name,
                List.of(Component.translatable("stardewcraft.farm.admin.delete_confirm", farm.ownerName(), farm.farmName())),
                null, true, () -> PacketDistributor.sendToServer(new FarmAdminPayload(1, farm.ownerUUID(), ""))));
    }

    private void confirmAction() {
        if (target == null || input == null) return;
        String value = input.getValue().trim();
        if (value.isEmpty()) {
            SdvUi.play(ModSounds.CANCEL.get());
            return;
        }
        PacketDistributor.sendToServer(new FarmAdminPayload(action == Action.RENAME ? 2 : 4, target.ownerUUID(), value));
        clearAction();
        relayout();
    }

    private void paintFarm(GuiGraphics g, FarmEntry farm, int rx, int ry, int rw, int rh, boolean hovered) {
        boolean chosen = farm.ownerUUID().equals(selected);
        SdvMenuParts.slot(g, rx, ry, rw, rh, chosen || hovered);
        if (chosen) SdvFarmArt.highlight(g, rx + 3, ry + 3, rw - 6, rh - 6);
        int lh = lineHeight(), ty = ry + (rh - lh * 2) / 2 + 1, tx = rx + 22;
        // OptionsCheckbox glyph: checked once the farm has been generated.
        (farm.initialized() ? SdvFarmArt.CHECKBOX_ON : SdvFarmArt.CHECKBOX_OFF).draw(g, rx + 8, ty);
        if (inside(rx + 6, ty - 2, 13, 13))
            setHover(Component.translatable("stardewcraft.farm.admin.column.status"));
        Component type = Component.translatable("gui.stardewcraft.farm_type." + farm.farmType() + ".name");
        int typeW = Math.min(rw / 3, font.width(type));
        label(g, Component.literal(farm.farmName()).append("  ").append(Component.translatable(
                "gui.stardewcraft.farm_browser.owner", farm.ownerName())), tx, ty, rw - 40 - typeW, TEXT);
        label(g, type, rx + rw - 8 - typeW, ty, typeW, MUTED);
        Component members = farm.memberCount() > 1
                ? Component.translatable("stardewcraft.farm.admin.member_count", farm.memberCount(), 4) : Component.empty();
        Component details = Component.translatable("stardewcraft.farm.admin.details", farm.slotIndex(),
                farm.ownerUUID().toString().substring(0, 8), lastOnlineDate(farm.lastOnlineDay()),
                farm.origin().toShortString(), members);
        label(g, details, tx, ty + lh, rw - 30, MUTED);
    }

    /** Absolute day (1-based, 112 days per year) formatted like the inventory page date: "Spring 12, Year 1". */
    private static Component lastOnlineDate(int absoluteDay) {
        if (absoluteDay <= 0) return Component.literal("-");
        int zeroBased = absoluteDay - 1;
        String season = switch ((zeroBased / 28) % 4) {
            case 1 -> "summer";
            case 2 -> "fall";
            case 3 -> "winter";
            default -> "spring";
        };
        // The date key uses %d (String.format), which Component.translatable rejects; format via I18n.
        return Component.literal(net.minecraft.client.resources.language.I18n.get("stardewcraft.game_menu.inventory.date",
                net.minecraft.client.resources.language.I18n.get("stardewcraft.season." + season),
                zeroBased % 28 + 1, zeroBased / 112 + 1));
    }

    @Override
    protected void paint(GuiGraphics g) {
        SdvFarmArt.dialogueBox(g, x, y, w, h);
        SdvFarmArt.scrollTitleCentered(g, title, x + w / 2, y - 20, w);
        Component count = Component.translatable("stardewcraft.farm.admin.count", farms.size());
        label(g, count, x + w - 16 - font.width(count), y + 12, font.width(count) + 1, MUTED);
        if (farms.isEmpty())
            centered(g, Component.translatable("gui.stardewcraft.farm_browser.empty"), x + w / 2,
                    listY() + rows() * rowH() / 2 - lineHeight() / 2, w - 40, MUTED);
        if (maxScroll() > 0) bar().draw(g, scroll, maxScroll());
        int ly = listY() + rows() * rowH() + 4;
        Component status = action != Action.NONE && target != null
                ? Component.translatable(action == Action.RENAME ? "stardewcraft.farm.admin.rename_target"
                        : "stardewcraft.farm.admin.transfer_target", target.ownerName())
                : selection() == null ? Component.translatable("gui.stardewcraft.farm_browser.choose")
                : Component.translatable("gui.stardewcraft.farm_browser.selected", selection().farmName());
        label(g, status, x + 16, ly, w - 32, TEXT);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && maxScroll() > 0) {
            var bar = bar();
            if (bar.onUp(mx, my) || bar.onDown(mx, my)) {
                scrollTo(scroll + (bar.onUp(mx, my) ? -1 : 1));
                return true;
            }
            if (bar.onRunner(mx, my)) {
                draggingThumb = true;
                scrollTo(bar.indexAt(my, maxScroll()));
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (draggingThumb) {
            scrollTo(bar().indexAt(my, maxScroll()));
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
        if (dy != 0 && maxScroll() > 0) {
            scrollTo(scroll + (dy > 0 ? -1 : 1));
            return true;
        }
        return super.mouseScrolled(mx, my, dy);
    }

    private void scrollTo(int value) {
        int next = Math.max(0, Math.min(maxScroll(), value));
        if (next == scroll) return;
        scroll = next;
        SdvUi.play(ModSounds.SHWIP.get());
        relayout();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((keyCode == 257 || keyCode == 335) && action != Action.NONE && input != null && input.isFocused()) {
            confirmAction();
            return true;
        }
        if (keyCode == 256) {
            if (action != Action.NONE) {
                clearAction();
                relayout();
                return true;
            }
            onClose();
            return true;
        }
        // R refreshes the list, as before.
        if (keyCode == 82 && action == Action.NONE) {
            PacketDistributor.sendToServer(new FarmAdminPayload(0, new UUID(0, 0), ""));
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
