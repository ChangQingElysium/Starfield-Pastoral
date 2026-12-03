package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry;
import com.stardew.craft.festival.LuauFestivalService;

import java.util.ArrayList;
import java.util.List;

/** Plays the Luau potluck ceremony and the source-derived governor reaction branch. */
public class LuauMainEventCommand implements EventCommand {
    private static boolean evenYear() {
        var layout = CutsceneAnchorRegistry.get(LuauFestivalService.LEO_LAYOUT_ANCHOR);
        return layout != null && (layout.y == 1 || layout.x == 2);
    }

    private static CameraCommand camera(double[] c, int ticks) {
        return new CameraCommand(c[0], c[1], c[2], (float) c[3], (float) c[4], false, ticks);
    }

    private final int reaction;
    private List<EventCommand> commands = List.of();
    private int tasteIndex;
    private int commandIndex;
    private boolean done;

    public LuauMainEventCommand(int reaction) {
        this.reaction = Math.max(0, Math.min(6, reaction));
    }

    @Override
    public void start(EventPlayer player) {
        commands = buildCommands(reaction);
        commandIndex = 0;
        done = commands.isEmpty();
        if (!done) {
            commands.get(commandIndex).start(player);
        }
    }

    @Override
    public void tick(EventPlayer player) {
        if (done || commandIndex >= commands.size()) {
            done = true;
            return;
        }
        EventCommand current = commands.get(commandIndex);
        if (!current.isComplete()) {
            current.tick(player);
            return;
        }
        commandIndex++;
        if (commandIndex >= commands.size()) {
            done = true;
            return;
        }
        if (commandIndex == tasteIndex) player.sendServerAction("luau_taste", "");
        commands.get(commandIndex).start(player);
    }

    @Override
    public boolean isComplete() {
        return done;
    }

    private List<EventCommand> buildCommands(int reaction) {
        List<EventCommand> commands = new ArrayList<>();
        addOpening(commands);
        tasteIndex = commands.size();
        addReaction(commands, reaction);
        return commands;
    }

    private static void addOpening(List<EventCommand> commands) {
        commands.add(new LockPlayerCommand());
        commands.add(new FadeCommand(true, 20));
        // Each year's MainEvent layer (LuauLayout); Leo only once he lives in town.
        var layout = CutsceneAnchorRegistry.get(LuauFestivalService.LEO_LAYOUT_ANCHOR);
        boolean evenYear = layout != null && (layout.y == 1 || layout.x == 2);
        boolean leo = layout != null && (layout.x == 1 || layout.x == 2);
        List<com.stardew.craft.festival.LuauLayout.Seat> cast = new ArrayList<>(com.stardew.craft.festival.LuauLayout.mainEvent(evenYear));
        if (!leo) cast.removeIf(seat -> "leo".equals(seat.npc()));
        if (layout == null || layout.z <= 1) cast.removeIf(seat -> "kent".equals(seat.npc()));
        cast.add(com.stardew.craft.festival.LuauLayout.governorMain(evenYear));
        for (var seat : com.stardew.craft.festival.LuauLayout.setUp(evenYear)) commands.add(new HideNpcCommand(seat.npc()));
        commands.add(new HideNpcCommand("governor"));
        for (var seat : cast) {
            var mark = seat.waypoint();
            var pos = mark.position();
            commands.add(new SpawnActorCommand(seat.npc(), seat.npc(), pos.x, pos.y, pos.z, false, mark.yaw(), null));
        }
        if (evenYear) {
            commands.add(new AnimateCommand("maru", "luau_bench", true));
            commands.add(new AnimateCommand("penny", "ledge_play", true));
        }
        double[] wide = com.stardew.craft.festival.LuauLayout.wideCamera(evenYear);
        commands.add(new CameraCommand(wide[0], wide[1], wide[2], (float) wide[3], (float) wide[4], false, 0));
        commands.add(new MusicCommand("OCEAN_AMBIENCE"));
        commands.add(new FadeCommand(false, 20));
        commands.add(new PauseCommand(40));
        commands.add(new FaceActorCommand("lewis", 90.0F, null));
        commands.add(new PauseCommand(5));
        commands.add(new FaceActorCommand("lewis", 0.0F, null));
        commands.add(new PauseCommand(5));
        commands.add(new FaceActorCommand("lewis", -90.0F, null));
        commands.add(new PauseCommand(5));
        commands.add(new FaceActorCommand("lewis", 0.0F, null));
        commands.add(new SpeakCommand("lewis", evenYear ? "event.luau.main.lewis_intro_y2" : "event.luau.main.lewis_intro"));
        commands.add(new PauseCommand(20));
        commands.add(new FaceActorCommand("lewis", 90.0F, null));
        commands.add(new PauseCommand(10));
        commands.add(new SpeakCommand("lewis", evenYear ? "event.luau.main.lewis_invite_y2" : "event.luau.main.lewis_invite"));
        commands.add(new PauseCommand(10));
        commands.add(new SpeakCommand("governor", evenYear ? "event.luau.main.governor_accept_y2" : "event.luau.main.governor_accept"));
        commands.add(new StopMusicCommand());
        commands.add(new PauseCommand(10));
        double[] pot = com.stardew.craft.festival.LuauLayout.potCamera(evenYear);
        double[] soup = com.stardew.craft.festival.LuauLayout.soupFront(evenYear);
        commands.add(new SimultaneousCommand(List.of(
            new CameraCommand(pot[0], pot[1], pot[2], (float) pot[3], (float) pot[4], false, 40),
            new MoveActorCommand("governor", soup[0], soup[1], soup[2], 40, false, null)
        )));
        commands.add(new FaceActorCommand("governor", 0.0F, null));
        commands.add(new PauseCommand(20));
        commands.add(new PlaySoundCommand("stardewcraft:dwop", 1.0F, 1.0F));
        commands.add(new PauseCommand(20));
        commands.add(new AnimateCommand("governor", "luau_taste", false));
        commands.add(new PauseCommand(22));
        commands.add(new PlaySoundCommand("stardewcraft:siptea", 1.0F, 1.0F));
        commands.add(new PauseCommand(20));
        commands.add(new PlaySoundCommand("stardewcraft:gulp", 1.0F, 1.0F));
        commands.add(new PauseCommand(28));
        commands.add(new AnimateCommand("governor", "idle", true));
        commands.add(new SpeakCommand("governor", "event.luau.main.governor_after_drink"));
        commands.add(new PauseCommand(6));
    }

    private static void addReaction(List<EventCommand> commands, int reaction) {
        switch (reaction) {
            case 6 -> addShortsReaction(commands);
            case 5 -> addMissingIngredientReaction(commands);
            case 4 -> addBestReaction(commands);
            case 3 -> addGoodReaction(commands);
            case 2 -> addNeutralReaction(commands);
            case 1 -> addBadReaction(commands);
            default -> addWorstReaction(commands);
        }
    }

    private static void addShortsReaction(List<EventCommand> commands) {
        commands.add(new PauseCommand(20));
        commands.add(new MusicCommand("OCEAN_AMBIENCE"));
        commands.add(new SpeakCommand("governor", "event.luau.reaction6.governor_tangy"));
        commands.add(new PauseCommand(12));
        commands.add(new EmoteCommand("governor", "question"));
        commands.add(new SpeakCommand("governor", "event.luau.reaction6.governor_bowl"));
        commands.add(new PauseCommand(10));
        commands.add(new PlaySoundCommand("stardewcraft:slimehit", 1.0F, 1.0F));
        commands.add(new JumpCommand("governor", 0.5));
        commands.add(new PauseCommand(10));
        commands.add(new JumpCommand("lewis", 0.5));
		commands.add(new TextAboveHeadCommand("lewis", "event.luau.reaction6.lewis_head", 20, 0.0));
        commands.add(new JumpCommand("marnie", 0.5));
		commands.add(new TextAboveHeadCommand("marnie", "event.luau.reaction6.marnie_head", 20, 0.0));
        commands.add(new ShakeActorCommand("governor", 40, 0.08));
        commands.add(new EmoteCommand("governor", "angry"));
        commands.add(new PauseCommand(10));
        commands.add(new SpeakCommand("governor", "event.luau.reaction6.governor_outrage"));
        commands.add(new PauseCommand(12));
        commands.add(new PlaySoundCommand("stardewcraft:throw_down_item", 1.0F, 1.0F));
        commands.add(new EventCommand() {
            @Override public void start(EventPlayer scene) {
                var governor = scene.getActor("governor");
                if (governor == null) return;
                // Original luauShorts sprite arcs west and a tile toward the audience.
                var shorts = new net.minecraft.world.entity.item.ItemEntity(governor.level(),
                        governor.getX(), governor.getY() + 1.2, governor.getZ(),
                        new net.minecraft.world.item.ItemStack(com.stardew.craft.item.ModItems.LUCKY_PURPLE_SHORTS.get()));
                shorts.setDeltaMovement(-0.15, 0.20, 0.075);
                shorts.setNeverPickUp();
                ((net.minecraft.client.multiplayer.ClientLevel) governor.level()).putNonPlayerEntity(shorts.getId(), shorts);
                scene.registerActor("luau_shorts", shorts);
            }
            @Override public void tick(EventPlayer scene) {}
            @Override public boolean isComplete() { return true; }
        });
        commands.add(new PauseCommand(10));
        commands.add(new JumpCommand("lewis", 0.5));
        commands.add(new PauseCommand(20));
        commands.add(new SpeakCommand("governor", "event.luau.reaction6.governor_sick"));
        commands.add(new FadeCommand(true, 8));
        commands.add(new WarpCommand("governor", -100.0, 60.0, -100.0, false, null));
        commands.add(new PlaySoundCommand("stardewcraft:slimedead", 1.0F, 1.0F));
        commands.add(camera(com.stardew.craft.festival.LuauLayout.wideCamera(evenYear()), 0));
        commands.add(new FadeCommand(false, 8));
        commands.add(new PauseCommand(20));
        commands.add(new FaceActorCommand("lewis", 0.0F, null));
        commands.add(new SpeakCommand("lewis", "event.luau.reaction6.lewis_private"));
        commands.add(new PauseCommand(10));
        commands.add(new EmoteCommand("lewis", "angry"));
        commands.add(new SpeakCommand("lewis", "event.luau.reaction6.lewis_home"));
        commands.add(new PauseCommand(10));
        commands.add(new FadeCommand(true, 20));
        commands.add(new MessageCommand("event.luau.reaction6.message_prank"));
        commands.add(new PauseCommand(10));
        commands.add(new MessageCommand("event.luau.message.home"));
    }

    private static void addMissingIngredientReaction(List<EventCommand> commands) {
        commands.add(new EmoteCommand("governor", "pause"));
        commands.add(new PauseCommand(8));
        commands.add(new SpeakCommand("governor", "event.luau.reaction5.governor"));
        commands.add(new EmoteCommand("lewis", "sad"));
        addLewisDrinks(commands);
        commands.add(new SpeakCommand("lewis", "event.luau.reaction5.lewis_bland"));
        commands.add(new PauseCommand(20));
        commands.add(new SpeakCommand("lewis", "event.luau.reaction5.lewis_thanks"));
        commands.add(new PauseCommand(10));
        commands.add(new FaceActorCommand("lewis", 0.0F, null));
        commands.add(new SpeakCommand("lewis", "event.luau.reaction5.lewis_wants"));
        addSoupQueue(commands);
        commands.add(new MessageCommand("event.luau.reaction5.message"));
        commands.add(new PauseCommand(10));
        commands.add(new MessageCommand("event.luau.message.home"));
    }

    private static void addBestReaction(List<EventCommand> commands) {
        commands.add(new EmoteCommand("governor", "exclamation"));
        commands.add(new PauseCommand(12));
        commands.add(new ShakeActorCommand("governor", 20, 0.08));
        commands.add(new JumpCommand("governor", 0.5));
        commands.add(new PauseCommand(16));
        commands.add(new MusicCommand("SETTLINGIN"));
        commands.add(new SpeakCommand("governor", "event.luau.reaction4.governor"));
        commands.add(new ShakeActorCommand("governor", 100, 0.06));
        commands.add(new AnimateCommand("governor", "luau_taste", true));
        commands.add(new PauseCommand(16));
        addLewisDrinks(commands);
        commands.add(new SpeakCommand("lewis", "event.luau.reaction4.lewis_delicious"));
        commands.add(new PauseCommand(10));
        commands.add(new FaceActorCommand("lewis", 0.0F, null));
        commands.add(new SpeakCommand("lewis", "event.luau.reaction4.lewis_wonderful"));
        addSoupQueue(commands);
        commands.add(new MessageCommand("event.luau.reaction4.message"));
        commands.add(new PauseCommand(10));
        commands.add(new MessageCommand("event.luau.message.home"));
    }

    private static void addGoodReaction(List<EventCommand> commands) {
        commands.add(new EmoteCommand("governor", "happy"));
        commands.add(new PauseCommand(8));
        commands.add(new MusicCommand("JAUNTY"));
        commands.add(new SpeakCommand("governor", "event.luau.reaction3.governor"));
        addLewisDrinks(commands);
        commands.add(new SpeakCommand("lewis", "event.luau.reaction3.lewis_tasty"));
        commands.add(new PauseCommand(10));
        commands.add(new FaceActorCommand("lewis", 0.0F, null));
        commands.add(new SpeakCommand("lewis", "event.luau.reaction3.lewis_wants"));
        addSoupQueue(commands);
        commands.add(new MessageCommand("event.luau.reaction3.message"));
        commands.add(new PauseCommand(10));
        commands.add(new MessageCommand("event.luau.message.home"));
    }

    private static void addNeutralReaction(List<EventCommand> commands) {
        commands.add(new PauseCommand(8));
        commands.add(new MusicCommand("OCEAN_AMBIENCE"));
        commands.add(new SpeakCommand("governor", "event.luau.reaction2.governor"));
        commands.add(new EmoteCommand("lewis", "sad"));
        addLewisDrinks(commands);
        commands.add(new SpeakCommand("lewis", "event.luau.reaction2.lewis"));
        commands.add(new PauseCommand(10));
        commands.add(new FaceActorCommand("lewis", 0.0F, null));
        commands.add(new SpeakCommand("lewis", "event.luau.reaction2.lewis_wants"));
        addSoupQueue(commands);
        commands.add(new MessageCommand("event.luau.reaction2.message"));
        commands.add(new PauseCommand(10));
        commands.add(new MessageCommand("event.luau.message.home"));
    }

    private static void addBadReaction(List<EventCommand> commands) {
        commands.add(new EmoteCommand("governor", "sad"));
        commands.add(new PauseCommand(8));
        commands.add(new MusicCommand("OCEAN_AMBIENCE"));
        commands.add(new SpeakCommand("governor", "event.luau.reaction1.governor"));
        commands.add(new EmoteCommand("lewis", "sad"));
        addLewisDrinks(commands);
        commands.add(new SpeakCommand("lewis", "event.luau.reaction1.lewis_yuck"));
        commands.add(new PauseCommand(10));
        commands.add(new FaceActorCommand("lewis", 0.0F, null));
        commands.add(new SpeakCommand("lewis", "event.luau.reaction1.lewis_wants"));
        addSoupQueue(commands);
        commands.add(new MessageCommand("event.luau.reaction1.message"));
        commands.add(new PauseCommand(10));
        commands.add(new MessageCommand("event.luau.message.home"));
    }

    private static void addWorstReaction(List<EventCommand> commands) {
        commands.add(new PauseCommand(10));
        commands.add(new ShakeActorCommand("governor", 40, 0.08));
        commands.add(new EmoteCommand("governor", "angry"));
        commands.add(new PauseCommand(10));
        commands.add(new SpeakCommand("governor", "event.luau.reaction0.governor_vile"));
        commands.add(new JumpCommand("lewis", 0.5));
        commands.add(new PauseCommand(16));
        commands.add(new SpeakCommand("governor", "event.luau.reaction0.governor_lie_down"));
        commands.add(new FadeCommand(true, 12));
        commands.add(new PauseCommand(20));
        commands.add(new WarpCommand("governor", -100.0, 60.0, -100.0, false, null));
        commands.add(new PlaySoundCommand("stardewcraft:slimedead", 1.0F, 1.0F));
        commands.add(camera(com.stardew.craft.festival.LuauLayout.wideCamera(evenYear()), 0));
        commands.add(new FadeCommand(false, 8));
        commands.add(new PauseCommand(20));
        commands.add(new FaceActorCommand("lewis", 0.0F, null));
        commands.add(new SpeakCommand("lewis", "event.luau.reaction0.lewis_ashamed"));
        commands.add(new PauseCommand(10));
        commands.add(new EmoteCommand("lewis", "angry"));
        commands.add(new SpeakCommand("lewis", "event.luau.reaction0.lewis_home"));
        commands.add(new PauseCommand(10));
        commands.add(new FadeCommand(true, 20));
        commands.add(new MessageCommand("event.luau.reaction0.message"));
        commands.add(new PauseCommand(10));
        commands.add(new MessageCommand("event.luau.message.home"));
    }

    // Event.MoveToSoup starts five independent routes while the final fade begins.
    private static void addSoupQueue(List<EventCommand> commands) {
        commands.add(new FaceActorCommand("marnie", 180.0F, null));
        commands.add(new EventCommand() {
            @Override public void start(EventPlayer player) {
                if (evenYear()) {
                    approach(player, "pierre", 47, 110);
                    approach(player, "pam", 55, 105, 51, 105, 51, 107);
                    approach(player, "abigail", 46, 112, 46, 107);
                    approach(player, "alex", 54, 112, 54, 111);
                    approach(player, "gus", 48, 111);
                } else {
                    approach(player, "gus", 57, 113, 62, 113);
                    approach(player, "jodi", 64, 111);
                    approach(player, "clint", 67, 105, 66, 105, 66, 110, 64, 110);
                    approach(player, "emily", 58, 111);
                    approach(player, "pam", 55, 107, 62, 107);
                }
            }
            @Override public void tick(EventPlayer player) {}
            @Override public boolean isComplete() { return true; }
        });
        commands.add(new PauseCommand(20));
        commands.add(new FadeCommand(true, 20));
    }

    private static void approach(EventPlayer player, String actor, int... cells) {
        List<EventCommand> path = new ArrayList<>();
        for (int i = 0; i < cells.length; i += 2) {
            path.add(new MoveActorCommand(actor, cells[i] + 0.5, 60, cells[i + 1] + 0.5, 0, false));
        }
        player.startActorMotion(actor, new SceneSequenceCommand(path));
    }

    private static void addLewisDrinks(List<EventCommand> commands) {
        commands.add(new PauseCommand(8));
        double[] front = com.stardew.craft.festival.LuauLayout.soupFront(evenYear());
        var mayor = com.stardew.craft.festival.LuauLayout.mainEvent(evenYear()).stream()
                .filter(seat -> seat.npc().equals("lewis")).findFirst().orElseThrow();
        commands.add(new MoveActorCommand("lewis", front[0] + 4, mayor.y(), mayor.z() + 0.5, 30, false, null));
        commands.add(new SimultaneousCommand(List.of(
            // Lewis steps round to the east side of the pot to taste
            new MoveActorCommand("lewis", front[0] + 4, 60.0, front[2] + 2, 50, false, null),
            camera(com.stardew.craft.festival.LuauLayout.potCamera(evenYear()), 30)
        )));
        commands.add(new PauseCommand(10));
        commands.add(new FaceActorCommand("lewis", 90.0F, null));
        commands.add(new SetActorOutfitCommand("lewis", "luau"));
        commands.add(new AnimateCommand("lewis", "luau_taste", false));
        commands.add(new PauseCommand(16));
        commands.add(new PlaySoundCommand("stardewcraft:gulp", 1.0F, 1.0F));
        commands.add(new PauseCommand(12));
        commands.add(new PlaySoundCommand("stardewcraft:gulp", 1.0F, 1.0F));
        commands.add(new PauseCommand(20));
        commands.add(new AnimateCommand("lewis", "idle", true));
        commands.add(new SetActorOutfitCommand("lewis", ""));
    }

}
