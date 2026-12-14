package com.stardew.craft.network.overnight;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.gui.overnight.SaveGameMenuScreen;
import com.stardew.craft.cutscene.network.PlayerWokeUpPayload;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraft.client.gui.screens.Screen;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.client.gui.overnight.ShippingMenuScreen;
import com.stardew.craft.client.gui.overnight.LevelUpMenuScreen;
import com.stardew.craft.player.ProfessionType;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@OnlyIn(Dist.CLIENT)
public class ClientOvernightHandler {
    private static final Set<Integer> LOCAL_OVERNIGHT_PROFESSIONS = new HashSet<>();
    private static final Deque<Screen> PENDING_SCREENS = new ArrayDeque<>();
    private static boolean sequenceActive;
    private static boolean awaitingBoat;
    private static net.minecraft.network.chat.Component lossNotice;
    private static boolean levelSoundPending;

    private static int goldenParrotBags;
    public static int goldenParrotBags() { return goldenParrotBags; }

    public static void beginSequence() {
        lossNotice = null;
        levelSoundPending = false;
        LOCAL_OVERNIGHT_PROFESSIONS.clear();
        PENDING_SCREENS.clear();
        sequenceActive = false;
        awaitingBoat = false;
        goldenParrotBags = 0;
    }

    /** Clears menu/fade state on disconnect or an aborted settlement. */
    public static void resetSession() {
        beginSequence();
        com.stardew.craft.cutscene.runtime.EventScreenFade.clear();
    }

    public static void recordLocalProfessionChoice(int professionId) {
        LOCAL_OVERNIGHT_PROFESSIONS.add(professionId);
    }

    public static boolean hasLocalProfession(ProfessionType profession) {
        return profession != null && LOCAL_OVERNIGHT_PROFESSIONS.contains(profession.getId());
    }

    public static boolean isSequenceActive() {
        return sequenceActive;
    }

    public static boolean openNextScreen(String source) {
        if (!sequenceActive) {
            return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Screen next = PENDING_SCREENS.pollFirst();
        if (next == null) {
            completeSequence(source);
            return false;
        }
        StardewCraft.LOGGER.info("[OVERNIGHT_CLIENT] Opening next settlement screen from {}: {} (remaining={})",
            source, next.getClass().getSimpleName(), PENDING_SCREENS.size());
        if (levelSoundPending && next instanceof LevelUpMenuScreen) {
            levelSoundPending = false;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.LEVEL_UP.get(), 1.0f, 1.0f));
        }
        minecraft.setScreen(next);
        return true;
    }

    public static void completeSequence(String source) {
        if (!sequenceActive) {
            return;
        }
        StardewCraft.LOGGER.info("[OVERNIGHT_CLIENT] Settlement sequence completed by {}", source);
        PENDING_SCREENS.clear();
        sequenceActive = false;
        awaitingBoat = false;
        goldenParrotBags = 0;
        PacketDistributor.sendToServer(new PlayerWokeUpPayload());
        Minecraft.getInstance().setScreen(null);
        if (lossNotice != null) {
            Minecraft.getInstance().gui.getChat().addMessage(lossNotice);
            lossNotice = null;
        }
    }

    public static void resumeAfterBoat() {
        if (!awaitingBoat || !sequenceActive) return;
        awaitingBoat = false;
        goldenParrotBags = 0;
        com.stardew.craft.cutscene.runtime.EventScreenFade.startFadeFromBlack(10);
        openNextScreen("returned_from_boat");
    }

    public static void startSequence(OvernightSettlementPayload payload) {
        beginSequence();
        var minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof net.minecraft.client.gui.screens.InBedChatScreen
                || minecraft.screen instanceof OvernightCollapseScreen) minecraft.setScreen(null);
        if (com.stardew.craft.npc.runtime.FamilyNightWindow.Client.deferSettlement(payload)) return;
        com.stardew.craft.cutscene.runtime.EventScreenFade.startFadeFromBlack(12);

        StardewCraft.LOGGER.info("[OVERNIGHT_CLIENT] startSequence: hasPassOut={}, passOutType={}, moneyLost={}, levelUps={}, shippedItems={}",
            payload.hasPassOut(), payload.passOutType(), payload.passOutMoneyLost(),
            payload.levelUps().size(), payload.shippedItems().size());

        List<Screen> screenStack = new java.util.ArrayList<>();

        // 原版 pass-out 罚款通过次日邮件说明，不在 showEndOfNightStuff
        // 中插入自定义摘要页。夜间菜单链只包含升级页和 Shipping/Save。
        int levelIndex = 0;
        for (OvernightSequencePlanner.Stage stage : OvernightSequencePlanner.plan(
                payload.levelUps().size(), !payload.shippedItems().isEmpty())) {
            switch (stage) {
                case LEVEL_UP -> screenStack.add(
                    new LevelUpMenuScreen(payload.levelUps().get(levelIndex++), screenStack));
                case SHIPPING -> screenStack.add(
                    new ShippingMenuScreen(payload.shippedItems(), payload.context(), screenStack));
                case SAVE -> screenStack.add(new SaveGameMenuScreen(screenStack));
            }
        }

        long levelUpScreenCount = screenStack.stream().filter(LevelUpMenuScreen.class::isInstance).count();
        if (levelUpScreenCount != payload.levelUps().size()) {
            StardewCraft.LOGGER.error("[OVERNIGHT_CLIENT] Level-up settlement self-check failed: payload={}, screens={}",
                payload.levelUps().size(), levelUpScreenCount);
        }

        levelSoundPending = !payload.levelUps().isEmpty();
        if (payload.context().windstorm()) PENDING_SCREENS.addLast(new RaccoonWindstormScreen());
        if (!payload.context().lostAnimal().isEmpty()) {
            var attack = new AnimalAttackNightScreen(payload.context().lostAnimal());
            lossNotice = attack.getTitle();
            PENDING_SCREENS.addLast(attack);
        }
        PENDING_SCREENS.addAll(screenStack);
        sequenceActive = true;
        StardewCraft.LOGGER.info("[OVERNIGHT_CLIENT] Screen chain size={}, opening first screen: {}",
            PENDING_SCREENS.size(), PENDING_SCREENS.peekFirst().getClass().getSimpleName());
        if (payload.context().hasNightScene()) {
            awaitingBoat = true;
            goldenParrotBags = payload.context().goldenParrotBags();
            Minecraft.getInstance().setScreen(null);
            com.stardew.craft.cutscene.runtime.EventScreenFade.holdBlack();
            PacketDistributor.sendToServer(new com.stardew.craft.gingerisland.WillyDockNetwork.NightRequest(0));
        } else openNextScreen("start");
    }
}
