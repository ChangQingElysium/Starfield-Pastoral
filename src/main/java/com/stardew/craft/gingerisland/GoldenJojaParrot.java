package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid="stardewcraft")
public final class GoldenJojaParrot {
    public static final BlockPos PERCH=new BlockPos(146,62,1786);
    static final String MAIL="activateGoldenParrotsTonight";
    private record Offer(UUID token, UUID farm, boolean confirm, long expires) {}
    private static final Map<ServerPlayer,Offer> offers=new WeakHashMap<>();
    private GoldenJojaParrot() {}

    public record Question(UUID token, boolean confirm, int price) implements CustomPacketPayload {
        static final Type<Question> ID=new Type<>(new ResourceLocation("stardewcraft:golden_parrot_question"));
        public Type<Question> type() { return ID; }
    }
    public record Presence(boolean visible,boolean ordered,boolean squawk) implements CustomPacketPayload {
        static final Type<Presence> ID=new Type<>(new ResourceLocation("stardewcraft:golden_parrot_presence"));
        public Type<Presence> type() { return ID; }
    }
    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Question.ID,StreamCodec.of((b,q)->{
            b.writeUUID(q.token); b.writeBoolean(q.confirm); b.writeVarInt(q.price);
        },b->new Question(b.readUUID(),b.readBoolean(),b.readVarInt())),(q,ctx)->ctx.enqueueWork(()->
                com.stardew.craft.client.gingerisland.GoldenParrotView.open(q)));
        registrar.playToClient(Presence.ID,StreamCodec.of((b,p)->{
            b.writeBoolean(p.visible); b.writeBoolean(p.ordered); b.writeBoolean(p.squawk);
        },b->new Presence(b.readBoolean(),b.readBoolean(),b.readBoolean())),(p,ctx)->ctx.enqueueWork(()->
                com.stardew.craft.client.gingerisland.GoldenParrotView.sync(p)));
    }
    public static boolean intact(Level level) {
        return intact(level, BlockPos.ZERO);
    }
    /** {@code offset} is the island instance site translation (zero for the authored copy). */
    public static boolean intact(Level level, BlockPos offset) {
        var PERCH=GoldenJojaParrot.PERCH.offset(offset);
        if ((level.dimension()!=ModDimensions.STARDEW_VALLEY && level.dimension()!=IslandInstanceSlots.DIMENSION)
                || !level.hasChunkAt(PERCH)) return false;
        var perch=GingerIslandBlocks.get("ginger_golden_parrot_perch");
        var main=level.getBlockState(PERCH);
        var bar=level.getBlockState(PERCH.above());
        return main.is(perch) && main.getValue(MapDecorStaticBlock.PART)==MapDecorStaticBlock.Part.MAIN
                && bar.is(perch) && bar.getValue(MapDecorStaticBlock.PART)==MapDecorStaticBlock.Part.EXTENSION;
    }
    private static BlockPos offset(Player p) {
        return IslandInstanceSlots.translation(p.level(),p.blockPosition());
    }
    private static BlockPos perch(Player p) { return PERCH.offset(offset(p)); }
    private static boolean eligible(ServerPlayer p,UUID farm) {
        var perch=perch(p);
        return p.isAlive() && !p.isSpectator() && intact(p.level(),offset(p)) && PortEntities.canInteractWithBlock(p, perch,0)
                && IslandWeather.host(p.serverLevel(),perch).filter(farm::equals).isPresent()
                && IslandContext.canModify(p,farm)
                && (p.level().dimension()==ModDimensions.STARDEW_VALLEY ? NorthTurtlePassage.unlocked(p.serverLevel())
                    : NorthTurtlePassage.open(GoldenWalnutData.get(p.server,farm),p.level().getGameTime()));
    }
    @SubscribeEvent public static void nearby(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount%20!=0
                || !perch(p).closerToCenterThan(p.position(),40) || !intact(p.level(),offset(p))) return;
        IslandWeather.host(p.serverLevel(),perch(p)).ifPresent(id->sendPresence(p,GoldenWalnutData.get(p.server,id),false));
    }
    private static void sendPresence(ServerPlayer p, GoldenWalnutData data, boolean sound) {
        PacketDistributor.sendToPlayer(p,new Presence(data.found()<130 && !data.goldenParrotActivated(),data.goldenParrotOrdered(),sound));
    }
    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickBlock event) {
        var offset=IslandInstanceSlots.translation(event.getLevel(),event.getPos());
        var pos=event.getPos().subtract(offset);
        if (event.getHand()!=InteractionHand.MAIN_HAND || !(pos.equals(PERCH) || pos.equals(PERCH.above()))
                || !intact(event.getLevel(),offset)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (event.getEntity() instanceof ServerPlayer p) ask(p);
    }
    public static boolean aims(Player p) {
        var perch=perch(p);
        return perch.closerToCenterThan(p.position(),8) && intact(p.level(),offset(p))
                && HutFirstParrot.visibleBird(p,perch,p.getEyePosition(),p.getLookAngle(),p.getBlockReach());
    }
    static boolean clickBird(ServerPlayer p) {
        if (!aims(p)) return false;
        ask(p);
        return true;
    }
    private static void ask(ServerPlayer p) {
        var id=IslandWeather.host(p.serverLevel(),perch(p)).orElse(null);
        if (id==null || !eligible(p,id)) return;
        var data=GoldenWalnutData.get(p.server,id);
        if (data.goldenParrotActivated() || data.found()>=130) return;
        p.serverLevel().playSound(null,perch(p),ModSounds.PARROT_SQUAWK.get(),SoundSource.NEUTRAL,1,1);
        sendPresence(p,data,true);
        if (data.goldenParrotOrdered()) sayTonight(p);
        else offer(p,id,false,data.goldenParrotPrice());
    }
    private static void offer(ServerPlayer p, UUID id, boolean confirmation,int price) {
        var offer=new Offer(UUID.randomUUID(),id,confirmation,p.level().getGameTime()+1200);
        offers.put(p,offer);
        PacketDistributor.sendToPlayer(p,new Question(offer.token,confirmation,price));
    }
    private static void sayTonight(ServerPlayer p) { ObjectDialogueService.show(p,"ginger.joja_parrot.tonight"); }

    static boolean accept(ServerPlayer p,UUID token) {
        var offer=offers.get(p);
        if (offer==null || !offer.token.equals(token)) return false;
        offers.remove(p);
        if (p.level().getGameTime()>offer.expires || !eligible(p,offer.farm)) return true;
        var data=GoldenWalnutData.get(p.server,offer.farm);
        if (data.goldenParrotOrdered()) { sayTonight(p); return true; }
        int price=data.goldenParrotPrice();
        if (price==0 || data.goldenParrotActivated()) return true;
        if (PlayerStardewDataAPI.getMoney(p)<price) {
            ObjectDialogueService.show(p,"stardewcraft.robin.upgrade.money");
        } else if (!offer.confirm) {
            offer(p,offer.farm,true,price);
        } else {
            int day=StardewTimeManager.get().getAbsoluteDay();
            if (data.orderGoldenParrot(day,amount->PlayerStardewDataAPI.removeMoney(p,amount))) {
                var farm=FarmInstanceRegistry.get(p.server).getFarmByInstanceId(offer.farm);
                for (var member:farm.getAllFarmers())
                    PlayerDataManager.getPlayerData(member).addMailFlagForTomorrow(MAIL,day);
                p.serverLevel().playSound(null,perch(p),ModSounds.PARROT_SQUAWK.get(),SoundSource.NEUTRAL,1,1);
                sendPresence(p,data,true);
                sayTonight(p);
            }
        }
        return true;
    }

    public static Map<UUID,Integer> onNewDay(ServerLevel valley,int morning) {
        Map<UUID,Integer> viewers=new java.util.HashMap<>();
        for (var farm:FarmInstanceRegistry.get(valley.getServer()).getAllFarms()) {
            var id=farm.getInstanceId();
            var ledger=GoldenWalnutData.get(valley.getServer(),id);
            if (!ledger.goldenParrotOrdered()) continue;
            UUID owner=farm.getOwnerUUID();
            if (PlayerDataManager.getPlayerData(owner).wasMailFlagQueuedOn("leoMoved", morning-1)
                    || WillyDockService.isRepairMorning(valley.getServer(),owner,morning)) continue;
            int bags=1+Math.max(0,130-ledger.found())/10;
            if (ledger.deliverGoldenParrot(morning)) {
                for (var member : farm.getAllFarmers()) viewers.put(member,bags);
                OfficeDonations.retirePrepaidWalnuts(valley.getServer(),id);
                AuthoredEastJungle.clearPurchasedFruits(valley,id);
                AuthoredEastJungle.clearPurchasedFruits(valley.getServer().overworld(),id);
            }
        }
        return viewers;
    }
}
