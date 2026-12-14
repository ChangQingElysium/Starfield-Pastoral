package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import java.util.*;
import net.minecraft.core.*;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.mining.WalnutFeedback;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Construction offers and paid work belong to the farm that owns the visited island. */
@EventBusSubscriber(modid="stardewcraft")
public enum IslandParrotWorks {
    WEST(-1,10,new BlockPos(159,60,1878),"Island_Turtle","ginger.south.wake_turtle"),
    HOUSE(-1,20,new BlockPos(139,60,1880),"Island_UpgradeHouse","ginger.west.build_house"),
    MAILBOX(-1,5,new BlockPos(139,60,1878),"Island_UpgradeHouse_Mailbox","ginger.west.deliver_mail"),
    OBELISK(-1,20,new BlockPos(127,60,1879),"Island_W_Obelisk","ginger.west.build_obelisk"),
    EXPRESS(-1,10,new BlockPos(127,63,1859),ParrotExpress.FLAG,"ginger.west.parrot_express"),
    DIG_SITE(-1,10,NorthDigSiteBridge.PERCH,"Island_UpgradeBridge","ginger.north.repair_bridge"),
    TRADER(-1,10,new BlockPos(163,62,1852),"Island_UpgradeTrader","ginger.north.build_trader"),
    RESORT(-1,20,new BlockPos(175,60,1892),"Island_Resort","ginger.south.build_resort"),
    BRIDGE(0,5,VolcanoPassages.ZERO.offset(27,5,39),"Island_VolcanoBridge",VolcanoEntranceBridge.QUESTION),
    EXIT(5,5,VolcanoFloorRooms.SUPPLY.origin().offset(29,5,34),"Island_VolcanoShortcutOut","ginger.volcano.build_exit");

    private static final String LEAVE="ginger.volcano.take_exit";
    final int cost;
    private final int floor;
    public final BlockPos perch;
    private final String flag,question;
    IslandParrotWorks(int floor,int cost,BlockPos perch,String flag,String question) {
        this.floor=floor; this.cost=cost; this.perch=perch; this.flag=flag; this.question=question;
    }
    private record Offer(UUID token, UUID farm, IslandParrotWorks work, boolean leaving, ServerLevel level, long expiry) {}
    private static final Map<ServerPlayer,Offer> offers=new WeakHashMap<>();
    Optional<FarmInstance> farm(ServerLevel level) {
        return farm(level, perch);
    }
    private Optional<FarmInstance> farm(ServerLevel level, BlockPos perch) {
        var idAtSite = IslandContext.isBound(level,perch) ? IslandContext.farmInstance(level,perch) : WillyDockLanding.recordedOwner(level);
        return idAtSite.map(id->FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(id));
    }
    /** The farm owning the copy of this work's island that contains {@code at} (either dimension). */
    Optional<FarmInstance> farmAt(ServerLevel level, BlockPos at) {
        return farm(level, perch.offset(IslandInstanceSlots.translation(level, at)));
    }
    boolean completedAt(ServerLevel level, BlockPos at) { return farmAt(level, at).map(this::completed).orElse(false); }
    boolean completed(FarmInstance host) { return has(host, flag); }
    boolean completed(ServerLevel level) { return farm(level).map(this::completed).orElse(false); }
    private String eventId() {
        return this == RESORT ? "ginger_resort_construction" : this == HOUSE ? "ginger_farmhouse_construction" : null;
    }
    private static boolean has(FarmInstance farm,String flag) {
        var data=PlayerDataManager.getPlayerData(farm.getOwnerUUID());
        return data.hasMailFlag(flag) || data.hasMailFlagForTomorrow(flag);
    }
    private ResourceLocation storage(FarmInstance farm) {
        if (this == MAILBOX || this == OBELISK || this == TRADER || this == DIG_SITE || this == EXPRESS) return new ResourceLocation("stardewcraft",
                "island_farm_work/" + farm.getInstanceId() + "/" + name().toLowerCase(Locale.ROOT));
        if (this == HOUSE) return new ResourceLocation("stardewcraft", "farmhouse_work/" + farm.getInstanceId());
        if (this == RESORT) return new ResourceLocation("stardewcraft", "resort_work/" + farm.getInstanceId());
        return new ResourceLocation("stardewcraft","volcano_work/"+farm.getInstanceId()+"/"+floor);
    }
    private boolean available(ServerLevel level,FarmInstance farm) {
        if (this == HOUSE || this == DIG_SITE || this == EXPRESS) return has(farm,"Island_Turtle");
        if (this == RESORT || this == MAILBOX || this == TRADER) return has(farm, "Island_UpgradeHouse");
        if (this == OBELISK) return has(farm, "Island_UpgradeHouse_Mailbox");
        if (this==WEST) return NorthTurtlePassage.open(GoldenWalnutData.get(level.getServer(),farm.getInstanceId()),level.getGameTime());
        return has(farm,"Island_Turtle") && (this==EXIT || has(farm,"reachedCaldera"));
    }
    private MapDecorStaticBlock post() { return (MapDecorStaticBlock)GingerIslandBlocks.get(floor < 0 ? "ginger_parrot_perch" : "ginger_volcano_parrot_perch"); }
    private static Block hole() { return GingerIslandBlocks.get("ginger_volcano_shortcut_hole"); }
    private boolean station(ServerLevel level, BlockPos perch) {
        var main=level.getBlockState(perch);
        var top=level.getBlockState(perch.above());
        return main.is(post()) && main.getValue(MapDecorStaticBlock.PART)==MapDecorStaticBlock.Part.MAIN
                && top.is(post()) && top.getValue(MapDecorStaticBlock.PART)==MapDecorStaticBlock.Part.EXTENSION;
    }
    private boolean supportsPerch(ServerLevel level, BlockPos perch) {
        var ground = level.getBlockState(perch.below());
        if (floor >= 0) {
            // Visited fifth floors can still have their original soil until the room migration runs.
            return ground.is(GingerIslandBlocks.get("ginger_volcano_floor"))
                    || this == EXIT && ground.is(ModBlocks.MINE_LAVA_SOIL.get());
        }
        if (this == MAILBOX || this == OBELISK || this == EXPRESS) return ground.is(ModBlocks.GRASS_BLOCK.get());
        return ground.is(ModBlocks.SAND.get());
    }
    private void prepareStation(ServerLevel level, BlockPos perch) {
        if (station(level, perch) || !level.isEmptyBlock(perch.above())
                || !(level.isEmptyBlock(perch) || this==EXIT && level.getBlockState(perch).is(hole()))) return;
        if (!supportsPerch(level, perch)) return;
        var main=post().defaultBlockState();
        if (floor < 0) main=main.setValue(MapDecorStaticBlock.FACING,Direction.SOUTH);
        level.setBlock(perch,main,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        if (!post().placeExtensions(level,perch,main)) level.removeBlock(perch,false);
    }
    private boolean clear(ServerLevel level, BlockPos perch) {
        var offset = perch.subtract(this.perch);
        if (this == MAILBOX || this == OBELISK) return IslandFarmServices.ready(level, offset, this == MAILBOX);
        if (this == EXPRESS) return ParrotExpress.Stop.FARM.present(level, offset);
        if (this == DIG_SITE) return NorthDigSiteBridge.installed(level,offset,false);
        if (this == TRADER) return IslandTraderBlock.structure(level,offset,false);
        if (this == HOUSE) return IslandFarmhouse.repair(level,offset,false);
        if (this == RESORT) return (level.dimension() != IslandInstanceSlots.DIMENSION ? ResortRestoration.construction(level, false)
                : ResortRestoration.construction(level, false, offset)) == ResortRestoration.Result.READY;
        // Instance copies have per-site gate turtles that WestTurtlePassage removes once the work is paid.
        if (this==WEST) return level.dimension() == IslandInstanceSlots.DIMENSION || WestTurtlePassage.actorReady(level);
        if (this==EXIT) return station(level, perch) && supportsPerch(level, perch);
        return VolcanoEntranceBridge.clearForBridge(level,perch);
    }
    private void finish(ServerLevel level, BlockPos perch) {
        if (this==WEST) { if (level.dimension() != IslandInstanceSlots.DIMENSION) WestTurtlePassage.wake(level); return; }
        if (this==EXIT) {
            MapDecorStaticBlock.runWithDropsSuppressed(()->level.removeBlock(perch,false));
            level.setBlock(perch.below(),hole().defaultBlockState(),Block.UPDATE_ALL);
            return;
        }
        var deck=GingerIslandBlocks.get("ginger_volcano_bridge_deck").defaultBlockState();
        var rail=GingerIslandBlocks.get("ginger_volcano_bridge_rail").defaultBlockState();
        var step=ModBlocks.VOLCANO_RETURN_GATE.get().defaultBlockState().setValue(VolcanoGatePartBlock.PART,5);
        for (int x=1;x<=5;x++) for (int z=-5;z<=-2;z++) {
            var pos=perch.offset(x,0,z);
            level.setBlock(pos,deck,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if(x==1 || x==5) level.setBlock(pos.above(),rail,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for(int x=2;x<=4;x++) for(int z:new int[]{-6,-1}) level.setBlock(perch.offset(x,0,z),step,Block.UPDATE_ALL);
    }
    private void broadcast(ServerLevel level, BlockPos perch, long start, long finish) {
        var packet = new WillyDockNetwork.ParrotWork(perch, start, finish);
        for (var viewer : level.players())
            if (perch.closerToCenterThan(viewer.position(), 36)) PacketDistributor.sendToPlayer(viewer, packet);
    }

    // Idle perches broadcast twice a second. Wake on the exact construction tick after payment.
    private final Map<ServerLevel, Map<BlockPos, Long>> due = new WeakHashMap<>();

    void visit(ServerLevel level) {
        visit(level, BlockPos.ZERO);
    }
    void visit(ServerLevel level, BlockPos offset) {
        if (!VolcanoPassages.portalWorld(level)) return;
        var perch = this.perch.offset(offset);
        long now = level.getGameTime();
        if (now % 10 != 0 && this.due.getOrDefault(level, Map.of()).getOrDefault(perch, -1L) != now) return;
        if (!level.hasChunkAt(perch)) return;
        var host = farm(level, perch).orElse(null);
        if (host == null) return;
        var storage = level.getServer().getCommandStorage();
        var key = this.storage(host);
        var progress = storage.get(key);
        if (this == WEST) WestTurtlePassage.reconcile(level, has(host, flag));
        if (progress.contains("finished")) {
            long finish = progress.getLong("finished");
            if (now - finish <= 120) this.broadcast(level, perch, progress.getLong("start"), finish);
            else {
                var remaining = new net.minecraft.nbt.CompoundTag();
                // Animation timestamps expire; the actual farm payment remains auditable.
                if (progress.contains("walnutsPaid")) remaining.putInt("walnutsPaid", progress.getInt("walnutsPaid"));
                if (this == TRADER || this == DIG_SITE) remaining.putInt("siteRevision",progress.getInt("siteRevision"));
                if (this == MAILBOX || this == OBELISK) remaining.putBoolean("installed", true);
                if (this==HOUSE) remaining.putInt("facadeRevision",progress.getInt("facadeRevision"));
                storage.set(key, remaining);
            }
            return;
        }
        boolean restored=has(host,this.flag);
        if (this == DIG_SITE && progress.getInt("siteRevision") < (restored ? 2 : 1)) {
            if (NorthDigSiteBridge.prepare(level,offset,restored)) {
                progress = progress.copy();
                progress.putInt("siteRevision",restored ? 2 : 1);
                storage.set(key,progress);
            } else if (!progress.contains("start")) return;
        }
        if (this==HOUSE && !restored && !progress.contains("start") && progress.getInt("facadeRevision")<2) {
            if (!IslandFarmhouse.facade(level,offset,false,true)) return;
            progress=progress.copy();
            progress.putInt("facadeRevision",2);
            storage.set(key,progress);
        }
        if (restored) {
            if (this == TRADER && progress.getInt("siteRevision") < IslandTraderBlock.SITE_REVISION && IslandTraderBlock.structure(level,offset,true)) {
                var saved=progress.copy();
                saved.putInt("siteRevision",IslandTraderBlock.SITE_REVISION);
                storage.set(key,saved);
            }
            if ((this == MAILBOX || this == OBELISK) && !progress.getBoolean("installed")
                    && IslandFarmServices.install(level, offset, host, this == MAILBOX)) {
                var installed = progress.copy();
                installed.putBoolean("installed", true);
                storage.set(key, installed);
            }
            return;
        }
        boolean active = progress.contains("start");
        if ((this == TRADER || this == DIG_SITE || this == EXPRESS) && !active && !available(level,host)) return;
        if (this == MAILBOX || this == OBELISK) {
            if (this == MAILBOX && !active) IslandFarmServices.stowAuthoredMailbox(level, offset);
            if (!active && !available(level, host)) return;
        }
        if (this == RESORT && !active) {
            if (level.dimension() != IslandInstanceSlots.DIMENSION) { if (!ResortRestoration.initializeRuins(level)) return; }
            else if (!ResortRestoration.initializeRuins(level, offset)) return;
        }
        if (!active && this == BRIDGE && !has(host, "reachedCaldera")) return;
        if (this != RESORT && this != HOUSE && (this!=WEST || !progress.getBoolean("postSupplied"))) {
            prepareStation(level, perch);
            if (this==WEST && station(level, perch)) {
                var installed=progress.copy();
                installed.putBoolean("postSupplied",true);
                storage.set(key,installed);
            }
        }
        if (!active && !available(level,host)) return;
        if (!(active && (this == RESORT || this == HOUSE)) && !station(level, perch)) return;
        long start = active ? progress.getLong("start") : -1;
        if (!active || now - start < 160 || this != RESORT && this != HOUSE && this != DIG_SITE && !this.clear(level, perch)) {
            this.broadcast(level, perch, start, -1);
            if (active && now < start+160) this.due.computeIfAbsent(level, ignored -> new HashMap<>()).put(perch,start+160);
            return;
        }
        if (this == RESORT) {
            var result = level.dimension() != IslandInstanceSlots.DIMENSION ? ResortRestoration.construction(level, true)
                    : ResortRestoration.construction(level, true, offset);
            if (result != ResortRestoration.Result.PLACED && result != ResortRestoration.Result.ALREADY_RESTORED) {
                this.broadcast(level, perch, start, -1);
                return;
            }
        } else if (this == EXPRESS) {
            MapDecorStaticBlock.runWithDropsSuppressed(() -> level.removeBlock(perch,false));
        } else if (this == DIG_SITE) {
            if (!NorthDigSiteBridge.repair(level, offset)) {
                this.broadcast(level, perch, start, -1);
                return;
            }
        } else if (this == TRADER) {
            if (!IslandTraderBlock.structure(level,offset,true)) return;
            MapDecorStaticBlock.runWithDropsSuppressed(()->level.removeBlock(perch,false));
        } else if (this == MAILBOX || this == OBELISK) {
            if (!IslandFarmServices.finish(level, offset, host, this == MAILBOX)) return;
            MapDecorStaticBlock.runWithDropsSuppressed(() -> level.removeBlock(perch, false));
        } else if (this == HOUSE) {
            if (!IslandFarmhouse.repair(level,offset,true)) return;
        } else {
            this.finish(level, perch);
        }
        var members = new HashSet<>(host.getMembers());
        members.add(host.getOwnerUUID());
        for (var member : members)
            PlayerDataManager.getPlayerData(member).addMailFlagForTomorrow(this.flag,StardewTimeManager.get().getAbsoluteDay());
        var completed = progress.copy();
        if (this==DIG_SITE) completed.putInt("siteRevision",2);
        if (this==TRADER) completed.putInt("siteRevision",IslandTraderBlock.SITE_REVISION);
        if (this==HOUSE) completed.putInt("facadeRevision",2);
        completed.putLong("finished", now);
        storage.set(key, completed);
        if (this.due.containsKey(level)) this.due.get(level).remove(perch);
        this.broadcast(level, perch, start, now);
        if (this != RESORT && this != HOUSE) level.playSound(null, perch, this==WEST ? ModSounds.SHADOW_DIE.get() : ModSounds.PARROT_WORK_COMPLETE.get(), SoundSource.BLOCKS, 1, 1);
    }
    private BlockPos perchAt(ServerPlayer player) {
        return perch.offset(IslandInstanceSlots.translation(player.level(), player.blockPosition()));
    }
    private boolean near(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && VolcanoPassages.portalWorld(player.level())
                && (floor >= 0 || player.level().dimension() == ModDimensions.STARDEW_VALLEY
                    || player.level().dimension() == IslandInstanceSlots.DIMENSION)
                && (floor < 0 || VolcanoPassages.floorAt(player.serverLevel(),player.blockPosition())==floor)
                && PortEntities.canInteractWithBlock(player, perchAt(player),0);
    }
    @SubscribeEvent public static void tickNorthWorks(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel sites && sites.dimension() == IslandInstanceSlots.DIMENSION) {
            // One visit per island copy with a player near each work; the dig-site eviction is IslandInstanceSlots.guardVisitor's.
            var seen = new HashSet<BlockPos>();
            for (var player : sites.players()) {
                var offset = IslandInstanceSlots.translation(sites, player.blockPosition());
                // RESORT is visited here too: ResortRestoration's own tick only covers the authored copy.
                for (var work : List.of(TRADER, DIG_SITE, EXPRESS, RESORT)) {
                    var perch = work.perch.offset(offset);
                    if (perch.closerToCenterThan(player.position(), 96) && sites.isPositionEntityTicking(perch)
                            && seen.add(perch)) work.visit(sites, offset);
                }
            }
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        if (level.isPositionEntityTicking(TRADER.perch)) TRADER.visit(level);
        if (level.isPositionEntityTicking(DIG_SITE.perch)) DIG_SITE.visit(level);
        if (level.isPositionEntityTicking(EXPRESS.perch)) EXPRESS.visit(level);
        NorthDigSiteBridge.guard(level);
    }

    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand()!=InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (IslandFarmServices.use(player,event.getPos()) || offerAt(player,event.getPos())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
    public static boolean aimsAtBird(net.minecraft.world.entity.player.Player player,BlockPos perch) {
        var local = perch.subtract(IslandInstanceSlots.translation(player.level(),perch));
        return VolcanoPassages.portalWorld(player.level())
                && player.level().getBlockState(perch).is((BRIDGE.perch.equals(local) || EXIT.perch.equals(local) ? BRIDGE : WEST).post()) && HutFirstParrot.visibleBird(player,perch,
                player.getEyePosition(),player.getLookAngle(),player.getBlockReach());
    }
    static int priceForQuestion(String question) {
        for (var work:values()) if (work.question.equals(question)) return work.cost;
        return WillyDockService.PRICE;
    }
    static boolean clickBird(ServerPlayer player) {
        for(var work:values()) if(work.near(player) && aimsAtBird(player,work.perchAt(player))) return offerAt(player,work.perchAt(player));
        return false;
    }
    private static boolean offerAt(ServerPlayer player,BlockPos clicked) {
        for(var work:values()) {
            var perch = work.perchAt(player);
            if (!clicked.equals(perch) && !clicked.equals(perch.above()) && !(work==EXIT && clicked.equals(perch.below()))) continue;
            if (!work.near(player)) return false;
            if (VolcanoShortcutDescent.active(player)) return true;
            var level=player.serverLevel();
            var host=work.farm(level, perch).orElse(null);
            if(host==null)return false;
            boolean leaving=work==EXIT && level.getBlockState(clicked).is(hole()) && has(host,work.flag);
            if (!leaving && (!work.station(level, perch) || !work.available(level,host) || has(host,work.flag)
                    || !IslandContext.canModify(player,host.getInstanceId()) || !work.clear(level, perch)
                    || level.getServer().getCommandStorage().get(work.storage(host)).contains("start"))) return false;
            if (!leaving) {
                int balance = GoldenWalnutData.get(player.server, host.getInstanceId()).balance();
                WalnutFeedback.showBalance(player, balance);
                if (balance < work.cost) {
                    ObjectDialogueService.show(player, work.question, work.cost);
                    return true;
                }
            }
            var offer=new Offer(UUID.randomUUID(),host.getInstanceId(),work,leaving,level,level.getGameTime()+200);
            offers.put(player,offer);
            PacketDistributor.sendToPlayer(player,new WillyDockNetwork.Offer(offer.token(),leaving?LEAVE:work.question));
            return true;
        }
        return false;
    }
    static boolean confirm(ServerPlayer player, UUID token) {
        var offer=offers.get(player);
        if(offer==null || !offer.token.equals(token)) return false;
        offers.remove(player);
        var work=offer.work;
        var perch=work.perchAt(player);
        var level=player.serverLevel();
        var host=work.farm(level, perch).orElse(null);
        if(level!=offer.level || host==null || !offer.farm.equals(host.getInstanceId()) || !work.near(player)
                || level.getGameTime()>offer.expiry) return true;
        if(offer.leaving) {
            if (has(host,work.flag) && level.getBlockState(perch.below()).is(hole()))
                VolcanoShortcutDescent.start(player);
            return true;
        }
        var storage=player.server.getCommandStorage();
        var key=work.storage(host);
        if (has(host,work.flag) || !work.available(level,host) || !IslandContext.canModify(player,offer.farm)
                || storage.get(key).contains("start") || !work.station(level, perch) || !work.clear(level, perch)) return true;
        // The camera is anchored at ginger_island_origin. The scene still waits on the crew at the authored
        // perch (WaitForParrotCrewCommand), which would never finish on a shifted copy, so instances skip it.
        var scene=work.eventId();
        if (scene!=null && !com.stardew.craft.cutscene.server.ServerCutsceneTracker.canStartEvent(player,scene)) return true;
        var ledger = GoldenWalnutData.get(player.server,offer.farm);
        if (ledger.spend(work.cost)) {
            WalnutFeedback.spent(player, java.util.Optional.of(offer.farm), ledger.balance(), work.cost);
            var progress=storage.get(key).copy();
            progress.putLong("start",level.getGameTime());
            progress.putInt("walnutsPaid",work.cost);
            storage.set(key,progress);
            work.due.computeIfAbsent(level, ignored -> new HashMap<>()).put(perch,level.getGameTime()+160);
            if (scene!=null) {
                var origin=perch.subtract(work.perch);
                PacketDistributor.sendToPlayer(player,new com.stardew.craft.cutscene.network.CutsceneAnchorPayload(
                        "ginger_island_origin",origin.getX(),origin.getY(),origin.getZ()));
                com.stardew.craft.cutscene.server.ServerCutsceneTracker.startEvent(player,scene);
            }
            work.broadcast(level, perch,level.getGameTime(),-1);
            level.playSound(null,perch,ModSounds.DWOP.get(),SoundSource.BLOCKS,.8F,1);
        }
        return true;
    }
}
