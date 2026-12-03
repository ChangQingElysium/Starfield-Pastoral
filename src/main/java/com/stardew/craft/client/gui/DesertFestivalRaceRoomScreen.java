package com.stardew.craft.client.gui;

import com.stardew.craft.client.gui.common.sdv.SdvMenuParts;
import com.stardew.craft.client.gui.overnight.StardewGuiUtil;
import com.stardew.craft.network.payload.DesertFestivalRaceActionPayload;
import com.stardew.craft.network.payload.DesertFestivalRaceSnapshot;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/**
 * One betting room: dialogue box with the room as a SpriteText scroll title, a LoadGameMenu slot per
 * racer (racer sprite at scale 1, pool and projected odds). The picked racer keeps a wheat slot with
 * the Billboard "today" box and the "Picked" label so the choice reads at a glance. The bet amount uses
 * the OptionsPlusMinus arrows (177,345 / 184,345); actions are OptionsButtons.
 */
@SuppressWarnings("null")
public class DesertFestivalRaceRoomScreen extends SdvFarmMenuScreen implements DesertFestivalRaceSnapshotScreen {
    private static final int WIDTH = 420;
    private static final SdvFarmArt.Sprite MINUS = new SdvFarmArt.Sprite(StardewGuiUtil.CURSORS,
            StardewGuiUtil.CURSORS_WIDTH, StardewGuiUtil.CURSORS_HEIGHT, 177, 345, 7, 8, 7, 8);
    private static final SdvFarmArt.Sprite PLUS = new SdvFarmArt.Sprite(StardewGuiUtil.CURSORS,
            StardewGuiUtil.CURSORS_WIDTH, StardewGuiUtil.CURSORS_HEIGHT, 184, 345, 7, 8, 7, 8);
    private DesertFestivalRaceSnapshot snapshot;
    private final String roomId;
    private int selectedRacer = -1;
    private int betAmount = 1;

    public DesertFestivalRaceRoomScreen(DesertFestivalRaceSnapshot snapshot, String roomId) {
        super(Component.translatable("stardewcraft.desert_festival.race.room_detail"), null);
        this.snapshot = snapshot;
        this.roomId = roomId;
        if (!snapshot.racers().isEmpty()) selectedRacer = snapshot.racers().get(0).racerIndex();
    }

    @Override
    public void updateSnapshot(DesertFestivalRaceSnapshot snapshot) {
        this.snapshot = snapshot;
        if (minecraft != null) relayout();
    }

    private DesertFestivalRaceSnapshot.RoomEntry room() {
        for (DesertFestivalRaceSnapshot.RoomEntry room : snapshot.rooms())
            if (room.roomId().equals(roomId)) return room;
        return null;
    }

    private Component heading(DesertFestivalRaceSnapshot.RoomEntry room) {
        return room == null ? Component.translatable("stardewcraft.desert_festival.race.room_missing")
                : Component.literal(room.roomId() + "  " + room.hostName());
    }

    private Component help() {
        return Component.translatable("stardewcraft.desert_festival.race.room_bet_help");
    }

    private int rowH() {
        return Math.max(20, lineHeight() + 8);
    }

    private int helpH() {
        return Math.min(2 * lineHeight(), wrappedHeight(help(), WIDTH - 32));
    }

    private int racersY() {
        return y + 14 + lineHeight() + 4 + helpH() + 4;
    }

    private int controlsY() {
        return racersY() + Math.max(1, snapshot.racers().size()) * rowH() + 4;
    }

    @Override
    protected int preferredWidth() {
        return WIDTH;
    }

    @Override
    protected int preferredHeight() {
        if (room() == null) return 14 + lineHeight() * 2 + 12 + 16 + 14;
        return controlsY() - y + 18 + 20 + 14;
    }

    @Override
    protected int marginY() {
        return 22;
    }

    @Override
    protected void layout() {
        var room = room();
        int rx = x + 14, rw = w - 28;
        if (room == null) {
            textButton(Component.translatable("gui.back"), x + w - 14 - 100, y + h - 30, 100, 16, this::onClose);
            return;
        }
        int ry = racersY();
        for (DesertFestivalRaceSnapshot.RacerEntry racer : snapshot.racers()) {
            int index = racer.racerIndex(), rowY = ry;
            tile(DesertFestivalRaceUi.racerName(index), rx, rowY, rw, rowH() - 2, () -> {
                selectedRacer = index;
            }, (g, b) -> paintRacer(g, room, index, b.getX(), b.getY(), b.getWidth(), b.getHeight(), b.isHovered()));
            ry += rowH();
        }
        // Row 1: bet amount, bet, watch.
        int cy = controlsY(), gap = 6;
        Component amountLabel = Component.translatable("stardewcraft.desert_festival.race.bet_amount");
        int lw = Math.min(90, font.width(amountLabel)), ax = rx + lw + 6;
        iconButton(Component.literal("-"), ax, cy + 4, MINUS, () -> { betAmount = Math.max(1, betAmount - 1); relayout(); }).active = betAmount > 1;
        iconButton(Component.literal("+"), ax + 44, cy + 4, PLUS, () -> { betAmount = Math.min(999, betAmount + 1); relayout(); }).active = betAmount < 999;
        int bx = ax + 58, bw = (rx + rw - bx - gap) / 2;
        boolean canBet = room.open() && room.playerAmount() <= 0 && snapshot.canGuess() && "PRE_RACE".equals(snapshot.raceState());
        var bet = textButton(Component.translatable("stardewcraft.desert_festival.race.bet"), bx, cy, bw, 16, () -> {
            DesertFestivalRaceUi.play(ModSounds.COIN);
            PacketDistributor.sendToServer(new DesertFestivalRaceActionPayload("bet", selectedRacer, betAmount, roomId));
        });
        bet.active = canBet && selectedRacer >= 0;
        disabledReason(bet, Component.translatable(room.playerAmount() > 0 ? "stardewcraft.desert_festival.race.bet_already"
                : "stardewcraft.desert_festival.race.bet_closed"));
        textButton(Component.translatable("stardewcraft.desert_festival.race.watch"), bx + bw + gap, cy, rx + rw - bx - bw - gap, 16,
                () -> Minecraft.getInstance().setScreen(new DesertFestivalRaceWatchScreen(snapshot)));
        // Row 2: host controls, claim, back.
        int cy2 = cy + 20, cols = room.host() ? 4 : 2, cw = (rw - gap * (cols - 1)) / cols, cx = rx;
        if (room.host()) {
            var lock = textButton(Component.translatable("stardewcraft.desert_festival.race.lock"), cx, cy2, cw, 16, () -> host("lock_room"));
            lock.active = room.open();
            cx += cw + gap;
            var start = textButton(Component.translatable("stardewcraft.desert_festival.race.start"), cx, cy2, cw, 16, () -> host("start_room"));
            start.active = !room.settled() && snapshot.canGuess() && "PRE_RACE".equals(snapshot.raceState());
            disabledReason(start, Component.translatable("stardewcraft.desert_festival.race.bet_closed_short"));
            cx += cw + gap;
        }
        var claim = textButton(Component.translatable("stardewcraft.desert_festival.race.claim"), cx, cy2, cw, 16, () -> {
            DesertFestivalRaceUi.play(ModSounds.REWARD);
            PacketDistributor.sendToServer(new DesertFestivalRaceActionPayload("claim", -1, 0, ""));
        });
        claim.active = DesertFestivalRaceUi.roomRewardPending(room);
        disabledReason(claim, Component.translatable("stardewcraft.desert_festival.race.claim_desc"));
        cx += cw + gap;
        textButton(Component.translatable("gui.back"), cx, cy2, rx + rw - cx, 16, this::onClose);
    }

    private void host(String action) {
        DesertFestivalRaceUi.play(ModSounds.BIG_SELECT);
        PacketDistributor.sendToServer(new DesertFestivalRaceActionPayload(action, selectedRacer, betAmount, roomId));
    }

    private void paintRacer(GuiGraphics g, DesertFestivalRaceSnapshot.RoomEntry room, int index, int rx, int ry, int rw, int rh,
                            boolean hovered) {
        boolean selected = selectedRacer == index, mine = room.playerRacer() == index;
        SdvMenuParts.slot(g, rx, ry, rw, rh, selected || hovered);
        if (selected) SdvMenuParts.today(g, rx + 1, ry + 1, rw - 2, rh - 2, 1);
        enableBlend();
        DesertFestivalRaceUi.drawRacerIcon(g, index, rx + 6, ry + (rh - 16) / 2, 1);
        int ty = ry + (rh - lineHeight()) / 2 + 1;
        int pool = 0, odds = 0;
        for (DesertFestivalRaceSnapshot.OddsEntry entry : room.odds()) {
            if (entry.racerIndex() == index) {
                pool = entry.pool();
                odds = entry.projectedPayout();
            }
        }
        int col3 = rx + rw - 8 - 60, col2 = col3 - 8 - 90, col1 = col2 - 8 - 70;
        Component badge = mine ? Component.translatable("stardewcraft.desert_festival.race.my_mark")
                : selected ? Component.translatable("stardewcraft.desert_festival.race.selected_badge") : null;
        label(g, DesertFestivalRaceUi.racerName(index), rx + 28, ty, col1 - rx - 32, TEXT);
        if (badge != null) label(g, badge, col1, ty, 70, mine ? GREEN : RED);
        label(g, Component.translatable("stardewcraft.desert_festival.race.room_pool", pool), col2, ty, 90, MUTED);
        label(g, Component.translatable("stardewcraft.desert_festival.race.odds", odds <= 0 ? "--" : "x" + odds), col3, ty, 60, TEXT);
    }

    @Override
    protected void paint(GuiGraphics g) {
        var room = room();
        SdvFarmArt.dialogueBox(g, x, y, w, h);
        SdvFarmArt.scrollTitleCentered(g, heading(room), x + w / 2, y - 20, w);
        if (room == null) {
            paragraph(g, Component.translatable("stardewcraft.desert_festival.race.room_missing"), x + 16, y + 16, w - 32, y + h - 34, TEXT);
            return;
        }
        int ty = y + 14, tx = x + 16, cw = (w - 32) / 3;
        label(g, Component.translatable("stardewcraft.desert_festival.race.room_pool", room.totalPool()), tx, ty, cw - 4, TEXT);
        label(g, Component.translatable("stardewcraft.desert_festival.race.room_bettors", room.bettorCount()), tx + cw, ty, cw - 4, TEXT);
        Component state = Component.translatable("stardewcraft.desert_festival.race.room_" + (room.open() ? "open" : "locked"));
        if (room.playerAmount() > 0)
            state = Component.translatable("stardewcraft.desert_festival.race.my_bet", room.playerAmount());
        else if (DesertFestivalRaceUi.roomRewardPending(room))
            state = Component.translatable("stardewcraft.desert_festival.race.room_reward", room.playerPayout());
        label(g, state, tx + cw * 2, ty, cw, room.open() ? GREEN : MUTED);
        paragraph(g, help(), tx, ty + lineHeight() + 4, w - 32, ty + lineHeight() + 4 + helpH(), MUTED);
        // Bet amount between the OptionsPlusMinus arrows.
        int rx = x + 14, cy = controlsY();
        Component amountLabel = Component.translatable("stardewcraft.desert_festival.race.bet_amount");
        int lw = Math.min(90, font.width(amountLabel)), ax = rx + lw + 6;
        label(g, amountLabel, rx + 2, cy + 4, lw, TEXT);
        String amount = String.valueOf(betAmount);
        SdvFarmArt.text(g, Component.literal(amount), ax + 8 + (36 - font.width(amount)) / 2, cy + 4, TEXT);
    }

    @Override
    public void onClose() {
        DesertFestivalRaceUi.playBack();
        Minecraft.getInstance().setScreen(new DesertFestivalRaceRoomListScreen(snapshot));
    }
}
