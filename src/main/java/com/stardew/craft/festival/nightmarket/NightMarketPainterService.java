package com.stardew.craft.festival.nightmarket;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.festival.FestivalInteractionBlocks;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.gingerisland.ParcelOverflowMenu;
import com.stardew.craft.network.payload.HoldUpItemPayload;
import com.stardew.craft.network.ItemPickupHudPacket;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.OpenDesertFestivalQuestionPayload;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class NightMarketPainterService {
    static final String MODEL = "night_market_lupini";
    static final UUID ARTIST = UUID.nameUUIDFromBytes(("stardewcraft:" + MODEL).getBytes(StandardCharsets.UTF_8));
    public static final String FESTIVAL_ID = "NightMarket";
    public static final String TARGET_ID = "night_market_painter";
    public static final String MARKER_TAG = "sdv_festival_marker:night_market_painter";
    public static final String QUESTION_CONTEXT = "night_market_painter";

    public static final BlockPos INTERACTION_BOTTOM_POS = new BlockPos(84, 60, 152);
    public static final BlockPos INTERACTION_TOP_POS = INTERACTION_BOTTOM_POS.above();
    public static final BlockPos PAINTING_MAIN_POS = new BlockPos(82, 60, 152);
    public static final BlockPos PAINTING_EXTENSION_POS = PAINTING_MAIN_POS.east();

    private static final BlockPos OLD_PAINTER = new BlockPos(81, 60, 153);
    private static final BlockPos OLD_PICTURE = new BlockPos(82, 61, 153);
    // Source furniture IDs 1838, 1840, ..., 1854. Inventory and exhibition share this ordering.
    private static final List<com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredBlock<Block>> PAINTINGS = List.of(
        ModBlocks.RED_EAGLE, ModBlocks.PORTRAIT_OF_A_MERMAID, ModBlocks.SOLAR_KINGDOM,
        ModBlocks.CLOUDS, ModBlocks.THOUSAND_YEARS_FROM_NOW, ModBlocks.THREE_TREES,
        ModBlocks.THE_SERPENT, ModBlocks.TROPICAL_FISH_173, ModBlocks.LAND_OF_CLAY);
    private static final Map<ServerPlayer, String> OFFERS = new WeakHashMap<>();
    private static final int PAINTING_PRICE = 1200;
    private static final String CHOICE_YES = "yes";

    private NightMarketPainterService() {
    }

    public static void install(ServerLevel level) {
        if (!isStardewLevel(level)) {
            return;
        }
        removeLegacyDisplay(level);
        FestivalInteractionBlocks.remove(level, INTERACTION_BOTTOM_POS, TARGET_ID);
        FestivalInteractionBlocks.remove(level, INTERACTION_TOP_POS, TARGET_ID);
        if (level.isPositionEntityTicking(INTERACTION_BOTTOM_POS) && level.getEntity(ARTIST) == null) {
            var actor = ModEntities.EVENT_ACTOR.get().create(level);
            if (actor != null) {
                actor.setUUID(ARTIST);
                actor.setNpcId(MODEL);
                actor.moveTo(INTERACTION_BOTTOM_POS.getX() + .72, INTERACTION_BOTTOM_POS.getY(),
                        INTERACTION_BOTTOM_POS.getZ() + .92, 0, 0);
                actor.setYBodyRot(0);
                actor.setYHeadRot(0);
                level.addFreshEntity(actor);
            }
        }
        setDisplay(level, isPaintingSold() ? 0 : currentPaintingIndex() + 1);
    }

    // Festival actors are transient. Restore the painter when the pier is revisited, even before opening.
    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !isStardewLevel(level)
                || level.getGameTime() % 4 != 0 || !level.isPositionEntityTicking(INTERACTION_BOTTOM_POS)) return;
        if (level.getEntity(ARTIST) instanceof EventActorEntity artist) {
            if ("present".equals(artist.getCustomAnimationName())
                    && level.getGameTime() - artist.getCustomAnimationStartTick() >= 48) artist.clearCustomAnimation();
        } else if (level.getGameTime() % 20 == 0 && FestivalService.isPassiveVenuePresent(level, FESTIVAL_ID)) {
            install(level);
        }
    }

    private static void removeLegacyDisplay(ServerLevel level) {
        if (!(level.getBlockEntity(OLD_PAINTER) instanceof com.stardew.craft.blockentity.PortalTriggerBlockEntity marker)
                || !TARGET_ID.equals(marker.getTargetId())) return;
        FestivalInteractionBlocks.remove(level, OLD_PAINTER, TARGET_ID);
        FestivalInteractionBlocks.remove(level, OLD_PAINTER.above(), TARGET_ID);
        MapDecorStaticBlock.runWithDropsSuppressed(() -> {
            for (BlockPos pos : List.of(OLD_PICTURE, OLD_PICTURE.east())) {
                if (PAINTINGS.stream().anyMatch(p -> level.getBlockState(pos).is(p.get()))) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        });
    }

    public static void cleanup(ServerLevel level) {
        if (!isStardewLevel(level)) {
            return;
        }
        removeLegacyDisplay(level);
        FestivalInteractionBlocks.remove(level, INTERACTION_BOTTOM_POS, TARGET_ID);
        FestivalInteractionBlocks.remove(level, INTERACTION_TOP_POS, TARGET_ID);
        if (level.getEntity(ARTIST) instanceof EventActorEntity artist) artist.discard();
        OFFERS.keySet().removeIf(p -> p.serverLevel() == level);
        restoreStand(level);
    }

    public static boolean interact(ServerPlayer player, EventActorEntity actor) {
        if (!ARTIST.equals(actor.getUUID()) || !MODEL.equals(actor.getNpcId()) || !atPainter(player)) return false;
        open(player, actor);
        return true;
    }

    private static void open(ServerPlayer player, EventActorEntity actor) {
        if (!FestivalService.isPassiveFestivalOpen(FESTIVAL_ID)) {
            ObjectDialogueService.show(player, "stardewcraft.night_market.painter.closed");
            return;
        }
        if (isPaintingSold()) {
            ObjectDialogueService.show(player, "stardewcraft.night_market.painter.sold");
            return;
        }

        if (!actor.hasCustomAnimation()) actor.setCustomAnimation("present", false);
        OFFERS.put(player, paintingSoldFlag());
        Component question = Component.translatable("stardewcraft.night_market.painter.question");
        PacketDistributor.sendToPlayer(player, new OpenDesertFestivalQuestionPayload(
            QUESTION_CONTEXT,
            0,
            "",
            Component.Serializer.toJson(question),
            List.of(
                response(CHOICE_YES, Component.translatable("stardewcraft.dialog.yes"), player),
                response("no", Component.translatable("stardewcraft.dialog.no"), player)
            )
        ));
    }

    public static void handleQuestionResponse(ServerPlayer player, String choiceId) {
        String offered = OFFERS.remove(player);
        if (!CHOICE_YES.equals(choiceId) || !atPainter(player) || !FestivalService.isPassiveFestivalOpen(FESTIVAL_ID)
                || !paintingSoldFlag().equals(offered)) return;
        if (isPaintingSold()) {
            ObjectDialogueService.show(player, "stardewcraft.night_market.painter.sold");
            return;
        }
        if (!PlayerStardewDataAPI.removeMoney(player, PAINTING_PRICE)) {
            ObjectDialogueService.show(player, "stardewcraft.night_market.painter.no_money");
            return;
        }

        ItemStack painting = new ItemStack(PAINTINGS.get(currentPaintingIndex()).get());
        markPaintingSoldForParty(player);
        setDisplay(player.serverLevel(), 0);

        ItemStack remainder = painting.copy();
        player.getInventory().add(remainder);
        if (remainder.isEmpty()) {
            HoldUpItemPayload.sendTo(player, painting);
            ItemPickupHudPacket.sendTo(player, painting, 1, false);
        } else {
            var menu = new SimpleMenuProvider((id, inventory, viewer) -> new ParcelOverflowMenu(id, inventory, remainder),
                    painting.getHoverName());
            if (player.openMenu(menu).isEmpty()) player.drop(remainder, false);
        }
        player.playNotifySound(ModSounds.PURCHASE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        player.server.getPlayerList().broadcastSystemMessage(
            Component.translatable("stardewcraft.night_market.painter.announcement",
                    com.stardew.craft.player.PlayerDisplayName.get(player)),
            false
        );
    }

    public static boolean isProtectedDisplayPosition(ServerLevel level, BlockPos pos) {
        if (!FestivalService.isPassiveVenuePresent(level, FESTIVAL_ID) || pos == null) {
            return false;
        }
        return inFootprint(pos) && level.getBlockState(pos).is(ModBlocks.NIGHT_MARKET_PAINTING_EASEL.get());
    }

    private static boolean inFootprint(BlockPos pos) {
        return pos.getZ() == PAINTING_MAIN_POS.getZ() && pos.getX() >= PAINTING_MAIN_POS.getX()
                && pos.getX() <= PAINTING_EXTENSION_POS.getX() && pos.getY() >= PAINTING_MAIN_POS.getY()
                && pos.getY() <= PAINTING_MAIN_POS.getY() + 1;
    }

    private static boolean atPainter(ServerPlayer player) {
        return FestivalService.isPassiveVenuePresent(player.serverLevel(), FESTIVAL_ID)
                && player.serverLevel().getEntity(ARTIST) instanceof EventActorEntity artist
                && PortEntities.canInteractWithEntity(player, artist, 0);
    }

    private static void setDisplay(ServerLevel level, int picture) {
        var easel = ModBlocks.NIGHT_MARKET_PAINTING_EASEL.get();
        var main = easel.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.SOUTH)
                .setValue(NightMarketEaselBlock.PAINTING, picture);
        var cells = BlockPos.betweenClosed(PAINTING_MAIN_POS, PAINTING_EXTENSION_POS.above());
        for (BlockPos pos : cells) {
            var existing = level.getBlockState(pos);
            if (!existing.is(easel) && !existing.equals(templateSupport(pos))) return;
        }
        for (BlockPos pos : cells) {
            BlockState state = pos.equals(PAINTING_MAIN_POS) ? main : main.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
            if (!level.getBlockState(pos).equals(state)) level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    static BlockState templateSupport(BlockPos pos) {
        if (pos.getY() > PAINTING_MAIN_POS.getY()) return Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        var connection = pos.getX() == PAINTING_MAIN_POS.getX()
            ? net.minecraft.world.level.block.FenceBlock.EAST : net.minecraft.world.level.block.FenceBlock.WEST;
        return Blocks.SPRUCE_FENCE.defaultBlockState().setValue(connection, true);
    }

    private static void restoreStand(ServerLevel level) {
        // Restore the venue's four support blocks before its own patch restores the original pier.
        for (BlockPos pos : BlockPos.betweenClosed(PAINTING_MAIN_POS, PAINTING_EXTENSION_POS.above())) {
            if (level.getBlockState(pos).is(ModBlocks.NIGHT_MARKET_PAINTING_EASEL.get())) {
                MapDecorStaticBlock.replaceStructureCell(level, pos, templateSupport(pos), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    private static boolean isPaintingSold() {
        String flag = paintingSoldFlag();
        return PlayerDataManager.get().getAllPlayerData().values().stream().anyMatch(data -> data.hasMailFlag(flag));
    }

    private static void markPaintingSoldForParty(ServerPlayer purchaser) {
        PlayerDataManager manager = PlayerDataManager.get();
        manager.getOrCreateData(purchaser.getUUID());
        for (ServerPlayer online : purchaser.server.getPlayerList().getPlayers()) {
            manager.getOrCreateData(online.getUUID());
        }
        String flag = paintingSoldFlag();
        for (PlayerStardewData data : manager.getAllPlayerData().values()) {
            data.addMailFlag(flag);
        }
        manager.setDirty();
        for (ServerPlayer online : purchaser.server.getPlayerList().getPlayers()) {
            PlayerDataEventHandler.syncPlayerData(online, manager.getData(online.getUUID()));
        }
    }

    private static String paintingSoldFlag() {
        StardewTimeManager time = StardewTimeManager.get();
        return "NightMarketYear" + time.getCurrentYear() + "Day" + currentFestivalDay() + "_paintingSold";
    }

    private static int currentPaintingIndex() {
        int yearCycle = Math.floorMod(StardewTimeManager.get().getCurrentYear() - 1, 3);
        return yearCycle * 3 + currentFestivalDay() - 1;
    }

    private static int currentFestivalDay() {
        int day = FestivalService.getDayOfPassiveFestival(FESTIVAL_ID);
        return Math.max(1, Math.min(3, day));
    }

    private static OpenDesertFestivalQuestionPayload.ResponseOption response(
        String id,
        Component label,
        ServerPlayer player
    ) {
        return new OpenDesertFestivalQuestionPayload.ResponseOption(
            id,
            Component.Serializer.toJson(label)
        );
    }

    private static boolean isStardewLevel(ServerLevel level) {
        return level != null && ModDimensions.STARDEW_VALLEY.equals(level.dimension());
    }
}
