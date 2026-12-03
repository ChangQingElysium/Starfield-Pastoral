package com.stardew.craft.client.gui;

import com.stardew.craft.network.payload.DesertFestivalRaceActionPayload;
import com.stardew.craft.network.payload.DesertFestivalRaceSnapshot;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Single race bet as the original "Race_Guess" question dialogue ({@link SdvQuestionPanel}): the announcer's
 * question, then one answer per racer and a way back to the booth. Choosing a racer places the guess at once,
 * like the original response; when guessing is closed or already done, the racer answers stay listed, greyed,
 * with the reason as hover text and the current pick shown under the question.
 */
@SuppressWarnings("null")
public class DesertFestivalRaceSingleBetScreen extends SdvFarmMenuScreen implements DesertFestivalRaceSnapshotScreen {
    private DesertFestivalRaceSnapshot snapshot;
    private final List<Component> answers = new ArrayList<>();
    private final List<Integer> racers = new ArrayList<>();

    public DesertFestivalRaceSingleBetScreen(DesertFestivalRaceSnapshot snapshot) {
        super(Component.translatable("stardewcraft.desert_festival.race.mode_single"), null);
        this.snapshot = snapshot;
    }

    @Override
    public void updateSnapshot(DesertFestivalRaceSnapshot snapshot) {
        this.snapshot = snapshot;
        if (minecraft != null) relayout();
    }

    private boolean canGuess() {
        return snapshot.nextGuess() < 0 && snapshot.canGuess() && !DesertFestivalRaceUi.raceInProgress(snapshot);
    }

    private List<Component> question() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("stardewcraft.desert_festival.race.guess_question"));
        if (snapshot.nextGuess() >= 0) {
            lines.add(Component.translatable("stardewcraft.desert_festival.race.ticket").copy().append(": ")
                    .append(DesertFestivalRaceUi.racerName(snapshot.nextGuess())));
        }
        return lines;
    }

    private void buildAnswers() {
        answers.clear();
        racers.clear();
        for (DesertFestivalRaceSnapshot.RacerEntry racer : snapshot.racers()) {
            answers.add(DesertFestivalRaceUi.racerName(racer.racerIndex()));
            racers.add(racer.racerIndex());
        }
        answers.add(Component.translatable("gui.back"));
        racers.add(-1);
    }

    @Override
    protected int preferredWidth() {
        return SdvQuestionPanel.WIDTH;
    }

    @Override
    protected int preferredHeight() {
        buildAnswers();
        return SdvQuestionPanel.height(question(), answers, false);
    }

    @Override
    protected boolean bottomAligned() {
        return true;
    }

    @Override
    protected void layout() {
        buildAnswers();
        var question = question();
        boolean open = canGuess();
        Component reason = snapshot.nextGuess() >= 0
                ? Component.translatable("stardewcraft.desert_festival.race.guess_made")
                : Component.translatable("stardewcraft.desert_festival.race.bet_closed_short");
        for (int i = 0; i < answers.size(); i++) {
            int racer = racers.get(i);
            boolean active = racer < 0 || open;
            int ay = SdvQuestionPanel.answerY(question, answers, false, y, i);
            int ah = SdvQuestionPanel.answerHeight(answers.get(i));
            int ax = x + SdvQuestionPanel.ANSWER_INDENT, aw = w - SdvQuestionPanel.ANSWER_INDENT * 2;
            var row = tile(answers.get(i), ax, ay, aw, ah, () -> choose(racer), (g, b) -> {
                SdvQuestionPanel.paintAnswer(g, b.getMessage(), b.getX(), b.getY(), b.getWidth(), b.getHeight(),
                        b.isHoveredOrFocused(), b.active);
                if (b.isHovered() && !b.active) setHover(reason);
            });
            row.active = active;
        }
    }

    @Override
    protected void paint(GuiGraphics g) {
        SdvQuestionPanel.paint(g, question(), null, false, x, y, h);
    }

    private void choose(int racer) {
        Minecraft mc = Minecraft.getInstance();
        if (racer < 0) {
            DesertFestivalRaceUi.playBack();
        } else {
            if (!canGuess()) return;
            DesertFestivalRaceUi.play(ModSounds.COIN);
            PacketDistributor.sendToServer(new DesertFestivalRaceActionPayload("guess", racer, 0, ""));
        }
        mc.setScreen(new DesertFestivalRaceHubScreen(snapshot));
    }
}
