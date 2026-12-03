package com.stardew.craft.client.animal;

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
    private static final int LIST_TOP = 40;
    private final CompoundTag offer;
    private final List<CompoundTag> animals;
    private String selected = "", search = "", homeFilter = "", draftName = "";
    private boolean refocusSearch;
    private int scroll;
    private boolean pending, confirmingSell;

    public LivestockManagementScreen(CompoundTag offer) {
        this(offer, null);
    }

    public LivestockManagementScreen(CompoundTag offer, net.minecraft.client.gui.screens.Screen parent) {
        super(Component.translatable("livestock.stardewcraft.manage"), parent);
        this.offer = offer;
        animals = offer.getList("Animals", 10).stream().map(t -> (CompoundTag) t).toList();
        selected = offer.getString("Selected");
        var a = current();
        if (a != null) draftName = a.getString("Name");
    }

    @Override
    public void onClose() {
        super.onClose();
        if (parent instanceof BuildingLedgerScreen ledger) ledger.returnFromAnimals();
    }

    public void preserveNavigation(LivestockManagementScreen previous) {
        search = previous.search;
        homeFilter = previous.homeFilter;
        scroll = previous.scroll;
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

    private Component homeName(CompoundTag animal) {
        if (animal.contains("HomeIssue")) return Component.translatable(animal.getString("HomeIssue"));
        return offer.getList("Homes", 10).stream().map(t -> (CompoundTag) t)
                .filter(h -> h.getUUID("Id").equals(animal.getUUID("Home"))).findFirst()
                .map(BuildingChoiceScreen::homeName)
                .orElseGet(() -> Component.translatable("livestock.stardewcraft.no_home"));
    }

    private void send(String action, String value, UUID home) {
        var a = current();
        if (a == null || pending) return;
        pending = true;
        relayout();
        PacketDistributor.sendToServer(new LivestockManagePayload(offer.getUUID("Nonce"), a.getUUID("Id"), home, action, value));
    }

    private SdvAnimalQueryPanel.Content content(CompoundTag a) {
        Component status = ui(a.getInt("Fullness") >= 200 ? "fed" : "hungry").copy().append(" · ")
                .append(ui(a.getBoolean("Petted") ? "petted" : "unpetted"));
        return new SdvAnimalQueryPanel.Content(a, a.getInt("Friendship"),
                Component.translatable("stardewcraft.animal.query.age", a.getInt("Age")), status,
                Component.translatable(moodKey(a.getInt("MoodMessage"), a.getBoolean("Baby")), a.getString("Name")),
                homeName(a));
    }

    // ── Layout ──────────────────────────────────────────────────────────────

    @Override
    protected int preferredWidth() {
        return current() == null ? SdvAnimalPageList.WIDTH + 20 : SdvAnimalQueryPanel.WIDTH;
    }

    @Override
    protected int preferredHeight() {
        var a = current();
        return a == null ? LIST_TOP + SdvAnimalPageList.HEIGHT : SdvAnimalQueryPanel.height(content(a));
    }

    @Override
    protected int marginX() {
        return 32;
    }

    @Override
    protected int marginY() {
        return 20;
    }

    private void back() {
        if (!selected.isEmpty()) {
            commitName();
            selected = "";
            confirmingSell = false;
            relayout();
        } else onClose();
    }

    @Override
    protected void layout() {
        var a = current();
        if (a != null) detailLayout(a);
        else listLayout();
    }

    private void detailLayout(CompoundTag a) {
        if (confirmingSell) {
            int ch = SdvAnimalQueryPanel.confirmHeight(ui("sell_warning"));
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
        input.setResponder(value -> draftName = value);
        input.setEditable(!pending);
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
            tile(Component.literal(a.getString("Name")), bx + 8, ry - 2, SdvAnimalPageList.WIDTH - 16,
                    SdvAnimalPageList.ROW_H, () -> {
                        selected = a.getUUID("Id").toString();
                        draftName = a.getString("Name");
                        relayout();
                    }, (g, b) -> SdvAnimalPageList.paintRow(g, this, row(a), bx, ry, b.isHoveredOrFocused()));
        }
        int ax = SdvAnimalPageList.arrowsX(bx);
        scrollArrow(false, ax, SdvAnimalPageList.upY(by), scroll > 0, () -> {
            scroll--;
            relayout();
        });
        scrollArrow(true, ax, SdvAnimalPageList.downY(by), scroll + SdvAnimalPageList.VISIBLE < list.size(), () -> {
            scroll++;
            relayout();
        });
        iconButton(Component.translatable("gui.done"), x + w - 12, y, SdvFarmArt.CLOSE, this::onClose);

        var homes = new LinkedHashMap<String, Component>();
        homes.put("", ui("all_homes"));
        for (var raw : offer.getList("Homes", 10)) {
            var home = (CompoundTag) raw;
            homes.put(home.getUUID("Id").toString(), BuildingChoiceScreen.homeName(home));
        }
        var keys = new ArrayList<>(homes.keySet());
        int fw = Math.min(120, homes.values().stream().mapToInt(this::buttonWidth).max().orElse(60));
        textButton(homes.getOrDefault(homeFilter, ui("all_homes")), x, y + 20, fw, 16, () -> {
            int at = keys.indexOf(homeFilter);
            homeFilter = keys.get((Math.max(0, at) + 1) % keys.size());
            scroll = 0;
            relayout();
        });
        var input = field(ui("search"), search, x + SdvAnimalPageList.WIDTH - 110, y + 22, 110, 64);
        input.setHint(ui("search"));
        input.setResponder(s -> {
            if (s.equals(search)) return;
            search = s;
            refocusSearch = true;
            scroll = 0;
            relayout();
        });
        if (refocusSearch) {
            refocusSearch = false;
            setInitialFocus(input);
        }
    }

    private SdvAnimalPageList.Row row(CompoundTag a) {
        return new SdvAnimalPageList.Row((g, box) -> SdvFarmArt.portrait(g, a, box[0], box[1], box[2], box[3], 1),
                Component.literal(a.getString("Name")), homeName(a), a.getInt("Friendship"),
                a.getBoolean("Petted"), a.getInt("Fullness") >= 200);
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
        if (!value.equals(a.getString("Name")) && FarmRenameScreen.valid(value)) send("rename", value, new UUID(0, 0));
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
            SdvFarmArt.scrollTitle(g, title, x + 8, y, SdvAnimalPageList.WIDTH - 24);
            var list = entries();
            int shown = Math.min(SdvAnimalPageList.VISIBLE, list.size() - scroll);
            SdvAnimalPageList.paintFrame(g, x, y + LIST_TOP, shown);
            SdvAnimalPageList.paintRunner(g, x, y + LIST_TOP, scroll, list.size());
            if (list.isEmpty())
                paragraph(g, ui("no_results"), x + 16, y + LIST_TOP + 20, SdvAnimalPageList.WIDTH - 32,
                        y + LIST_TOP + SdvAnimalPageList.HEIGHT - 12, TEXT);
            return;
        }
        SdvAnimalQueryPanel.paint(g, content(a), x, y, h);
        if (confirmingSell) {
            int column = SdvAnimalQueryPanel.columnX(x), bottom = y + h;
            SdvFarmArt.MOVE_HOME.draw(g, column, SdvAnimalQueryPanel.moveY(bottom));
            SdvFarmArt.SELL.draw(g, column, SdvAnimalQueryPanel.sellY(bottom));
            SdvFarmArt.OK.draw(g, column, SdvAnimalQueryPanel.okY(bottom));
            SdvFarmArt.textBox(g, SdvAnimalQueryPanel.nameFieldX(x), SdvAnimalQueryPanel.nameFieldY(y), 80);
            int ch = SdvAnimalQueryPanel.confirmHeight(ui("sell_warning"));
            SdvAnimalQueryPanel.paintConfirm(g, Component.translatable("stardewcraft.animal.query.confirm_sell"),
                    ui("sell_warning"), a.getInt("SellPrice"), width / 2, (height - ch) / 2, ch, width, height);
        }
    }

    private static String moodKey(int message, boolean baby) {
        return switch (message) {
            case 0 -> baby ? "stardewcraft.animal.query.mood.0_baby" : "stardewcraft.animal.query.mood.0_adult";
            case 1, 3, 4, 5, 6 -> "stardewcraft.animal.query.mood." + message;
            default -> "stardewcraft.animal.query.mood.2";
        };
    }
}
