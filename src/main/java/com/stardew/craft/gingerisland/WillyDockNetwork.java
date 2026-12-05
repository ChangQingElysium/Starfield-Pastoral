package com.stardew.craft.gingerisland;

import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.List;
import java.util.UUID;

public final class WillyDockNetwork {
    private WillyDockNetwork() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String name) {
        return new CustomPacketPayload.Type<>(new ResourceLocation("stardewcraft", name));
    }

    record Offer(UUID nonce, String question) implements CustomPacketPayload {
        static final Type<Offer> ID = id("willy_dock_offer");
        @Override public Type<Offer> type() { return ID; }
    }

    public record Accept(UUID nonce) implements CustomPacketPayload {
        static final Type<Accept> ID = id("willy_dock_accept");
        @Override public Type<Accept> type() { return ID; }
    }

    record ParrotWork(net.minecraft.core.BlockPos perch,long started,long finished) implements CustomPacketPayload {
        static final Type<ParrotWork> ID=id("volcano_parrot_station");
        @Override public Type<ParrotWork> type(){return ID;}
    }

    record BoatLanding(ResourceLocation dimension, BlockPos feet, Direction facing) implements CustomPacketPayload {
        static final Type<BoatLanding> ID=id("boat_landing");
        @Override public Type<BoatLanding> type() { return ID; }
    }

    static void finishBoatFade(ServerPlayer player, boolean landed) {
        if (landed) PacketDistributor.sendToPlayer(player,new BoatLanding(player.level().dimension().location(),
                player.blockPosition(),player.getDirection()));
        else PacketDistributor.sendToPlayer(player,new com.stardew.craft.network.payload.DesertBusFadePayload((byte)1,12));
    }

    record ShoreBoy(long start) implements CustomPacketPayload {
        static final Type<ShoreBoy> ID=id("south_shore_leo");
        @Override public Type<ShoreBoy> type() { return ID; }
    }

    record HomeParrotCall() implements CustomPacketPayload {
        static final Type<HomeParrotCall> ID=id("leo_mountain_parrot_call");
        @Override public Type<HomeParrotCall> type() { return ID; }
    }

    record BridgeWork(long started) implements CustomPacketPayload {
        static final Type<BridgeWork> ID = id("volcano_bridge_work");
        @Override public Type<BridgeWork> type() { return ID; }
    }

    record ShortcutControls(boolean locked) implements CustomPacketPayload {
        static final Type<ShortcutControls> ID = id("volcano_shortcut_controls");
        @Override public Type<ShortcutControls> type() { return ID; }
    }

    record Indicators(int missing) implements CustomPacketPayload {
        static final Type<Indicators> ID = id("willy_dock_indicators");
        @Override public Type<Indicators> type() { return ID; }
    }

    public record ShakeFruit() implements CustomPacketPayload {
        static final Type<ShakeFruit> ID = id("shake_island_walnut");
        @Override public Type<ShakeFruit> type() { return ID; }
    }

    private record UseBird() implements CustomPacketPayload {
        static final Type<UseBird> ID = id("use_hut_bird");
        @Override public Type<UseBird> type() { return ID; }
    }

    @OnlyIn(Dist.CLIENT)
    public static void useHutBird() { PacketDistributor.sendToServer(new UseBird()); }

    record CaveLine(int line) implements CustomPacketPayload {
        static final Type<CaveLine> ID = id("professor_boulder_speech");
        @Override public Type<CaveLine> type() { return ID; }
    }

    record HutHint(String name, int remaining) implements CustomPacketPayload {
        static final Type<HutHint> ID = id("hut_parrot_daily_hint");
        @Override public Type<HutHint> type() { return ID; }
    }

    record IslandMusic(IslandMusicScene scene, boolean fed, int floor, boolean rain) implements CustomPacketPayload {
        static final Type<IslandMusic> ID = id("island_music_scene");
        @Override public Type<IslandMusic> type() { return ID; }
    }

    record Flames(int waiting, int departing) implements CustomPacketPayload {
        static final Type<Flames> ID = id("island_flame_guides");
        @Override public Type<Flames> type() { return ID; }
    }

    public record HutStage(long start, boolean boy, boolean hitTree, long treeStart) implements CustomPacketPayload {
        static final Type<HutStage> ID = id("hut_tree_and_parrot_stage");
        @Override public Type<HutStage> type() { return ID; }
    }

    public record NightRequest(long token) implements CustomPacketPayload {
        static final Type<NightRequest> ID = id("willy_night_request");
        @Override public Type<NightRequest> type() { return ID; }
    }
    record NightStage(long token, net.minecraft.core.BlockPos watch, net.minecraft.core.BlockPos greenhouse) implements CustomPacketPayload {
        NightStage(long token) {
            this(token, net.minecraft.core.BlockPos.ZERO, net.minecraft.core.BlockPos.ZERO);
        }

        static final Type<NightStage> ID = id("willy_night_stage");
        @Override public Type<NightStage> type() { return ID; }
    }

    @OnlyIn(Dist.CLIENT)
    private static void nightStage(NightStage stage) {
        long token = stage.token();
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (token == 0) {
            com.stardew.craft.network.overnight.ClientOvernightHandler.resumeAfterBoat();
        } else if (mc.level != null && mc.player != null
                && mc.level.dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                && (WillyRepairNight.WATCH.closerToCenterThan(mc.player.position(), 3)
                && mc.level.hasChunkAt(WillyDockService.MACHINE) && mc.level.hasChunkAt(WillyDockService.ANCHOR)
                && mc.level.hasChunkAt(new net.minecraft.core.BlockPos(61,28,126))
                && mc.level.hasChunkAt(new net.minecraft.core.BlockPos(66,28,126))
                || !stage.greenhouse().equals(net.minecraft.core.BlockPos.ZERO)
                && stage.watch().closerToCenterThan(mc.player.position(), 3)
                && mc.level.hasChunkAt(stage.greenhouse()) && mc.level.hasChunkAt(stage.greenhouse().offset(14, 0, 12))
                || stage.watch().equals(WillyRepairNight.WAREHOUSE_WATCH)
                && stage.watch().closerToCenterThan(mc.player.position(), 3)
                && mc.level.hasChunkAt(stage.watch().north(6))
                || stage.watch().equals(com.stardew.craft.communitycenter.AbandonedJojaMart.WATCH)
                && stage.watch().closerToCenterThan(mc.player.position(), 3)
                && mc.level.hasChunkAt(new net.minecraft.core.BlockPos(108, 65, -17))
                || WillyRepairNight.GOLD_WATCH.closerToCenterThan(mc.player.position(),3)
                && mc.level.hasChunkAt(WillyRepairNight.GOLD_WATCH.north(14))
                || com.stardew.craft.desert.DesertBusRepair.WATCH.closerToCenterThan(mc.player.position(), 3)
                && mc.level.hasChunkAt(com.stardew.craft.desert.DesertBusRepair.BUS)
                || com.stardew.craft.minecart.MinecartRepair.WATCH.closerToCenterThan(mc.player.position(), 3)
                && mc.level.hasChunkAt(com.stardew.craft.minecart.MinecartRepair.POWER_UNIT)
                || WillyRepairNight.BRIDGE_WATCH.closerToCenterThan(mc.player.position(), 3) && mc.level.hasChunkAt(WillyRepairNight.BRIDGE_WATCH)
                || WillyRepairNight.BOULDER_WATCH.closerToCenterThan(mc.player.position(),3)
                && mc.level.hasChunkAt(WillyRepairNight.BOULDER_WATCH.north(6))
                || WillyRepairNight.TREE_WATCH.closerToCenterThan(mc.player.position(), 3)
                && mc.level.hasChunkAt(LeoMountainHouse.DOOR) && mc.level.hasChunkAt(LeoMountainHouse.INSIDE))) {
            PacketDistributor.sendToServer(new NightRequest(token));
        }
    }

    public static void register(PayloadRegistrar registrar) {
        GoldenJojaParrot.register(registrar);
        Fizz.register(registrar);
        ParrotExpress.register(registrar);
        CovePartyOpening.register(registrar);
        PirateDarts.register(registrar);
        GourmandRequests.register(registrar);
        PirateBar.register(registrar);
        OfficeDonations.register(registrar);
        registrar.playToClient(ShortcutControls.ID, StreamCodec.of((b,p) -> b.writeBoolean(p.locked()),
                b -> new ShortcutControls(b.readBoolean())), (p,ctx) -> ctx.enqueueWork(() ->
                com.stardew.craft.client.gingerisland.VolcanoShortcutInput.setLocked(p.locked())));
        registrar.playToServer(ShakeFruit.ID, StreamCodec.unit(new ShakeFruit()), (p,ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player && !com.stardew.craft.cutscene.server.ServerCutsceneTracker.isActive(player.getUUID()))
                AuthoredEastJungle.targetedFruit(player).ifPresent(pos -> AuthoredEastJungle.harvest(player,pos,player.level().getBlockState(pos)));
        }));
        registrar.playToServer(UseBird.ID, StreamCodec.unit(new UseBird()), (p,ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player && !GoldenJojaParrot.clickBird(player) && !LeoMountainHouse.clickBird(player) && !IslandParrotWorks.clickBird(player)) HutFirstParrot.clickBird(player);
        }));
        registrar.versioned("island_music_2").playToClient(IslandMusic.ID, StreamCodec.of((b,p) -> { b.writeEnum(p.scene()); b.writeBoolean(p.fed()); b.writeByte(p.floor()); b.writeBoolean(p.rain()); },
                b -> new IslandMusic(b.readEnum(IslandMusicScene.class),b.readBoolean(),b.readByte(),b.readBoolean())), (p,ctx) -> ctx.enqueueWork(() -> {
            VolcanoPassages.syncClientFloor(ctx.player().level(), p.floor());
            com.stardew.craft.client.sound.StardewMusicManager.islandScene(p.scene(),p.fed(),p.floor(),p.rain());
        }));
        registrar.playToClient(Flames.ID, StreamCodec.of((b,p) -> { b.writeByte(p.waiting()); b.writeByte(p.departing()); },
                b -> new Flames(b.readUnsignedByte(), b.readUnsignedByte())), (p,ctx) -> ctx.enqueueWork(() ->
                com.stardew.craft.client.gingerisland.FlameGuideRenderer.sync(p.waiting(), p.departing())));
        registrar.playToClient(CaveLine.ID, StreamCodec.of((b,p) -> b.writeByte(p.line()),
                b -> new CaveLine(b.readUnsignedByte())), (p,ctx) -> ctx.enqueueWork(() ->
                com.stardew.craft.client.gingerisland.ProfessorCaveBubble.show(p.line())));
        registrar.playToClient(HutHint.ID, StreamCodec.of((b,p) -> { b.writeUtf(p.name(), 48); b.writeVarInt(p.remaining()); },
                b -> new HutHint(b.readUtf(48), b.readVarInt())), (p,ctx) -> ctx.enqueueWork(() ->
                com.stardew.craft.client.gingerisland.HutActors.hint(p.name(), p.remaining())));
        registrar.playToClient(HutStage.ID, StreamCodec.of((b,p)->{ b.writeLong(p.start()); b.writeBoolean(p.boy()); b.writeBoolean(p.hitTree()); b.writeLong(p.treeStart()); },
                b->new HutStage(b.readLong(),b.readBoolean(),b.readBoolean(),b.readLong())), (p,ctx)->ctx.enqueueWork(()->
                com.stardew.craft.client.gingerisland.HutActors.sync(p.start(),p.boy(),p.hitTree(),p.treeStart())));
        registrar.playToServer(NightRequest.ID, StreamCodec.of((b,p) -> b.writeVarLong(p.token),
                b -> new NightRequest(b.readVarLong())), (p,ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                if (p.token == 0) WillyRepairNight.begin(player);
                else WillyRepairNight.ready(player, p.token);
            }
        }));
        registrar.playToClient(NightStage.ID, StreamCodec.of((b,p) -> {
            b.writeVarLong(p.token());
            b.writeBlockPos(p.watch());
            b.writeBlockPos(p.greenhouse());
        }, b -> new NightStage(b.readVarLong(), b.readBlockPos(), b.readBlockPos())),
                (p,ctx) -> ctx.enqueueWork(() -> nightStage(p)));
        registrar.playToClient(BoatLanding.ID,StreamCodec.of((buf,landing)->{
            buf.writeResourceLocation(landing.dimension());
            buf.writeBlockPos(landing.feet());
            buf.writeEnum(landing.facing());
        },buf->new BoatLanding(buf.readResourceLocation(),buf.readBlockPos(),buf.readEnum(Direction.class))),
                (landing,ctx)->ctx.enqueueWork(()->com.stardew.craft.cutscene.runtime.EventScreenFade.holdForLanding(
                        net.minecraft.resources.ResourceKey.create(Registries.DIMENSION,landing.dimension()),landing.feet(),landing.facing())));
        registrar.playToClient(ShoreBoy.ID, StreamCodec.of((b,p)->b.writeLong(p.start()),b->new ShoreBoy(b.readLong())),
                (p,ctx)->ctx.enqueueWork(()->com.stardew.craft.client.gingerisland.HutActors.shoreBoy(p.start())));
        registrar.playToClient(HomeParrotCall.ID,StreamCodec.unit(new HomeParrotCall()),(p,ctx)->ctx.enqueueWork(
                com.stardew.craft.client.gingerisland.LeoMountainFlock::called));
        registrar.playToClient(ParrotWork.ID,StreamCodec.of((b,p)->{b.writeBlockPos(p.perch);b.writeLong(p.started);b.writeLong(p.finished);},
                b->new ParrotWork(b.readBlockPos(),b.readLong(),b.readLong())),(p,ctx)->ctx.enqueueWork(()->
                com.stardew.craft.client.gingerisland.HutActors.station(p.perch,p.started,p.finished)));
        registrar.playToClient(BridgeWork.ID, StreamCodec.of((b,p) -> b.writeVarLong(p.started()),
                b -> new BridgeWork(b.readVarLong())), (p,ctx) -> ctx.enqueueWork(() ->
                com.stardew.craft.client.gingerisland.HutActors.bridgeWork(p.started())));
        registrar.playToClient(Offer.ID, StreamCodec.of(
                (b, p) -> { b.writeUUID(p.nonce()); b.writeUtf(p.question()); },
                b -> new Offer(b.readUUID(), b.readUtf())), (p, ctx) -> ctx.enqueueWork(() -> open(p)));
        registrar.playToServer(Accept.ID, StreamCodec.of((b, p) -> b.writeUUID(p.nonce()),
                b -> new Accept(b.readUUID())), (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player && !IslandReturnBoat.accept(player,p.nonce()) && !Fizz.accept(player, p.nonce()) && !GoldenJojaParrot.accept(player,p.nonce()) && !HutFirstParrot.confirm(player,p.nonce())
                    && !GourmandRequests.confirm(player, p.nonce()) && !PirateDarts.confirm(player, p.nonce()) && !ResortHours.confirm(player, p.nonce()) && !VolcanoEntranceBridge.confirm(player,p.nonce()) && !IslandParrotWorks.confirm(player,p.nonce())) WillyDockService.confirm(player, p.nonce());
        }));
        registrar.playToClient(Indicators.ID, StreamCodec.of((b, p) -> b.writeByte(p.missing()),
                b -> new Indicators(b.readUnsignedByte())), (p, ctx) -> ctx.enqueueWork(() ->
                WillyDockIndicators.update(p.missing())));
    }

    @OnlyIn(Dist.CLIENT)
    static void open(Offer offer) {
        var question = offer.question().equals("ginger.hut.request")
                ? Component.translatable(offer.question()).append("  ").append(Component.translatable("item.stardewcraft.golden_walnut")).append(" ×1")
                : Component.translatable(offer.question(),IslandParrotWorks.priceForQuestion(offer.question()));
        var screen = StardewConfirmDialogScreen.createQuestionDialog(
                StardewQuestionDialogSpec.of(question, offer.question().equals(IslandReturnBoat.QUESTION)
                        ? List.of(Component.translatable("ginger.boat.return_yes"), Component.translatable("ginger.boat.return_wait"))
                        : List.of(Component.translatable("gui.yes"), Component.translatable("gui.no")),
                        index -> { if (index == 0) PacketDistributor.sendToServer(new Accept(offer.nonce())); }, -1));
        if (offer.question().startsWith("ginger.cove.pirates7_") || offer.question().startsWith("stardewcraft.gourmand.")) screen.withTypedQuestion();
        net.minecraft.client.Minecraft.getInstance().setScreen(screen);
    }
}
