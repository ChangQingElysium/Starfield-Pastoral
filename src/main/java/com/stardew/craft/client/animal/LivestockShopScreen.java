package com.stardew.craft.client.animal;

import com.stardew.craft.animal.runtime.*;
import com.stardew.craft.client.gui.*;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

/**
 * PurchaseAnimalsMenu: "Livestock:" scroll, dialogue box with three columns of 32×16 shop
 * icons (locked entries as a 40 % black silhouette), scroll arrows, the money box, and the
 * name / price scrolls under the box. Our category, availability and search filters and the
 * management shortcut sit in one row between the box and the scrolls. Clicking an available
 * animal goes on to the home picker and naming, as before.
 */
public class LivestockShopScreen extends SdvFarmMenuScreen {
    private static final int BOX_W = 128, BOX_H = 106, COLS = 3, VISIBLE_ROWS = 3;
    private final CompoundTag offer;
    private List<CompoundTag> catalog;
    private String search = "", category = "";
    private boolean available;
    private boolean refocusSearch;
    private int scrollRow;
    private CompoundTag hovered;

    public LivestockShopScreen(CompoundTag offer) {
        super(Component.translatable("livestock.stardewcraft.shop"), null);
        this.offer = offer;
        catalog = offer.getList("Catalog", Tag.TAG_COMPOUND).stream().map(t -> (CompoundTag) t).toList();
    }

    @Override public void removed() {
        if (offer.getBoolean("PhonePrices")) com.stardew.craft.telephone.GuildPhoneMenu.hangUp();
        super.removed();
    }

    private static Component displayName(CompoundTag row) {
        return LivestockPortrait.name(row);
    }

    private static String reasonKey(CompoundTag row) {
        if (!row.getString("ReasonKey").isEmpty()) return row.getString("ReasonKey");
        return row.getString("Reason").isEmpty() ? "" : "livestock.stardewcraft." + row.getString("Reason");
    }

    /** Original: only a missing requirement hides the animal; a short purse only dims the price. */
    private static boolean locked(CompoundTag row) {
        return !row.getBoolean("Available") && !reasonKey(row).endsWith(".money");
    }

    private List<CompoundTag> entries() {
        return catalog.stream()
                .filter(r -> category.isEmpty() || r.getString("Family").equals(category))
                .filter(r -> !available || r.getBoolean("Available"))
                .filter(r -> search.isBlank() || (locked(r) ? "" : displayName(r).getString())
                        .toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT)))
                .toList();
    }

    private List<String> categories() {
        var list = new ArrayList<String>();
        list.add("");
        catalog.stream().map(r -> r.getString("Family")).distinct().forEach(list::add);
        return list;
    }

    private static Component categoryLabel(String family) {
        return family.isEmpty() ? ui("all_animals") : Component.translatable("stardewcraft.manager.building."
                + new net.minecraft.resources.ResourceLocation(family).getPath());
    }

    private int categoryWidth() {
        int widest = 0;
        for (var family : categories()) widest = Math.max(widest, buttonWidth(categoryLabel(family)));
        return Math.min(112, widest);
    }

    private int stripWidth() {
        int width = categoryWidth() + 6 + Math.min(96, 13 + SdvFarmArt.font().width(ui("available"))) + 6 + 90;
        if (offer.hasUUID("Nonce"))
            width += 6 + Math.min(112, buttonWidth(Component.translatable("livestock.stardewcraft.manage")));
        return width;
    }

    @Override
    protected int preferredWidth() {
        return Math.max(BOX_W + 20, stripWidth());
    }

    @Override
    protected int preferredHeight() {
        return BOX_H + 72;
    }

    @Override
    protected int marginY() {
        return 24;
    }

    private int boxX() {
        return x + (w - BOX_W) / 2;
    }

    @Override
    protected void layout() {
        var list = entries();
        int rows = (list.size() + COLS - 1) / COLS;
        scrollRow = com.stardew.craft.port.PortJava.clamp(scrollRow, 0, Math.max(0, rows - VISIBLE_ROWS));
        int bx = boxX();
        boolean pending = offer.getBoolean("ClientPending");
        for (int i = scrollRow * COLS; i < Math.min(list.size(), (scrollRow + VISIBLE_ROWS) * COLS); i++) {
            var row = list.get(i);
            int j = i - scrollRow * COLS, px = bx + 10 + j % COLS * 32, py = y + 29 + j / COLS * 21;
            var tile = tile(locked(row) ? Component.literal("？？？") : displayName(row), px, py, 32, 16, () -> choose(row),
                    (g, b) -> {
                        SdvFarmArt.shopIcon(g, row, b.getX(), b.getY(), 32, 16, locked(row));
                        if (b.isHoveredOrFocused()) hovered = row;
                    });
            tile.active = !offer.getBoolean("PhonePrices") && !pending && row.getBoolean("Available");
        }
        int arrowX = bx + BOX_W - 17;
        scrollArrow(false, arrowX, y + 28, scrollRow > 0, () -> {
            scrollRow--;
            relayout();
        }).visible = rows > VISIBLE_ROWS;
        scrollArrow(true, arrowX, y + 84, scrollRow + VISIBLE_ROWS < rows, () -> {
            scrollRow++;
            relayout();
        }).visible = rows > VISIBLE_ROWS;
        iconButton(Component.translatable("gui.cancel"), bx + BOX_W + 1, y + BOX_H - 26, SdvFarmArt.CANCEL, this::onClose);

        int sx = x + (w - stripWidth()) / 2, sy = y + BOX_H + 6, cw = categoryWidth();
        var categories = categories();
        textButton(categoryLabel(category), sx, sy, cw, 16, () -> {
            category = categories.get((categories.indexOf(category) + 1) % categories.size());
            scrollRow = 0;
            relayout();
        });
        sx += cw + 6;
        int checkW = Math.min(96, 13 + font.width(ui("available")));
        checkbox(ui("available"), sx, sy + 4, checkW, available, () -> {
            available = !available;
            scrollRow = 0;
            relayout();
        });
        sx += checkW + 6;
        var searchBox = field(ui("search"), search, sx, sy + 2, 90, 64);
        searchBox.setHint(ui("search"));
        searchBox.setResponder(s -> {
            if (s.equals(search)) return;
            search = s;
            refocusSearch = true;
            scrollRow = 0;
            relayout();
        });
        if (refocusSearch) {
            refocusSearch = false;
            setInitialFocus(searchBox);
        }
        sx += 96;
        if (offer.hasUUID("Nonce"))
            textButton(Component.translatable("livestock.stardewcraft.manage"), sx, sy,
                    Math.min(112, buttonWidth(Component.translatable("livestock.stardewcraft.manage"))), 16,
                    () -> PacketDistributor.sendToServer(new LivestockManagePayload(offer.getUUID("Nonce"),
                            new UUID(0, 0), new UUID(0, 0), "open", ""))).active = !pending;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dy) {
        double dx = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        int rows = (entries().size() + COLS - 1) / COLS;
        if (rows > VISIBLE_ROWS && dy != 0) {
            scrollRow = com.stardew.craft.port.PortJava.clamp(scrollRow + (dy < 0 ? 1 : -1), 0, rows - VISIBLE_ROWS);
            relayout();
            return true;
        }
        return super.mouseScrolled(mx, my, dy);
    }

    protected void choose(CompoundTag row) {
        if (!offer.hasUUID("Nonce") || offer.getBoolean("ClientPending")) return;
        offer.putBoolean("ClientPending", true);
        PacketDistributor.sendToServer(new LivestockSelectionPayload(offer.getUUID("Nonce"), row.getString("Species")));
        relayout();
    }

    void cancelSelection() {
        PacketDistributor.sendToServer(new LivestockSelectionPayload(offer.getUUID("Nonce"), ""));
    }

    private void selected(CompoundTag snapshot) {
        String failure = snapshot.getString("Result");
        if (snapshot.hasUUID("Nonce")) refresh(snapshot);
        relayout();
        if (!failure.isEmpty()) {
            var message = Component.translatable("livestock.stardewcraft." + failure);
            minecraft.setScreen(new com.stardew.craft.client.gui.common.StardewObjectDialogueScreen(List.of(message))
                    .withAfterClose(() -> minecraft.setScreen(snapshot.hasUUID("Nonce") ? this : null)));
            return;
        }
        var type = snapshot.getCompound("Selected");
        minecraft.setScreen(BuildingChoiceScreen.purchase(this, homes(type), LivestockPortrait.name(type),
                this::cancelSelection, home -> minecraft.setScreen(new LivestockPurchaseScreen(this, offer, type, home))));
    }

    List<CompoundTag> homes(CompoundTag type) {
        return offer.getList("Homes", 10).stream().map(t -> (CompoundTag) t)
                .filter(r -> com.stardew.craft.animal.runtime.LivestockHomes.offered(r, type)).toList();
    }

    public void refresh(CompoundTag snapshot) {
        offer.merge(snapshot);
        catalog = offer.getList("Catalog", 10).stream().map(t -> (CompoundTag) t).toList();
    }

    public void result(CompoundTag snapshot) {
        if (!offer.hasUUID("Nonce") || !snapshot.hasUUID("RequestNonce")
                || !offer.getUUID("Nonce").equals(snapshot.getUUID("RequestNonce"))) return;
        offer.putBoolean("ClientPending", false);
        if ("selection".equals(snapshot.getString("Kind"))) {
            selected(snapshot);
            return;
        }
        if (snapshot.getString("Result").isEmpty()) onClose();
        else {
            refresh(snapshot);
            relayout();
        }
    }

    @Override
    protected void paint(GuiGraphics g) {
        hovered = null;
        int bx = boxX();
        SdvFarmArt.dialogueBox(g, bx, y + 16, BOX_W, BOX_H - 16);
        SdvFarmArt.scrollTitle(g, title, bx + 24, y, BOX_W + 80);
        SdvFarmArt.moneyBox(g, width - 73, 8, offer.getInt("Money"));
        // Our filter row needs a backing on the dimmed world (ShopMenu draws its inventory the same way).
        int sw = stripWidth();
        SdvFarmArt.textureBox(g, x + (w - sw) / 2 - 6, y + BOX_H + 1, sw + 12, 26);
        if (entries().isEmpty())
            paragraph(g, ui("no_results"), bx + 12, y + 32, BOX_W - 30, y + BOX_H - 8, TEXT);
    }

    @Override
    protected void overlay(GuiGraphics g) {
        if (hovered == null) return;
        var row = hovered;
        int bx = boxX(), sy = y + BOX_H + 32;
        if (locked(row)) {
            String key = reasonKey(row);
            setHover(key.isEmpty() ? Component.literal("？？？") : Component.translatable(key));
            return;
        }
        Component name = displayName(row);
        SdvFarmArt.scrollTitle(g, name, bx + 4, sy, width - bx - 8);
        int price = row.getInt("Price");
        boolean afford = offer.getInt("Money") >= price;
        int pw = SdvFarmArt.scrollTitleWidth(Component.literal(price + "g"), 200);
        g.setColor(1, 1, 1, afford ? 1 : 0.5F);
        SdvFarmArt.scrollTitle(g, Component.literal(String.format(Locale.ROOT, "%,dg", price)), bx + 16, sy + 20, pw + 40);
        g.setColor(1, 1, 1, 1);
        Component description = row.getString("Description").isEmpty() ? null : Component.translatable(row.getString("Description"));
        if (!row.getBoolean("Available")) setHover(Component.translatable(reasonKey(row)));
        else if (description != null) setHover(description);
    }
}
