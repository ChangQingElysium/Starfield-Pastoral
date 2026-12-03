package com.stardew.craft.client.gui;

import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.client.building.BuildingPlacementPreview;
import com.stardew.craft.network.payload.BuildingLedgerActionPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Locale;

/**
 * Building ledger on the CarpenterMenu frame: building art in the viewer, name scroll, and the
 * description box listing residents, self-build facilities, pond or silo state. Original icons
 * carry move / demolish / accept / upgrade preview; actions the original has no icon for
 * (rename, range, residents, grazing, refresh) are OptionsButtons in the side column.
 * Ledger sessions, permissions and the demolition confirmation are unchanged.
 */
public final class BuildingLedgerScreen extends SdvCarpenterScreen {
    private final CompoundTag data;
    private final BuildingRecord building;
    private boolean pending;
    private int page;

    private BuildingLedgerScreen(CompoundTag data, Screen parent) {
        super(BuildingRecord.load(data).title(), parent);
        this.data = data;
        building = BuildingRecord.load(data);
    }

    public static void show(CompoundTag data) {
        var mc = Minecraft.getInstance();
        Screen current = mc.screen;
        while (current != null && !(current instanceof BuildingLedgerScreen)) current = SdvFarmMenuScreen.parentOf(current);
        if (current == null) current = mc.screen;
        if (data.hasUUID("ReplySession") && (!(current instanceof BuildingLedgerScreen ledger)
                || !ledger.acceptsReply(data.getUUID("ReplySession")))) return;
        if (data.getBoolean("Close")) {
            if (current instanceof BuildingLedgerScreen) mc.setScreen(null);
            return;
        }
        mc.setScreen(new BuildingLedgerScreen(data, current instanceof BuildingLedgerScreen old ? old.parent : null));
    }

    public boolean acceptsReply(java.util.UUID session) {
        return pending && data.getUUID("Session").equals(session);
    }

    public void returnFromAnimals() {
        pending = false;
        send("refresh");
    }

    private Component tr(String key, Object... args) {
        return Component.translatable("building.stardewcraft." + key, args);
    }

    private void send(String action) {
        send(action, "");
    }

    private void send(String action, String value) {
        if (pending) return;
        pending = true;
        relayout();
        PacketDistributor.sendToServer(new BuildingLedgerActionPayload(data.getUUID("Session"), action, value));
    }

    private boolean pond() {
        return com.stardew.craft.building.runtime.FishPondPrefabs.isPond(building.family());
    }

    private boolean cabin() {
        return com.stardew.craft.building.runtime.UtilityBuildings.isCabin(building.family());
    }

    private boolean stable() {
        return com.stardew.craft.building.runtime.UtilityBuildings.STABLE.equals(building.family());
    }

    private boolean silo() {
        return com.stardew.craft.building.runtime.UtilityBuildings.supported(building.family());
    }

    private boolean greenhouse() {
        return data.getBoolean("GreenhouseOnly");
    }

    private boolean self() {
        return building.mode() == BuildingRecord.Mode.SELF_BUILT;
    }

    private boolean working() {
        return building.phase() == BuildingRecord.Phase.CONSTRUCTING || building.phase() == BuildingRecord.Phase.UPGRADING;
    }

    private boolean residents() {
        return !cabin() && !stable() && !greenhouse() && !working() && !pond() && !silo() && !self();
    }

    private boolean facilities() {
        return !greenhouse() && !working() && !pond() && !silo() && self();
    }

    @Override
    protected boolean column() {
        return !greenhouse();
    }

    private int listTop() {
        return oy() + SdvCarpenterFrame.DESC_Y + 6 + lineHeight() * 2 + 6;
    }

    /** AnimalPage portraits need 28-unit rows; facility items keep the 17-unit ingredient rows. */
    private int row() {
        return residents() ? 28 : 17;
    }

    private int perPage() {
        return Math.max(1, (oy() + SdvCarpenterFrame.DESC_Y + SdvCarpenterFrame.DESC_H - 4 - listTop()) / row());
    }

    private int listSize() {
        return residents() ? data.getList("Animals", 10).size() : facilities() ? data.getList("Facilities", 10).size() : 0;
    }

    private void toggleRange() {
        BuildingPlacementPreview.toggleRange(building.claim().min(), building.claim().maxExclusive());
        onClose();
    }

    @Override
    protected void layout() {
        int ox = ox(), oy = oy();
        rowButton(Component.translatable("gui.back"), 0, SdvFarmArt.CANCEL, this::onClose);
        if (greenhouse()) {
            rowButton(tr("move_building"), 1, SdvFarmArt.MOVE_BUILDING, () -> send("move")).active = !pending && data.getBoolean("CanMove");
            return;
        }
        columnButton(tr("rename"), 0, () -> minecraft.setScreen(new FarmRenameScreen(this, tr("rename"), title.getString(),
                s -> send("rename", s)))).active = !pending;
        if (working()) {
            columnButton(tr("toggle_range"), 1, this::toggleRange);
            if (building.phase() == BuildingRecord.Phase.UPGRADING)
                columnButton(Component.translatable("livestock.stardewcraft.manage"), 2, () -> send("animals")).active = !pending;
            return;
        }
        rowButton(tr("demolish"), 1, SdvFarmArt.DEMOLISH, this::confirmDemolition).active = !pending && data.getBoolean("CanDemolish");
        rowButton(tr("move_building"), 2, SdvFarmArt.MOVE_BUILDING, () -> send("move")).active = !pending && data.getBoolean("CanMove");
        if (stable() || cabin()) {
            columnButton(tr("toggle_range"), 1, this::toggleRange);
            columnButton(Component.translatable("gui.stardew_craft.fish_pond_manager.refresh"), 2, () -> send("refresh")).active = !pending;
            return;
        }
        if (pond()) return;
        if (silo()) {
            if (self()) {
                columnButton(tr("toggle_range"), 1, this::toggleRange);
                if (building.phase() == BuildingRecord.Phase.WAITING)
                    rowButton(tr("accept_build"), 3, SdvFarmArt.BUILD, () -> send("accept")).active = !pending && data.getBoolean("CanAccept");
            }
            columnButton(Component.translatable("gui.stardew_craft.fish_pond_manager.refresh"), self() ? 2 : 1, () -> send("refresh")).active = !pending;
            return;
        }
        int total = listSize(), count = perPage();
        page = com.stardew.craft.port.PortJava.clamp(page, 0, Math.max(0, (total - 1) / count));
        arrow(false, ox + SdvCarpenterFrame.BACK_X, oy + SdvCarpenterFrame.ROW_Y, page > 0, () -> {
            page--;
            relayout();
        }).visible = total > count;
        arrow(true, ox + SdvCarpenterFrame.FORWARD_X, oy + SdvCarpenterFrame.ROW_Y, (page + 1) * count < total, () -> {
            page++;
            relayout();
        }).visible = total > count;
        if (self()) {
            columnButton(tr("toggle_range"), 1, this::toggleRange);
            columnButton(Component.translatable("livestock.stardewcraft.manage"), 2, () -> send("animals")).active = !pending;
            rowButton(tr(building.tier() == 0 ? "accept_build" : "accept_upgrade"), 3, SdvFarmArt.BUILD, () -> send("accept"))
                    .active = !pending && data.getBoolean("CanAccept");
            return;
        }
        if (data.getBoolean("CanUpgrade"))
            iconButton(tr("preview_upgrade"), SdvCarpenterFrame.rowButtonX(ox, 3) + 3, oy + SdvCarpenterFrame.ROW_Y + 1, SdvFarmArt.UPGRADE, () -> {
                if (BuildingPlacementPreview.upgradeVisible(building.id())) {
                    BuildingPlacementPreview.closeRanges();
                    onClose();
                } else send("preview");
            }).active = !pending;
        columnButton(Component.translatable("building.stardewcraft.grazing_button." + (data.getBoolean("Outdoors") ? "open" : "closed")),
                1, () -> send("grazing")).active = !pending;
        columnButton(Component.translatable("livestock.stardewcraft.manage"), 2, () -> send("animals")).active = !pending;
        var animals = data.getList("Animals", 10);
        int tx = SdvCarpenterFrame.descTextX(ox), tw = SdvCarpenterFrame.descTextWidth();
        for (int i = page * count; i < Math.min(animals.size(), (page + 1) * count); i++) {
            var a = animals.getCompound(i);
            int ry = listTop() + (i - page * count) * row();
            tile(Component.literal(a.getString("Name")), tx - 4, ry - 1, tw + 8, row(), () -> send("animals", a.getUUID("Id").toString()),
                    (g, b) -> paintResident(g, a, tx, ry, tw, b.isHoveredOrFocused())).active = !pending;
        }
    }

    private void confirmDemolition() {
        boolean occupied = !data.getList("Animals", 10).isEmpty();
        var details = new java.util.ArrayList<Component>();
        details.add(building.title());
        if (cabin() && data.contains("CabinResidentName")) details.add(tr("cabin_loses_home", data.getString("CabinResidentName")));
        details.add(tr(self() ? "demolish_self_confirm" : "demolish_prefab_confirm"));
        var screen = new SdvConfirmScreen(this, tr("demolish"), details,
                occupied ? tr("demolish_animals") : null, !occupied, () -> send("demolish"))
                .withBuilding(SdvFarmArt.buildingArtId(building.family(), 1));
        if (occupied) screen.withExtra(Component.translatable("livestock.stardewcraft.manage"), () -> send("animals"));
        minecraft.setScreen(screen);
    }

    private void paintResident(GuiGraphics g, CompoundTag a, int tx, int ry, int tw, boolean hovered) {
        if (hovered) SdvFarmArt.highlight(g, tx - 4, ry - 1, tw + 8, 28);
        SdvFarmArt.portrait(g, a, tx - 3, ry - 1, 34, 28, 1);
        label(g, Component.literal(a.getString("Name")), tx + 33, ry + 9, tw - 33 - 44, TEXT);
        g.renderItem(new ItemStack(com.stardew.craft.item.ModItems.HAY.get()), tx + tw - 42, ry + 5);
        (a.getInt("Fullness") >= 200 ? SdvFarmArt.CHECKBOX_ON : SdvFarmArt.CHECKBOX_OFF).draw(g, tx + tw - 26, ry + 9);
        com.stardew.craft.client.gui.common.CommonGuiTextures.drawAnimalPagePetStatus(g, tx + tw - 13, ry + 9, a.getBoolean("Petted") ? 2 : 0, 1, 0.8F);
    }

    @Override
    protected void paint(GuiGraphics g) {
        int ox = ox(), oy = oy(), tx = SdvCarpenterFrame.descTextX(ox), tw = SdvCarpenterFrame.descTextWidth();
        int top = oy + SdvCarpenterFrame.DESC_Y + 6, bottom = oy + SdvCarpenterFrame.DESC_Y + SdvCarpenterFrame.DESC_H - 4;
        if (greenhouse()) {
            SdvCarpenterFrame.paintViewer(g, ox, oy, null);
            g.pose().pushPose();
            g.pose().translate(ox + SdvCarpenterFrame.VIEW_X + 32, oy + 36, 0);
            g.pose().scale(4, 4, 1);
            g.renderItem(new ItemStack(com.stardew.craft.item.ModItems.GREENHOUSE_BLUEPRINT.get()), 0, 0);
            g.pose().popPose();
            SdvCarpenterFrame.paintDescription(g, ox, oy, building.title());
            paragraph(g, tr("greenhouse_move_only"), tx, top, tw, bottom, TEXT);
            return;
        }
        SdvCarpenterFrame.paintViewer(g, ox, oy, SdvFarmArt.buildingArtId(building.family(), building.tier()));
        SdvCarpenterFrame.paintDescription(g, ox, oy, building.title());
        if (working()) {
            SdvFarmArt.CLOCK.draw(g, tx, top + 1);
            label(g, tr("phase." + building.phase().name().toLowerCase(Locale.ROOT)), tx + 12, top + 1, tw - 12, TEXT);
            paragraph(g, tr("days_remaining", data.getInt("Days")), tx, top + lineHeight() + 6, tw, bottom, TEXT);
            return;
        }
        label(g, tr(self() ? "mode_self" : "mode_prefab"), tx, top, tw, MUTED);
        int ty = top + lineHeight() + 4;
        if (cabin()) {
            var name = data.getString("CabinResidentName");
            int end = paragraph(g, name.isEmpty() ? tr("cabin_vacant") : tr("cabin_resident", name), tx, ty, tw, bottom, TEXT);
            if (!data.getBoolean("CanDemolish")) paragraph(g, tr("cabin_demolish_rule"), tx, end + 4, tw, bottom, MUTED);
            return;
        }
        if (stable()) {
            String horse = data.getString("HorseName");
            if (horse.isEmpty()) {
                paragraph(g, tr("stable_naming_hint"), tx, ty, tw, bottom, TEXT);
            } else {
                item(g, new ItemStack(net.minecraft.world.item.Items.SADDLE), tx, ty);
                label(g, Component.literal(horse), tx + 20, ty + 4, tw - 20, TEXT);
                String owner = data.getString("HorseOwner");
                if (!owner.isEmpty()) paragraph(g, Component.translatable("gui.stardewcraft.farm_browser.owner", owner),
                        tx, ty + 22, tw, bottom, MUTED);
            }
            return;
        }
        if (pond()) {
            var fish = ResourceLocation.tryParse(data.getString("PondFish"));
            if (fish != null && BuiltInRegistries.ITEM.containsKey(fish)) {
                var stack = new ItemStack(BuiltInRegistries.ITEM.get(fish));
                item(g, stack, tx, ty);
                label(g, stack.getHoverName(), tx + 20, ty + 4, tw - 20, TEXT);
                ty += 18;
                label(g, Component.translatable("gui.stardew_craft.fish_pond_manager.population", data.getInt("PondPopulation"),
                        data.getInt("PondCapacity")), tx, ty, tw, TEXT);
                ty += lineHeight() + 4;
            } else ty = paragraph(g, Component.translatable("gui.stardew_craft.fish_pond_manager.status_no_fish"), tx, ty, tw, bottom, TEXT) + 4;
            paragraph(g, Component.translatable("stardewcraft.robin.blueprint.fish_pond.desc"), tx, ty, tw, bottom, MUTED);
            return;
        }
        if (silo()) {
            int stored = data.getInt("Hay"), capacity = data.getInt("HayCapacity");
            item(g, new ItemStack(com.stardew.craft.item.ModItems.HAY.get()), tx, ty);
            label(g, Component.translatable("gui.stardew_craft.silo_manager.hay", stored, capacity), tx + 20, ty + 4, tw - 20, TEXT);
            ty = paragraph(g, Component.translatable("gui.stardew_craft.silo_manager.shared_hint"), tx, ty + 20, tw, bottom, MUTED) + 4;
            if (self()) {
                item(g, new ItemStack(net.minecraft.world.level.block.Blocks.BRICKS), tx, ty);
                SdvFarmArt.text(g, Component.literal(data.getInt("Bricks") + " / 39"), tx + 20, ty + 4, data.getInt("Bricks") == 39 ? TEXT : RED);
                paragraph(g, Component.translatable("gui.stardew_craft.silo_manager.build_hint"), tx, ty + 20, tw, bottom, MUTED);
            } else paragraph(g, tr("silo_storage_hint"), tx, ty, tw, bottom, MUTED);
            return;
        }
        int count = perPage(), total = listSize();
        if (self()) {
            label(g, ui("facilities_in_range"), tx, ty, tw, MUTED);
            var list = data.getList("Facilities", 10);
            for (int i = page * count; i < Math.min(list.size(), (page + 1) * count); i++) {
                var row = list.getCompound(i);
                var id = ResourceLocation.tryParse(row.getString("Item"));
                if (id == null) continue;
                var stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
                int ry = listTop() + (i - page * count) * row();
                boolean met = row.getInt("Have") >= row.getInt("Need");
                Component amount = Component.literal(row.getInt("Have") + "/" + row.getInt("Need"));
                item(g, stack, tx - 2, ry - 1);
                label(g, stack.getHoverName(), tx + 18, ry + 3, tw - 18 - font.width(amount) - 14, TEXT);
                SdvFarmArt.text(g, amount, tx + tw - 12 - font.width(amount), ry + 3, met ? TEXT : RED);
                (met ? SdvFarmArt.CHECKBOX_ON : SdvFarmArt.CHECKBOX_OFF).draw(g, tx + tw - 9, ry + 3);
            }
        } else {
            label(g, Component.translatable("livestock.stardewcraft.occupancy", data.getList("Animals", 10).size(), data.getInt("Capacity")),
                    tx, ty, tw, TEXT);
            if (data.getList("Animals", 10).isEmpty()) paragraph(g, tr("animals_empty"), tx, listTop(), tw, bottom, MUTED);
        }
        if (total > count) SdvCarpenterFrame.paintPage(g, ox, oy, page, (total + count - 1) / count);
    }
}
