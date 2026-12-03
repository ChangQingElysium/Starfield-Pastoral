package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import net.minecraft.client.Minecraft;

/**
 * speak: opens a dialogue screen with the given NPC portrait and text.
 * The command blocks until the player dismisses the dialogue.
 * Uses the same text resolution pipeline as NPC dialogue (@ player name,
 * gender tokens, $ control commands, % substitutions).
 * JSON: { "cmd": "speak", "npc_id": "abigail", "text": "stardewcraft.event.test.line1" }
 */
public class SpeakCommand implements EventCommand {

    private final String npcId;
    private final String text;
    private final String requiredFlag;
    private boolean done;
    private final boolean anonymous;

    public SpeakCommand(String npcId, String text) {
        this(npcId,text,null);
    }

    public SpeakCommand(String npcId, String text, String requiredFlag) {
        this(npcId, text, requiredFlag, false);
    }

    public SpeakCommand(String npcId, String text, String requiredFlag, boolean anonymous) {
        this.anonymous = anonymous;
        this.requiredFlag = requiredFlag;
        this.npcId = npcId;
        this.text = text;
    }

    @SuppressWarnings("null")
    @Override
    public void start(EventPlayer player) {
        done = false;
        Minecraft mc = Minecraft.getInstance();
        var flag = requiredFlag == null ? null : com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.get(requiredFlag);
        if (mc.player == null || (requiredFlag != null && (flag == null || flag.x == 0))) {
            done = true;
            return;
        }

        String resolvedNpcId =
                com.stardew.craft.cutscene.runtime.CombatRescueCutsceneContext.resolveNpcId(npcId);
        String resolvedText =
                com.stardew.craft.cutscene.runtime.CombatRescueCutsceneContext.resolveDialogue(text);

        var fiance = com.stardew.craft.client.NpcFriendshipClientCache.fiance();
        boolean welcome = "stardewcraft.marriage.welcome".equals(resolvedText);
        boolean vows = "stardewcraft.marriage.vows".equals(resolvedText);
        var wedding = player.wedding();
        String spouse = wedding != null ? wedding.spouse() : fiance == null ? null : fiance.npcId();
        boolean male = wedding != null ? wedding.male() : com.stardew.craft.client.ClientPlayerDataCache.isPlayerMale();
        if (welcome) {
            resolvedText += male ? ".male" : ".female";
        } else if (vows && spouse != null) {
            boolean groom = wedding != null ? wedding.spouseMale()
                    : com.stardew.craft.api.v1.npc.StardewNpcProfiles.resolve(spouse)
                            .map(def -> def.profile().gender() == 0).orElse(true);
            resolvedText += male ? (groom ? ".mm" : ".mf") : (groom ? ".fm" : ".ff");
        }
        // Resolve translation key or use raw text
        String displayText;
        if (resolvedText.startsWith("stardewcraft.") || resolvedText.startsWith("event.")) {
            displayText = OpenNpcDialogueScreenPayload.rawTranslation(resolvedText);
        } else {
            displayText = resolvedText;
        }

        if (welcome) {
            var date = com.stardew.craft.client.hud.StardewTimeHud.getClientTimeCache();
            String season = "stardewcraft.season." + (wedding == null ? date.getSeasonName().toLowerCase(java.util.Locale.ROOT)
                    : java.util.List.of("spring", "summer", "fall", "winter").get(wedding.season()));
            displayText = displayText.replace("{0}", Integer.toString(wedding == null ? date.getCurrentDay() : wedding.day()))
                    .replace("{1}", OpenNpcDialogueScreenPayload.rawTranslation(season));
        }
        if (spouse != null && (welcome || vows)) {
            String name = wedding != null && wedding.partner().isPresent() ? wedding.partner().get().name()
                    : com.stardew.craft.client.NpcDisplayNames.translated(spouse);
            displayText = displayText.replace("%spouse", name);
        }

        // Full SDV text resolution pipeline (same as NPC dialogue)
        String playerName = mc.player.getName().getString();
        var host = player.broadcastFarmer();
        if (host != null && wedding == null) {
            displayText = OpenNpcDialogueScreenPayload.resolvePlayerDialogueText(displayText, host.name(), host.male(), player.pastAnswers());
        } else if (wedding != null) {
            displayText = OpenNpcDialogueScreenPayload.resolvePlayerDialogueText(displayText, wedding.name(), wedding.male(), player.pastAnswers());
        } else {
            displayText = OpenNpcDialogueScreenPayload.resolvePlayerDialogueText(displayText, playerName, player.pastAnswers());
        }

        var screen = new com.stardew.craft.client.gui.common.StardewNpcDialogueScreen(resolvedNpcId, displayText, 0);
        if (anonymous) screen.concealSpeakerName();
        mc.setScreen(screen);
    }

    @Override
    public void tick(EventPlayer player) {
        // Complete when dialogue screen is closed
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null || !(mc.screen instanceof com.stardew.craft.client.gui.common.StardewNpcDialogueScreen)) {
            done = true;
        }
    }

    @Override
    public boolean isComplete() { return done; }
}
