package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.crop.StardewCropBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.network.CutsceneAnchorPayload;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.manager.CropGrowthManager;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import com.stardew.craft.block.terrain.TerrainSoils;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid="stardewcraft")
public final class GourmandRequests {
    private static final ResourceLocation INSTALLED = new ResourceLocation("stardewcraft", "gourmand_cave_actor");
    private static final String TEXT = "stardewcraft.gourmand.";
    private static final String INTRO = "talkedToGourmand";

    private record Visit(UUID frog, UUID farm, int stage, UUID ticket) {
        String event() { return "ginger_gourmand_" + (stage + 1); }
    }
    private static final Map<ServerPlayer, Visit> offers = new WeakHashMap<>();
    private static final Map<ServerPlayer, Visit> inspections = new WeakHashMap<>();

    private record Ask(UUID ticket, int stage) implements CustomPacketPayload {
        private static final Type<Ask> TYPE = new Type<>(new ResourceLocation("stardewcraft", "gourmand_question"));
        public Type<Ask> type() { return TYPE; }
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Ask.TYPE, StreamCodec.of((b,p) -> { b.writeUUID(p.ticket); b.writeByte(p.stage); },
                b -> new Ask(b.readUUID(), b.readByte())), (p,c) -> c.enqueueWork(() -> question(p)));
    }

    @OnlyIn(Dist.CLIENT)
    private static void question(Ask ask) {
        var screen = new com.stardew.craft.client.gui.common.StardewObjectDialogueScreen(
                List.of(line("request_" + ask.stage)));
        net.minecraft.client.Minecraft.getInstance().setScreen(screen.withAfterClose(() ->
                WillyDockNetwork.open(new WillyDockNetwork.Offer(ask.ticket, TEXT + "requestquestion"))));
    }

    private static Component line(String key) { return Component.translatable(TEXT + key); }
    private static int stage(GoldenWalnutData data) {
        int n = 0;
        while (n < 3 && data.isCollected("IslandGourmand" + (n + 1))) n++;
        return n;
    }

    // The fresh island patch carries the cave blocks. Region-only saves may lack its entity chunk.
    @SubscribeEvent public static void loadCave(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel sites && sites.dimension() == IslandInstanceSlots.DIMENSION) {
            if (sites.getGameTime() % 40 != 0) return;
            var seen = new java.util.HashSet<BlockPos>();
            for (var player : sites.players()) {
                var offset = IslandInstanceSlots.translation(sites, player.blockPosition());
                if (player.position().closerThan(GourmandIslandRoom.SEAT.add(Vec3.atLowerCornerOf(offset)), 64) && seen.add(offset))
                    loadInstanceCave(sites, offset);
            }
            return;
        }
        var oldSeat = GourmandIslandRoom.OLD_SEAT;
        var seat = GourmandIslandRoom.SEAT;
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 40 != 0 || !level.isPositionEntityTicking(oldSeat)
                || !level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(oldSeat))
                || !level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(BlockPos.containing(seat)))) return;
        var storage = level.getServer().getCommandStorage();
        var host = IslandParrotWorks.HOUSE.farm(level);
        if (host.isEmpty()) return;
        boolean restored = IslandParrotWorks.HOUSE.completed(host.get());
        GourmandIslandRoom.updateMouth(level, BlockPos.ZERO, restored);
        if (!restored) return;
        boolean fitted = GourmandIslandRoom.fit(level);
        Vec3 at = fitted ? seat : Vec3.atLowerCornerOf(oldSeat);
        var actors = level.getEntitiesOfClass(GourmandEntity.class, AABB.ofSize(at, 2, 2, 2));
        String actorMarker = fitted ? "fittedSeat" : "placed";
        if (actors.isEmpty()) {
            if (storage.get(INSTALLED).getBoolean(actorMarker)) return;
            if (fitted ? !level.getBlockState(BlockPos.containing(at)).is(GingerIslandBlocks.get("ginger_gourmand_woven_mat"))
                    : !level.getBlockState(oldSeat.below()).is(Blocks.PACKED_MUD)
                      || !level.getBlockState(oldSeat.south()).is(GingerIslandBlocks.get("ginger_gourmand_woven_mat"))) return;
            var frog = ModEntities.GINGER_GOURMAND.get().create(level);
            if (frog == null) return;
            frog.moveTo(at.x, at.y, at.z, 0, 0);
            if (!level.noCollision(frog, frog.getBoundingBox()) || !level.addFreshEntity(frog)) return;
            actors = List.of(frog);
        }
        boolean pending = stage(GoldenWalnutData.get(level.getServer(),host.get().getInstanceId())) < 3;
        for (var actor : actors) actor.setRequestAvailable(pending);
        if (storage.get(INSTALLED).getBoolean(actorMarker)) return;
        var tag = storage.get(INSTALLED).copy();
        tag.putBoolean(actorMarker, true);
        storage.set(INSTALLED, tag);
    }

    /** Island instance copies of the fitted room: the mouth is kept by the instance visitor guard. */
    private static void loadInstanceCave(ServerLevel level, BlockPos offset) {
        var seat = GourmandIslandRoom.SEAT.add(Vec3.atLowerCornerOf(offset));
        var seatPos = BlockPos.containing(seat);
        if (!level.isPositionEntityTicking(seatPos)
                || !level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(seatPos))) return;
        var host = IslandParrotWorks.HOUSE.farmAt(level, seatPos).filter(IslandParrotWorks.HOUSE::completed).orElse(null);
        if (host == null) return;
        var storage = level.getServer().getCommandStorage();
        var marker = new ResourceLocation("stardewcraft", "gourmand_cave_actor/" + host.getInstanceId());
        var actors = level.getEntitiesOfClass(GourmandEntity.class, AABB.ofSize(seat, 2, 2, 2));
        if (actors.isEmpty()) {
            if (storage.get(marker).getBoolean("fittedSeat")
                    || !level.getBlockState(seatPos).is(GingerIslandBlocks.get("ginger_gourmand_woven_mat"))) return;
            var frog = ModEntities.GINGER_GOURMAND.get().create(level);
            if (frog == null) return;
            frog.moveTo(seat.x, seat.y, seat.z, 0, 0);
            if (!level.noCollision(frog, frog.getBoundingBox()) || !level.addFreshEntity(frog)) return;
            actors = List.of(frog);
        }
        boolean pending = stage(GoldenWalnutData.get(level.getServer(), host.getInstanceId())) < 3;
        for (var actor : actors) actor.setRequestAvailable(pending);
        if (storage.get(marker).getBoolean("fittedSeat")) return;
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putBoolean("fittedSeat", true);
        storage.set(marker, tag);
    }

    private static Optional<UUID> host(ServerPlayer p, GourmandEntity frog) {
        var level = p.serverLevel();
        if (!p.isAlive() || p.isSpectator() || !PortEntities.canInteractWithEntity(p, frog, 0)) return Optional.empty();
        if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            var shift = Vec3.atLowerCornerOf(IslandInstanceSlots.translation(level, frog.blockPosition()));
            if (frog.position().distanceToSqr(GourmandIslandRoom.SEAT.add(shift)) > 4
                    && frog.position().distanceToSqr(Vec3.atLowerCornerOf(GourmandIslandRoom.OLD_SEAT).add(shift)) > 4) return Optional.empty();
        } else if (level.dimension() != ModDimensions.STARDEW_VALLEY
                || frog.position().distanceToSqr(GourmandIslandRoom.installed(level)
                        ? GourmandIslandRoom.SEAT : Vec3.atLowerCornerOf(GourmandIslandRoom.OLD_SEAT)) > 4) return Optional.empty();
        return IslandParrotWorks.HOUSE.farmAt(level, frog.blockPosition()).filter(IslandParrotWorks.HOUSE::completed)
                .map(f -> f.getInstanceId()).filter(id -> IslandContext.canModify(p,id));
    }

    static boolean talk(ServerPlayer p, GourmandEntity frog) {
        var farm = host(p, frog);
        if (farm.isEmpty()) return false;
        int n = stage(GoldenWalnutData.get(p.server, farm.get()));
        if (n == 3) {
            ObjectDialogueService.show(p, line("finished"));
            return true;
        }
        croak(frog);
        var personal = PlayerDataManager.getPlayerData(p);
        if (!personal.hasMailFlag(INTRO)) {
            personal.addMailFlag(INTRO);
            ObjectDialogueService.show(p, List.of(line("intro"), line("requestintro"), line("request_" + n)));
        } else {
            var visit = new Visit(frog.getUUID(), farm.get(), n, UUID.randomUUID());
            offers.put(p, visit);
            PacketDistributor.sendToPlayer(p, new Ask(visit.ticket, n));
        }
        return true;
    }

    private static void croak(GourmandEntity frog) {
        frog.react();
        frog.level().playSound(null, frog.blockPosition(), ModSounds.CROAK.get(), SoundSource.NEUTRAL, 1, 1);
    }

    static boolean confirm(ServerPlayer p, UUID ticket) {
        var visit = offers.get(p);
        if (visit == null || !visit.ticket.equals(ticket)) return false;
        offers.remove(p);
        var level = p.serverLevel();
        if (!(level.getEntity(visit.frog) instanceof GourmandEntity frog)
                || host(p, frog).filter(visit.farm::equals).isEmpty()
                || stage(GoldenWalnutData.get(p.server, visit.farm)) != visit.stage) return true;
        inspections.entrySet().removeIf(e -> !ServerCutsceneTracker.isActive(e.getKey().getUUID()) || e.getKey().hasDisconnected());
        if (inspections.values().stream().anyMatch(other -> other.farm.equals(visit.farm))) return true;
        Block requested = switch (visit.stage) {
            case 0 -> ModBlocks.MELON_CROP.get();
            case 1 -> ModBlocks.WHEAT_CROP.get();
            default -> ModBlocks.GARLIC_CROP.get();
        };
        boolean planted = false, ripe = false;
        for (var global : CropGrowthManager.get(level).getAllCropPositions()) {
            BlockPos pos = global.pos();
            if (global.dimension() != level.dimension() || !IslandFarmField.soil(level, pos.below())
                    || !level.hasChunkAt(pos) || !TerrainSoils.farmland(level.getBlockState(pos.below()))) continue;
            var state = level.getBlockState(pos);
            if (!state.is(requested) || state.getValue(StardewCropBlock.POTTED)
                    || IslandWeather.host(level,pos).filter(visit.farm::equals).isEmpty()) continue;
            planted = true;
            if (!((StardewCropBlock)requested).isReadyForFarmComputer(level, pos, state)) continue;
            ripe = true;
            var shot = GourmandFieldScene.find(level,pos);
            if (shot == null) continue;
            if (!ServerCutsceneTracker.canStartEvent(p,visit.event())) return true;
            anchor(p,"gourmand_crop",shot.focus());
            anchor(p,"gourmand_frog",shot.frog());
            anchor(p,"gourmand_farmer",shot.farmer());
            anchor(p,"gourmand_eye",shot.eye());
            if (ServerCutsceneTracker.startEvent(p,visit.event())) inspections.put(p,visit);
            return true;
        }
        if (!planted) croak(frog);
        ObjectDialogueService.show(p, line(ripe ? "needspace" : planted ? "inprogress" : "requestfailed"));
        return true;
    }

    private static void anchor(ServerPlayer p, String name, Vec3 at) {
        PacketDistributor.sendToPlayer(p,new CutsceneAnchorPayload(name,at.x,at.y,at.z));
    }

    public static void complete(ServerPlayer p, String event) {
        var visit = inspections.remove(p);
        if (visit == null || !visit.event().equals(event) || !(p.serverLevel().getEntity(visit.frog) instanceof GourmandEntity frog)
                || host(p,frog).filter(visit.farm::equals).isEmpty()) return;
        var data = GoldenWalnutData.get(p.server,visit.farm);
        if (stage(data) == visit.stage && WalnutDebris.presentToFarmer(p.serverLevel(), frog.blockPosition().south(), p.blockPosition(), 5, visit.farm)) {
            data.markCollectedNut("IslandGourmand" + (visit.stage + 1));
            frog.setRequestAvailable(visit.stage < 2);
            frog.react();
        }
    }

    private GourmandRequests() {}
}
