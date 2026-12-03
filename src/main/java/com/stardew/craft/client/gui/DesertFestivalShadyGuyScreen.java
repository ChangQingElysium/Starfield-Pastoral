package com.stardew.craft.client.gui;

import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.DesertFestivalRaceActionPayload;
import com.stardew.craft.network.payload.DesertFestivalRaceSnapshot;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * The suspicious guy as original question dialogues ({@link SdvQuestionPanel}). First visit: the three intro
 * lines, clicked through like Game1.multipleDialogues. Then the "Shady_Guy" offer and "Shady_Guy_Question"
 * with the Calico Egg cost in the item frame and one answer per racer; choosing one arranges the sabotage
 * (our payload, unchanged). When the job is done or betting has closed the racers stay listed, greyed.
 */
@SuppressWarnings("null")
public class DesertFestivalShadyGuyScreen extends SdvFarmMenuScreen implements DesertFestivalRaceSnapshotScreen {
    private DesertFestivalRaceSnapshot snapshot;
    private final List<Component> answers = new ArrayList<>();
    private final List<Integer> actions = new ArrayList<>();
    private int introPage;
    private static final int NEXT = -2, CLOSE = -1;

    public DesertFestivalShadyGuyScreen(DesertFestivalRaceSnapshot snapshot) {
        super(Component.translatable("stardewcraft.location.desert_festival_shady_guy"), null);
        this.snapshot = snapshot;
    }

    @Override
    public void updateSnapshot(DesertFestivalRaceSnapshot snapshot) {
        this.snapshot = snapshot;
        if (minecraft != null) relayout();
    }

    private boolean intro() {
        return introPage < 3 && snapshot.sabotageTarget() < 0;
    }

    private boolean canSabotage() {
        return snapshot.sabotageTarget() < 0 && snapshot.canGuess() && !DesertFestivalRaceUi.raceInProgress(snapshot);
    }

    private List<Component> question() {
        if (intro()) return List.of(Component.translatable("stardewcraft.desert_festival.race.shady_intro." + introPage));
        if (snapshot.sabotageTarget() >= 0) {
            return List.of(Component.translatable("stardewcraft.desert_festival.race.shady_already"),
                    DesertFestivalRaceUi.racerName(snapshot.sabotageTarget()));
        }
        return List.of(Component.translatable("stardewcraft.desert_festival.race.shady_prompt"),
                Component.translatable("stardewcraft.desert_festival.race.shady_question"));
    }

    private void buildAnswers() {
        answers.clear();
        actions.clear();
        if (intro()) {
            answers.add(Component.translatable("stardewcraft.desert_festival.race.continue"));
            actions.add(NEXT);
        } else {
            for (DesertFestivalRaceSnapshot.RacerEntry racer : snapshot.racers()) {
                answers.add(DesertFestivalRaceUi.racerName(racer.racerIndex()));
                actions.add(racer.racerIndex());
            }
        }
        answers.add(Component.translatable("gui.done"));
        actions.add(CLOSE);
    }

    @Override
    protected int preferredWidth() {
        return SdvQuestionPanel.WIDTH;
    }

    @Override
    protected int preferredHeight() {
        buildAnswers();
        return SdvQuestionPanel.height(question(), answers, !intro());
    }

    @Override
    protected boolean bottomAligned() {
        return true;
    }

    @Override
    protected void layout() {
        buildAnswers();
        var question = question();
        boolean icon = !intro();
        boolean open = canSabotage();
        Component reason = snapshot.sabotageTarget() >= 0
                ? Component.translatable("stardewcraft.desert_festival.race.shady_already")
                : Component.translatable("stardewcraft.desert_festival.race.shady_late");
        for (int i = 0; i < answers.size(); i++) {
            int action = actions.get(i);
            int ay = SdvQuestionPanel.answerY(question, answers, icon, y, i);
            int ah = SdvQuestionPanel.answerHeight(answers.get(i));
            int ax = x + SdvQuestionPanel.ANSWER_INDENT, aw = w - SdvQuestionPanel.ANSWER_INDENT * 2;
            var row = tile(answers.get(i), ax, ay, aw, ah, () -> choose(action), (g, b) -> {
                SdvQuestionPanel.paintAnswer(g, b.getMessage(), b.getX(), b.getY(), b.getWidth(), b.getHeight(),
                        b.isHoveredOrFocused(), b.active);
                if (b.isHovered() && !b.active) setHover(reason);
            });
            row.active = action < 0 || open;
        }
    }

    @Override
    protected void paint(GuiGraphics g) {
        boolean icon = !intro();
        SdvQuestionPanel.paint(g, question(), null, icon, x, y, h);
        if (icon) {
            // The price: one Calico Egg in the question's item frame.
            itemWithCount(g, new ItemStack(ModItems.CALICO_EGG.get(), 1), x + SdvQuestionPanel.PAD + 8, y + SdvQuestionPanel.PAD + 8);
        }
    }

    private void choose(int action) {
        switch (action) {
            case NEXT -> {
                DesertFestivalRaceUi.playButton();
                introPage++;
                relayout();
            }
            case CLOSE -> onClose();
            default -> {
                if (!canSabotage()) return;
                DesertFestivalRaceUi.play(ModSounds.COIN);
                PacketDistributor.sendToServer(new DesertFestivalRaceActionPayload("sabotage", action, 0, ""));
            }
        }
    }

    @Override
    public void onClose() {
        DesertFestivalRaceUi.playBack();
        super.onClose();
    }
}
