package com.stardew.craft.client.gui;

import com.stardew.craft.client.gui.common.sdv.SdvMenuParts;
import com.stardew.craft.network.payload.DesertFestivalRaceActionPayload;
import com.stardew.craft.network.payload.DesertFestivalRaceSnapshot;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Betting rooms as a LoadGameMenu / FarmhandMenu list: dialogue box, SpriteText scroll title, one
 * slot per room (wheat when hovered, the option highlight on the selected room), the OptionsPage
 * scroll column right of the box and OptionsButton actions under the list.
 */
@SuppressWarnings("null")
public class DesertFestivalRaceRoomListScreen extends SdvFarmMenuScreen implements DesertFestivalRaceSnapshotScreen {
    private static final int WIDTH = 400;
    private DesertFestivalRaceSnapshot snapshot;
    private String selectedRoom = "";
    private boolean enterCreatedRoom, draggingThumb;
    private int scroll;

    public DesertFestivalRaceRoomListScreen(DesertFestivalRaceSnapshot snapshot) {
        super(Component.translatable("stardewcraft.desert_festival.race.room_list"), null);
        this.snapshot = snapshot;
        if (!snapshot.rooms().isEmpty()) selectedRoom = snapshot.rooms().get(0).roomId();
    }

    @Override
    public void updateSnapshot(DesertFestivalRaceSnapshot snapshot) {
        this.snapshot = snapshot;
        if (enterCreatedRoom) {
            for (DesertFestivalRaceSnapshot.RoomEntry room : snapshot.rooms()) {
                if (room.host()) {
                    enterCreatedRoom = false;
                    Minecraft.getInstance().setScreen(new DesertFestivalRaceRoomScreen(snapshot, room.roomId()));
                    return;
                }
            }
        }
        if (selectedRoom.isBlank() && !snapshot.rooms().isEmpty()) selectedRoom = snapshot.rooms().get(0).roomId();
        if (minecraft != null) relayout();
    }

    private Component help() {
        return Component.translatable("stardewcraft.desert_festival.race.room_list_help");
    }

    /** Four LoadGameMenu-style slots, three with the taller Korean / Turkish glyph metrics. */
    private int rows() {
        return lineHeight() > 12 ? 3 : 4;
    }

    private int rowH() {
        return lineHeight() * 2 + 10;
    }

    private int helpH() {
        return Math.min(2 * lineHeight(), wrappedHeight(help(), WIDTH - 32));
    }

    private int listY() {
        return y + 14 + helpH() + 4;
    }

    private int maxScroll() {
        return Math.max(0, snapshot.rooms().size() - rows());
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
        return 14 + helpH() + 4 + rows() * rowH() + 6 + 16 + 14;
    }

    @Override
    protected int marginY() {
        return 24;
    }

    @Override
    protected void layout() {
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        List<DesertFestivalRaceSnapshot.RoomEntry> rooms = snapshot.rooms();
        int rx = x + 14, rw = w - 28;
        for (int i = 0; i < rows() && scroll + i < rooms.size(); i++) {
            var room = rooms.get(scroll + i);
            int ry = listY() + i * rowH();
            tile(Component.literal(room.roomId() + "  " + room.hostName()), rx, ry, rw, rowH() - 2, () -> {
                selectedRoom = room.roomId();
                relayout();
            }, (g, b) -> paintRoom(g, room, b.getX(), b.getY(), b.getWidth(), b.getHeight(), b.isHovered()));
        }
        int by = y + h - 30, gap = 6, bw = (rw - gap * 2) / 3;
        var create = textButton(Component.translatable("stardewcraft.desert_festival.race.room_create"), rx, by, bw, 16, () -> {
            DesertFestivalRaceUi.play(ModSounds.BIG_SELECT);
            enterCreatedRoom = true;
            PacketDistributor.sendToServer(new DesertFestivalRaceActionPayload("create_room", -1, 0, ""));
        });
        create.active = snapshot.canGuess() && "PRE_RACE".equals(snapshot.raceState());
        disabledReason(create, Component.translatable("stardewcraft.desert_festival.race.bet_closed_short"));
        var join = textButton(Component.translatable("stardewcraft.desert_festival.race.join_room"), rx + bw + gap, by, bw, 16,
                () -> Minecraft.getInstance().setScreen(new DesertFestivalRaceRoomScreen(snapshot, selectedRoom)));
        join.active = !selectedRoom.isBlank() && rooms.stream().anyMatch(r -> r.roomId().equals(selectedRoom));
        textButton(Component.translatable("gui.back"), rx + (bw + gap) * 2, by, rw - (bw + gap) * 2, 16, this::onClose);
    }

    private void paintRoom(GuiGraphics g, DesertFestivalRaceSnapshot.RoomEntry room, int rx, int ry, int rw, int rh, boolean hovered) {
        boolean selected = room.roomId().equals(selectedRoom);
        SdvMenuParts.slot(g, rx, ry, rw, rh, hovered || selected);
        if (selected) SdvFarmArt.highlight(g, rx + 3, ry + 3, rw - 6, rh - 6);
        int lh = lineHeight(), tx = rx + 8, ty = ry + (rh - lh * 2) / 2 + 1;
        Component state = room.settled() ? Component.translatable("stardewcraft.desert_festival.race.room_settled")
                : Component.translatable("stardewcraft.desert_festival.race.room_" + (room.open() ? "open" : "locked"));
        int sw = Math.min(rw / 3, font.width(state));
        label(g, state, rx + rw - 8 - sw, ty, sw, room.open() && !room.settled() ? GREEN : MUTED);
        label(g, Component.literal(room.roomId() + "  " + room.hostName()), tx, ty, rw - 24 - sw, TEXT);
        Component detail = Component.translatable("stardewcraft.desert_festival.race.room_pool", room.totalPool())
                .copy().append("  ").append(Component.translatable("stardewcraft.desert_festival.race.room_bettors", room.bettorCount()));
        if (room.playerAmount() > 0)
            detail = detail.copy().append("  ").append(Component.translatable("stardewcraft.desert_festival.race.my_bet", room.playerAmount()));
        else if (DesertFestivalRaceUi.roomRewardPending(room))
            detail = detail.copy().append("  ").append(Component.translatable("stardewcraft.desert_festival.race.room_reward", room.playerPayout()));
        label(g, detail, tx, ty + lh, rw - 16, MUTED);
    }

    @Override
    protected void paint(GuiGraphics g) {
        SdvFarmArt.dialogueBox(g, x, y, w, h);
        SdvFarmArt.scrollTitleCentered(g, title, x + w / 2, y - 20, w);
        paragraph(g, help(), x + 16, y + 14, w - 32, y + 14 + helpH(), TEXT);
        if (snapshot.rooms().isEmpty())
            centered(g, Component.translatable("stardewcraft.desert_festival.race.room_empty"), x + w / 2,
                    listY() + rows() * rowH() / 2 - lineHeight() / 2, w - 40, MUTED);
        if (maxScroll() > 0) bar().draw(g, scroll, maxScroll());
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
        com.stardew.craft.client.gui.common.sdv.SdvUi.play(ModSounds.SHWIP.get());
        relayout();
    }

    @Override
    public void onClose() {
        DesertFestivalRaceUi.playBack();
        Minecraft.getInstance().setScreen(new DesertFestivalRaceHubScreen(snapshot));
    }
}
