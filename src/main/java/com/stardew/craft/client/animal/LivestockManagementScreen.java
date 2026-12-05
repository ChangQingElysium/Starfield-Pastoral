package com.stardew.craft.client.animal;

import com.stardew.craft.animal.runtime.LivestockUiData;
import com.stardew.craft.animal.runtime.LivestockManagePayload;
import com.stardew.craft.client.gui.*;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

/**
 * Livestock management: an AnimalPage list (sprite, name + home, hearts, petted / fed) with our
 * home filter and name search, and an AnimalQueryMenu detail page (rename in the name box,
 * move home, reproduction, sell with confirmation). Server nonce handling is unchanged.
 */
public final class LivestockManagementScreen extends SdvFarmMenuScreen {
    private static final int LIST_TOP = 42;
    private static final int SEARCH_X = 176;
    private final CompoundTag offer;
    private final List<CompoundTag> animals;
    private String selected = "", search = "", homeFilter = "", draftName = "";
    private com.stardew.craft.port.PortEditBox searchBox;
    private boolean direct, leaveAfterRename, draggingRunner, renameRejected;
    private String error = "", pendingAction = "";
    private int scroll;
    private double grabOffset;
    private boolean pending, confirmingSell;

    public LivestockManagementScreen(CompoundTag offer) {
        this(offer, null);
    }

    public LivestockManagementScreen(CompoundTag offer, net.minecraft.client.gui.screens.Screen parent) {
        super(Component.translatable("livestock.stardewcraft.manage"), parent);
        this.offer = offer;
        animals = offer.getList("Animals", 10).stream().map(t -> (CompoundTag) t)
                .sorted(Comparator.comparing(a -> !a.getBoolean("Newborn"))).toList();
        selected = offer.getString("Selected");
        direct = !selected.isEmpty();
        if (parent instanceof BuildingLedgerScreen ledger) {
            homeFilter = ledger.buildingId().toString();
        }
        error = offer.getString("Error");
        var a = current();
        if (a != null) draftName = a.getString("Name");
    }

    @Override
    public void onClose() {
        super.onClose();
        if (parent instanceof BuildingLedgerScreen ledger) ledger.returnFromAnimals();
    }

    public void showInitial() {
        var a = current();
        net.minecraft.client.Minecraft.getInstance().setScreen(a != null && a.getBoolean("Newborn")
                ? new LivestockNamingScreen(a, parent) : this);
    }

    void refreshAfterNaming() {
        pendingAction = "refresh";
        pending = true;
        PacketDistributor.sendToServer(new LivestockManagePayload(offer.getUUID("Nonce"),
                new UUID(0, 0), new UUID(0, 0), pendingAction, ""));
    }

    public void showReply(LivestockManagementScreen previous) {
        search = previous.search;
        homeFilter = previous.homeFilter;
        scroll = previous.scroll;
        direct = previous.direct;
        renameRejected = previous.pendingAction.equals("rename") && !error.isEmpty();
        // Keep a real edit across a reply, but never turn a teammate's rename into
        // an unsaved local change that Back would silently undo.
        var old = previous.current();
        if (current() != null && old != null && !previous.draftName.equals(old.getString("Name"))
                && (!previous.pendingAction.equals("rename") || !error.isEmpty()))
            draftName = previous.draftName;
        boolean leave = current() == null || previous.leaveAfterRename && error.isEmpty();
        if (leave) selected = "";
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (leave && direct) {
            mc.setScreen(parent);
            if (parent instanceof BuildingLedgerScreen ledger) ledger.returnFromAnimals();
        } else mc.setScreen(this);
    }

    public boolean acceptsReply(UUID nonce) {
        return pending && offer.getUUID("Nonce").equals(nonce);
    }

    private List<CompoundTag> entries() {
        return animals.stream()
                .filter(r -> homeFilter.isEmpty() || r.getUUID("Home").toString().equals(homeFilter))
                .filter(r -> search.isBlank() || r.getString("Name").toLowerCase(Locale.ROOT)
                        .contains(search.toLowerCase(Locale.ROOT)))
                .toList();
    }

    private CompoundTag current() {
        return animals.stream().filter(r -> r.getUUID("Id").toString().equals(selected)).findFirst().orElse(null);
    }

    private Component homeLabel(CompoundTag home) {
        var name = BuildingChoiceScreen.homeTitle(home);
        boolean duplicate = offer.getList("Homes", 10).stream().map(t -> (CompoundTag) t)
                .filter(h -> BuildingChoiceScreen.homeTitle(h).getString().equals(name.getString())).limit(2).count() > 1;
        return duplicate ? name.append(" · " + BuildingChoiceScreen.position(home)) : name;
    }

    private Component homeName(CompoundTag animal) {
        var home = residenceLabel(animal);
        return animal.getBoolean("Outside")
                ? Component.translatable("building.stardewcraft.outside_home", home) : home;
    }

    private Component residenceLabel(CompoundTag animal) {
        if (animal.contains("HomeIssue")) return Component.translatable(animal.getString("HomeIssue"));
        return offer.getList("Homes", 10).stream().map(t -> (CompoundTag) t)
                .filter(h -> h.getUUID("Id").equals(animal.getUUID("Home"))).findFirst()
                .map(this::homeLabel)
                .orElseGet(() -> Component.translatable("livestock.stardewcraft.no_home"));
    }

    private void send(String action, String value, UUID home) {
        var a = current();
        if (a == null || pending) return;
        pendingAction = action;
        pending = true;
        relayout();
        PacketDistributor.sendToServer(new LivestockManagePayload(offer.getUUID("Nonce"), a.getUUID("Id"), home, action, value));
    }

    private SdvAnimalQueryPanel.Content content(CompoundTag a) {
        Component status = SdvAnimalQueryPanel.careStatus(a.getInt("Fullness") >= 200,
                SdvAnimalPageList.petLabel(LivestockUiData.petStatus(a)));
        return new SdvAnimalQueryPanel.Content(a, a.getInt("Friendship"),
                Component.translatable("stardewcraft.animal.query.age", a.getInt("Age")), status,
                Component.translatable(moodKey(a.getInt("MoodMessage"), a.getBoolean("Baby")), a.getString("Name")),
                homeName(a));
    }

    // ── Layout ──────────────────────────────────────────────────────────────

    @Override
    protected int preferredWidth() {
        return current() == null ? SdvAnimalPageList.WIDTH : SdvAnimalQueryPanel.WIDTH;
    }

    @Override
    protected int preferredHeight() {
        var a = current();
        if (a != null) return SdvAnimalQueryPanel.height(content(a));
        // Anchor the search field while typing, even as the result frame shrinks.
        int rows = com.stardew.craft.port.PortJava.clamp(animals.size(), 1, SdvAnimalPageList.VISIBLE);
        return LIST_TOP + 2 * SdvAnimalPageList.TOP + rows * SdvAnimalPageList.ROW_H;
    }

    @Override
    protected int marginX() {
        return 32;
    }

    @Override
    protected int marginY() {
        return current() != null && !error.isEmpty() ? Math.max(44, errorHeight() + 4) : 20;
    }

    private int errorHeight() {
        return wrappedHeight(Component.translatable(error), SdvAnimalQueryPanel.WIDTH + 28) + 12;
    }

    private void back() {
        if (pending) return;
        if (current() == null) {
            onClose();
            return;
        }
        if (renameRejected && !error.isEmpty() && !draftName.strip().equals(current().getString("Name"))) {
            draftName = current().getString("Name");
            error = "";
            relayout();
            return;
        }
        if (!draftName.strip().equals(current().getString("Name"))) {
            leaveAfterRename = true;
            commitName();
            return;
        }
        if (direct) onClose();
        else {
            selected = "";
            error = "";
            relayout();
        }
    }

    @Override
    protected void layout() {
        var a = current();
        if (a != null) detailLayout(a);
        else listLayout();
    }

    private Component saleWarning(CompoundTag animal) {
        return LivestockUiData.residentName(animal).copy().append("\n").append(ui("sell_warning"));
    }

    private void detailLayout(CompoundTag a) {
        if (confirmingSell) {
            int ch = SdvAnimalQueryPanel.confirmHeight(saleWarning(a));
            int by = SdvAnimalQueryPanel.confirmButtonsY((height - ch) / 2, ch);
            var yes = iconButton(ui("sell"), width / 2 - 17, by, SdvFarmArt.OK, () -> {
                confirmingSell = false;
                send("sell", "", new UUID(0, 0));
            });
            yes.active = !pending;
            setInitialFocus(iconButton(ui("keep"), width / 2 + 1, by, SdvFarmArt.CANCEL, () -> {
                confirmingSell = false;
                relayout();
            }));
            return;
        }
        EditBox input = field(Component.translatable("building.stardewcraft.rename"), draftName,
                SdvAnimalQueryPanel.nameFieldX(x), SdvAnimalQueryPanel.nameFieldY(y), 80, 32);
        input.setResponder(value -> {
            draftName = value;
            error = "";
            leaveAfterRename = false;
        });
        input.setEditable(!pending);
        if (renameRejected && !error.isEmpty()) iconButton(Component.translatable("gui.cancel"), x + w - 21,
                SdvAnimalQueryPanel.nameFieldY(y), SdvFarmArt.CANCEL, () -> {
                    draftName = a.getString("Name");
                    error = "";
                    leaveAfterRename = false;
                    relayout();
                });
        int column = SdvAnimalQueryPanel.columnX(x), bottom = y + h;
        iconButton(Component.translatable("stardewcraft.animal.query.hover.move"), column, SdvAnimalQueryPanel.moveY(bottom),
                SdvFarmArt.MOVE_HOME, () -> {
                    var homes = offer.getList("Homes", 10).stream().map(t -> (CompoundTag) t)
                            .filter(r -> com.stardew.craft.animal.runtime.LivestockHomes.offered(r, a)
                                    && !r.getUUID("Id").equals(a.getUUID("Home"))).toList();
                    minecraft.setScreen(new BuildingChoiceScreen(this, homes, a,
                            home -> send("move", "", home.getUUID("Id"))));
                }).active = !pending;
        iconButton(Component.translatable("stardewcraft.animal.query.hover.sell", a.getInt("SellPrice")), column,
                SdvAnimalQueryPanel.sellY(bottom), SdvFarmArt.SELL, () -> {
                    confirmingSell = true;
                    relayout();
                }).active = !pending;
        if (a.getBoolean("CanReproduce"))
            iconButton(Component.translatable("stardewcraft.animal.query.hover.repro").append(": ")
                            .append(Component.translatable(a.getBoolean("Reproduction") ? "options.on" : "options.off")),
                    column + 3, SdvAnimalQueryPanel.reproY(bottom),
                    a.getBoolean("Reproduction") ? SdvFarmArt.REPRO_ON : SdvFarmArt.REPRO_OFF,
                    () -> send(a.getBoolean("Reproduction") ? "disable" : "enable", "", new UUID(0, 0))).active = !pending;
        iconButton(Component.translatable("gui.back"), column, SdvAnimalQueryPanel.okY(bottom), SdvFarmArt.OK, this::back);
    }

    private void listLayout() {
        var list = entries();
        scroll = com.stardew.craft.port.PortJava.clamp(scroll, 0, Math.max(0, list.size() - SdvAnimalPageList.VISIBLE));
        int bx = x, by = y + LIST_TOP;
        for (int i = scroll; i < Math.min(list.size(), scroll + SdvAnimalPageList.VISIBLE); i++) {
            var a = list.get(i);
            int ry = SdvAnimalPageList.rowY(by, i - scroll);
            var row = row(a);
            tile(LivestockUiData.residentName(a), bx + 8, ry, SdvAnimalPageList.WIDTH - 16,
                    SdvAnimalPageList.ROW_H, () -> {
                        if (pending) return;
                        if (a.getBoolean("Newborn")) {
                            minecraft.setScreen(new LivestockNamingScreen(a, this));
                            return;
                        }
                        selected = a.getUUID("Id").toString();
                        draftName = a.getString("Name");
                        relayout();
                    }, (g, b) -> SdvAnimalPageList.paintRow(g, this, row, bx, ry, b.isHoveredOrFocused()));
        }
        if (list.size() > SdvAnimalPageList.VISIBLE) {
            int ax = SdvAnimalPageList.arrowsX(bx);
            scrollArrow(false, ax, SdvAnimalPageList.upY(by), scroll > 0, () -> {
                scroll--;
                relayout();
            });
            scrollArrow(true, ax, SdvAnimalPageList.downY(by), scroll + SdvAnimalPageList.VISIBLE < list.size(), () -> {
                scroll++;
                relayout();
            });
        }
        iconButton(Component.translatable("gui.done"), x + w - 16, y + 3, SdvFarmArt.CLOSE, this::onClose);

        var homes = offer.getList("Homes", 10).stream().map(t -> (CompoundTag) t).toList();
        Component filter = ui("all_homes");
        if (!homeFilter.isEmpty()) {
            filter = homes.stream().filter(home -> home.getUUID("Id").toString().equals(homeFilter))
                    .map(this::homeLabel)
                    .findFirst().orElse(parent == null ? ui("choose_home") : parent.getTitle());
        }
        textButton(filter.copy().append("  (" + list.size() + ")"), x + 4, y + 22, SEARCH_X - 10, 14,
                () -> minecraft.setScreen(BuildingChoiceScreen.filter(this, homes, home -> {
                    homeFilter = home == null ? "" : home.getUUID("Id").toString();
                    scroll = 0;
                    relayout();
                }).withSelection(homeFilter)));
        // Keep the actual editor across row rebuilds so caret, selection and IME input survive.
        if (searchBox == null) {
            searchBox = field(ui("search"), search, x + SEARCH_X, y + 23, w - SEARCH_X - 4, 64);
            searchBox.setTextShadow(false);
            searchBox.setResponder(value -> {
                if (value.equals(search)) return;
                search = value;
                scroll = 0;
                relayout();
                setInitialFocus(searchBox);
            });
        } else {
            searchBox.setPosition(x + SEARCH_X + 5, y + 25);
            addRenderableWidget(searchBox);
        }
        if (!search.isEmpty()) iconButton(Component.translatable("gui.cancel"), x + w + 2, y + 21,
                SdvFarmArt.CANCEL, () -> searchBox.setValue(""));
    }

    private SdvAnimalPageList.Row row(CompoundTag a) {
        Component name = LivestockUiData.residentName(a);
        Component sub = homeName(a);
        if (!homeFilter.isEmpty() && !a.contains("HomeIssue") && !a.getBoolean("Outside")
                && !a.getString("NameKey").isBlank()) {
            sub = Component.translatable(a.getString("NameKey"));
            if (!a.getBoolean("Newborn") && a.getInt("Namesake") != 0)
                name = Component.literal("#" + a.getInt("Namesake") + " " + a.getString("Name"));
        }
        return new SdvAnimalPageList.Row((g, box) -> SdvFarmArt.portrait(g, a, box[0], box[1], box[2], box[3], 1),
                name, sub, a.getInt("Friendship"),
                LivestockUiData.petStatus(a), a.getInt("Fullness") >= 200);
    }

    private void dragRunner(double my) {
        int next = SdvAnimalPageList.runnerIndex(y + LIST_TOP, my - grabOffset, entries().size());
        if (next == scroll) return;
        scroll = next;
        relayout();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int rx = SdvAnimalPageList.arrowsX(x), by = y + LIST_TOP;
        draggingRunner = button == 0 && current() == null && entries().size() > SdvAnimalPageList.VISIBLE
                && mx >= rx && mx < rx + 12 && my >= SdvAnimalPageList.runnerTop(by)
                && my < SdvAnimalPageList.downY(by) - 2;
        if (!draggingRunner) return super.mouseClicked(mx, my, button);
        double offset = my - SdvAnimalPageList.thumbY(by, scroll, entries().size());
        grabOffset = offset >= 0 && offset < 10 ? offset - 5 : 0;
        dragRunner(my);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!draggingRunner || button != 0) return super.mouseDragged(mx, my, button, dx, dy);
        dragRunner(my);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (!draggingRunner || button != 0) return super.mouseReleased(mx, my, button);
        draggingRunner = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dy) {
        double dx = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        if (current() == null && dy != 0) {
            int max = Math.max(0, entries().size() - SdvAnimalPageList.VISIBLE);
            int next = com.stardew.craft.port.PortJava.clamp(scroll + (dy < 0 ? 1 : -1), 0, max);
            if (next != scroll) {
                scroll = next;
                relayout();
            }
            return true;
        }
        return super.mouseScrolled(mx, my, dy);
    }

    private void commitName() {
        var a = current();
        if (a == null || pending) return;
        String value = draftName.strip();
        if (!FarmRenameScreen.valid(value)) {
            draftName = a.getString("Name");
            error = "livestock.stardewcraft.name_required";
            leaveAfterRename = false;
            relayout();
        } else if (!value.equals(a.getString("Name"))) send("rename", value, new UUID(0, 0));
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == 256 && current() != null) {
            if (confirmingSell) {
                confirmingSell = false;
                relayout();
            } else back();
            return true;
        }
        if ((key == 257 || key == 335) && getFocused() instanceof EditBox && current() != null) {
            commitName();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    protected void paint(GuiGraphics g) {
        var a = current();
        if (a == null) {
            SdvAnimalPageList.title(g, title, x + w / 2, y);
            var list = entries();
            int shown = Math.min(SdvAnimalPageList.VISIBLE, list.size() - scroll);
            SdvAnimalPageList.paintFrame(g, x, y + LIST_TOP, shown);
            SdvAnimalPageList.paintRunner(g, x, y + LIST_TOP, scroll, list.size());
            if (list.isEmpty())
                centered(g, ui("no_results"), x + w / 2, y + LIST_TOP + SdvAnimalPageList.TOP
                        + (SdvAnimalPageList.ROW_H - lineHeight()) / 2, w - 32, MUTED);
            return;
        }
        SdvAnimalQueryPanel.paint(g, content(a), x, y, h);
        if (!error.isEmpty() && !confirmingSell) {
            Component message = Component.translatable(error);
            int height = errorHeight();
            SdvFarmArt.textureBox(g, x - 20, y + h, w + 40, height);
            paragraph(g, message, x - 14, y + h + 6, w + 28, y + h + height - 4, RED);
        }
        if (confirmingSell) {
            int column = SdvAnimalQueryPanel.columnX(x), bottom = y + h;
            SdvFarmArt.MOVE_HOME.draw(g, column, SdvAnimalQueryPanel.moveY(bottom));
            SdvFarmArt.SELL.draw(g, column, SdvAnimalQueryPanel.sellY(bottom));
            SdvFarmArt.OK.draw(g, column, SdvAnimalQueryPanel.okY(bottom));
            SdvFarmArt.textBox(g, SdvAnimalQueryPanel.nameFieldX(x), SdvAnimalQueryPanel.nameFieldY(y), 80);
            int ch = SdvAnimalQueryPanel.confirmHeight(saleWarning(a));
            SdvAnimalQueryPanel.paintConfirm(g, Component.translatable("stardewcraft.animal.query.confirm_sell"),
                    saleWarning(a), a.getInt("SellPrice"), width / 2, (height - ch) / 2, ch, width, height);
        }
    }

    @Override
    protected void overlay(GuiGraphics g) {
        if (current() == null && search.isEmpty() && !searchBox.isFocused())
            g.drawString(font, SdvFarmArt.ellipsize(ui("search"), searchBox.getWidth()),
                    searchBox.getX(), searchBox.getY() - 1, MUTED, false);
    }

    private static String moodKey(int message, boolean baby) {
        return switch (message) {
            case 0 -> baby ? "stardewcraft.animal.query.mood.0_baby" : "stardewcraft.animal.query.mood.0_adult";
            case 1, 3, 4, 5, 6 -> "stardewcraft.animal.query.mood." + message;
            default -> "stardewcraft.animal.query.mood.2";
        };
    }
}
