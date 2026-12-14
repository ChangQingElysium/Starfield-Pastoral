package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.network.ObjectDialogueService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

@EventBusSubscriber(modid=StardewCraft.MODID)
public final class HutFirstParrot {
    public static final BlockPos PERCH = new BlockPos(229,48,1822);
    public static final AABB ROOM = new AABB(225,47,1819,235,54,1829);
    public static final String INTRO = "ginger_hut_first_response";
    public static final String MEETING = "ginger_meet_leo";
    private static final String RECRUITED = "addedParrotBoy";
    private static final Map<ServerPlayer, Boolean> inside = new WeakHashMap<>();
    private record Offer(UUID nonce, UUID farm, ServerLevel level, long expires) {}
    private static final Map<ServerPlayer,Offer> offers = new WeakHashMap<>();
    private HutFirstParrot() {}

    static boolean scene(Level level) { return scene(level, BlockPos.ZERO); }
    static boolean scene(Level level, BlockPos offset) {
        var perch = PERCH.offset(offset);
        return (VolcanoPassages.portalWorld(level) || level.dimension().equals(Level.OVERWORLD))
                && level.hasChunkAt(perch) && LeoTreehouseDoor.intact(level,LeoTreehouseDoor.INSIDE.offset(offset))
                && LeoTreehouseDoor.intact(level,LeoTreehouseDoor.OUTSIDE.offset(offset));
    }

    public static void prepare(ServerLevel level) { prepare(level,BlockPos.ZERO); }
    public static void prepare(ServerLevel level, BlockPos offset) {
        var base = PERCH.offset(offset);
        if (!scene(level,offset)
                || !level.isEmptyBlock(base) || !level.isEmptyBlock(base.above())
                || !level.getBlockState(base.below()).isFaceSturdy(level,base.below(),Direction.UP)
                || !level.getBlockState(base.west()).is(GingerIslandBlocks.get("ginger_bamboo_mat"))
                || !level.getEntities(null,new AABB(base).expandTowards(0,1,0)).isEmpty()) return;
        var perch = (MapDecorStaticBlock) GingerIslandBlocks.get("ginger_parrot_perch");
        var state = perch.defaultBlockState().setValue(MapDecorStaticBlock.FACING,Direction.SOUTH);
        if (level.setBlock(base,state,2) && !perch.placeExtensions(level,base,state)) level.removeBlock(base,false);
    }

    static Optional<UUID> owner(ServerLevel level) { return owner(level,BlockPos.ZERO); }
    static Optional<UUID> owner(ServerLevel level, BlockPos offset) {
        var perch = PERCH.offset(offset);
        return IslandContext.isBound(level,perch) ? IslandContext.farmInstance(level,perch) : WillyDockLanding.recordedOwner(level);
    }

    static boolean station(Level level) { return station(level,BlockPos.ZERO); }
    static boolean station(Level level, BlockPos offset) {
        var perch = PERCH.offset(offset);
        var block=GingerIslandBlocks.get("ginger_parrot_perch");
        var bottom=level.getBlockState(perch);
        var top=level.getBlockState(perch.above());
        return bottom.is(block) && top.is(block) && bottom.getValue(MapDecorStaticBlock.PART)==MapDecorStaticBlock.Part.MAIN
                && top.getValue(MapDecorStaticBlock.PART)==MapDecorStaticBlock.Part.EXTENSION;
    }

    public static BlockPos offset(Player player) {
        return IslandInstanceSlots.translation(player.level(), player.blockPosition());
    }

    public static boolean inside(Player player) {
        return ROOM.move(offset(player)).contains(player.position());
    }

    private static void startScene(ServerPlayer player,String id) {
        var delta = offset(player);
        PacketDistributor.sendToPlayer(player,new com.stardew.craft.cutscene.network.CutsceneAnchorPayload(
                "ginger_island_origin",delta.getX(),delta.getY(),delta.getZ()));
        ServerCutsceneTracker.startEvent(player,id);
    }

    private static boolean eligible(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && inside(player) && scene(player.level(),offset(player))
                && station(player.level(),offset(player)) && PortEntities.canInteractWithBlock(player, PERCH.offset(offset(player)),0) && !ServerCutsceneTracker.isActive(player.getUUID());
    }

    // Coordinates are relative to the bottom of the station, in blocks.
    private static final AABB BIRD = new AABB(.22, 1.62, .24, .79, 2.69, .9);

    static boolean visibleBird(Player player, BlockPos station, Vec3 eye, Vec3 direction, double reach) {
        var hit = BIRD.move(station).clip(eye, eye.add(direction.scale(reach)));
        if (hit.isEmpty()) return false;
        var obstacle = player.level().clip(new ClipContext(eye,hit.get(),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,player));
        return obstacle.getType() == HitResult.Type.MISS;
    }

    public static boolean aimsAtBird(Player player) {
        return inside(player) && scene(player.level(),offset(player)) && station(player.level(),offset(player))
                && visibleBird(player, PERCH.offset(offset(player)), player.getEyePosition(), player.getLookAngle(), player.getBlockReach());
    }

    static void clickBird(ServerPlayer player) {
        if (aimsAtBird(player)) interact(player);
    }

    @SubscribeEvent public static void click(PlayerInteractEvent.RightClickBlock event) {
        var pos=event.getPos();
        var offset=IslandInstanceSlots.translation(event.getLevel(),pos);
        var perch=PERCH.offset(offset);
        if ((!pos.equals(perch) && !pos.equals(perch.above())) || event.getHand()!=InteractionHand.MAIN_HAND
                || !scene(event.getLevel(),offset) || !station(event.getLevel(),offset)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (event.getEntity() instanceof ServerPlayer player) interact(player);
    }

    private static void interact(ServerPlayer player) {
        if (!eligible(player)) return;
        owner(player.serverLevel(),offset(player)).filter(id->IslandContext.canModify(player,id)).ifPresent(id->{
            var data=GoldenWalnutData.get(player.server,id);
            if (data.firstParrotFed()) {
                sync(player,id);
                var hint = HutNutHints.today(player.serverLevel(), id);
                PacketDistributor.sendToPlayer(player, new WillyDockNetwork.HutHint(hint.name(), hint.count()));
                return;
            }
            if (data.firstParrotStart()>=0) return;
            levelSquawk(player.serverLevel(),offset(player));
            com.stardew.craft.mining.WalnutFeedback.showBalance(player, data.balance());
            if (data.balance()<1) {
                ObjectDialogueService.show(player,"ginger.hut.request");
                return;
            }
            var offer=new Offer(UUID.randomUUID(),id,player.serverLevel(),player.level().getGameTime()+200);
            offers.put(player,offer);
            PacketDistributor.sendToPlayer(player,new WillyDockNetwork.Offer(offer.nonce(),"ginger.hut.request"));
        });
    }

    static boolean confirm(ServerPlayer player, UUID nonce) {
        var offer=offers.get(player);
        if (offer==null || !offer.nonce().equals(nonce)) return false;
        offers.remove(player);
        var level=player.serverLevel();
        if (level!=offer.level() || level.getGameTime()>offer.expires() || !eligible(player)
                || owner(level,offset(player)).filter(offer.farm()::equals).isEmpty() || !IslandContext.canModify(player,offer.farm())) return true;
        var ledger = GoldenWalnutData.get(player.server,offer.farm());
        if (ledger.beginFirstParrot(level.getGameTime())) {
            com.stardew.craft.mining.WalnutFeedback.spent(player, java.util.Optional.of(offer.farm()), ledger.balance(), 1);
            levelSquawk(level, offset(player));
            level.playSound(null,PERCH.offset(offset(player)),com.stardew.craft.sound.ModSounds.DWOP.get(),SoundSource.BLOCKS,.7F,1F);
            for (var viewer:level.players()) if (ROOM.move(offset(player)).contains(viewer.position())) sync(viewer,offer.farm());
            startScene(player,"ginger_hut_toss");
        }
        return true;
    }

    private static void levelSquawk(ServerLevel level,BlockPos offset) {
        level.playSound(null,PERCH.offset(offset),ModSounds.PARROT_SQUAWK.get(),SoundSource.NEUTRAL,.8F,1.2F);
    }

    static void sync(ServerPlayer player, UUID id) {
        var data=GoldenWalnutData.get(player.server,id);
        boolean hiding = !recruited(player.serverLevel(), id);
        PacketDistributor.sendToPlayer(player,new WillyDockNetwork.HutStage(data.firstParrotStart(), hiding, data.isCollected("TreeNut"), data.treeHitTick()));
    }

    private static boolean recruited(ServerLevel level, UUID id) {
        var farm = com.stardew.craft.farm.FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(id);
        var owner = farm == null ? null : com.stardew.craft.player.PlayerDataManager.getPlayerData(farm.getOwnerUUID());
        return owner != null && (owner.hasMailFlag(RECRUITED) || owner.hasMailFlagForTomorrow(RECRUITED));
    }

    /** Leo has joined this farm's island copy (its hut meeting is done). */
    public static boolean leoLivesOnIsland(ServerLevel level, UUID farm) {
        return recruited(level, farm);
    }

    public static boolean leoLivesOnIsland(ServerLevel level) {
        var valley = level.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        return valley != null && owner(valley).filter(id -> recruited(valley, id)).isPresent();
    }

    static boolean leoLivesOnIsland(ServerPlayer player) {
        var level = player.serverLevel();
        if (level.dimension() != IslandInstanceSlots.DIMENSION) return leoLivesOnIsland(level);
        return owner(level,offset(player)).filter(id -> recruited(level,id)).isPresent();
    }

    public static void finishResponse(ServerPlayer player,String eventId) {
        if (MEETING.equals(eventId) && inside(player) && scene(player.level(),offset(player))) {
            var level = player.serverLevel();
            owner(level,offset(player)).filter(id -> IslandContext.canModify(player,id)).ifPresent(id -> {
                var farm = com.stardew.craft.farm.FarmInstanceRegistry.get(player.server).getFarmByInstanceId(id);
                if (farm == null || GoldenWalnutData.get(player.server,id).found() < 10) return;
                if (!recruited(level,id)) {
                    for (var member : farm.getAllFarmers()) {
                        var personal = com.stardew.craft.player.PlayerDataManager.getPlayerData(member);
                        personal.addMailFlag(RECRUITED);
                        var online = player.server.getPlayerList().getPlayer(member);
                        if (online != null) com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(online,personal);
                    }
                    com.stardew.craft.npc.runtime.NpcSpawnManager.forceSpawnNpc("leo");
                }
                for (var viewer : level.players()) if (ROOM.move(offset(player)).contains(viewer.position())) sync(viewer,id);
                LeoTreehouseDoor.landing(level, LeoTreehouseDoor.OUTSIDE.offset(offset(player)).south(), player).ifPresent(feet ->
                        com.stardew.craft.warp.ModTeleport.to(player,level,feet.x,feet.y,feet.z,0,0));
            });
            return;
        }
        if (!INTRO.equals(eventId) || !inside(player) || !scene(player.level(),offset(player))) return;
        LeoTreehouseDoor.landing(player.serverLevel(),new BlockPos(231,48,1824).offset(offset(player)),player).ifPresent(feet ->
                com.stardew.craft.warp.ModTeleport.to(player,player.serverLevel(),feet.x,feet.y,feet.z,-90,0));
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount%5!=0) return;
        if (!inside(player) || !scene(player.level(),offset(player))) {
            inside.remove(player);
            return;
        }
        var level=player.serverLevel();
        if (!station(level,offset(player))) prepare(level,offset(player));
        if (player.tickCount % 20 == 0 && !HutWalnutTree.present(level,offset(player))) HutWalnutTree.fit(level,offset(player));
        var farm=owner(level,offset(player));
        if (farm.isEmpty()) return;
        var data=GoldenWalnutData.get(player.server,farm.get());
        boolean entered = inside.put(player, Boolean.TRUE) == null;
        if (entered && data.found() >= 10 && !player.isSpectator() && IslandContext.canModify(player,farm.get())
                && !recruited(level,farm.get()) && ServerCutsceneTracker.canStartEvent(player,MEETING)) {
            // Farm members already inside share the introduction. Other islands retain their own events.
            for (var viewer : level.players()) {
                if (ROOM.move(offset(player)).contains(viewer.position()) && !viewer.isSpectator() && IslandContext.canModify(viewer,farm.get())
                        && ServerCutsceneTracker.canStartEvent(viewer,MEETING)) {
                    sync(viewer,farm.get());
                    startScene(viewer,MEETING);
                }
            }
            return;
        }
        data.finishFirstParrot(level.getGameTime());
        if (player.tickCount%20==0) sync(player,farm.get());
        if (data.firstParrotFed() && !recruited(level,farm.get()) && !player.isSpectator() && !ServerCutsceneTracker.isActive(player.getUUID())
                && !EventSeenData.get(level).hasSeen(player.getUUID(),INTRO) && ServerCutsceneTracker.canStartEvent(player,INTRO))
            startScene(player,INTRO);
    }
}
