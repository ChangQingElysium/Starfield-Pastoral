package com.stardew.craft.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/** Compare homes before confirming a move. Filtering is immediate and includes full homes. */
public final class BuildingChoiceScreen extends SdvCarpenterScreen {
    private static final int PAGE = 4;
    private final List<CompoundTag> homes;
    private final Consumer<CompoundTag> choose;
    private final boolean filter;
    private int page, selected = -1;
    private Runnable cancelPurchase;
    private Component confirm = Component.translatable("gui.done");

    public BuildingChoiceScreen(Screen parent, List<CompoundTag> homes, Consumer<CompoundTag> choose) {
        this(parent, homes, null, choose);
    }

    public BuildingChoiceScreen(Screen parent, List<CompoundTag> homes, CompoundTag animal, Consumer<CompoundTag> choose) {
        this(parent, homes, animal != null && !animal.getString("Name").isBlank()
                ? Component.translatable("stardewcraft.animal.query.move_target", animal.getString("Name"))
                : ui("choose_home"), false, choose);
        if (animal != null && !animal.getString("Name").isBlank())
            confirm = Component.translatable("stardewcraft.animal.query.move_confirm");
    }

    public static BuildingChoiceScreen purchase(Screen parent, List<CompoundTag> homes, Component animal,
            Runnable cancel, Consumer<CompoundTag> choose) {
        var title = Component.empty().append(ui("choose_home")).append(" · ").append(animal);
        var screen = new BuildingChoiceScreen(parent, homes, title, false, choose);
        screen.cancelPurchase = cancel;
        if (screen.homes.stream().filter(BuildingChoiceScreen::selectable).count() == 1) screen.selected = 0;
        return screen;
    }

    /** Reopening the picker from naming keeps the chosen home, even on later pages. */
    public BuildingChoiceScreen withSelection(String previous) {
        if (previous.isEmpty()) return this;
        for (int i = 0; i < homes.size(); i++) {
            var home = homes.get(i);
            if (home.hasUUID("Id") && previous.equals(home.getUUID("Id").toString()) && (filter || selectable(home))) {
                selected = i;
                page = i / PAGE;
                break;
            }
        }
        return this;
    }

    @Override public void onClose() {
        if (cancelPurchase != null) cancelPurchase.run();
        super.onClose();
    }

    public static BuildingChoiceScreen filter(Screen parent, List<CompoundTag> homes, Consumer<CompoundTag> choose) {
        return new BuildingChoiceScreen(parent, homes, ui("choose_home"), true, choose);
    }

    private BuildingChoiceScreen(Screen parent, List<CompoundTag> homes, Component title, boolean filter, Consumer<CompoundTag> choose) {
        super(title, parent);
        this.filter = filter;
        this.choose = choose;
        // Keep the order stable while the player compares rows. A filter can include full homes.
        this.homes = homes.stream().sorted(Comparator.comparing((CompoundTag h) -> !filter && !selectable(h))
                .thenComparingDouble(BuildingChoiceScreen::distance)).toList();
    }

    public static net.minecraft.network.chat.MutableComponent homeName(CompoundTag home) {
        if (!home.getString("BuildingName").isBlank()) return Component.literal(home.getString("BuildingName"));
        if (!home.getString("TitleKey").isBlank()) return Component.translatable(home.getString("TitleKey"));
        if (!home.getString("Title").isBlank()) return Component.literal(home.getString("Title"));
        var family = net.minecraft.resources.ResourceLocation.tryParse(home.getString("Family"));
        return family == null ? Component.literal("?")
                : com.stardew.craft.api.v1.building.StardewBuildingFamilies.title(family, home.getInt("Tier"));
    }

    public static net.minecraft.network.chat.MutableComponent homeTitle(CompoundTag home) {
        var name = homeName(home);
        return switch (home.getString("HomeMode")) {
            case "SELF_BUILT" -> name.append(" · ").append(Component.translatable("livestock.stardewcraft.self_built"));
            case "PREFAB" -> name.append(" · ").append(Component.translatable("livestock.stardewcraft.prefab"));
            default -> name;
        };
    }

    private static double distance(CompoundTag home) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player == null || !home.contains("X")
                || !player.level().dimension().location().toString().equals(home.getString("HomeDimension")))
            return Double.POSITIVE_INFINITY;
        return Math.sqrt(player.distanceToSqr(home.getInt("X") + .5, home.getInt("Y"), home.getInt("Z") + .5));
    }

    private static Component location(CompoundTag home) {
        double distance = distance(home);
        if (!Double.isFinite(distance)) return Component.literal(position(home));
        return Component.translatable("livestock.stardewcraft.distance", Math.round(distance))
                .append("  ·  ").append(position(home));
    }

    public static String position(CompoundTag home) {
        return home.contains("X") ? home.getInt("X") + ", " + home.getInt("Y") + ", " + home.getInt("Z") : "";
    }

    public static boolean selectable(CompoundTag home) {
        return (!home.contains("Selectable") || home.getBoolean("Selectable"))
                && home.getInt("Used") < home.getInt("Capacity");
    }

    private void finish(CompoundTag home) {
        minecraft.setScreen(parent);
        choose.accept(home);
    }

    private void step(int delta) {
        int next = com.stardew.craft.port.PortJava.clamp(page + delta, 0, Math.max(0, (homes.size() - 1) / PAGE));
        if (next == page) return;
        page = next;
        selected = -1;
        relayout();
    }

    private Component unavailable(CompoundTag home) {
        if (home.getBoolean("NoFloor")) return Component.translatable("livestock.stardewcraft.no_floor");
        return Component.translatable(home.getInt("Used") >= home.getInt("Capacity")
                ? "stardewcraft.animal.query.move_status.full" : "building.stardewcraft.unavailable_home");
    }

    @Override
    protected void layout() {
        int ox = ox(), oy = oy();
        arrow(false, ox + SdvCarpenterFrame.BACK_X, oy + SdvCarpenterFrame.ROW_Y, page > 0, () -> step(-1)).visible = homes.size() > PAGE;
        arrow(true, ox + SdvCarpenterFrame.FORWARD_X, oy + SdvCarpenterFrame.ROW_Y, (page + 1) * PAGE < homes.size(), () -> step(1)).visible = homes.size() > PAGE;
        rowButton(Component.translatable("gui.cancel"), 0, SdvFarmArt.CANCEL, this::onClose);
        int tx = SdvCarpenterFrame.descTextX(ox), tw = SdvCarpenterFrame.descTextWidth();
        if (filter) textButton(ui("all_homes"), tx, oy + SdvCarpenterFrame.ROW_Y, tw - 22, 16, () -> finish(null));
        else textButton(confirm, tx, oy + SdvCarpenterFrame.ROW_Y, tw - 22, 16,
                () -> finish(homes.get(selected))).active = selected >= 0 && selectable(homes.get(selected));
        for (int i = page * PAGE; i < Math.min(homes.size(), (page + 1) * PAGE); i++) {
            int index = i, ry = oy + 26 + (i % PAGE) * 27;
            var home = homes.get(i);
            boolean enabled = filter || selectable(home);
            var title = homeTitle(home);
            var details = enabled ? location(home) : unavailable(home).copy().append("  " + position(home));
            var button = tile(title.copy().append("  ").append(details), tx - 3, ry, tw + 6, 26, () -> {
                if (filter) finish(home);
                else {
                    selected = index;
                    relayout();
                }
            }, (g, b) -> {
                if (index == selected || b.isHoveredOrFocused()) SdvFarmArt.highlight(g, tx - 3, ry, tw + 6, 26);
                if (index == selected) SdvFarmArt.CHECKBOX_ON.draw(g, tx, ry + 2);
                String count = home.getInt("Used") + "/" + home.getInt("Capacity");
                int right = tx + tw - font.width(count);
                label(g, title, tx + 13, ry + 2, right - tx - 17, enabled ? TEXT : MUTED);
                SdvFarmArt.text(g, Component.literal(count), right, ry + 2, enabled ? TEXT : RED);
                label(g, details, tx + 13, ry + 3 + lineHeight(), tw - 13, enabled ? MUTED : RED);
            });
            button.active = enabled;
            if (!enabled) disabledReason(button, unavailable(home));
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dy) {
        double dx = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        if (dy == 0 || homes.size() <= PAGE) return super.mouseScrolled(mx, my, dy);
        step(dy < 0 ? 1 : -1);
        return true;
    }

    @Override
    protected void paint(GuiGraphics g) {
        int ox = ox(), oy = oy();
        int preview = selected < 0 ? page * PAGE : selected;
        if (selected < 0) {
            for (int i = page * PAGE; i < Math.min(homes.size(), (page + 1) * PAGE); i++)
                if (inside(SdvCarpenterFrame.descTextX(ox) - 3, oy + 26 + (i % PAGE) * 27,
                        SdvCarpenterFrame.descTextWidth() + 6, 26)) preview = i;
        }
        var home = homes.isEmpty() ? new CompoundTag() : homes.get(preview);
        var family = net.minecraft.resources.ResourceLocation.tryParse(home.getString("Family"));
        SdvCarpenterFrame.paintViewer(g, ox, oy, family == null ? null : SdvFarmArt.buildingArtId(family, home.getInt("Tier")));
        SdvCarpenterFrame.paintDescription(g, ox, oy, title);
        if (homes.isEmpty()) paragraph(g, Component.translatable("stardewcraft.animal.query.move_empty"),
                SdvCarpenterFrame.descTextX(ox), oy + 30, SdvCarpenterFrame.descTextWidth(), oy + 136, TEXT);
        SdvCarpenterFrame.paintPage(g, ox, oy, page, (homes.size() + PAGE - 1) / PAGE);
    }
}
