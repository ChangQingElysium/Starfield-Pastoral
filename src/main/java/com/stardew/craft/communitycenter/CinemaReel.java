package com.stardew.craft.communitycenter;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.stardew.craft.StardewCraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import java.util.List;
import java.util.Optional;

/** One immutable programme, loaded when a farm's audience is seated. */
public record CinemaReel(List<Shot> shots, List<String> loves, List<String> dislikes) {
    public record Shot(ResourceLocation texture, int columns, int rows, int frames, int ticks) {
        private static final Codec<Shot> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("texture").forGetter(Shot::texture),
                com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.intRange(1,64), "columns",1).forGetter(Shot::columns),
                com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.intRange(1,64), "rows",1).forGetter(Shot::rows),
                com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.intRange(1,4096), "frames",1).forGetter(Shot::frames),
                Codec.intRange(1,72000).fieldOf("ticks").forGetter(Shot::ticks)).apply(i,Shot::new));
    }
    private static final Codec<CinemaReel> CODEC = RecordCodecBuilder.create(i -> i.group(
            Shot.CODEC.listOf().fieldOf("shots").forGetter(CinemaReel::shots),
            com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.STRING.listOf(), "loves",List.of()).forGetter(CinemaReel::loves),
            com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.STRING.listOf(), "dislikes",List.of()).forGetter(CinemaReel::dislikes)).apply(i,CinemaReel::new));

    public static Optional<CinemaReel> load(MinecraftServer server,int film) {
        var id = new ResourceLocation("stardewcraft","cinema/films/"+film+".json");
        var file = server.getResourceManager().getResource(id);
        if (file.isEmpty()) return Optional.empty();
        try (var input = file.get().openAsReader()) {
            var reel = com.stardew.craft.port.PortDataResults.getOrThrow(CODEC.parse(JsonOps.INSTANCE,JsonParser.parseReader(input)));
            if (reel.shots.isEmpty() || reel.shots.size()>256 || reel.shots.stream().anyMatch(
                    shot -> shot.frames > shot.columns*shot.rows || !shot.texture.getPath().endsWith(".png")))
                throw new IllegalArgumentException("Invalid shot count, frame dimensions or texture");
            return Optional.of(reel);
        } catch (Exception e) {
            StardewCraft.LOGGER.error("Cannot play cinema programme {}",id,e);
            return Optional.empty();
        }
    }

    int duration() { return shots.stream().mapToInt(Shot::ticks).sum(); }
    int reaction(String guest) { return loves.contains(guest) ? 2 : dislikes.contains(guest) ? 0 : 1; }
}
