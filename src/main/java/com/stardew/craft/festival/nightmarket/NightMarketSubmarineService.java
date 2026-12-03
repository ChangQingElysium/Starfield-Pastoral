package com.stardew.craft.festival.nightmarket;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.festival.FestivalInteractionBlocks;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.festival.FestivalSessionState;
import com.stardew.craft.festival.FestivalWorldData;
import com.stardew.craft.fishing.server.FishingSessionManager;
import com.stardew.craft.fishing.splash.FishSplashState;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.NightMarketStatePayload;
import com.stardew.craft.network.payload.OpenDesertFestivalQuestionPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = "stardewcraft")
public final class NightMarketSubmarineService {
    public static final String ENTRANCE_TARGET_ID = "night_market_submarine_enter";
    public static final String EXIT_TARGET_ID = "night_market_submarine_exit";
    public static final String QUESTION_CONTEXT = "night_market_submarine";

    public static final BlockPos ENTRANCE_BOTTOM_POS = new BlockPos(26, 60, 158);
    public static final BlockPos ENTRANCE_TOP_POS = new BlockPos(26, 61, 158);
    public static final BlockPos SUBMARINE_ARRIVAL_POS = new BlockPos(28, 44, 161);
    public static final BlockPos EXIT_BOTTOM_POS = new BlockPos(28, 44, 162);
    public static final BlockPos EXIT_TOP_POS = new BlockPos(28, 45, 162);
    public static final BlockPos BEACH_RETURN_POS = new BlockPos(26, 60, 159);

    public static final BlockPos CAPTAIN_POS = new BlockPos(15, 44, 154);
    public static final BlockPos POOL_MIN = new BlockPos(23, 44, 152);
    public static final BlockPos PILOT_LIGHT = new BlockPos(17, 47, 153);
    // Waterlogged skylight points in the reef cut into the Night Market schematic.
    private static final BlockPos[] REEF_LIGHTS = {
            new BlockPos(20,47,143), new BlockPos(31,47,144), new BlockPos(32,47,144),
            new BlockPos(33,47,144), new BlockPos(42,47,145), new BlockPos(15,47,150)
    };
    public static final int POOL_WIDTH = 12;
    public static final int POOL_LENGTH = 5;
    public static final BlockPos DECK = new BlockPos(27,43,159);
    private static final java.util.UUID CAPTAIN = java.util.UUID.nameUUIDFromBytes(
            "stardewcraft:submarine_captain".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    public static boolean installed(net.minecraft.world.level.Level level) {
        return level.hasChunkAt(DECK) && level.getBlockState(DECK).is(ModBlocks.SUBMARINE_HULL.get("side").get());
    }

    public static boolean interact(ServerPlayer player, EventActorEntity actor) {
        if (!CAPTAIN.equals(actor.getUUID()) || !"submarine_captain".equals(actor.getNpcId())) return false;
        openCaptain(player);
        return true;
    }

    private static void syncCaptain(ServerLevel level, SubmarineVoyage voyage) {
        if (!level.isPositionEntityTicking(CAPTAIN_POS) || !installed(level)) return;
        EventActorEntity actor = level.getEntity(CAPTAIN) instanceof EventActorEntity npc ? npc : null;
        if (actor == null) {
            actor = ModEntities.EVENT_ACTOR.get().create(level);
            if (actor == null) return;
            actor.setUUID(CAPTAIN);
            actor.setNpcId("submarine_captain");
            actor.moveTo(15.75,44,154.25,0,0);
            actor.setYBodyRot(0);
            actor.setYHeadRot(0);
            level.addFreshEntity(actor);
        }
        long age = level.getGameTime() - voyage.startedAt();
        if (!voyage.docked() && age < 55 && !actor.hasCustomAnimation()) actor.setCustomAnimation("operate", false);
        if ((voyage.docked() || age >= 55) && actor.hasCustomAnimation()) actor.clearCustomAnimation();
    }

    private static final BlockPos PERMANENT_PIER = new BlockPos(35, 60, 159);
    private static final String BOARDING_DAY = "sdvNightMarketSubmarineDay";
    private record Offer(FestivalSessionState session, SubmarineVoyage voyage, long until) {}
    private static final Map<ServerPlayer, Offer> OFFERS = new WeakHashMap<>();
    private static final Map<ServerLevel, Integer> COVERED_COLUMNS = new WeakHashMap<>();

    // Open interior spans at foot height from the shipped cabin, by z=149..162.
    private static final int[] CABIN_WEST = {22, 20, 19, 19, 18, 15, 15, 14, 14, 14, 15, 18, 19, 19, 20};
    private static final int[] CABIN_EAST = {35, 37, 38, 38, 38, 38, 38, 38, 38, 38, 38, 38, 38, 38, 37};
    private static final int TOUR_PRICE = 1000;
    private static final float SOUTH_YAW = 0.0F;
    private static final String CHOICE_YES = "yes";

    private NightMarketSubmarineService() {
    }

    public static void install(ServerLevel level) {
        if (!isStardewLevel(level)) {
            return;
        }
        com.stardew.craft.festival.NightMarketCabinUpgrade.applySubmarine(level);
        removeLegacyTriggers(level);
        COVERED_COLUMNS.remove(level);
        syncPool(level, voyage(level));
    }

    public static void cleanup(ServerLevel level) {
        if (!isStardewLevel(level)) {
            return;
        }
        boolean cabinInstalled = installed(level);
        for (ServerPlayer player : level.players()) {
            if ((cabinInstalled || player.getPersistentData().contains(BOARDING_DAY))
                    && (isInsideSubmarineBounds(player.blockPosition()) || onGangway(player.blockPosition()))) {
                leave(player, PERMANENT_PIER);
            }
        }
        clearSplash(level);
        if (level.getEntity(CAPTAIN) instanceof EventActorEntity actor) actor.discard();
        if (cabinInstalled) {
            com.stardew.craft.festival.SubmarineReef.restore(level);
            setHatch(level,new BlockPos(26,60,157),false,true);
            setHatch(level,new BlockPos(28,44,163),true,true);
            updatePoolBlocks(level, 0);
            syncPilotLight(level, SubmarineVoyage.Signal.OFF);
        }
        COVERED_COLUMNS.remove(level);
        OFFERS.keySet().removeIf(player -> player.serverLevel() == level);
        FestivalWorldData.get(level).getSession(NightMarketPainterService.FESTIVAL_ID)
                .ifPresent(session -> session.setSubmarine(SubmarineVoyage.DOCKED));
        removeLegacyTriggers(level);
    }

    private static void removeLegacyTriggers(ServerLevel level) {
        FestivalInteractionBlocks.remove(level, ENTRANCE_BOTTOM_POS, ENTRANCE_TARGET_ID);
        FestivalInteractionBlocks.remove(level, ENTRANCE_TOP_POS, ENTRANCE_TARGET_ID);
        FestivalInteractionBlocks.remove(level, EXIT_BOTTOM_POS, EXIT_TARGET_ID);
        FestivalInteractionBlocks.remove(level, EXIT_TOP_POS, EXIT_TARGET_ID);
    }

    public static void updateHatches(ServerLevel level, boolean docked) {
        int time = FestivalService.currentTimeOfDay();
        boolean boarding = docked && marketOpen() && time >= 1700 && time < 2300;
        setHatch(level, new BlockPos(26,60,157), false, boarding);
        setHatch(level, new BlockPos(28,44,163), true, docked);
    }

    private static void setHatch(ServerLevel level, BlockPos base, boolean inside, boolean open) {
        var block = ModBlocks.SUBMARINE_HULL.get("hatch").get();
        for (int y=0; y<2; y++) {
            var pos = base.above(y);
            var state = level.getBlockState(pos);
            if (!state.isAir() && !state.is(block)) continue;
            var target = open ? Blocks.AIR.defaultBlockState() : block.defaultBlockState()
                    .setValue(SubmarineHatchBlock.INSIDE,inside).setValue(SubmarineHatchBlock.UPPER,y==1);
            if (state != target) level.setBlock(pos,target,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    public static boolean docked(ServerLevel level) {
        return voyage(level).docked();
    }

    public static boolean canCross(ServerPlayer player, boolean entering, boolean notify) {
        ServerLevel level = player.serverLevel();
        if (!FestivalService.isPassiveVenuePresent(level, NightMarketPainterService.FESTIVAL_ID)) return false;
        if (!docked(level)) {
            if (notify) ObjectDialogueService.show(player, "stardewcraft.night_market.submarine.in_use");
            return false;
        }
        if (!entering) return true;
        int time = FestivalService.currentTimeOfDay();
        if (time >= 1700 && time < 2300 && marketOpen()) return true;
        if (notify) ObjectDialogueService.show(player, "stardewcraft.shop.hours.locked_range",
                com.stardew.craft.shop.ShopHoursService.timeComponent(1700),
                com.stardew.craft.shop.ShopHoursService.timeComponent(2300));
        return false;
    }

    public static void crossed(ServerPlayer player, boolean entering) {
        if (entering) player.getPersistentData().putInt(BOARDING_DAY, StardewTimeManager.get().getAbsoluteDay());
        else {
            player.getPersistentData().remove(BOARDING_DAY);
            FishingSessionManager.get(player.server).cancel(player);
        }
    }

    public static void openCaptain(ServerPlayer player) {
        if (!atCaptain(player) || !marketOpen()) return;
        var level = player.serverLevel();
        var session = FestivalWorldData.get(level).getSession(NightMarketPainterService.FESTIVAL_ID).orElse(null);
        if (session == null) return;
        var voyage = session.submarine();
        if (!voyage.docked() && !voyage.canFish(level.getGameTime())) return;
        String key = voyage.docked() ? "question" : "ascend";
        OFFERS.put(player, new Offer(session, voyage, level.getGameTime() + 1200));
        Component question = Component.translatable("stardewcraft.night_market.submarine." + key);
        PacketDistributor.sendToPlayer(player, new OpenDesertFestivalQuestionPayload(
                QUESTION_CONTEXT, 0, "", Component.Serializer.toJson(question, player.registryAccess()),
                List.of(response(CHOICE_YES, Component.translatable("stardewcraft.dialog.yes"), player),
                        response("no", Component.translatable("stardewcraft.dialog.no"), player))));
    }

    public static void handleQuestionResponse(ServerPlayer player, String choiceId) {
        Offer offer = OFFERS.remove(player);
        if (offer == null || !CHOICE_YES.equals(choiceId) || !atCaptain(player) || !marketOpen()) return;
        var level = player.serverLevel();
        long now = level.getGameTime();
        var session = FestivalWorldData.get(level).getSession(NightMarketPainterService.FESTIVAL_ID).orElse(null);
        if (session != offer.session() || !session.submarine().equals(offer.voyage()) || now > offer.until()) return;
        boolean returning = !session.submarine().docked();
        if (!returning && !PlayerStardewDataAPI.removeMoney(player, TOUR_PRICE)) {
            ObjectDialogueService.show(player, "stardewcraft.night_market.submarine.no_money");
            return;
        }
        if (returning) {
            for (ServerPlayer passenger : level.players()) {
                if (!isInsideSubmarineBounds(passenger.blockPosition())) continue;
                FishingSessionManager.get(level.getServer()).cancel(passenger);
                if (inPoolRecess(passenger.blockPosition()) && (overPool(passenger.blockPosition()) || passenger.getY() < POOL_MIN.getY())) {
                    ModTeleport.to(passenger, level, SUBMARINE_ARRIVAL_POS, passenger.getYRot(), passenger.getXRot());
                }
            }
        }
        setVoyage(level, session, new SubmarineVoyage(now, returning));
        if (returning) cabinSound(level, ModSounds.SUBMARINE_LANDING.get());
    }

    public static void tick(ServerLevel level, FestivalSessionState session) {
        var voyage = session.submarine();
        long now = level.getGameTime();
        long age = now - voyage.startedAt();
        if (!voyage.docked()) {
            if (!voyage.returning() && age == SubmarineVoyage.TRAVEL_TICKS) cabinSound(level, ModSounds.SUBMARINE_LANDING.get());
            if (age == 4 || age == 8) cabinSound(level, ModSounds.COWBOY_MONSTERHIT.get());
            if (!voyage.returning() && age == SubmarineVoyage.TRAVEL_TICKS + SubmarineVoyage.HATCH_TICKS)
                cabinSound(level, ModSounds.NEW_ARTIFACT.get());
        }
        if (voyage.reachedSurface(now)) {
            cabinSound(level, ModSounds.PULL_ITEM_FROM_WATER.get());
            setVoyage(level, session, SubmarineVoyage.DOCKED);
        } else {
            syncPool(level, voyage);
        }
    }

    private static void setVoyage(ServerLevel level, FestivalSessionState session, SubmarineVoyage voyage) {
        if (voyage.returning() || voyage.docked()) clearSplash(level);
        session.setSubmarine(voyage);
        FestivalWorldData.get(level).setDirty();
        syncPool(level, voyage);
        PacketDistributor.sendToPlayersInDimension(level, new NightMarketStatePayload(true, voyage));
    }

    static SubmarineVoyage voyage(ServerLevel level) {
        return FestivalWorldData.get(level).getSession(NightMarketPainterService.FESTIVAL_ID)
                .map(FestivalSessionState::submarine).orElse(SubmarineVoyage.DOCKED);
    }

    private static void cabinSound(ServerLevel level, SoundEvent cue) {
        for (var p : level.players()) {
            if (isInsideSubmarineBounds(p.blockPosition())) p.playNotifySound(cue, SoundSource.BLOCKS, 1, 1);
        }
    }

    private static void clearSplash(ServerLevel level) {
        var splashes = FishSplashState.get(level);
        if (splashes.get("Submarine") == null) return;
        splashes.remove("Submarine");
        FishSplashState.broadcastChange(level, "Submarine", null);
    }

    /** Evaluate shoreline distance on the 12-by-5 source pool before mapping to the built well. */
    public static void updateFishingSplash(ServerLevel level, int gameMinutes) {
        if (!marketOpen() || !fishingAllowed(level) || !level.hasChunkAt(POOL_MIN)) return;
        var random = StardewDeterministicRandom.createFromDoubles(StardewTimeManager.get().getAbsoluteDay(),
                level.getSeed() / 2, FestivalService.currentTimeOfDay(), 0, 0);
        var splashes = FishSplashState.get(level);
        if (splashes.get("Submarine") != null) {
            if (random.nextDouble() < .25) clearSplash(level);
            return;
        }
        // Submarine.performTenMinuteUpdate consumes the guaranteed splash-chance roll first.
        random.nextDouble();
        for (int attempt = 0; attempt < 2; attempt++) {
            int x = random.nextInt(12), z = random.nextInt(5);
            int distance = Math.min(Math.min(x, 11 - x), Math.min(z, 4 - z));
            if (distance < 2 || distance > 4) continue;
            var pos = POOL_MIN.offset(x, -1, z);
            if (!level.getBlockState(pos).is(Blocks.WATER)) continue;
            splashes.put("Submarine", new FishSplashState.Entry(pos, gameMinutes));
            FishSplashState.broadcastChange(level, "Submarine", pos);
            cabinSound(level, ModSounds.WATER_SLOSH.get());
            return;
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer departing)) return;
        OFFERS.remove(departing);
        if (isStardewLevel(departing.serverLevel()) && onGangway(departing.blockPosition())
                && FestivalService.isPassiveVenuePresent(departing.serverLevel(), NightMarketPainterService.FESTIVAL_ID)) {
            departing.getPersistentData().putInt(BOARDING_DAY, StardewTimeManager.get().getAbsoluteDay());
        }
        if (!inOpenCabin(departing)) return;
        var level = departing.serverLevel();
        var session = FestivalWorldData.get(level).getSession(NightMarketPainterService.FESTIVAL_ID).orElse(null);
        if (session == null || session.submarine().docked() || session.submarine().returning()) return;
        if (level.players().stream().noneMatch(p -> p != departing && isInsideSubmarineBounds(p.blockPosition()))) {
            // An empty vessel releases its boarding lock even if the only passenger never reconnects.
            setVoyage(level, session, SubmarineVoyage.DOCKED);
        }
    }

    private static boolean marketOpen() {
        return FestivalService.isPassiveFestivalOpen(NightMarketPainterService.FESTIVAL_ID);
    }

    private static boolean atCaptain(ServerPlayer player) {
        return player != null && isStardewLevel(player.serverLevel()) && isInsideSubmarineBounds(player.blockPosition())
                && CAPTAIN_POS.closerToCenterThan(player.position(), 5);
    }

    private static boolean overPool(BlockPos pos) {
        return pos != null && pos.getX() >= POOL_MIN.getX() && pos.getX() < POOL_MIN.getX() + POOL_WIDTH
                && pos.getZ() >= POOL_MIN.getZ() && pos.getZ() < POOL_MIN.getZ() + POOL_LENGTH;
    }

    private static boolean inPoolRecess(BlockPos pos) {
        return pos.getY() >= POOL_MIN.getY() - 2 && pos.getY() <= POOL_MIN.getY()
                && pos.getX() >= POOL_MIN.getX() - 1 && pos.getX() <= POOL_MIN.getX() + POOL_WIDTH
                && pos.getZ() >= POOL_MIN.getZ() - 1 && pos.getZ() <= POOL_MIN.getZ() + POOL_LENGTH;
    }

    public static boolean atFishingPool(ServerLevel level, BlockPos pos) {
        return isStardewLevel(level) && overPool(pos) && pos.getY() >= POOL_MIN.getY() - 1
                && pos.getY() <= POOL_MIN.getY() + 1 && marketOpen();
    }

    public static boolean inOpenCabin(ServerPlayer player) {
        return isStardewLevel(player.serverLevel()) && isInsideSubmarineBounds(player.blockPosition()) && marketOpen();
    }

    public static boolean fishingAllowed(ServerLevel level) {
        return voyage(level).canFish(level.getGameTime());
    }

    private static void syncPool(ServerLevel level, SubmarineVoyage voyage) {
        if (!level.hasChunkAt(POOL_MIN) || !level.hasChunkAt(POOL_MIN.offset(POOL_WIDTH-1, 0, POOL_LENGTH-1))) {
            COVERED_COLUMNS.remove(level);
            return;
        }
        // Never write shutters into the ordinary seabed while the overlay is still being applied.
        if (!installed(level)) return;
        com.stardew.craft.festival.SubmarineReef.sync(level,voyage);
        if (level.getGameTime() % 10 == 0 || level.getGameTime() == voyage.startedAt()) syncCaptain(level, voyage);
        syncPilotLight(level, voyage.signal(level.getGameTime()));
        // Surface light recedes over the descent. Sea pickles retain their own local light.
        long time = level.getGameTime();
        if (time % 10 == 0 || voyage.startedAt() == time) {
            int brightness = 13 - (int) Math.round(9 * voyage.depth(time));
            for (var pos : REEF_LIGHTS) {
                if (!level.hasChunkAt(pos)) continue;
                var light = level.getBlockState(pos);
                var intensity = net.minecraft.world.level.block.LightBlock.LEVEL;
                if (light.is(Blocks.LIGHT) && light.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED)
                        && light.getValue(intensity) != brightness) {
                    level.setBlock(pos, light.setValue(intensity, brightness), Block.UPDATE_CLIENTS);
                }
            }
        }
        double aperture = voyage.aperture(level.getGameTime());
        int covered = (int)Math.ceil((1 - aperture) * POOL_WIDTH / 2.0 - 1e-6);
        if (COVERED_COLUMNS.getOrDefault(level, -1) != covered) {
            updatePoolBlocks(level, covered);
            COVERED_COLUMNS.put(level, covered);
        }
    }

    private static void syncPilotLight(ServerLevel level, SubmarineVoyage.Signal signal) {
        if (!level.hasChunkAt(PILOT_LIGHT)) return;
        var state = level.getBlockState(PILOT_LIGHT);
        var intensity = net.minecraft.world.level.block.LightBlock.LEVEL;
        // Only remove the light this fixture places. The overlay restores the ordinary seabed.
        if (signal == SubmarineVoyage.Signal.OFF) {
            if (state.is(Blocks.LIGHT) && state.getValue(intensity) == 10) {
                level.setBlock(PILOT_LIGHT, Blocks.AIR.defaultBlockState(), 3);
            }
        } else if (state.isAir()) {
            level.setBlock(PILOT_LIGHT, Blocks.LIGHT.defaultBlockState().setValue(intensity, 10), 3);
        }
    }

    private static void updatePoolBlocks(ServerLevel level, int covered) {
        for (int x = 0; x < POOL_WIDTH; x++) {
            boolean solid = x < covered || POOL_WIDTH - 1 - x < covered;
            for (int z = 0; z < POOL_LENGTH; z++) {
                BlockPos pos = POOL_MIN.offset(x, 0, z);
                if (!level.hasChunkAt(pos)) continue;
                var current = level.getBlockState(pos);
                var shutter = ModBlocks.SUBMARINE_HULL.get("shutter").get();
                if (solid && (current.isAir() || current.is(Blocks.WATER))) level.setBlock(pos, shutter.defaultBlockState(), 2);
                if (!solid && current.is(shutter)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.getPersistentData().contains(BOARDING_DAY)) return;
        if (isStardewLevel(player.serverLevel()) && onGangway(player.blockPosition())) {
            if (!FestivalService.isPassiveVenuePresent(player.serverLevel(), NightMarketPainterService.FESTIVAL_ID)) {
                leave(player, PERMANENT_PIER);
            } else {
                player.getPersistentData().remove(BOARDING_DAY);
            }
        } else if (!isStardewLevel(player.serverLevel()) || !isInsideSubmarineBounds(player.blockPosition())) {
            player.getPersistentData().remove(BOARDING_DAY);
        } else if (player.getPersistentData().getInt(BOARDING_DAY) != StardewTimeManager.get().getAbsoluteDay() || !marketOpen()) {
            leave(player, PERMANENT_PIER);
        } else if (inPoolRecess(player.blockPosition()) && !fishingAllowed(player.serverLevel())) {
            ModTeleport.to(player, player.serverLevel(), SUBMARINE_ARRIVAL_POS, player.getYRot(), player.getXRot());
        }
    }

    // The seven temporary planks end at x=32. The permanent pier begins at x=33.
    static boolean onGangway(BlockPos pos) {
        return pos.getY() >= 60 && pos.getY() <= 62
                && ((pos.getX() == 26 && pos.getZ() >= 157 && pos.getZ() <= 158)
                || (pos.getZ() == 159 && pos.getX() >= 26 && pos.getX() <= 32));
    }

    public static boolean isInsideSubmarineBounds(BlockPos pos) {
        if (pos == null) return false;
        if (inPoolRecess(pos)) return true;
        if (pos.getX() == EXIT_BOTTOM_POS.getX() && pos.getZ() == EXIT_BOTTOM_POS.getZ() + 1
                && pos.getY() >= EXIT_BOTTOM_POS.getY() && pos.getY() <= EXIT_TOP_POS.getY()) return true;
        int row = pos.getZ() - 148;
        return row >= 0 && row < CABIN_WEST.length && pos.getY() >= 44 && pos.getY() < 49
                && pos.getX() >= CABIN_WEST[row] && pos.getX() <= CABIN_EAST[row];
    }

    private static void leave(ServerPlayer player, BlockPos pier) {
        crossed(player, false);
        ModTeleport.to(player, player.serverLevel(), pier, SOUTH_YAW, 0.0F);
        player.fallDistance = 0.0F;
    }

    private static OpenDesertFestivalQuestionPayload.ResponseOption response(
            String id,
            Component label,
            ServerPlayer player) {
        return new OpenDesertFestivalQuestionPayload.ResponseOption(
            id,
            Component.Serializer.toJson(label, player.registryAccess())
        );
    }

    private static boolean isStardewLevel(ServerLevel level) {
        return level != null && ModDimensions.STARDEW_VALLEY.equals(level.dimension());
    }
}
