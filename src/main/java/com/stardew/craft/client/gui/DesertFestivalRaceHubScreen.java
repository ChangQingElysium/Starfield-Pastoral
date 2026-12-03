package com.stardew.craft.client.gui;

import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.DesertFestivalRaceActionPayload;
import com.stardew.craft.network.payload.DesertFestivalRaceSnapshot;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Race booth as a Game1 question dialogue ({@link SdvQuestionPanel}): the Calico Egg in its item
 * frame, the egg count / race state / ticket as the question, and one answer row per action.
 * Unavailable answers stay listed, greyed, with the reason as hover text.
 */
@SuppressWarnings("null")
public class DesertFestivalRaceHubScreen extends SdvFarmMenuScreen implements DesertFestivalRaceSnapshotScreen {
    private DesertFestivalRaceSnapshot snapshot;
    private final List<Component> answers = new ArrayList<>();
    private final List<String> actions = new ArrayList<>();
    private final List<Boolean> enabled = new ArrayList<>();
    private final List<Component> reasons = new ArrayList<>();

    public DesertFestivalRaceHubScreen(DesertFestivalRaceSnapshot snapshot) {
        super(Component.translatable("stardewcraft.desert_festival.race.title"), null);
        this.snapshot = snapshot;
    }

    @Override
    public void updateSnapshot(DesertFestivalRaceSnapshot snapshot) {
        this.snapshot = snapshot;
        if (minecraft != null) relayout();
    }

    private List<Component> question() {
        Component pick = snapshot.nextGuess() >= 0 ? DesertFestivalRaceUi.racerName(snapshot.nextGuess()) : Component.literal("--");
        return List.of(
                Component.translatable("stardewcraft.desert_festival.race.eggs").copy().append(": " + snapshot.eggCount()),
                Component.translatable("stardewcraft.desert_festival.race.status").copy().append(": ")
                        .append(Component.translatable("stardewcraft.desert_festival.race.state." + snapshot.raceState())),
                Component.translatable("stardewcraft.desert_festival.race.ticket").copy().append(": ").append(pick));
    }

    private void buildAnswers() {
        answers.clear();
        actions.clear();
        enabled.clear();
        reasons.clear();
        boolean canBet = snapshot.canGuess() && !DesertFestivalRaceUi.raceInProgress(snapshot);
        Component closed = Component.translatable("stardewcraft.desert_festival.race.bet_closed_short");
        add("single", "mode_single", canBet, closed);
        add("rooms", "mode_multi", canBet, closed);
        add("watch", "watch", true, null);
        boolean reward = snapshot.rewardClaims() > 0 || snapshot.specialRewardPending() || hasBetReward();
        add("claim", "claim", reward, Component.translatable("stardewcraft.desert_festival.race.claim_desc"));
    }

    private void add(String action, String key, boolean on, Component reason) {
        actions.add(action);
        answers.add(Component.translatable("stardewcraft.desert_festival.race." + key));
        enabled.add(on);
        reasons.add(on ? Component.translatable("stardewcraft.desert_festival.race." + key + "_desc") : reason);
    }

    private boolean hasBetReward() {
        for (DesertFestivalRaceSnapshot.RoomEntry room : snapshot.rooms())
            if (DesertFestivalRaceUi.roomRewardPending(room)) return true;
        return false;
    }

    @Override
    protected int preferredWidth() {
        return SdvQuestionPanel.WIDTH;
    }

    @Override
    protected int preferredHeight() {
        buildAnswers();
        return SdvQuestionPanel.height(question(), answers, true);
    }

    @Override
    protected boolean bottomAligned() {
        return true;
    }

    @Override
    protected void layout() {
        buildAnswers();
        var question = question();
        for (int i = 0; i < answers.size(); i++) {
            int index = i;
            int ay = SdvQuestionPanel.answerY(question, answers, true, y, i);
            int ah = SdvQuestionPanel.answerHeight(answers.get(i));
            int ax = x + SdvQuestionPanel.ANSWER_INDENT, aw = w - SdvQuestionPanel.ANSWER_INDENT * 2;
            var row = tile(answers.get(i), ax, ay, aw, ah, () -> choose(actions.get(index)), (g, b) -> {
                SdvQuestionPanel.paintAnswer(g, b.getMessage(), b.getX(), b.getY(), b.getWidth(), b.getHeight(),
                        b.isHoveredOrFocused(), b.active);
                if (b.isHovered() && reasons.get(index) != null) setHover(reasons.get(index));
            });
            row.active = enabled.get(i);
        }
    }

    @Override
    protected void paint(GuiGraphics g) {
        SdvQuestionPanel.paint(g, question(), null, true, x, y, h);
        item(g, new ItemStack(ModItems.CALICO_EGG.get()), x + SdvQuestionPanel.PAD + 8, y + SdvQuestionPanel.PAD + 8);
        SdvFarmArt.scrollTitleCentered(g, title, x + w / 2, y - 22, w);
    }

    private void choose(String action) {
        Minecraft mc = Minecraft.getInstance();
        switch (action) {
            case "single" -> {
                mc.setScreen(new DesertFestivalRaceSingleBetScreen(snapshot));
            }
            case "rooms" -> {
                mc.setScreen(new DesertFestivalRaceRoomListScreen(snapshot));
            }
            case "watch" -> {
                mc.setScreen(new DesertFestivalRaceWatchScreen(snapshot));
            }
            case "claim" -> {
                DesertFestivalRaceUi.play(ModSounds.REWARD);
                PacketDistributor.sendToServer(new DesertFestivalRaceActionPayload("claim", -1, 0, ""));
            }
            default -> { }
        }
    }

    @Override
    public void onClose() {
        DesertFestivalRaceUi.playBack();
        super.onClose();
    }
}
