package com.stardew.craft.client.building;

import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.client.gui.SdvCarpenterFrame;
import com.stardew.craft.client.gui.SdvCarpenterScreen;
import com.stardew.craft.client.gui.SdvFarmArt;
import com.stardew.craft.network.payload.BuildingWorkRequestPayload;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/**
 * Prefab works list on the CarpenterMenu frame: one building at a time with the back / forward
 * arrows, its state in the description box, and the move (257,284) / upgrade preview (402,328)
 * actions. Request ids and revisions are unchanged.
 */
public final class BuildingWorkScreen extends SdvCarpenterScreen {
    private CompoundTag data;
    private int selected;
    private java.util.UUID pendingRequest;

    public BuildingWorkScreen(CompoundTag data) {
        super(Component.translatable("building.stardewcraft.manage_prefabs"), null);
        this.data = data;
    }

    private void step(int delta) {
        var entries = data.getList("Entries", 10);
        if (entries.size() < 2 || pendingRequest != null) return;
        selected = Math.floorMod(selected + delta, entries.size());
        relayout();
    }

    @Override
    protected void layout() {
        var entries = data.getList("Entries", 10);
        selected = entries.isEmpty() ? 0 : com.stardew.craft.port.PortJava.clamp(selected, 0, entries.size() - 1);
        int ox = ox(), oy = oy();
        boolean idle = pendingRequest == null;
        arrow(false, ox + SdvCarpenterFrame.BACK_X, oy + SdvCarpenterFrame.ROW_Y, idle && entries.size() > 1, () -> step(-1));
        arrow(true, ox + SdvCarpenterFrame.FORWARD_X, oy + SdvCarpenterFrame.ROW_Y, idle && entries.size() > 1, () -> step(1));
        rowButton(Component.translatable("gui.back"), 0, SdvFarmArt.CANCEL, this::onClose);
        if (entries.isEmpty()) return;
        var row = entries.getCompound(selected);
        var record = BuildingRecord.load(row);
        rowButton(Component.translatable("building.stardewcraft.move_building"), 1, SdvFarmArt.MOVE_BUILDING,
                () -> send("move", row)).active = idle && record.phase() == BuildingRecord.Phase.READY;
        var preview = iconButton(Component.translatable("building.stardewcraft.preview_upgrade"),
                SdvCarpenterFrame.rowButtonX(ox, 2) + 3, oy + SdvCarpenterFrame.ROW_Y + 1, SdvFarmArt.UPGRADE,
                () -> send("preview", row));
        preview.active = idle && row.getBoolean("CanUpgrade");
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dy) {
        double dx = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        if (dy != 0) {
            step(dy < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(mx, my, dy);
    }

    private void send(String action, CompoundTag row) {
        if (pendingRequest != null) return;
        pendingRequest = java.util.UUID.randomUUID();
        relayout();
        PacketDistributor.sendToServer(new BuildingWorkRequestPayload(new ResourceLocation(data.getString("Family")),
                data.getLong("Catalog"), row.getUUID("Id"), row.getLong("Revision"), action, pendingRequest));
    }

    public boolean acceptsReply(java.util.UUID request) {
        return request.equals(pendingRequest);
    }

    public void applyReply(CompoundTag reply) {
        pendingRequest = null;
        if (reply.getBoolean("Close")) {
            onClose();
            return;
        }
        var oldRows = data.getList("Entries", 10);
        var selectedId = selected >= 0 && selected < oldRows.size() ? oldRows.getCompound(selected).getUUID("Id") : null;
        data = reply.copy();
        var rows = data.getList("Entries", 10);
        for (int i = 0; i < rows.size(); i++)
            if (rows.getCompound(i).getUUID("Id").equals(selectedId)) {
                selected = i;
                break;
            }
        relayout();
    }

    @Override
    protected void paint(GuiGraphics g) {
        int ox = ox(), oy = oy(), tx = SdvCarpenterFrame.descTextX(ox), tw = SdvCarpenterFrame.descTextWidth();
        var entries = data.getList("Entries", 10);
        if (entries.isEmpty()) {
            SdvCarpenterFrame.paintViewer(g, ox, oy, null);
            SdvCarpenterFrame.paintDescription(g, ox, oy, title);
            paragraph(g, Component.translatable("building.stardewcraft.no_prefabs"), tx, oy + 26, tw, oy + 136, TEXT);
            return;
        }
        var r = BuildingRecord.load(entries.getCompound(selected));
        SdvCarpenterFrame.paintViewer(g, ox, oy, SdvFarmArt.buildingArtId(r.family(), r.tier()));
        SdvCarpenterFrame.paintDescription(g, ox, oy, r.title());
        int ty = oy + SdvCarpenterFrame.DESC_Y + 6;
        label(g, title, tx, ty, tw, MUTED);
        paragraph(g, Component.translatable("building.stardewcraft.ledger_state", r.tier(),
                Component.translatable("building.stardewcraft.phase." + r.phase().name().toLowerCase(java.util.Locale.ROOT))),
                tx, ty + lineHeight() + 4, tw, oy + 136, TEXT);
        SdvCarpenterFrame.paintPage(g, ox, oy, selected, entries.size());
    }
}
