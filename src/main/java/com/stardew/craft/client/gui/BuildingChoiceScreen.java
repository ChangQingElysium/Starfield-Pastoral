package com.stardew.craft.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

/**
 * Home picker. The original selects a building on the farm map; here every registered home is
 * shown one at a time on the CarpenterMenu frame (integer-scale building art, name scroll,
 * occupancy) and cycled with the back / forward arrows. Selection rules are unchanged.
 */
public final class BuildingChoiceScreen extends SdvCarpenterScreen {
    private final List<CompoundTag> homes;
    private final Consumer<CompoundTag> choose;
    private final CompoundTag animal;
    private int selected;

    public BuildingChoiceScreen(Screen parent, List<CompoundTag> homes, Consumer<CompoundTag> choose) {
        this(parent, homes, null, choose);
    }

    public BuildingChoiceScreen(Screen parent, List<CompoundTag> homes, CompoundTag animal, Consumer<CompoundTag> choose) {
        super(ui("choose_home"), parent);
        this.homes = List.copyOf(homes);
        this.animal = animal;
        this.choose = choose;
        // PurchaseAnimalsMenu.GetSuggestedBuilding: start on a home with room.
        for (int i = 0; i < this.homes.size(); i++)
            if (selectable(this.homes.get(i))) {
                selected = i;
                break;
            }
    }

    public static net.minecraft.network.chat.MutableComponent homeName(CompoundTag home) {
        if (!home.getString("BuildingName").isBlank()) return Component.literal(home.getString("BuildingName"));
        if (!home.getString("TitleKey").isBlank()) return Component.translatable(home.getString("TitleKey"));
        if (!home.getString("Title").isBlank()) return Component.literal(home.getString("Title"));
        var family = net.minecraft.resources.ResourceLocation.tryParse(home.getString("Family"));
        return family == null ? Component.literal("?")
                : com.stardew.craft.api.v1.building.StardewBuildingFamilies.title(family, home.getInt("Tier"));
    }

    private static boolean selectable(CompoundTag home) {
        return (!home.contains("Selectable") || home.getBoolean("Selectable"))
                && home.getInt("Used") < home.getInt("Capacity");
    }

    private void step(int delta) {
        selected = Math.floorMod(selected + delta, homes.size());
        relayout();
    }

    @Override
    protected void layout() {
        selected = homes.isEmpty() ? 0 : com.stardew.craft.port.PortJava.clamp(selected, 0, homes.size() - 1);
        int ox = ox(), oy = oy();
        arrow(false, ox + SdvCarpenterFrame.BACK_X, oy + SdvCarpenterFrame.ROW_Y, homes.size() > 1, () -> step(-1));
        arrow(true, ox + SdvCarpenterFrame.FORWARD_X, oy + SdvCarpenterFrame.ROW_Y, homes.size() > 1, () -> step(1));
        rowButton(Component.translatable("gui.cancel"), 0, SdvFarmArt.CANCEL, this::onClose);
        var ok = rowButton(Component.translatable("stardewcraft.animal.query.move_confirm"), 1, SdvFarmArt.OK, () -> {
            if (homes.isEmpty()) return;
            var home = homes.get(selected);
            minecraft.setScreen(parent);
            choose.accept(home);
        });
        ok.active = !homes.isEmpty() && selectable(homes.get(selected));
        if (!ok.active && !homes.isEmpty())
            disabledReason(ok, Component.translatable("stardewcraft.animal.query.move_status.full"));
        if (ok.active) setInitialFocus(ok);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dy) {
        double dx = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        if (homes.size() > 1 && dy != 0) {
            step(dy < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(mx, my, dy);
    }

    @Override
    protected void paint(GuiGraphics g) {
        int ox = ox(), oy = oy(), tx = SdvCarpenterFrame.descTextX(ox), tw = SdvCarpenterFrame.descTextWidth();
        if (homes.isEmpty()) {
            SdvCarpenterFrame.paintViewer(g, ox, oy, null);
            SdvCarpenterFrame.paintDescription(g, ox, oy, title);
            paragraph(g, Component.translatable("stardewcraft.animal.query.move_empty"), tx, oy + 30, tw, oy + 136, TEXT);
            return;
        }
        var home = homes.get(selected);
        String family = home.getString("Family");
        SdvCarpenterFrame.paintViewer(g, ox, oy, family.isEmpty() ? null : family + (home.getInt("Tier") > 1 ? "_upgrade_" + home.getInt("Tier") : ""));
        SdvCarpenterFrame.paintDescription(g, ox, oy, homeName(home));
        int ty = oy + 30;
        label(g, title, tx, ty, tw, MUTED);
        ty += lineHeight() + 4;
        label(g, Component.translatable("livestock.stardewcraft.occupancy", home.getInt("Used"), home.getInt("Capacity")),
                tx, ty, tw, TEXT);
        ty += lineHeight() + 2;
        label(g, Component.translatable(selectable(home) ? "stardewcraft.animal.query.move_status.available"
                : "stardewcraft.animal.query.move_status.full"), tx, ty, tw, selectable(home) ? TEXT : RED);
        ty += lineHeight() + 2;
        if (home.contains("X"))
            label(g, Component.literal(home.getInt("X") + ", " + home.getInt("Y") + ", " + home.getInt("Z")), tx, ty, tw, MUTED);
        if (animal != null) {
            int ax = SdvCarpenterFrame.descRight(ox) - 44, ay = oy + 100;
            SdvFarmArt.itemBox(g, ax, ay, 36, 34, false);
            SdvFarmArt.portrait(g, animal, ax + 2, ay + 3, 32, 28, 1);
        }
        SdvCarpenterFrame.paintPage(g, ox, oy, selected, homes.size());
    }
}
