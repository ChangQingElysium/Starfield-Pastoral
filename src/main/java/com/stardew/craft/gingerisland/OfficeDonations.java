package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.inventory.FarmBackpack;

import com.stardew.craft.network.GlobalHudMessagePayload;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.mining.WalnutFeedback;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = "stardewcraft")
public final class OfficeDonations {
    private static final BlockPos COUNTER = new BlockPos(184,45,1818);
    public static final int TALK = 0, DONATE = 1, COLLECT = 2, HINT = 3, CLOSE = 4, KEEP = 5;
    public static final int SURVEY_PROMPT = OfficeSurvey.PROMPT, SURVEY_QUESTION = OfficeSurvey.QUESTION;
    public static final int ALL = 2047;
    private static final int[] IDS = {823,824,823,822,821,820,826,826,825,827,828};
    private static final List<Supplier<Item>> BONES = List.of(ModItems.FOSSILIZED_SKULL, ModItems.FOSSILIZED_SPINE,
            ModItems.FOSSILIZED_TAIL, ModItems.FOSSILIZED_LEG, ModItems.FOSSILIZED_RIBS, ModItems.SNAKE_SKULL,
            ModItems.SNAKE_VERTEBRAE, ModItems.MUMMIFIED_BAT, ModItems.MUMMIFIED_FROG);
    private static final List<Supplier<Item>> REWARDS = List.of(ModItems.GOLDEN_WALNUT, ModItems.BANANA_SAPLING,
            ModItems.MANGO_SAPLING, ModItems.TENT_KIT, ModItems.COOKOUT_KIT);
    private record Exhibit(int mask, String source, BlockPos pos, int variant, int nuts, int item) {}
    private static final List<Exhibit> EXHIBITS = List.of(
            new Exhibit(63,"IslandCenterSkeletonRestored",new BlockPos(180,45,1817),1,6,1),
            new Exhibit(448,"IslandSnakeRestored",new BlockPos(176,45,1818),2,3,2),
            new Exhibit(512,"IslandBatRestored",new BlockPos(178,46,1812),1,1,3),
            new Exhibit(1024,"IslandFrogRestored",new BlockPos(183,46,1812),2,1,4));

    private static final class Visit {
        final UUID token = UUID.randomUUID();
        final UUID farm;
        int page = TALK;
        int stage;
        boolean donated, rewarded;
        long expires;
        Visit(UUID farm, long now) { this.farm = farm; expires = now + 100; }
        ResourceLocation key() { return OfficeSurvey.ledger(farm); }
    }
    private static final WeakHashMap<ServerPlayer,Visit> visitors = new WeakHashMap<>();
    private static ResourceLocation id(String path) { return new ResourceLocation("stardewcraft",path); }
    public static Item bone(int slot) { return BONES.get(IDS[slot]-820).get(); }
    public static Item reward(int index) { return REWARDS.get(index).get(); }


    @SubscribeEvent public static void desk(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand()!=InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p)
                || !PortEntities.canInteractWithBlock(p, event.getPos(),0)) return;
        var state = p.level().getBlockState(event.getPos());
        boolean survey = state.is(GingerIslandBlocks.get("ginger_field_office_survey_board"));
        if (!survey && !state.is(GingerIslandBlocks.get("ginger_professor_work_desk"))) return;
        var anchor = (survey ? OfficeSurvey.BOARD : COUNTER).offset(IslandInstanceSlots.translation(p.level(),event.getPos()));
        if (!anchor.equals(((MapDecorStaticBlock)state.getBlock()).findMainPos(p.level(),event.getPos(),state))) return;
        open(p,survey);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
    }

    private static boolean nearby(ServerPlayer p, boolean survey) {
        var offset = IslandInstanceSlots.translation(p.level(),p.blockPosition());
        return p.isAlive() && !p.isSpectator() && FieldOffice.indoors(p.level(),p.blockPosition())
                && (survey ? OfficeSurvey.BOARD : COUNTER).offset(offset).closerToCenterThan(p.position(),6)
                && !ServerCutsceneTracker.isActive(p.getUUID());
    }
    static void open(ServerPlayer p) {
        open(p,false);
    }
    private static void open(ServerPlayer p, boolean survey) {
        if (!nearby(p,survey)) return;
        var host=FieldOffice.host(p.serverLevel(),p.blockPosition()).filter(ProfessorCave::open);
        if (host.isEmpty()) return;
        UUID farm=host.get().getInstanceId();
        if (!IslandContext.canModify(p,farm)) return;
        long now=p.level().getGameTime();
        visitors.entrySet().removeIf(e -> e.getKey().hasDisconnected() || !nearby(e.getKey(),e.getValue().page >= OfficeSurvey.PROMPT) || now>e.getValue().expires);
        if (visitors.containsKey(p) || (!survey && visitors.values().stream()
                .anyMatch(v -> v.farm.equals(farm) && v.page < OfficeSurvey.PROMPT))) return;
        var visit=new Visit(farm,now);
        if (survey) {
            var state = p.server.getCommandStorage().get(visit.key());
            if (OfficeSurvey.failedToday(state)) {
                say(p,OfficeSurvey.PREFIX+"Failed");
                return;
            }
            visit.stage = state.getInt("surveys");
            if (visit.stage >= 2) return;
            visit.page = OfficeSurvey.PROMPT;
        }
        visitors.put(p,visit);
        send(p,visit,p.server.getCommandStorage().get(visit.key()));
    }

    private static void send(ServerPlayer p, Visit visit, CompoundTag state) {
        PacketDistributor.sendToPlayer(p,new Panel(visit.token,visit.page,visit.page >= OfficeSurvey.PROMPT ? visit.stage : state.getInt("pieces"),prizes(state)));
    }

    /** IslandFieldOffice queues each earned stack in completion order, including separate walnuts. */
    public record Prize(int ticket, int item, int count) {}
    private static List<Prize> prizes(CompoundTag state) {
        var result = new ArrayList<Prize>();
        if (state.contains("prizes")) {
            for (var entry : state.getList("prizes",net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                var saved = (CompoundTag)entry;
                result.add(new Prize(saved.getInt("ticket"), saved.getInt("item"), saved.getInt("count")));
            }
        } else {
            for (int item=0; item<REWARDS.size(); item++) {
                int count=state.getInt("reward"+item);
                if (count>0) result.add(new Prize(item,item,count));
            }
        }
        return result;
    }
    private static void storePrizes(CompoundTag state,List<Prize> prizes) {
        var list = new net.minecraft.nbt.ListTag();
        for (var prize:prizes) {
            var tag = new CompoundTag();
            tag.putInt("ticket",prize.ticket());
            tag.putInt("item",prize.item());
            tag.putInt("count",prize.count());
            list.add(tag);
        }
        state.put("prizes",list);
        for(int i=0;i<REWARDS.size();i++) state.remove("reward"+i);
    }

    static void retirePrepaidWalnuts(net.minecraft.server.MinecraftServer server, UUID farm) {
        var store=server.getCommandStorage();
        var key=OfficeSurvey.ledger(farm);
        var state=store.get(key).copy();
        var pending=prizes(state);
        if (pending.removeIf(prize->prize.item()==0)) {
            storePrizes(state,pending);
            store.set(key,state);
        }
    }

    static void answer(ServerPlayer p, Action a) {
        var v=visitors.get(p);
        if (v==null || !v.token.equals(a.token)) return;
        if (!nearby(p,v.page >= OfficeSurvey.PROMPT) || v.expires<p.level().getGameTime()
                || FieldOffice.host(p.serverLevel(),p.blockPosition()).filter(ProfessorCave::open).filter(h -> h.getInstanceId().equals(v.farm)).isEmpty()
                || !IslandContext.canModify(p,v.farm)) {
            visitors.remove(p);
            return;
        }
        v.expires=p.level().getGameTime()+100;
        if (a.action==KEEP) return;
        var storage=p.server.getCommandStorage();
        var state=storage.get(v.key()).copy();
        int pieces=state.getInt("pieces");
        if (a.action==CLOSE) {
            visitors.remove(p);
            if (v.rewarded) announce(p, v.farm, Component.translatable("stardewcraft.snail.chat.complete",
                    com.stardew.craft.player.PlayerDisplayName.get(p)));
            if (v.donated) say(p,"stardewcraft.snail."+(v.rewarded?"donated_reward.":"donated.")+p.getRandom().nextInt(4));
            return;
        }
        if (v.page == OfficeSurvey.PROMPT && a.action == OfficeSurvey.QUESTION) {
            v.page = OfficeSurvey.QUESTION;
            send(p,v,state);
            return;
        }
        if (v.page == OfficeSurvey.QUESTION && a.action == OfficeSurvey.QUESTION) {
            visitors.remove(p);
            OfficeSurvey.answer(p,v.farm,v.stage,a.index);
            return;
        }
        if (v.page==TALK) {
            if (a.action==HINT && pieces!=ALL) {
                visitors.remove(p);
                var rng=StardewDeterministicRandom.create(p.serverLevel().getSeed(),StardewTimeManager.get().getAbsoluteDay(),0);
                int slot=Integer.numberOfTrailingZeros(~pieces);
                for (int attempt=0;attempt<25;attempt++) {
                    int pick=rng.nextInt(11);
                    if ((pieces & (1<<pick))==0) { slot=pick; break; }
                }
                say(p,"stardewcraft.snail.hint."+(IDS[slot]==823?824:IDS[slot]));
                return;
            }
            if (a.action!=DONATE && (a.action!=COLLECT || prizes(state).isEmpty())) return;
            v.page=a.action;
        } else if (v.page==DONATE && a.action==DONATE) {
            if (a.index<0 || a.index>=11 || a.slot<0 || a.slot>=FarmBackpack.capacity(p) || (pieces & (1<<a.index))!=0) return;
            var stack=p.getInventory().getItem(a.slot);
            if (!stack.is(bone(a.index))) return;
            Component itemName = stack.getItem().getDescription();
            stack.shrink(1);
            int next=pieces | (1<<a.index);
            state.putInt("pieces",next);
            v.donated=true;
            v.rewarded=false;
            for (var ex:EXHIBITS) {
                if ((pieces & ex.mask)==ex.mask || (next & ex.mask)!=ex.mask) continue;
                var ledger=GoldenWalnutData.get(p.server,v.farm);
                boolean walnuts=ledger.found()<130;
                var pending=prizes(state);
                // Reserve ticket IDs above the original five item-indexed slots for old saves.
                int ticket=6+ex.item*2;
                if (walnuts) pending.add(new Prize(ticket,0,ex.nuts));
                if (ex.item<=2 || !walnuts) pending.add(new Prize(ticket+1,ex.item,1));
                storePrizes(state,pending);
                ledger.markCollectedNut(ex.source);
                var exhibit=ex.pos.offset(IslandInstanceSlots.translation(p.level(),p.blockPosition()));
                var block=p.level().getBlockState(exhibit);
                var expected=GingerIslandBlocks.get(ex.item<=2?"ginger_field_office_fossil_display":"ginger_field_office_fossil_backing");
                if (block.is(expected) && block.getValue(MapDecorStaticBlock.PART)==MapDecorStaticBlock.Part.MAIN)
                    p.level().setBlock(exhibit,block.setValue(GingerIslandStateDecorBlock.VARIANT,ex.variant),Block.UPDATE_CLIENTS);
                v.rewarded=true;
            }
            storage.set(v.key(),state);
            announce(p, v.farm, Component.translatable("stardewcraft.snail.chat.donation",
                    com.stardew.craft.player.PlayerDisplayName.get(p), itemName));
            p.inventoryMenu.broadcastChanges();
        } else if (v.page==COLLECT && a.action==COLLECT) {
            var pending=prizes(state);
            var prize=pending.stream().filter(entry -> entry.ticket()==a.index).findFirst().orElse(null);
            if (prize==null) return;
            if (prize.item()==0) WalnutFeedback.collect(p,Optional.of(v.farm),prize.count(),false,true);
            else {
                var inventory = new PlayerMainInvWrapper(p.getInventory());
                var stack = new ItemStack(reward(prize.item()),prize.count());
                if (!ItemHandlerHelper.insertItemStacked(inventory,stack,true).isEmpty()) {
                    p.playNotifySound(ModSounds.CANCEL.get(),SoundSource.PLAYERS,1,1);
                    GlobalHudMessagePayload.sendTo(p, Component.translatable("stardewcraft.snail.inventory_full")
                            .withStyle(net.minecraft.ChatFormatting.RED));
                    return;
                }
                ItemHandlerHelper.insertItemStacked(inventory,stack,false);
                p.playNotifySound(ModSounds.COIN.get(),SoundSource.PLAYERS,1,1);
            }
            pending.remove(prize);
            storePrizes(state,pending);
            storage.set(v.key(),state);
            p.inventoryMenu.broadcastChanges();
        } else return;
        send(p,v,state);
    }
    static void announce(ServerPlayer player, UUID farm, Component message) {
        var server = player.server;
        if (server.isDedicatedServer() || server.isPublished()) {
            IslandContext.onlineFarmers(server, Optional.of(farm)).forEach(member -> member.sendSystemMessage(message));
        }
    }

    static void say(ServerPlayer p,String key) { NpcInteractionService.sendDialogue(p,new OpenNpcDialogueScreenPayload("safariguy",key,0)); }

    public record Panel(UUID token,int page,int pieces,List<Prize> rewards) implements CustomPacketPayload {
        static final Type<Panel> TYPE=new Type<>(id("field_office_panel"));
        public Type<Panel> type(){ return TYPE; }
    }
    public record Action(UUID token,int action,int index,int slot) implements CustomPacketPayload {
        static final Type<Action> TYPE=new Type<>(id("field_office_answer"));
        public Type<Action> type(){ return TYPE; }
    }
    record Greeting(int actor,int line) implements CustomPacketPayload {
        static final Type<Greeting> TYPE=new Type<>(id("field_office_welcome"));
        public Type<Greeting> type(){ return TYPE; }
    }
    static void register(PayloadRegistrar r) {
        r.playToClient(Panel.TYPE,StreamCodec.of((b,p)->{b.writeUUID(p.token);b.writeByte(p.page);b.writeVarInt(p.pieces);b.writeCollection(p.rewards,(buf,prize)->{buf.writeVarInt(prize.ticket());buf.writeVarInt(prize.item());buf.writeVarInt(prize.count());});},
                b->new Panel(b.readUUID(),b.readUnsignedByte(),b.readVarInt(),b.readList(buf->new Prize(buf.readVarInt(),buf.readVarInt(),buf.readVarInt())))),
                (p,c)->c.enqueueWork(()->com.stardew.craft.client.gingerisland.OfficeDonationScreen.show(p)));
        r.playToServer(Action.TYPE,StreamCodec.of((b,p)->{b.writeUUID(p.token);b.writeByte(p.action);b.writeByte(p.index);b.writeByte(p.slot);},
                b->new Action(b.readUUID(),b.readUnsignedByte(),b.readByte(),b.readByte())),(a,c)->c.enqueueWork(()->{
                    if(c.player() instanceof ServerPlayer p) answer(p,a);
                }));
        r.playToClient(Greeting.TYPE,StreamCodec.of((b,p)->{b.writeVarInt(p.actor);b.writeByte(p.line);},
                b->new Greeting(b.readVarInt(),b.readUnsignedByte())),(p,c)->c.enqueueWork(()->
                com.stardew.craft.client.gingerisland.ProfessorRenderer.welcome(p.actor,p.line)));
    }
    private OfficeDonations() {}
}
