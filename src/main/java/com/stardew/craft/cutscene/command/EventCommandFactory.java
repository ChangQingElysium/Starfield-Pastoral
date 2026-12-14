package com.stardew.craft.cutscene.command;

import com.google.gson.JsonArray;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

/**
 * Creates {@link EventCommand} instances from JSON command objects.
 */
public final class EventCommandFactory {

    private static final Logger LOGGER = LogUtils.getLogger();

    private EventCommandFactory() {}

    static BlockState sceneBlockState(String definition) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), definition, false).blockState();
        } catch (CommandSyntaxException e) {
            throw new IllegalArgumentException("Invalid cutscene block state " + definition, e);
        }
    }

    /**
     * Parse a single JSON command object into an EventCommand.
     * Returns null for unknown/comment commands.
     */
    public static EventCommand create(JsonObject obj) {
        String cmd = obj.get("cmd").getAsString();

        if (cmd.indexOf(':') > 0) {
            ResourceLocation id = ResourceLocation.tryParse(cmd);
            if (id == null) {
                LOGGER.warn("Invalid namespaced event command: {}", cmd);
                return null;
            }
            JsonObject data = obj.deepCopy();
            data.remove("cmd");
            EventCommand custom = com.stardew.craft.api.v1.cutscene.StardewCutsceneCommands.create(id, data);
            if (custom == null) LOGGER.warn("Unknown namespaced event command: {}", cmd);
            return custom;
        }

        return switch (cmd) {
            case "console_puff" -> new EventCommand() {
                @Override public void start(com.stardew.craft.cutscene.runtime.EventPlayer scene) {
                    com.stardew.craft.client.render.TVScreenOverlayRenderer.consolePuff(scene, getBool(obj, "right", false));
                }
                @Override public void tick(com.stardew.craft.cutscene.runtime.EventPlayer scene) {}
                @Override public boolean isComplete() { return true; }
            };
            case "abigail_mine_bats" -> new com.stardew.craft.client.cutscene.AbigailMineBats(getBool(obj, "swarm", false));
            case "abigail_spirit_board" -> new com.stardew.craft.client.cutscene.AbigailSpiritBoard.Cue(
                    getString(obj, "phase", "place"), new net.minecraft.world.phys.Vec3(
                            getDouble(obj, "x", 0), getDouble(obj, "y", 0), getDouble(obj, "z", 0)));
            case "abigail_arcade" -> new AbigailArcadeCommand(obj);
            case "sam_street_skate" -> new SamStreetSkateCommand(
                    getBool(obj, "loose", false), obj.getAsJsonArray("route"));
            case "sebastian_ride_map" -> new com.stardew.craft.client.cutscene.SebastianNightRide(
                    obj.get("map").getAsString().equals("road"));
            case "harvey_dinner_setting" -> new HarveyDinnerSetting(obj.get("phase").getAsString());
            case "maru_comet" -> new com.stardew.craft.client.cutscene.MaruComet();
            case "maru_stars" -> new com.stardew.craft.client.cutscene.MaruObservatorySky();
            case "maru_drop_sample" -> new com.stardew.craft.client.cutscene.MaruClinicSample();
            case "sam_snack_egg" -> new EventCommand() {
                @Override public void start(com.stardew.craft.cutscene.runtime.EventPlayer player) {
                    if (getBool(obj, "clear", false)) com.stardew.craft.client.cutscene.SamSnackEgg.clear();
                    else com.stardew.craft.client.cutscene.SamSnackEgg.drop(new net.minecraft.world.phys.Vec3(
                            getDouble(obj, "x", 0), getDouble(obj, "y", 0), getDouble(obj, "z", 0)));
                }
                @Override public void tick(com.stardew.craft.cutscene.runtime.EventPlayer player) {}
                @Override public boolean isComplete() { return true; }
            };
            case "record_dialogue_answer" -> new RecordDialogueAnswerCommand(obj.get("id").getAsString());
            case "add_conversation_topic" -> new AddConversationTopicCommand(
                    obj.get("id").getAsString(), getInt(obj, "days", 4));
            case "queue_npc_dialogue" -> new QueueNpcDialogueCommand(obj.get("npc").getAsString(),
                    obj.get("text").getAsString(), getBool(obj, "apply_on_skip", true));
            case "sam_beach_stage" -> new SamBeachStageCommand(getBool(obj, "visible", true),
                    new net.minecraft.world.phys.Vec3(getDouble(obj, "x", 0),
                            getDouble(obj, "y", 0), getDouble(obj, "z", 0)));
            case "wait_for_parrot_crew" -> new WaitForParrotCrewCommand(obj.get("site").getAsString());
            case "lock_player"   -> new LockPlayerCommand();
            case "unlock_player" -> new UnlockPlayerCommand();
            case "pause"         -> new PauseCommand(obj.get("ticks").getAsInt());
            case "skippable"     -> new SkippableCommand();
            case "unskippable"   -> new SkippableCommand(false);
            case "end"           -> new EndCommand();
            case "comment"       -> null; // skip comments

            case "spawn_actor"   -> new SpawnActorCommand(
                    obj.get("actor").getAsString(),
                    obj.get("npc_id").getAsString(),
                    getDouble(obj, "x", 0),
                    getDouble(obj, "y", 0),
                    getDouble(obj, "z", 0),
                    getBool(obj, "relative", false),
                    getFloat(obj, "facing", 0),
                    getString(obj, "anchor", null),
                    getString(obj, "target_anchor", null)
            );
            case "set_actor_outfit" -> new SetActorOutfitCommand(obj.get("actor").getAsString(),
                    obj.get("outfit").getAsString());
            case "hide_shadow" -> new HideActorShadowCommand(obj.get("actor").getAsString(), getBool(obj, "hidden", true));
            case "hold_museum_find" -> new SetActorHandCommand(obj.get("actor").getAsString(),
                    com.stardew.craft.cutscene.runtime.PreconditionEvaluator::firstMuseumDonation);
            case "set_actor_hand" -> new SetActorHandCommand(obj.get("actor").getAsString(),
                    net.minecraft.resources.ResourceLocation.parse(obj.get("item").getAsString()));
            case "remove_actor"  -> new RemoveActorCommand(obj.get("actor").getAsString());
            case "move_player"   -> new MovePlayerCommand(
                    getDouble(obj, "x", 0),
                    getDouble(obj, "y", 0),
                    getDouble(obj, "z", 0),
                    obj.get("ticks").getAsInt(),
                    getBool(obj, "relative", false),
                    getString(obj, "anchor", null)
            );
            case "junimo_broadcast" -> new com.stardew.craft.client.render.TVScreenOverlayRenderer.JunimoBroadcast();
            case "scene_sam_show" -> new SceneLocationCommand("scene_sam_show", null);
            case "scene_spouse_porch" -> new SceneLocationCommand("scene_spouse_porch", "spouse_porch");
            case "scene_farm_spawn" -> new SceneLocationCommand("scene_farm_spawn", "farm_spawn");
            case "scene_location" -> {
                List<net.minecraft.core.BlockPos> visible = new ArrayList<>();
                if (obj.has("visible_blocks")) {
                    for (var point : obj.getAsJsonArray("visible_blocks")) {
                        var coords = point.getAsJsonArray();
                        visible.add(new net.minecraft.core.BlockPos(coords.get(0).getAsInt(),
                                coords.get(1).getAsInt(), coords.get(2).getAsInt()));
                    }
                }
                yield new SceneLocationCommand(obj.get("x").getAsDouble(), obj.get("y").getAsDouble(),
                        obj.get("z").getAsDouble(), visible);
            }
            case "place_player"  -> new PlacePlayerCommand(
                    getDouble(obj, "x", 0),
                    getDouble(obj, "y", 0),
                    getDouble(obj, "z", 0),
                    getFloat(obj, "yaw", 0),
                    getFloat(obj, "pitch", 0)
            );

            case "move_actor"    -> new MoveActorCommand(
                    obj.get("actor").getAsString(),
                    getDouble(obj, "x", 0),
                    getDouble(obj, "y", 0),
                    getDouble(obj, "z", 0),
                    getInt(obj, "ticks", 0),
                    getBool(obj, "relative", true),
                    getString(obj, "anchor", null)
            ).atSourceSpeed(getInt(obj, "source_speed", 0));
            case "navigate_actor" -> new NavigateActorCommand(
                    obj.get("actor").getAsString(),
                    getDouble(obj, "x", 0),
                    getDouble(obj, "y", 0),
                    getDouble(obj, "z", 0),
                    getBool(obj, "relative", false),
                    getDouble(obj, "speed", 0.0D),
                    getString(obj, "anchor", null)
            ).atSourceSpeed(getInt(obj, "source_speed", 0));
            case "face_actor"    -> new FaceActorCommand(
                    obj.get("actor").getAsString(),
                    obj.has("yaw") ? obj.get("yaw").getAsFloat() : null,
                    obj.has("face_actor") ? obj.get("face_actor").getAsString() : null,
                    getBool(obj, "relative", false), getString(obj, "target_anchor", null)
            );
            case "concert_bus_doors" -> new ConcertBusDoorCommand(obj.get("open").getAsBoolean());
            case "enter_concert_bus" -> new EnterConcertBusCommand(obj.get("actor").getAsString(), obj.get("slot").getAsInt());
            case "concert_performance" -> new ConcertPerformanceCommand(obj);
            case "close_player_eyes" -> new ClosePlayerEyesCommand(obj.get("actor").getAsString(), obj.get("ticks").getAsInt());
            case "animate"       -> new AnimateCommand(
                    obj.get("actor").getAsString(),
                    obj.get("anim").getAsString(),
                    getBool(obj, "loop", false), getDouble(obj, "cycle_seconds", 0), getDouble(obj, "hold_at_seconds", -1),
                    getDouble(obj, "blend_seconds", 0)
            );
            case "hide_npc"      -> new HideNpcCommand(obj.get("npc_id").getAsString());

            case "camera"        -> {
                if (obj.has("action") && "reset".equals(obj.get("action").getAsString())) {
                    yield new CameraResetCommand();
                }
                yield new CameraCommand(
                        getDouble(obj, "x", 0),
                        getDouble(obj, "y", 0),
                        getDouble(obj, "z", 0),
                        getFloat(obj, "yaw", 0),
                        getFloat(obj, "pitch", 30),
                        getBool(obj, "relative", false),
                        getInt(obj, "ticks", 0),
                        getString(obj, "anchor", null),
                        getString(obj, "target_anchor", null), getBool(obj, "background", false)
                );
            }

            case "speak"         -> new SpeakCommand(
                    obj.get("npc_id").getAsString(),
                    sceneText(obj), getString(obj, "requires_flag", null), getBool(obj, "anonymous", false)
            );
            case "object_dialogue" -> new ObjectDialogueCommand(sceneText(obj));

            case "egg_festival_players" -> new EggFestivalPlayersCommand(
                    getString(obj, "action", "spawn_lineup"),
                    getInt(obj, "ticks", 60)
            );

            case "egg_festival_speak" -> new EggFestivalSpeakCommand(
                    getString(obj, "npc_id", "lewis"),
                    getString(obj, "mode", "winner"),
                    getString(obj, "text", ""),
                    getString(obj, "player_text", ""),
                    getString(obj, "npc_text", "")
            );

            case "ice_fishing_speak" -> new IceFishingSpeakCommand(
                    getString(obj, "npc_id", "lewis"),
                    getString(obj, "mode", "winner"),
                    getString(obj, "text", ""),
                    getString(obj, "player_text", ""),
                    getString(obj, "npc_text", "")
            );
			case "ice_fishing_message" -> new IceFishingMessageCommand(
					getString(obj, "winner_text", "event.festival_of_ice.message.won"),
					getString(obj, "other_text", "event.festival_of_ice.message.not_won")
			);

            case "wait_for_other_players" -> new WaitForOtherPlayersCommand(obj.get("gate").getAsString());
            case "egg_festival_stage" -> new EggFestivalStageCommand(
                    getString(obj, "stage", "main"),
                    getInt(obj, "ticks", 10)
            );

            case "flower_dance_stage" -> new FlowerDanceStageCommand(
                    getString(obj, "stage", "main"),
                    getInt(obj, "ticks", 10)
            );

            case "moonlight_jellies_stage" -> new MoonlightJelliesStageCommand(
                    getString(obj, "stage", "release"),
                    getInt(obj, "ticks", 10)
            );

            case "krobus_cove" -> new KrobusCoveCommand(
                    obj.get("action").getAsString(),
                    new net.minecraft.world.phys.Vec3(getDouble(obj, "x", 0), getDouble(obj, "y", 0), getDouble(obj, "z", 0)),
                    getInt(obj, "ticks", 1), getString(obj, "rider", ""), getDouble(obj, "lift", 0),
                    getBool(obj, "wake", false)
            );

            case "flower_dance_dancers" -> new FlowerDanceDancersCommand(
                    getString(obj, "action", "spawn"),
                    getInt(obj, "ticks", 220)
            );

            case "choose_marnie_portrait", "choose_penny_bedroom", "first_painting_prize", "stardew_hero_prize", "joja_soda_prize" -> new EventCommand() {
                @Override public void start(EventPlayer player) {
                    player.sendServerAction(obj.get("cmd").getAsString(), getString(obj, "style", ""));
                }
                @Override public void tick(EventPlayer player) {}
                @Override public boolean isComplete() { return true; }
            };
            case "show_leah_painting" -> new ShowLeahPaintingCommand(scenePosition(obj), getFloat(obj, "yaw", 0), getFloat(obj, "scale", 1));
            case "sam_boombox_prize" -> new EventCommand() {
                @Override public void start(EventPlayer player) { player.sendServerAction("sam_boombox_prize", ""); }
                @Override public void tick(EventPlayer player) {}
                @Override public boolean isComplete() { return true; }
            };
            case "emily_outfit" -> new EmilyOutfitCommand();
            case "egg_hunt_prize" -> new EggHuntPrizeCommand();
            case "ice_fishing_prize" -> new IceFishingPrizeCommand();
            case "egg_festival_finish" -> new EggFestivalFinishCommand();

            case "luau_main_event" -> new LuauMainEventCommand(
                    getInt(obj, "reaction", 2)
            );

            case "winter_star_stage" -> new WinterStarStageCommand(
                    getString(obj, "action", "")
            );

            case "wait_for_floor" -> new WaitForFloorCommand(obj.get("anchor").getAsString());
            case "fade"          -> new FadeCommand(
                    "out".equals(getString(obj, "mode", "out")),
                    getInt(obj, "ticks", 20)
            );

            case "emote"         -> new EmoteCommand(
                    obj.get("actor").getAsString(),
                    obj.get("emote").getAsString()
            );
            case "position_offset" -> new EventCommand() {
                private final String actor = obj.get("actor").getAsString();
                private double x, z;
                private final int duration = getInt(obj, "ticks", 0);
                private int elapsed;
                private double applied;
                @Override public void start(com.stardew.craft.cutscene.runtime.EventPlayer player) {
                    elapsed = 0;
                    applied = 0;
                    x = getDouble(obj, "x", 0);
                    z = getDouble(obj, "z", 0);
                    if (obj.has("towards_actor")) {
                        var from = player.getActor(actor);
                        var to = player.getActor(obj.get("towards_actor").getAsString());
                        if (from != null && to != null) {
                            var line = to.position().subtract(from.position()).multiply(1, 0, 1).normalize()
                                    .scale(getDouble(obj, "distance", 0));
                            x = line.x;
                            z = line.z;
                        }
                    }
                    if (duration <= 0) player.offsetActor(actor, x, z);
                }
                @Override public void tick(com.stardew.craft.cutscene.runtime.EventPlayer player) {
                    if (isComplete()) return;
                    double t = ++elapsed / (double) duration;
                    double eased = t * t * (3 - 2 * t);
                    player.offsetActor(actor, x * (eased - applied), z * (eased - applied));
                    applied = eased;
                }
                @Override public boolean isComplete() { return elapsed >= duration; }
            };
            case "swim_actor" -> new SwimActorCommand(obj.get("actor").getAsString(),
                    new net.minecraft.world.phys.Vec3(obj.get("x").getAsDouble(), obj.get("y").getAsDouble(),
                            obj.get("z").getAsDouble()), obj.get("ticks").getAsInt());
            case "frog_tank_escape" -> new FrogTankEscapeCommand();
            case "actor_transfer" -> new ActorTransferCommand(obj.get("actor").getAsString(),
                    scenePosition(obj), obj.get("ticks").getAsInt(), getDouble(obj, "lift", 0));
            case "leah_fruit_lift" -> new LeahFruitLiftCommand(obj.get("raise").getAsBoolean());
            case "jump"          -> new JumpCommand(
                    obj.get("actor").getAsString(),
                    getDouble(obj, "strength", 0.5), getBool(obj, "sound", true),
                    getDouble(obj, "step_x", 0), getInt(obj, "step_ticks", 0), getFloat(obj, "visual_height", 0)
            );
            case "haley_bracelet_search" -> new com.stardew.craft.client.cutscene.HaleyBraceletSearch(
                    new net.minecraft.world.phys.Vec3(obj.get("x").getAsDouble(),obj.get("y").getAsDouble(),obj.get("z").getAsDouble()));
            case "haley_darkroom" -> new com.stardew.craft.client.cutscene.HaleyDarkroom.Cue(
                    com.stardew.craft.client.cutscene.HaleyDarkroom.Phase.valueOf(obj.get("phase").getAsString().toUpperCase(java.util.Locale.ROOT)));
            case "haley_photography" -> new com.stardew.craft.client.cutscene.HaleyPhotography(
                    com.stardew.craft.client.cutscene.HaleyPhotography.Cue.valueOf(obj.get("phase").getAsString().toUpperCase(java.util.Locale.ROOT)));
            case "haley_jar" -> new com.stardew.craft.client.cutscene.HaleyJarScene.Cue(
                    com.stardew.craft.client.cutscene.HaleyJarScene.Phase.valueOf(obj.get("phase").getAsString().toUpperCase(java.util.Locale.ROOT)));
            case "harvey_balloon" -> new com.stardew.craft.client.cutscene.HarveyBalloonScene(
                    obj.get("phase").getAsString());
            case "harvey_flyby" -> new com.stardew.craft.client.cutscene.HarveyRadioScene();
            case "alex_dinner" -> new com.stardew.craft.client.cutscene.AlexDinnerScene.Cue(
                    com.stardew.craft.client.cutscene.AlexDinnerScene.Phase.valueOf(obj.get("phase").getAsString().toUpperCase(java.util.Locale.ROOT)));
            case "light_grandpa_candles" -> new com.stardew.craft.client.render.GrandpaCandles();
            case "ceremony_staff" -> new com.stardew.craft.client.cutscene.JojaCeremonyStaff(getBool(obj, "presenting", false));
            case "ceremony_balloons" -> new com.stardew.craft.client.cutscene.TownCeremonyBalloons(getBool(obj, "joja", false));
            case "grandpa_dream" -> new com.stardew.craft.client.cutscene.GrandpaDream(
                    com.stardew.craft.client.cutscene.GrandpaDream.Phase.valueOf(obj.get("phase").getAsString().toUpperCase(java.util.Locale.ROOT)));
            case "alex_music_box_memory" -> new com.stardew.craft.client.cutscene.AlexMusicBoxMemory();
            case "alex_gridball" -> new com.stardew.craft.client.cutscene.AlexBeachGridball.Cue(getBool(obj, "launch", false));
            case "gus_sauce" -> new com.stardew.craft.client.cutscene.GusSauceScene.Cue(obj.get("action").getAsString());
            case "marnie_barn", "stadium" -> new TemporaryRoomCommand(new net.minecraft.core.BlockPos(
                    obj.get("x").getAsInt(), obj.get("y").getAsInt(), obj.get("z").getAsInt()), cmd);
            case "jas_gift" -> new com.stardew.craft.client.cutscene.JasGiftScene.Cue(
                    getString(obj, "state", "clear"), getDouble(obj, "x", 0), getDouble(obj, "y", 0), getDouble(obj, "z", 0));
            case "george_gifts" -> new com.stardew.craft.client.cutscene.GeorgeGiftParcels.Cue(getBool(obj, "open", false));
            case "camp_tent" -> new com.stardew.craft.client.cutscene.EmilyCampingTent.Cue(
                    obj.get("action").getAsString());
            case "emily_therapy_curtain" -> new EventCommand() {
                @Override public void start(com.stardew.craft.cutscene.runtime.EventPlayer player) {
                    com.stardew.craft.client.cutscene.EmilyTherapyCurtain.setOpen(
                            obj.get("open").getAsBoolean(), obj.has("initial") && obj.get("initial").getAsBoolean());
                }
                @Override public void tick(com.stardew.craft.cutscene.runtime.EventPlayer player) {}
                @Override public boolean isComplete() { return true; }
            };
            case "emily_parrot" -> new EventCommand() {
                @Override public void start(com.stardew.craft.cutscene.runtime.EventPlayer player) {
                    com.stardew.craft.client.cutscene.EmilyRescuedParrot.cue(player, obj.get("action").getAsString());
                }
                @Override public void tick(com.stardew.craft.cutscene.runtime.EventPlayer player) {}
                @Override public boolean isComplete() { return true; }
            };
            case "departure_parrot" -> new EventCommand() {
                @Override public void start(com.stardew.craft.cutscene.runtime.EventPlayer player) {
                    com.stardew.craft.client.gingerisland.DepartureParrot.cue(player, obj.get("action").getAsString());
                }
                @Override public void tick(com.stardew.craft.cutscene.runtime.EventPlayer player) {}
                @Override public boolean isComplete() { return true; }
            };
            case "leo_shore_fish" -> new EventCommand() {
                @Override public void start(com.stardew.craft.cutscene.runtime.EventPlayer player) {
                    // Optional "anchor": coordinates are offsets from that anchor's origin (zero when unset).
                    String anchor = getString(obj, "anchor", null);
                    com.stardew.craft.client.gingerisland.LeoShoreFish.start(
                            obj.get("x").getAsDouble() + com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.offsetX(anchor),
                            obj.get("y").getAsDouble() + com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.offsetY(anchor),
                            obj.get("z").getAsDouble() + com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.offsetZ(anchor));
                }
                @Override public void tick(com.stardew.craft.cutscene.runtime.EventPlayer player) {}
                @Override public boolean isComplete() { return true; }
            };
            case "hut_descend_ladder" -> new com.stardew.craft.client.gingerisland.LeoLadderDescent();
            case "hut_parrot_line" -> new EventCommand() {
                @Override public void start(com.stardew.craft.cutscene.runtime.EventPlayer player) {
                    com.stardew.craft.client.gingerisland.HutActors.parrotLine(obj.get("text").getAsString(), obj.get("ticks").getAsInt());
                }
                @Override public void tick(com.stardew.craft.cutscene.runtime.EventPlayer player) {}
                @Override public boolean isComplete() { return true; }
            };
            case "hut_actor_cue" -> new EventCommand() {
                @Override public void start(com.stardew.craft.cutscene.runtime.EventPlayer player) {
                    com.stardew.craft.client.gingerisland.HutActors.cue(obj.get("actor").getAsString());
                }
                @Override public void tick(com.stardew.craft.cutscene.runtime.EventPlayer player) {}
                @Override public boolean isComplete() { return true; }
            };
            case "play_sound"    -> new PlaySoundCommand(
                    obj.get("sound").getAsString(),
                    getFloat(obj, "volume", 1.0f),
                    getFloat(obj, "pitch", 1.0f), getInt(obj, "delay", 0)
            );
            case "door", "scene_door" -> new DoorCommand(
                    getInt(obj, "x", 0),
                    getInt(obj, "y", 0),
                    getInt(obj, "z", 0),
                    getBool(obj, "open", true), "scene_door".equals(obj.get("cmd").getAsString()), getString(obj,"anchor",null)
            );
            case "message"       -> new MessageCommand(obj.get("text").getAsString());
            case "add_quest"     -> new AddQuestCommand(obj.get("quest_id").getAsString());
            case "remove_quest"  -> new RemoveQuestCommand(obj.get("quest_id").getAsString());
            case "set_flag"      -> new SetFlagCommand(obj.get("flag").getAsString());
            case "grant_rusty_key" -> new GrantRustyKeyCommand();
            case "grant_magnifying_glass" -> new GrantMagnifyingGlassCommand();
            case "fund_alex_project" -> new FundAlexProjectCommand();
            case "deliver_cave_carrot" -> new DeliverCaveCarrotCommand();
            case "grant_emily_clothes" -> new GrantEmilyClothesCommand();
            case "grant_bear_knowledge" -> new GrantBearKnowledgeCommand();
            case "learn_fishing_basics" -> new LearnFishingBasicsCommand();
            case "mark_opened_sewer" -> new MarkOpenedSewerCommand();
            case "show_npc"      -> new ShowNpcCommand(obj.get("npc_id").getAsString());
            case "spawn_entity"  -> new SpawnEntityCommand(
                    obj.get("entity_type").getAsString(),
                    obj.get("tag").getAsString(),
                    getDouble(obj, "x", 0), getDouble(obj, "y", 0), getDouble(obj, "z", 0),
                    getInt(obj, "color", 0),
                    getFloat(obj, "facing", 0),
                    getString(obj, "anchor", null),
                    getString(obj, "target_anchor", null)
            );
            case "solarion_slide" -> new com.stardew.craft.client.cutscene.SolarionBoardGame(obj.get("slide").getAsInt());
            case "solarion_finale" -> new com.stardew.craft.client.cutscene.SolarionBoardGame.Finale(obj);
            case "screen_glow" -> new ScreenGlowCommand(getInt(obj, "color", 0), getBool(obj, "release", false));
            case "lost_junimo_stage" -> new com.stardew.craft.client.cutscene.LostJunimoFarewell(obj.get("stage").getAsString());
            case "screen_flash"  -> new ScreenFlashCommand(getInt(obj, "ticks", 4), getBool(obj, "white", false));

            // ── Layer 2: new commands ──

            case "raccoon_family_song" -> new com.stardew.craft.forest.RaccoonFamilySong();
            case "music"         -> new MusicCommand(obj.get("track").getAsString(), getBool(obj, "loop", true));
            case "stop_music"    -> new StopMusicCommand();
            case "spring_onion_demo" -> new SpringOnionDemoCommand(
                    SpringOnionDemoCommand.Stage.valueOf(obj.get("stage").getAsString().toUpperCase(java.util.Locale.ROOT)));
            case "aerobics_class" -> new com.stardew.craft.client.cutscene.HarveyAerobicsClass(obj);
            case "emily_dance" -> new com.stardew.craft.client.cutscene.EmilyDancePerformance(obj);
            case "emily_dream" -> new EmilyDreamCommand(EmilyDreamCommand.Phase.valueOf(obj.get("phase").getAsString().toUpperCase(java.util.Locale.ROOT)));
            case "marilda_launch" -> new MarildaLaunchCommand();
            case "marilda_sky_flight" -> new com.stardew.craft.client.cutscene.MarildaSkyFlight();
            case "sewer_shove" -> new com.stardew.craft.client.cutscene.SewerShove(getBool(obj, "apart", false));
            case "sewer_spell" -> new com.stardew.craft.client.cutscene.SewerSpell(getBool(obj, "promise", false));
            case "wizard_spell" -> new com.stardew.craft.client.cutscene.WizardSpell(getBool(obj, "departing", false));
            case "wizard_forest_vision" -> new com.stardew.craft.client.cutscene.WizardForestVision();
            case "green_tea_vision" -> new GreenTeaVisionCommand();

            case "add_friendship" -> new AddFriendshipCommand(
                    obj.get("npc").getAsString(),
                    getInt(obj, "points", 250)
            );
            case "add_item"      -> new AddItemCommand(
                    obj.get("item").getAsString(),
                    getInt(obj, "count", 1), getBool(obj, "if_missing_on_skip", false)
            );
            case "add_item_if_missing" -> new AddItemIfMissingCommand(
                    obj.get("item").getAsString(),
                    getInt(obj, "count", 1)
            );
            case "remove_item"   -> new RemoveItemCommand(
                    obj.get("item").getAsString(),
                    getInt(obj, "count", 1)
            );
            case "add_mail"      -> new AddMailCommand(obj.get("id").getAsString());
            case "add_mail_now"  -> new AddMailNowCommand(obj.get("id").getAsString());
            case "add_mail_for_tomorrow", "host_mail_for_tomorrow" -> new AddMailForTomorrowCommand(
                    obj.get("id").getAsString(), "host_mail_for_tomorrow".equals(cmd));
            case "add_recipe"    -> new AddRecipeCommand(obj.get("recipe").getAsString());
            case "apply_unlock_source" -> new ApplyUnlockSourceCommand(obj.get("source").getAsString());
            case "set_cave_choice" -> new SetCaveChoiceCommand(obj.get("choice").getAsString());

            case "question"      -> QuestionCommand.fromJson(obj);

            case "cakewalk_circuit" -> new CakewalkCircuitCommand("stop".equals(obj.get("phase").getAsString()));
            case "actor_async" -> new ActorAsyncCommand(obj.getAsJsonObject("motion"));
            case "scene_sequence" -> new SceneSequenceCommand(obj.getAsJsonArray("commands"));
            case "simultaneous"  -> {
                JsonArray cmdsArr = obj.getAsJsonArray("commands");
                List<EventCommand> subCmds = new ArrayList<>();
                for (var el : cmdsArr) {
                    EventCommand sub = create(el.getAsJsonObject());
                    if (sub != null) subCmds.add(sub);
                }
                yield new SimultaneousCommand(subCmds);
            }

            case "camera_shake"  -> new CameraShakeCommand(
                    getFloat(obj, "intensity", 0.5f),
                    getInt(obj, "ticks", 20)
            );
            case "shake_bush" -> new ShakeBushCommand(new net.minecraft.core.BlockPos(
                    obj.get("x").getAsInt(), obj.get("y").getAsInt(), obj.get("z").getAsInt()));
            case "shake_actor"   -> new ShakeActorCommand(
                    obj.get("actor").getAsString(),
                    getInt(obj, "ticks", 20),
                    getDouble(obj, "amplitude", 0.08), getBool(obj, "background", false)
            );
            case "camera_follow" -> new CameraFollowCommand(
                    obj.get("actor").getAsString(),
                    getDouble(obj, "dx", 0),
                    getDouble(obj, "dy", 3),
                    getDouble(obj, "dz", 5),
                    getFloat(obj, "yaw", 0),
                    getFloat(obj, "pitch", 30),
                    getInt(obj, "ticks", 60),
                    getBool(obj, "follow_height", true)
            );
            case "warp"          -> new WarpCommand(
                    obj.get("actor").getAsString(),
                    getDouble(obj, "x", 0),
                    getDouble(obj, "y", 0),
                    getDouble(obj, "z", 0),
                    getBool(obj, "relative", false),
                    getString(obj, "anchor", null)
            );
            case "particle"      -> new ParticleCommand(
                    obj.get("type").getAsString(),
                    getDouble(obj, "x", 0),
                    getDouble(obj, "y", 0),
                    getDouble(obj, "z", 0),
                    getInt(obj, "count", 3),
                    getInt(obj, "ticks", 20),
                    getString(obj, "anchor", null), getInt(obj, "interval", 1),
                    getDouble(obj, "spread", 1.5), getDouble(obj, "height", 1)
            );
            case "scene_pan_point" -> new EventCommand() {
                @Override public void start(EventPlayer player) {
                    com.stardew.craft.client.render.PanPointRenderer.showScenePoint(new net.minecraft.world.phys.Vec3(
                            obj.get("x").getAsDouble(), obj.get("y").getAsDouble(), obj.get("z").getAsDouble()));
                }
                @Override public void tick(EventPlayer player) {}
                @Override public boolean isComplete() { return true; }
            };
            case "forest_pylon_prize" -> new EventCommand() {
                public void start(com.stardew.craft.cutscene.runtime.EventPlayer player) { player.sendServerAction("forest_pylon_prize", ""); }
                public void tick(com.stardew.craft.cutscene.runtime.EventPlayer player) {}
                public boolean isComplete() { return true; }
                public boolean isStateCommand() { return true; }
            };
            case "forest_pylon_effect" -> new com.stardew.craft.client.cutscene.ForestPylonScene(obj.get("leave").getAsBoolean());
            case "willy_bug_wad" -> new com.stardew.craft.client.cutscene.WillyBugWad();
            case "willy_crabs" -> new com.stardew.craft.client.cutscene.WillyCrabs(getInt(obj, "remove_group", 0));
            case "wedding_celebration" -> new WeddingCelebrationCommand();
            case "wedding_guest" -> new WeddingGuestCommand(obj.get("npc_id").getAsString(),
                    obj.get("x").getAsDouble(), obj.get("y").getAsDouble(), obj.get("z").getAsDouble(),
                    getFloat(obj, "facing", 180));
            case "wedding_scenery" -> new WeddingSceneryCommand(new net.minecraft.world.phys.Vec3(
                    obj.get("x").getAsDouble(), obj.get("y").getAsDouble(), obj.get("z").getAsDouble()));
            case "elliott_rowboat" -> new ElliottRowboatCommand(obj.get("action").getAsString(),
                    new net.minecraft.world.phys.Vec3(getDouble(obj, "x", 0), getDouble(obj, "y", 0), getDouble(obj, "z", 0)));
            case "scene_model_prop" -> {
                var feet = new net.minecraft.world.phys.Vec3(obj.get("x").getAsDouble(), obj.get("y").getAsDouble(), obj.get("z").getAsDouble());
                var anchor = com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.get(getString(obj, "anchor", null));
                yield SceneModelPropCommand.fromModel(obj.get("model"), getInt(obj, "frame_ticks", 1),
                        anchor == null ? feet : anchor.add(feet), getFloat(obj, "yaw", 0), getFloat(obj, "scale", 1), getString(obj, "id", null), getInt(obj, "tint", 0xffffff));
            }
            case "remove_scene_model_prop" -> new SceneModelPropCommand.Remove(obj.get("id").getAsString());
            case "scene_block_prop" -> new SceneBlockPropCommand(obj.get("id").getAsString(),
                    obj.get("block").getAsString(), scenePosition(obj), getFloat(obj, "scale", 1));
            case "bin_lid" -> new BinLidCommand(new net.minecraft.core.BlockPos(
                    obj.get("x").getAsInt(), obj.get("y").getAsInt(), obj.get("z").getAsInt()),
                    obj.get("open").getAsBoolean());
            case "temporary_block" -> new TemporaryBlockCommand(
                    getString(obj, "id", obj.get("block").getAsString() + "@" + getInt(obj, "x", 0) + "," + getInt(obj, "y", 0) + "," + getInt(obj, "z", 0)),
                    obj.get("block").getAsString(),
                    getInt(obj, "x", 0),
                    getInt(obj, "y", 0),
                    getInt(obj, "z", 0),
                    net.minecraft.core.Direction.byName(getString(obj, "facing", "north")),
                    getString(obj, "replaces", null)
            );
            case "restore_temporary_block" -> new RestoreTemporaryBlockCommand(
                    obj.get("id").getAsString()
            );

            case "hold_item"     -> new HoldItemCommand(
                    obj.get("actor").getAsString(),
                    getString(obj, "item", null),
                    getInt(obj, "ticks", 60),
                    getFloat(obj, "offset_y", 0), getBool(obj, "inventory_model", false)
            );
            case "eat_item"      -> new EatItemCommand(
                    obj.get("actor").getAsString(),
                    obj.get("item").getAsString(),
                    getInt(obj, "ticks", 40),
                    getBool(obj, "served", false)
            );
            case "remove_ground_item" -> new EventCommand() {
                @Override public void start(com.stardew.craft.cutscene.runtime.EventPlayer player) {
                    GroundItemCommand.remove(obj.get("id").getAsString());
                }
                @Override public void tick(com.stardew.craft.cutscene.runtime.EventPlayer player) {}
                @Override public boolean isComplete() { return true; }
            };
            case "ground_item"    -> new GroundItemCommand(
                    getString(obj, "id", obj.get("item").getAsString() + "@" + getDouble(obj, "x", 0) + "," + getDouble(obj, "z", 0)),
                    obj.get("item").getAsString(),
                    getDouble(obj, "x", 0),
                    getDouble(obj, "y", 0),
                    getDouble(obj, "z", 0),
                    getFloat(obj, "scale", 0.98F),
                    getFloat(obj, "yaw", 0.0F), getInt(obj, "custom_model_data", 0),
                    getString(obj, "anchor", null)
            );
            case "text_above_head", "textAboveHead" -> new TextAboveHeadCommand(
                    obj.get("actor").getAsString(),
                    obj.get("text").getAsString(),
                    getInt(obj, "ticks", 40),
                    getDouble(obj, "offset_y", 0.0), getBool(obj, "background", false)
            );

            case "teleport_cc"   -> new TeleportCCCommand();

            default -> {
                LOGGER.warn("Unknown event command: {}", cmd);
                yield null;
            }
        };
    }

    // ─── JSON helpers ───

    private static String sceneText(JsonObject obj) {
        var flag = com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.get(getString(obj, "alternate_flag", null));
        return obj.get(flag != null && flag.x != 0 ? "alternate_text" : "text").getAsString();
    }

    private static net.minecraft.world.phys.Vec3 scenePosition(JsonObject obj) {
        var pos = new net.minecraft.world.phys.Vec3(getDouble(obj, "x", 0), getDouble(obj, "y", 0), getDouble(obj, "z", 0));
        var anchor = com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.get(getString(obj, "anchor", null));
        return anchor == null ? pos : anchor.add(pos);
    }

    private static double getDouble(JsonObject obj, String key, double def) {
        return obj.has(key) ? obj.get(key).getAsDouble() : def;
    }

    private static float getFloat(JsonObject obj, String key, float def) {
        return obj.has(key) ? obj.get(key).getAsFloat() : def;
    }

    private static int getInt(JsonObject obj, String key, int def) {
        return obj.has(key) ? obj.get(key).getAsInt() : def;
    }

    private static boolean getBool(JsonObject obj, String key, boolean def) {
        return obj.has(key) ? obj.get(key).getAsBoolean() : def;
    }

    private static String getString(JsonObject obj, String key, String def) {
        return obj.has(key) ? obj.get(key).getAsString() : def;
    }
}
