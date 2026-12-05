package com.stardew.craft.communitycenter;

import com.stardew.craft.StardewCraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.event.AddPackFindersEvent;

import java.nio.file.Files;

@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class CinemaCounterPack {
    private CinemaCounterPack() {}

    @SubscribeEvent public static void discover(AddPackFindersEvent event) {
        var cinema = FMLPaths.CONFIGDIR.get().resolve("stardewcraft/cinema");
        var counter = cinema.resolve("counter");
        if (Files.isRegularFile(counter.resolve("pack.mcmeta")))
            add(event, "local_cinema_counter", "block.stardewcraft.cinema_concession",
                    name -> new PathPackResources(name, counter, true));
        var audio = cinema.resolve("audio.zip");
        if (event.getPackType() == PackType.CLIENT_RESOURCES && Files.isRegularFile(audio))
            add(event, "local_cinema_audio", "block.stardewcraft.cinema_projector",
                    name -> new FilePackResources(name, audio.toFile(), true));
    }

    private static void add(AddPackFindersEvent event, String id, String label, Pack.ResourcesSupplier resources) {
        event.addRepositorySource(output -> {
            var pack = Pack.readMetaAndCreate("stardewcraft/" + id, Component.translatable(label),
                    true, resources, event.getPackType(), Pack.Position.TOP, PackSource.DEFAULT);
            if (pack != null) output.accept(pack);
        });
    }
}
