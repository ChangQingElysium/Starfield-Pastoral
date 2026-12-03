package com.stardew.craft.mining;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.mine.SkullLobbyAssemblyBlock;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.emote.EmoteCatalog;
import com.stardew.craft.network.GlobalHudMessagePayload;
import com.stardew.craft.network.payload.EmoteBroadcastPayload;
import com.stardew.craft.network.payload.SkullShrineConfirmation;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.specialorder.QiChallengeOrders;
import com.stardew.craft.time.StardewTimeManager;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkWatchEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** The altar shares the lobby, but its appearance and night-time switch belong to each farm. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class SkullShrine {
    private static final String RULE = "SC_HARD";
    private static final String TEXT = "ginger.qi.skull_shrine.";
    private static final Map<OrdinaryMineLayout,Map<BlockPos,Part>> parts = new WeakHashMap<>();
    private static final Map<UUID,Prompt> prompts = new HashMap<>();
    private static final Map<UUID,Boolean> previousViews = new HashMap<>();

    private SkullShrine() {}

    private record Prompt(UUID id, BlockPos pos, int wing, int day) {}
    private record Part(SkullLobbyAssemblyBlock block, Direction facing, int section) {
        boolean matches(BlockState state) {
            return state.is(block) && state.getValue(SkullLobbyAssemblyBlock.FACING)==facing
                    && state.getValue(SkullLobbyAssemblyBlock.SECTION)==section;
        }
    }

    enum Use { LOCKED, CHALLENGE, ASK_TO_ENABLE, DISABLE, CANCEL_DISABLE, PENDING_ENABLE }

    static Use action(DangerousMineData.Mine shrine,int day,boolean challenge) {
        if (challenge) return Use.CHALLENGE;
        if (shrine==null || !shrine.shrineUnlocked(day)) return Use.LOCKED;
        boolean on=shrine.shrineOn(day);
        if (shrine.shrinePending(day)) return on ? Use.CANCEL_DISABLE : Use.PENDING_ENABLE;
        return on ? Use.DISABLE : Use.ASK_TO_ENABLE;
    }

    static boolean lit(DangerousMineData.Mine shrine,int day,boolean challenge) {
        return shrine!=null && ((shrine.shrineOn(day) || challenge) ^ shrine.shrinePending(day));
    }

    private static boolean inLobby(ServerPlayer player) {
        if (player.level().dimension()!=ModMiningDimensions.STARDEW_MINING) return false;
        return player.blockPosition().distSqr(MiningCoordinates.getFloorCenter(SkullCavernRuntime.LOBBY))<32*32;
    }

    private static Map<BlockPos,Part> authoredParts(ServerLevel level) {
        var lobby=OrdinaryMineLayout.load(level,SkullCavernRuntime.LOBBY);
        return parts.computeIfAbsent(lobby,layout -> {
            Map<BlockPos,Part> result=new HashMap<>();
            var assemblies=layout.metadata.getAsJsonArray("assemblies");
            if (assemblies==null) return Map.of();
            for (var entry : assemblies) {
                var assembly=entry.getAsJsonObject();
                SkullLobbyAssemblyBlock block=switch (assembly.get("block").getAsString()) {
                    case "skull_shrine_altar" -> ModBlocks.SKULL_SHRINE_ALTAR.get();
                    case "skull_shrine_wall" -> ModBlocks.SKULL_SHRINE_WALL.get();
                    default -> null;
                };
                if (block==null) continue;
                var xyz=assembly.getAsJsonArray("root");
                var root=layout.origin(SkullCavernRuntime.LOBBY)
                        .offset(xyz.get(0).getAsInt(),xyz.get(1).getAsInt(),xyz.get(2).getAsInt());
                var facing=Direction.valueOf(assembly.get("facing").getAsString().toUpperCase(Locale.ROOT));
                for (int i=0;i<block.sectionCount();i++) {
                    result.put(block.sectionAt(root,facing,i),new Part(block,facing,i));
                }
            }
            return Map.copyOf(result);
        });
    }

    private static boolean canReach(ServerPlayer player,BlockPos pos) {
        if (!inLobby(player) || !player.isAlive() || player.isSpectator() || !PortEntities.canInteractWithBlock(player, pos,0)) return false;
        var level=player.serverLevel();
        var part=authoredParts(level).get(pos);
        return part!=null && part.block()==ModBlocks.SKULL_SHRINE_ALTAR.get() && part.matches(level.getBlockState(pos));
    }

    public static boolean use(ServerPlayer player, BlockPos pos) {
        if (!canReach(player,pos)) return false;
        var farm=DangerousMines.stateFor(player);
        var shrine=farm==null ? null : farm.skull();
        int day=StardewTimeManager.get().getAbsoluteDay();
        switch (action(shrine,day,QiChallengeOrders.isRuleActive(player,RULE))) {
            case LOCKED -> emote(player,"question");
            case CHALLENGE -> emote(player,"pause");
            case ASK_TO_ENABLE -> {
                var prompt=new Prompt(UUID.randomUUID(),pos.immutable(),farm.wing(),day);
                prompts.put(player.getUUID(),prompt);
                PacketDistributor.sendToPlayer(player,new SkullShrineConfirmation.Open(prompt.id()));
            }
            case DISABLE -> {
                if (shrine.toggleTomorrow(day)) feedback(player,false,false);
            }
            case CANCEL_DISABLE -> {
                if (shrine.cancelToggle(day)) feedback(player,false,true);
            }
            case PENDING_ENABLE -> { /* The activation is already queued. */ }
        }
        return true;
    }

    public static void confirm(ServerPlayer player,UUID id,boolean choice) {
        var prompt=prompts.get(player.getUUID());
        if (prompt==null || !prompt.id().equals(id)) return;
        prompts.remove(player.getUUID());
        if (!choice || !canReach(player,prompt.pos())) return;
        var farm=DangerousMines.stateFor(player);
        int day=StardewTimeManager.get().getAbsoluteDay();
        if (farm==null || farm.wing()!=prompt.wing() || day!=prompt.day()) return;
        var shrine=farm.skull();
        if (action(shrine,day,QiChallengeOrders.isRuleActive(player,RULE))==Use.ASK_TO_ENABLE
                && shrine.toggleTomorrow(day)) feedback(player,true,false);
    }

    private static void feedback(ServerPlayer player,boolean enable,boolean cancelled) {
        DangerousMineData.get(player.server).setDirty();
        GlobalHudMessagePayload.sendTo(player,Component.translatable(TEXT+(cancelled?"cancelled":enable?"queued_on":"queued_off")));
        player.playNotifySound(enable?ModSounds.SERPENT_DIE.get():ModSounds.SKELETON_STEP.get(),SoundSource.BLOCKS,1,1);
        for (var viewer : player.serverLevel().players()) refreshView(viewer);
    }

    private static void emote(ServerPlayer player,String id) {
        PacketDistributor.sendToPlayer(player,new EmoteBroadcastPayload(player.getId(),
                EmoteCatalog.getBubbleBaseIndex(EmoteCatalog.byId(id))));
    }

    private static boolean litFor(ServerPlayer player) {
        var farm=DangerousMines.stateFor(player);
        return farm!=null && lit(farm.skull(),StardewTimeManager.get().getAbsoluteDay(),QiChallengeOrders.isRuleActive(player,RULE));
    }

    private static void sendView(ServerPlayer player,boolean active,ChunkPos chunk) {
        var level=player.serverLevel();
        for (var entry : authoredParts(level).entrySet()) {
            var pos=entry.getKey();
            var at=new ChunkPos(pos);
            if (chunk!=null ? !at.equals(chunk) : !level.getChunkSource().chunkMap.getPlayers(at,false).contains(player)) continue;
            if (!level.hasChunkAt(pos)) continue;
            var state=level.getBlockState(pos);
            if (entry.getValue().matches(state)) player.connection.send(new ClientboundBlockUpdatePacket(
                    pos,state.setValue(SkullLobbyAssemblyBlock.LIT,active)));
        }
    }

    private static void refreshView(ServerPlayer player) {
        if (!inLobby(player)) {
            clear(player);
            return;
        }
        boolean active=litFor(player);
        if (!Boolean.valueOf(active).equals(previousViews.put(player.getUUID(),active))) sendView(player,active,null);
    }

    private static void clear(ServerPlayer player) {
        prompts.remove(player.getUUID());
        previousViews.remove(player.getUUID());
    }

    @SubscribeEvent public static void onChunkSent(ChunkWatchEvent.Watch event) {
        var player=event.getPlayer();
        if (event.getLevel()==player.serverLevel() && inLobby(player)) sendView(player,litFor(player),event.getPos());
    }

    @SubscribeEvent public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension()!=ModMiningDimensions.STARDEW_MINING
                || level.getGameTime()%10!=0) return;
        for (var player : level.players()) refreshView(player);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clear(player);
    }

    @SubscribeEvent public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getFrom()==ModMiningDimensions.STARDEW_MINING && event.getEntity() instanceof ServerPlayer player) clear(player);
    }
}
