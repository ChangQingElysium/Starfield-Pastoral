package com.stardew.craft.client.gui.menu;

import com.stardew.craft.client.gui.FarmPermissionClientCache;
import com.stardew.craft.client.gui.common.sdv.SdvOption;
import com.stardew.craft.client.gui.common.sdv.SdvOptionsDropDown;
import com.stardew.craft.client.gui.common.sdv.SdvOptionsList;
import com.stardew.craft.network.payload.FarmPermissionUpdatePayload;
import com.stardew.craft.network.payload.FarmPermSyncPayload.PlayerPermEntry;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Farm permissions as original OptionsPage rows inside the game-menu frame: the default level and every online
 * player get an OptionsDropDown. Payloads, the optimistic cache update and the per-player "use default" choice are
 * unchanged; a roster change rebuilds the rows so a departing player can never keep a stale editor.
 */
final class FarmManagementPage {
    private final SdvOptionsList list = new SdvOptionsList().uniformLabels(true);
    private List<String> rosterKey = null;
    private Component hoveredTooltip;

    Component hoveredTooltip() { return hoveredTooltip; }

    void reset() {
        list.closeOverlays();
        list.setScrollIndex(0);
    }

    private static Component text(String key) { return Component.translatable("gui.stardewcraft.farm_mgmt." + key); }

    private static Component permission(int level) {
        return level < 0 ? Component.translatable("stardewcraft.menu_pages.use_default")
                : Component.translatable("gui.stardewcraft.farm_entry." + switch (level) {
                    case 0 -> "perm_none";
                    case 1 -> "perm_visit";
                    default -> "perm_full";
                });
    }

    private void rebuild(List<PlayerPermEntry> players) {
        int keep = list.scrollIndex();
        list.clear();
        list.add(SdvOption.header(text("title")));
        list.add(new SdvOptionsDropDown(text("default_perm"),
                List.of(permission(0), permission(1), permission(2)),
                () -> Math.max(0, Math.min(2, FarmPermissionClientCache.getDefaultPerm())),
                level -> {
                    if (level != FarmPermissionClientCache.getDefaultPerm()) {
                        PacketDistributor.sendToServer(new FarmPermissionUpdatePayload(2, new UUID(0, 0), level));
                        FarmPermissionClientCache.update(level, FarmPermissionClientCache.getPlayers());
                    }
                }).tooltip(text("default_perm.desc")));
        list.add(SdvOption.text(text("online_players")));
        if (players.isEmpty()) list.add(SdvOption.text(text("no_players")));
        for (PlayerPermEntry entry : players) {
            UUID id = entry.uuid();
            // Choice 0 is "use default" (-1), then none / visit / full.
            list.add(new SdvOptionsDropDown(Component.literal(entry.name()),
                    List.of(permission(-1), permission(0), permission(1), permission(2)),
                    () -> current(id) + 1,
                    choice -> assign(id, choice - 1)) {
                @Override
                public Component tooltipAt(int lx, int ly) {
                    int level = current(id);
                    Component effective = permission(level < 0 ? FarmPermissionClientCache.getDefaultPerm() : level);
                    if (level < 0) effective = effective.copy().append(" · ").append(FarmManagementPage.text("using_default"));
                    return Component.literal(entry.name()).append("\n").append(effective);
                }
            });
        }
        list.setScrollIndex(keep);
    }

    private static int current(UUID id) {
        for (PlayerPermEntry p : FarmPermissionClientCache.getPlayers()) if (p.uuid().equals(id)) return p.permission();
        return -1;
    }

    private static void assign(UUID id, int level) {
        var players = FarmPermissionClientCache.getPlayers();
        for (int j = 0; j < players.size(); j++) {
            var p = players.get(j);
            if (p.uuid().equals(id) && p.permission() != level) {
                PacketDistributor.sendToServer(new FarmPermissionUpdatePayload(level < 0 ? 1 : 0, p.uuid(), level));
                var changed = new ArrayList<>(players);
                changed.set(j, new PlayerPermEntry(p.uuid(), p.name(), level));
                FarmPermissionClientCache.update(FarmPermissionClientCache.getDefaultPerm(), changed);
                return;
            }
        }
    }

    /** x/y/width/height are the game-menu frame, as OptionsPage uses its GameMenu bounds. */
    void render(GuiGraphics g, Font font, int x, int y, int width, int height, int canvasHeight, int mx, int my) {
        hoveredTooltip = null;
        if (!FarmPermissionClientCache.hasData()) {
            rosterKey = null;
            list.clear();
            list.add(SdvOption.header(text("title")));
            list.add(SdvOption.text(text("loading")));
            list.layout(x, y, width, height, canvasHeight);
            list.render(g, mx, my);
            return;
        }
        var players = FarmPermissionClientCache.getPlayers();
        List<String> key = new ArrayList<>();
        for (PlayerPermEntry p : players) key.add(p.uuid() + "/" + p.name());
        if (!key.equals(rosterKey)) {
            rosterKey = key;
            rebuild(players);
        }
        list.layout(x, y, width, height, canvasHeight);
        hoveredTooltip = list.render(g, mx, my);
    }

    boolean click(int mx, int my) { return FarmPermissionClientCache.hasData() && list.mouseClicked(mx, my); }
    boolean drag(double mx, double my) { return list.mouseDragged(mx, my); }
    boolean release(double mx, double my) { return list.mouseReleased(mx, my); }
    boolean scroll(double mx, double my, double dy) { return list.mouseScrolled(mx, my, dy); }
    boolean key(int keyCode, int scanCode, int modifiers) { return list.keyPressed(keyCode, scanCode, modifiers); }
}
