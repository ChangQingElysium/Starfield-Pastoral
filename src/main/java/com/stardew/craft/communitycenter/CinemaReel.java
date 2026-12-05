package com.stardew.craft.communitycenter;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.stardew.craft.StardewCraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** One immutable programme, loaded when a farm's audience is seated. */
public record CinemaReel(List<Shot> shots, List<String> loves, List<String> dislikes, List<Reading> readings, List<Audio> audio, int leadTicks,
                         String title, Map<String, List<GuestDialogue>> guestDialogue, List<ReactionPoint> reactionPoints) {
    public record Shot(ResourceLocation texture, int columns, int rows, int frames, int ticks, boolean shake) {
        private static final Codec<Shot> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("texture").forGetter(Shot::texture),
                com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.intRange(1,64), "columns",1).forGetter(Shot::columns),
                com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.intRange(1,64), "rows",1).forGetter(Shot::rows),
                com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.intRange(1,4096), "frames",1).forGetter(Shot::frames),
                Codec.intRange(1,72000).fieldOf("ticks").forGetter(Shot::ticks),
                com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.BOOL, "shake", false).forGetter(Shot::shake)).apply(i,Shot::new));
    }
    public record Reading(int start, int resume, String text, int color) {
        private static final Codec<Reading> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("start").forGetter(Reading::start),
                Codec.INT.fieldOf("resume").forGetter(Reading::resume),
                com.stardew.craft.port.PortCodecs.validate(Codec.STRING, value -> value.isEmpty() || value.length() > 256
                        ? com.mojang.serialization.DataResult.error(() -> "Expected 1 to 256 characters")
                        : com.mojang.serialization.DataResult.success(value)).fieldOf("text").forGetter(Reading::text),
                com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.intRange(-1, 0xffffff), "color", -1).forGetter(Reading::color)).apply(i, Reading::new));
    }

    public record Audio(int tick, boolean music, ResourceLocation sound, boolean loop) {
        private static final Codec<Audio> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("tick").forGetter(Audio::tick),
                Codec.BOOL.fieldOf("music").forGetter(Audio::music),
                ResourceLocation.CODEC.fieldOf("sound").forGetter(Audio::sound),
                com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.BOOL, "loop", true).forGetter(Audio::loop)).apply(i, Audio::new));
    }

    public record ReactionPoint(int tick, String name) {
        private static final Codec<ReactionPoint> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("tick").forGetter(ReactionPoint::tick),
                Codec.STRING.fieldOf("name").forGetter(ReactionPoint::name)).apply(i, ReactionPoint::new));
    }

    public record Action(String op, String key, int value) {
        static final Codec<Action> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("op").forGetter(Action::op),
                com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.STRING, "key", "").forGetter(Action::key),
                com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.intRange(0, 72000), "value", 0).forGetter(Action::value)).apply(i, Action::new));
    }

    public record During(Optional<String> point, List<Action> actions) {
        static final Codec<During> CODEC = RecordCodecBuilder.create(i -> i.group(
                com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.STRING, "point").forGetter(During::point),
                Action.CODEC.listOf().fieldOf("actions").forGetter(During::actions)).apply(i, During::new));
    }

    public record GuestDialogue(List<String> with, String before, String after, int taste, List<During> during) {
        private static final Codec<GuestDialogue> CODEC = RecordCodecBuilder.create(i -> i.group(
                com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.STRING.listOf(), "with", List.of()).forGetter(GuestDialogue::with),
                Codec.STRING.fieldOf("before").forGetter(GuestDialogue::before),
                Codec.STRING.fieldOf("after").forGetter(GuestDialogue::after),
                com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.intRange(-1,2), "taste", -1).forGetter(GuestDialogue::taste),
                com.stardew.craft.port.PortCodecs.optionalFieldOf(During.CODEC.listOf(), "during", List.of()).forGetter(GuestDialogue::during)).apply(i, GuestDialogue::new));
    }

    private static final Codec<CinemaReel> CODEC = RecordCodecBuilder.create(i -> i.group(
            Shot.CODEC.listOf().fieldOf("shots").forGetter(CinemaReel::shots),
            com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.STRING.listOf(), "loves",List.of()).forGetter(CinemaReel::loves),
            com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.STRING.listOf(), "dislikes",List.of()).forGetter(CinemaReel::dislikes),
            com.stardew.craft.port.PortCodecs.optionalFieldOf(Reading.CODEC.listOf(), "readings", List.of()).forGetter(CinemaReel::readings),
            com.stardew.craft.port.PortCodecs.optionalFieldOf(Audio.CODEC.listOf(), "audio", List.of()).forGetter(CinemaReel::audio),
            com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.intRange(0, 72000), "lead_ticks", 0).forGetter(CinemaReel::leadTicks),
            com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.STRING, "title", "").forGetter(CinemaReel::title),
            com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.unboundedMap(Codec.STRING, GuestDialogue.CODEC.listOf()), "guest_dialogue", Map.of())
                    .forGetter(CinemaReel::guestDialogue),
            com.stardew.craft.port.PortCodecs.optionalFieldOf(ReactionPoint.CODEC.listOf(), "reaction_points", List.of()).forGetter(CinemaReel::reactionPoints)).apply(i,CinemaReel::new));

    public static Optional<CinemaReel> load(MinecraftServer server,int film) {
        var id = new ResourceLocation("stardewcraft","cinema/films/"+film+".json");
        var file = server.getResourceManager().getResource(id);
        if (file.isEmpty()) return Optional.empty();
        try (var input = file.get().openAsReader()) {
            var reel = com.stardew.craft.port.PortDataResults.getOrThrow(CODEC.parse(JsonOps.INSTANCE,JsonParser.parseReader(input)));
            if (reel.shots.isEmpty() || reel.shots.size()>256 || reel.shots.stream().anyMatch(
                    shot -> shot.frames > shot.columns*shot.rows || !shot.texture.getPath().endsWith(".png")))
                throw new IllegalArgumentException("Invalid shot count, frame dimensions or texture");
            int last = 0;
            int duration = reel.duration();
            for (var page : reel.readings) {
                if (page.start < last || page.start >= page.resume || page.resume > duration)
                    throw new IllegalArgumentException("Overlapping or out-of-range movie text " + page.text);
                last = page.resume;
            }
            last = 0;
            for (var point : reel.reactionPoints) {
                if (point.tick < last || point.tick > duration || reel.readings.stream().anyMatch(
                        page -> page.start < point.tick && point.tick < page.resume))
                    throw new IllegalArgumentException("Invalid audience response point " + point);
                last = point.tick;
            }
            last = -reel.leadTicks;
            for (var cue : reel.audio) {
                if (cue.tick < last || cue.tick > duration)
                    throw new IllegalArgumentException("Audio cue outside movie timeline " + cue.sound);
                last = cue.tick;
            }
            return Optional.of(reel);
        } catch (Exception e) {
            StardewCraft.LOGGER.error("Cannot play cinema programme {}",id,e);
            return Optional.empty();
        }
    }

    int duration() { return shots.stream().mapToInt(Shot::ticks).sum(); }
    int reaction(String guest) { return loves.contains(guest) ? 2 : dislikes.contains(guest) ? 0 : 1; }
}
