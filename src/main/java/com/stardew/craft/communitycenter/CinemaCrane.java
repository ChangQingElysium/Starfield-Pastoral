package com.stardew.craft.communitycenter;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.CinemaCranePayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.server.ServerStoppedEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

@EventBusSubscriber(modid="stardewcraft")
public final class CinemaCrane {
    private record Machine(UUID farm,CinemaAdmission venue) {}
    private record Round(UUID owner,CraneMotion motion) {}
    private record Quote(Machine machine,long until) {}
    private static final Map<Machine,Round> rounds=new HashMap<>();
    private static final Map<ServerPlayer,Quote> quotes=new WeakHashMap<>();
    private static final Map<ServerPlayer,CinemaCranePayload> shown=new WeakHashMap<>();
    private static final String RECORD="stardewcraft:cinema_crane/";
    private CinemaCrane() {}

    private static CompoundTag wallet(ServerPlayer p) {
        var row=CommunityCenterSavedData.get(p.serverLevel()).getAddonData(p.getUUID(),RECORD+p.getStringUUID());
        return row==null ? new CompoundTag() : row;
    }
    private static void save(ServerPlayer p,CompoundTag row) {
        CommunityCenterSavedData.get(p.serverLevel()).putAddonData(p.getUUID(),RECORD+p.getStringUUID(),row);
    }
    public static ItemStack prize(int index) {
        if (CraneMotion.isSmallPlush(index))
            return com.stardew.craft.block.ModBlocks.SMALL_JUNIMO_PLUSH.get().toy(index - CraneMotion.FIRST_SMALL_PLUSH);
        if (CraneMotion.isPoster(index))
            return com.stardew.craft.block.ModBlocks.FRAMED_MOVIE_POSTER.get().poster(index - CraneMotion.FIRST_POSTER);
        return switch(index) {
            case CraneMotion.DINO_EGG -> ModItems.DINOSAUR_EGG.toStack();
            case CraneMotion.OMNI_GEODES -> new ItemStack(ModItems.OMNI_GEODE.get(),5);
            case CraneMotion.FARM_TOTEMS -> new ItemStack(ModItems.WARP_TOTEM_FARM.get(),5);
            case CraneMotion.MEGA_BOMBS -> new ItemStack(ModItems.MEGA_BOMB.get(),5);
            case CraneMotion.BONUS_TICKET -> ModItems.MOVIE_TICKET.toStack();
            case CraneMotion.WUMBUS_STATUE -> ModItems.WUMBUS_STATUE.toStack();
            case CraneMotion.BOBO_STATUE -> ModItems.BOBO_STATUE.toStack();
            case CraneMotion.LARGE_BEAR -> ModItems.BLUE_BEAR_PLUSHIE.toStack();
            case 1 -> ModItems.PLUSH_BUNNY.toStack();
            case 2 -> ModItems.JUNIMO_PLUSH.toStack();
            case CraneMotion.SPRING_BASKET -> ModItems.SPRING_WALL_BASKET.toStack();
            case CraneMotion.WINTER_TREE -> ModItems.WINTER_TREE_DECAL.toStack();
            case CraneMotion.WALL_PUMPKIN -> ModItems.AUTUMN_WALL_PUMPKIN.toStack();
            case CraneMotion.FUTAN_BEAR -> ModItems.BEAR_FIGURINE.toStack();
            case CraneMotion.FUTAN_RABBIT -> ModItems.FUTAN_RABBIT.toStack();
            case CraneMotion.LONG_PALM -> ModItems.LONG_PALM.toStack();
            case CraneMotion.LONG_CACTUS -> ModItems.LONG_CACTUS.toStack();
            case CraneMotion.FLAMINGO -> ModItems.LAWN_FLAMINGO.toStack();
            case CraneMotion.SEASONAL_DECOR -> ModItems.SEASONAL_DECOR.toStack();
            case CraneMotion.PLANT_A -> ModItems.SEASONAL_PLANT_A.toStack();
            case CraneMotion.PLANT_B -> ModItems.SEASONAL_PLANT_B.toStack();
            case CraneMotion.PLANT_C -> ModItems.SEASONAL_PLANT_C.toStack();
            case CraneMotion.PLANT_D -> ModItems.SEASONAL_PLANT_D.toStack();
            case CraneMotion.FESTIVE_TREE -> ModItems.WINTER_STAR_TREE.toStack();
            case CraneMotion.GREEN_CANE -> ModItems.WINTER_STAR_LARGE_GREEN_CANDY_CANE.toStack();
            case CraneMotion.GREEN_CANES -> ModItems.WINTER_STAR_GREEN_CANDY_CANES.toStack();
            case CraneMotion.RED_CANES -> ModItems.WINTER_STAR_RED_CANDY_CANES.toStack();
            case CraneMotion.MIXED_CANES -> ModItems.WINTER_STAR_MIXED_CANDY_CANES.toStack();
            case CraneMotion.RED_CANE -> ModItems.WINTER_STAR_LARGE_RED_CANDY_CANE.toStack();
            case CraneMotion.JADE_PLANT -> com.stardew.craft.block.ModBlocks.CINEMA_HOUSE_PLANT.get().plant(com.stardew.craft.block.decor.CinemaHousePlantBlock.JADE);
            case CraneMotion.OPAL_CACTUS -> com.stardew.craft.block.ModBlocks.CINEMA_HOUSE_PLANT.get().plant(com.stardew.craft.block.decor.CinemaHousePlantBlock.OPAL);
            case CraneMotion.HOUSE_PLANT -> ModItems.CINEMA_HOUSE_PLANT.toStack();
            case CraneMotion.GREEN_SERPENT, CraneMotion.PURPLE_SERPENT ->
                    com.stardew.craft.block.ModBlocks.SERPENT_STATUE.get().statue(index == CraneMotion.PURPLE_SERPENT);
            case CraneMotion.HARVEST_PUMPKIN -> ModItems.HARVEST_MOON_PUMPKIN.toStack();
            case CraneMotion.GRAVE_STONE -> ModItems.FAIR_GRAVE_STONE.toStack();
            case CraneMotion.DRIED_FLOWERS -> ModItems.DRIED_SUNFLOWERS.toStack();
            case CraneMotion.PALM -> ModItems.STUDIO_POTTED_PALM.toStack();
            default -> throw new IllegalArgumentException("Unknown crane prize "+index);
        };
    }
    private static void tell(ServerPlayer p,String key,Object... args) {
        p.displayClientMessage(Component.translatable("stardewcraft.cinema.crane."+key,args),true);
    }
    // Inventory.add may move only part of a stack. Claim a parcel only when it fits in full.
    private static boolean canCollect(Inventory inventory, ItemStack award) {
        if (inventory.getFreeSlot() >= 0) return true;
        int needed = award.getCount();
        for (var held : inventory.items) {
            if (ItemStack.isSameItemSameTags(held, award))
                needed -= Math.max(0, Math.min(inventory.getMaxStackSize(), held.getMaxStackSize()) - held.getCount());
        }
        var offhand = com.stardew.craft.port.PortJava.getFirst(inventory.offhand);
        if (ItemStack.isSameItemSameTags(offhand, award))
            needed -= Math.max(0, Math.min(inventory.getMaxStackSize(), offhand.getMaxStackSize()) - offhand.getCount());
        return needed <= 0;
    }

    private static boolean collect(ServerPlayer p,CompoundTag row) {
        for (int i=0;i<CraneMotion.PRIZES;i++) {
            String key="Prize"+i;
            if (row.getInt(key)<=0) continue;
            var stack=prize(i);
            var name=stack.getHoverName();
            var inventory=p.getInventory();
            if (!canCollect(inventory,stack) || !inventory.add(stack)) {
                tell(p,"full");
                return true;
            }
            row.putInt(key,row.getInt(key)-1);
            save(p,row);
            p.inventoryMenu.broadcastChanges();
            tell(p,"taken",name);
            return true;
        }
        return false;
    }
    private static Machine machine(ServerPlayer p,CinemaAdmission v) {
        return new Machine(CommunityCenterOwnership.progressKey(p.getUUID()),v);
    }
    private static CraneBoard offeredBed(ServerPlayer player, CompoundTag row) {
        int season = StardewTimeManager.get().getCurrentSeason();
        int film = com.stardew.craft.communitycenter.block.CinemaPosterBlock.movie(player, false);
        if (row.contains("OfferBed") && row.getInt("OfferSeason") == season && row.getInt("OfferFilm") == film)
            return CraneBoard.read(row, "OfferBed");
        var bed = CraneBoard.draw(player.getRandom(), season, film);
        row.putInt("OfferSeason", season);
        row.putInt("OfferFilm", film);
        bed.write(row, "OfferBed");
        save(player, row);
        return bed;
    }
    private static void across(ServerPlayer p,Machine machine,CompoundTag row,long now) {
        var motion=new CraneMotion(CraneMotion.ACROSS,now,CraneMotion.HOME_X,CraneMotion.HOME_Z,-1,CraneBoard.read(row, "Bed"));
        rounds.put(machine,new Round(p.getUUID(),motion));
        tell(p,"across",row.getInt("Tries"));
    }
    public static void use(ServerPlayer p,BlockPos root,BlockHitResult hit) {
        var venue=root.equals(CinemaAdmission.CENTER.craneOrigin(p.level())) ? CinemaAdmission.CENTER : CinemaAdmission.STORE;
        if (!root.equals(venue.craneOrigin(p.level())) || !venue.inside(p) || !PortEntities.canInteractWithBlock(p, hit.getBlockPos(),0)
                || !CinemaAuditorium.admitted(p,venue)) return;
        var m=machine(p,venue);
        var round=rounds.get(m);
        long now=p.level().getGameTime();
        var row=wallet(p);
        var point=hit.getLocation().subtract(root.getX(),root.getY(),root.getZ()).scale(16);
        boolean south = venue.serviceLayout(p.level());
        if (south) point = new net.minecraft.world.phys.Vec3(16-point.x, point.y, 16-point.z);
        boolean front = point.z < 8 && (south ? p.getZ() > root.getZ()+.85 : p.getZ() < root.getZ()+.15);
        boolean hatch=front && point.x>=5.5 && point.x<=13.75 && point.y>=3.75 && point.y<=10.5;
        boolean moving=round!=null && round.owner.equals(p.getUUID()) && round.motion.stage()==CraneMotion.LOWER;
        if (hatch && !moving && collect(p,row)) return;
        if (round!=null && !round.owner.equals(p.getUUID())) { tell(p,"busy"); return; }
        if (round==null && CinemaCranePatron.scheduled(p,venue)) {
            quotes.remove(p);
            tell(p,"occupied");
            return;
        }
        if (round==null) {
            if (row.getInt("Tries")<=0) {
                var quote=quotes.get(p);
                boolean slot=front && point.x>=18.25 && point.x<=25 && point.y>=5.25 && point.y<=9;
                if (!slot || quote==null || now>quote.until || !quote.machine.equals(m)) {
                    quotes.put(p,new Quote(m,now+400));
                    tell(p,"price");
                    return;
                }
                quotes.remove(p);
                if (!PlayerStardewDataAPI.removeMoney(p,500)) {
                    p.displayClientMessage(Component.translatable("stardewcraft.uncertainty_statue.not_enough_money"),true);
                    return;
                }
                int season=StardewTimeManager.get().getCurrentSeason();
                var bed = offeredBed(p, row);
                row.putInt("Tries",3);
                row.putInt("Season",season);
                bed.write(row, "Bed");
                row.remove("OfferBed");
                save(p,row);
            }
            across(p,m,row,now);
        } else {
            var motion=round.motion;
            if (now-motion.start()<4 || moving) return;
            var pose=motion.pose(now-motion.start());
            if (motion.stage()==CraneMotion.ACROSS) {
                rounds.put(m,new Round(round.owner,new CraneMotion(CraneMotion.DEPTH,now,pose.x(),pose.z(),-1,motion.bed())));
                tell(p,"depth");
            } else {
                int slot=motion.catchAt(pose.x(),pose.z(),now-motion.start());
                // Commit the result and unused credit together before playing the mechanical sequence.
                row.putInt("Tries",row.getInt("Tries")-1);
                if (slot>=0) {
                    int toy = motion.bed().prize(slot);
                    motion.bed().remove(slot).write(row, "Bed");
                    row.putInt("Prize"+toy,row.getInt("Prize"+toy)+1);
                }
                save(p,row);
                rounds.put(m,new Round(round.owner,new CraneMotion(CraneMotion.LOWER,now,pose.x(),pose.z(),slot,motion.bed())));
            }
        }
        p.playNotifySound(SoundEvents.STONE_BUTTON_CLICK_ON,SoundSource.BLOCKS,.5f,1.1f);
        sync(p,venue,rounds.get(m).motion());
    }
    private static void sync(ServerPlayer p,CinemaAdmission venue,CraneMotion motion) {
        var row=wallet(p);
        var active=rounds.get(machine(p,venue));
        int falling=active!=null && active.owner.equals(p.getUUID()) ? motion.bed().prize(motion.target()) : -1;
        int hatch=-1;
        for (int i=0;i<CraneMotion.PRIZES;i++) if (row.getInt("Prize"+i)>(i==falling ? 1 : 0)) { hatch=i; break; }
        if (active==null) {
            var bed = row.getInt("Tries") > 0 && row.contains("Bed") ? CraneBoard.read(row, "Bed") : offeredBed(p, row);
            motion=new CraneMotion(CraneMotion.IDLE,0,CraneMotion.HOME_X,CraneMotion.HOME_Z,-1,bed);
        }
        boolean patron=active==null && CinemaCranePatron.scheduled(p,venue);
        CinemaCranePatron.show(p,venue,patron);
        if (patron) motion=CinemaCranePatron.motion(p.level().getGameTime(),motion.bed());
        var packet=new CinemaCranePayload(venue.portal,motion,hatch);
        if (!packet.equals(shown.put(p,packet))) PacketDistributor.sendToPlayer(p,packet);
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount%4!=0) return;
        CinemaAdmission venue=null;
        for (var v:CinemaAdmission.values()) if (v.inside(p) && CinemaAuditorium.admitted(p,v)) { venue=v; break; }
        CinemaFoyerAttendant.show(p, venue);
        CinemaWaitingVisitors.show(p, venue);
        var current=venue==null ? null : machine(p,venue);
        rounds.entrySet().removeIf(e->e.getValue().owner.equals(p.getUUID()) && !e.getKey().equals(current));
        if (venue==null) {
            CinemaCranePatron.show(p,null,false);
            quotes.remove(p);
            if (shown.remove(p)!=null) PacketDistributor.sendToPlayer(p,new CinemaCranePayload(0,CraneMotion.REST,-1));
            return;
        }
        var round=rounds.get(current);
        long now=p.level().getGameTime();
        if (round!=null && round.owner.equals(p.getUUID())) {
            long age=now-round.motion.start();
            if (round.motion.stage()==CraneMotion.LOWER && age>=CraneMotion.CYCLE) {
                var row=wallet(p);
                if (row.getInt("Tries")>0) across(p,current,row,now);
                else rounds.remove(current);
                tell(p,round.motion.target()>=0 ? "won" : "miss",row.getInt("Tries"));
            } else if (age>1200 || !PortEntities.canInteractWithBlock(p, venue.craneOrigin(p.level()),1)) rounds.remove(current);
        }
        round=rounds.get(current);
        sync(p,venue,round==null ? CraneMotion.REST : round.motion);
    }
    @SubscribeEvent public static void logout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) {
        rounds.values().removeIf(r->r.owner.equals(e.getEntity().getUUID()));
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent e) { rounds.clear(); quotes.clear(); shown.clear(); }
}
