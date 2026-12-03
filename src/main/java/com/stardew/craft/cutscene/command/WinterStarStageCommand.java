package com.stardew.craft.cutscene.command;

import com.stardew.craft.client.festival.WinterStarCutsceneContext;
import com.stardew.craft.client.festival.WinterStarParcel;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.network.payload.ClientNpcVisibilityState;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import net.minecraft.client.Minecraft;

/** Dynamic beats used by the shared Winter Star return-gift cutscene. */
public final class WinterStarStageCommand implements EventCommand {
    private final String action;
    private boolean done;
    private FaceActorCommand turn;
    private boolean waitingForDialogue;

    public WinterStarStageCommand(String action) {
        this.action = action;
    }

    @Override
    public void start(EventPlayer player) {
        done = false;
        waitingForDialogue = false;
        turn = null;
        switch (action) {
            case "hide_giver" -> {
                String giverId = WinterStarCutsceneContext.giverId();
                ClientNpcVisibilityState.hide(giverId);
                player.trackHiddenNpc(giverId);
                if (evenYear()) {
                    // The original Abigail tile lies inside the 3D banquet table. Use its aisle.
                    moveBystander(player, giverId, "abigail", 7.5, 15.5);
                    moveBystander(player, giverId, "caroline", -11.5, -4.5);
                } else {
                    moveBystander(player, giverId, "emily", 9.5, 0.5);
                    moveBystander(player, giverId, "haley", 7.5, 15.5);
                }
                done = true;
            }
            case "look_for_giver" -> {
                if (evenYear()) {
                    done = true;
                } else {
                    turn = new FaceActorCommand("fake_player", 180F, null);
                    turn.start(player);
                }
            }
            case "before_dialogue" -> openDialogue(WinterStarCutsceneContext.beforeKey());
            case "after_dialogue" -> openDialogue(WinterStarCutsceneContext.afterKey());
            case "place_gift" -> {
                WinterStarParcel.place();
                done = true;
            }
            case "open_gift" -> {
                WinterStarParcel.open(player.presentationTick());
                done = true;
            }
            case "reveal_gift" -> {
                var center = WinterStarParcel.CENTER;
                new GroundItemCommand(
                    "winter_star_return_gift",
                    WinterStarCutsceneContext.itemId(),
                    center.x, center.y + 0.55D, center.z,
                    0.8F, 0.0F
                ).start(player);
                done = true;
            }
            case "receive_gift" -> {
                GroundItemCommand.remove("winter_star_return_gift");
                WinterStarCutsceneContext.awaitGift();
                player.sendServerAction("winter_star_open_gift", "");
            }
            default -> done = true;
        }
    }

    private static boolean evenYear() {
        return com.stardew.craft.client.hud.StardewTimeHud.getClientTimeCache().getCurrentYear() % 2 == 0;
    }

    private static void moveBystander(EventPlayer player, String giverId, String id, double x, double z) {
        if (id.equals(giverId)) return;
        ClientNpcVisibilityState.hide(id);
        player.trackHiddenNpc(id);
        new SpawnActorCommand("winter_star_" + id, id, x, 64, z, false, 180F).start(player);
    }

    private void openDialogue(String key) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || key == null || key.isBlank()) {
            done = true;
            return;
        }
        String playerName = mc.player.getName().getString();
        String text = OpenNpcDialogueScreenPayload.resolvePlayerDialogueText(
                OpenNpcDialogueScreenPayload.rawTranslation(key), playerName);
        mc.setScreen(new com.stardew.craft.client.gui.common.StardewNpcDialogueScreen(
            WinterStarCutsceneContext.giverId(), text, 0));
        waitingForDialogue = true;
    }

    @Override
    public void tick(EventPlayer player) {
        if (turn != null) {
            turn.tick(player);
            done = turn.isComplete();
            return;
        }
        if ("receive_gift".equals(action)) done = !WinterStarCutsceneContext.awaitingGift();
        if (!waitingForDialogue) {
            return;
        }
        if (!(Minecraft.getInstance().screen
            instanceof com.stardew.craft.client.gui.common.StardewNpcDialogueScreen)) {
            waitingForDialogue = false;
            done = true;
        }
    }

    @Override
    public boolean isComplete() {
        return done;
    }
}
