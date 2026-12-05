package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraftforge.event.entity.player.PlayerEvent;

final class MarriageHomePickerGameTest {
    static void run(GameTestHelper h, ServerLevel level, SpouseResidence main) {
        var server = level.getServer();
        var farms = FarmInstanceRegistry.get(server);
        var buildings = BuildingWorldData.get(server);
        var friends = NpcFriendshipDataManager.get(level);
        var id = main.farm().getOwnerUUID();
        var ownMessages = new ArrayList<MarriageHomePicker.Prompt>();
        var otherMessages = new ArrayList<MarriageHomePicker.Prompt>();
        var owner = player(level,id,"Resident",ownMessages);
        var other = player(level,UUID.randomUUID(),"Neighbour",otherMessages);
        int day = StardewTimeManager.get().getAbsoluteDay();
        com.stardew.craft.farm.FarmInstance second = null;
        UUID cabin = null, neighbourCabin = null;
        try {
            FamilySettlementGameTest.prepareNursery(h,level,main,owner);
            second = farms.createDebugFarm(id,"OtherOwner",main.farm().getFarmName(),FarmType.STANDARD);
            cabin = MarriageHouseholdGameTests.deliveryCabin(h,level,second,id,SpouseResidence.main(second).position(0,0,48),0);
            neighbourCabin = MarriageHouseholdGameTests.deliveryCabin(h,level,main.farm(),other.getUUID(),main.position(0,0,48),0);
            var neighbourBond = friends.getOrCreate(other.getUUID(),"penny");
            neighbourBond.addPoints(3500,3500);
            h.assertTrue(friends.engage(other.getUUID(),"penny",day+1,UUID.randomUUID()) && friends.finishWedding(other.getUUID(),day+1),
                    "Neighbour has a different marriage with a lost address");
            var bond = friends.getOrCreate(id,"harvey");
            bond.addPoints(3500,3500);
            h.assertTrue(friends.engage(id,"harvey",day+1) && friends.finishWedding(id,day+1),"Marriage from before address registration");
            MarriageHomeCommand.onLogin(new PlayerEvent.PlayerLoggedInEvent(owner));
            var buffer = new com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),level.registryAccess());
            MarriageHomePicker.Prompt prompt;
            try {
                MarriageHomePicker.Prompt.CODEC.encode(buffer,com.stardew.craft.port.PortJava.getFirst(ownMessages));
                prompt = MarriageHomePicker.Prompt.CODEC.decode(buffer);
                h.assertTrue(prompt.equals(com.stardew.craft.port.PortJava.getFirst(ownMessages)) && !buffer.isReadable(),"Labels, registry components and home identities survive the network codec");
            } finally { buffer.release(); }
            h.assertTrue(ownMessages.size()==1 && prompt.homes().size()==2 && prompt.partner().equals("harvey")
                    && otherMessages.isEmpty() && friends.marriageFarm(level,id,"harvey")==null,"No automatic choice between two eligible homes");
            // The recycled slot queue can put either of the two identically named farms first.
            var house = prompt.homes().stream().filter(option -> option.farm().equals(main.id())).findFirst();
            var cabinFarmId = second.getInstanceId();
            var hut = prompt.homes().stream().filter(option -> option.farm().equals(cabinFarmId)).findFirst();
            h.assertTrue(house.isPresent() && hut.isPresent(), "Both eligible farm identities are present");
            var farmhouse = house.get();
            var cabinHome = hut.get();
            h.assertTrue(farmhouse.label().getContents() instanceof TranslatableContents first && first.getKey().endsWith(".farmhouse")
                    && java.util.Arrays.asList(first.getArgs()).contains(main.farm().getFarmName()+" (#"+(main.farm().getSlotIndex()+1)+")")
                    && cabinHome.label().getContents() instanceof TranslatableContents last && last.getKey().endsWith(".cabin")
                    && java.util.Arrays.asList(last.getArgs()).contains(second.getFarmName()+" (#"+(second.getSlotIndex()+1)+")"),
                    "Same-name farms distinguished by slot, residence type and UUID");
            var cabinChoice = new MarriageHomePicker.Selection(prompt.partner(),cabinHome.farm());
            MarriageHomeCommand.onLogin(new PlayerEvent.PlayerLoggedInEvent(other));
            var neighbourPrompt = com.stardew.craft.port.PortJava.getFirst(otherMessages);
            h.assertTrue(neighbourPrompt.partner().equals("penny") && neighbourPrompt.homes().size()==1
                    && neighbourPrompt.homes().get(0).farm().equals(main.id()),"Each viewer only receives their own homes");
            MarriageHomePicker.select(other,cabinChoice);
            MarriageHomePicker.select(other,new MarriageHomePicker.Selection("penny",cabinHome.farm()));
            h.assertTrue(friends.marriageFarm(level,other.getUUID(),"penny")==null && friends.marriageFarm(level,id,"harvey")==null,
                    "Someone else's spouse and a farm with no eligible home are both rejected");
            MarriageHomePicker.select(other,new MarriageHomePicker.Selection("penny",main.id()));
            h.assertTrue(SpouseResidence.of(level,"penny").id().equals(neighbourCabin),"The neighbour goes to their cabin on the host's farm");
            MarriageHomePicker.select(owner,cabinChoice);
            MarriageHomePicker.select(owner,new MarriageHomePicker.Selection(prompt.partner(),farmhouse.farm()));
            var home = SpouseResidence.of(level,"harvey");
            h.assertTrue(home != null && home.id().equals(cabin) && com.stardew.craft.port.PortJava.getLast(ownMessages).message().getContents() instanceof TranslatableContents ack
                    && ack.getKey().endsWith(".bound"),"Old second reply keeps selected cabin and chat-hidden owner receives confirmation");
            ownMessages.clear();
            MarriageHomeCommand.onLogin(new PlayerEvent.PlayerLoggedInEvent(player(level,id,"Resident",ownMessages)));
            h.assertTrue(ownMessages.isEmpty(),"Reconnecting with a valid address is silent");
            buildings.demolish(cabin);
            MarriageHomeCommand.onLogin(new PlayerEvent.PlayerLoggedInEvent(owner));
            h.assertTrue(ownMessages.size()==1 && com.stardew.craft.port.PortJava.getFirst(ownMessages).homes().size()==1
                    && com.stardew.craft.port.PortJava.getFirst(ownMessages).homes().get(0).farm().equals(main.id()),"Lost named address requires a choice even with a single replacement");
            MarriageHomePicker.select(owner,cabinChoice);
            h.assertTrue(friends.marriageFarm(level,id,"harvey")==null && com.stardew.craft.port.PortJava.getLast(ownMessages).homes().equals(com.stardew.craft.port.PortJava.getFirst(ownMessages).homes()),
                    "Stale cabin reply redisplays remaining eligible house");
            MarriageHomePicker.select(owner,new MarriageHomePicker.Selection("harvey",main.id()));
            h.assertTrue(friends.marriageFarm(level,id,"harvey")==main.farm(),"Bind replacement");
            var saved = NpcFriendshipDataManager.load(friends.save(new net.minecraft.nbt.CompoundTag()),level.registryAccess());
            h.assertTrue(saved.marriageFarm(level,id,"harvey")==main.farm(),"Bound address survives NBT round trip");
            bond.divorce();
            MarriageHomePicker.select(owner,cabinChoice);
            h.assertTrue(friends.committedPartner(id)==null && friends.marriageFarm(level,id,"harvey")==null,"Stale reply after divorce leaves marriage closed");
            StardewCraft.LOGGER.info("[MARRIAGE-HOME-PICKER] Passed chat-hidden login, two same-name homes, two households with distinct candidate lists, foreign rows rejected, cabin chosen, duplicate selection, reconnect, demolition, stale selection, replacement, reload and divorce");
        } finally {
            if (cabin != null && buildings.cabinRoom(cabin)!=null) buildings.demolish(cabin);
            if (neighbourCabin != null && buildings.cabinRoom(neighbourCabin)!=null) buildings.demolish(neighbourCabin);
            friends.clearPlayer(other.getUUID());
            friends.clearPlayer(id);
            if (second != null) farms.deleteDebugFarm(id,second.getInstanceId());
            farms.deleteFarm(id);
            FamilySettlementGameTest.date(day);
        }
    }

    private static ServerPlayer player(ServerLevel level,UUID id,String name,List<MarriageHomePicker.Prompt> messages) {
        var player = MarriageHouseholdGameTests.recordingPlayer(level,id,name,p -> {
            if (p instanceof MarriageHomePicker.Prompt prompt) messages.add(prompt);
        });
        player.updateOptions(new net.minecraft.network.protocol.game.ServerboundClientInformationPacket("en_us", 2,
                ChatVisiblity.HIDDEN, true, 0, net.minecraft.world.entity.HumanoidArm.RIGHT, false, false));
        return player;
    }
}
