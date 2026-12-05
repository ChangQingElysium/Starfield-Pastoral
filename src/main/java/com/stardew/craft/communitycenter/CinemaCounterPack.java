package com.stardew.craft.communitycenter;

import com.stardew.craft.StardewCraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.AddPackFindersEvent;

import java.nio.file.Files;
import java.util.Optional;

@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class CinemaCounterPack {
    private CinemaCounterPack() {}

    @SubscribeEvent public static void discover(AddPackFindersEvent event) {
        var cinema = FMLPaths.CONFIGDIR.get().resolve("stardewcraft/cinema");
        var counter = cinema.resolve("counter");
        if (Files.isRegularFile(counter.resolve("pack.mcmeta")))
            add(event, "local_cinema_counter", "block.stardewcraft.cinema_concession",
                    new PathPackResources.PathResourcesSupplier(counter));
        var audio = cinema.resolve("audio.zip");
        if (event.getPackType() == PackType.CLIENT_RESOURCES && Files.isRegularFile(audio))
            add(event, "local_cinema_audio", "block.stardewcraft.cinema_projector",
                    new FilePackResources.FileResourcesSupplier(audio));
    }

    private static void add(AddPackFindersEvent event, String id, String label, Pack.ResourcesSupplier resources) {
        event.addRepositorySource(output -> {
            var location = new PackLocationInfo("stardewcraft/" + id,
                    Component.translatable(label), PackSource.DEFAULT, Optional.empty());
            var pack = Pack.readMetaAndCreate(location, resources, event.getPackType(),
                    new PackSelectionConfig(true, Pack.Position.TOP, false));
            if (pack != null) output.accept(pack);
        });
    }
}
