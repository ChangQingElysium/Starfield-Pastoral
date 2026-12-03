package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.WitchShrineBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.ServerRealTickTaskScheduler;
import com.stardew.craft.weather.ModParticles;
import com.stardew.craft.world.WitchArea;
import com.stardew.craft.world.WitchAreaService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import com.stardew.craft.network.payload.NightShrineConfirmation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

public final class ChildrenShrine {
    private record Offering(UUID token,BlockPos pos, UUID home,List<HouseholdChildren.Child> children) {}
    private static final Map<ServerPlayer,Offering> offers = new WeakHashMap<>();
    private ChildrenShrine() {}

    private static boolean inReach(ServerPlayer p, BlockPos pos) {
        var level = p.serverLevel();
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !WitchArea.isInHut(p.blockPosition())
                || !p.isAlive() || p.isSpectator() || !PortEntities.canInteractWithBlock(p, pos,1)) return false;
        var state = level.getBlockState(pos);
        return state.is(ModBlocks.WITCH_SELFISHNESS_SHRINE.get()) && WitchAreaService.SELFISHNESS_SHRINE.equals(
                ((WitchShrineBlock)state.getBlock()).findMainPos(level,pos,state));
    }

    private static SpouseResidence home(ServerPlayer p) {
        var farm = FarmInstanceRegistry.get(p.server).getFarmForPlayer(p.getUUID());
        return SpouseResidence.ofResident(p.serverLevel(),farm,p.getUUID());
    }

    public static boolean ask(ServerPlayer p, BlockPos pos) {
        var residence = home(p);
        if (residence == null || !inReach(p,pos)) return false;
        var kids = HouseholdChildren.get(p.server).children(residence.id());
        if (kids.isEmpty()) return false;
        var offer = new Offering(UUID.randomUUID(),pos.immutable(),residence.id(),kids);
        offers.put(p,offer);
        FarmerProposalWindow.open(p,offer.token,Component.translatable("stardewcraft.family.doves.offering"),false);
        return true;
    }

    static void returnHatsAndRemove(net.minecraft.server.level.ServerLevel level, SpouseResidence home,
                                    HouseholdChildren data, java.util.List<HouseholdChildren.Child> children) {
        var hats = data.removeChildren(children);
        if (!hats.isEmpty()) com.stardew.craft.lostandfound.LostAndFoundService.queueForFarm(level,home.farm(),hats,
                com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay());
    }

    static boolean answer(ServerPlayer p,UUID token,boolean yes) {
        var offering = offers.get(p);
        if (offering == null || !offering.token.equals(token)) return false;
        offers.remove(p);
        FarmerProposalWindow.close(p,token);
        if (!yes || !inReach(p,offering.pos)) return true;
        var house = home(p);
        var data = HouseholdChildren.get(p.server);
        if (house == null || !house.id().equals(offering.home) || !offering.children.equals(data.children(house.id()))) return true;
        int slot = -1;
        for (int i = 0; i < p.getInventory().items.size(); i++) {
            if (p.getInventory().getItem(i).is(ModItems.PRISMATIC_SHARD.get())) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            ObjectDialogueService.show(p,"stardewcraft.witch_hut.night_terrors.no_offering");
            return true;
        }
        p.getInventory().removeItem(slot,1);
        p.inventoryMenu.broadcastChanges();
        returnHatsAndRemove(p.serverLevel(),house,data,offering.children);
        ChildSocialOverview.householdChanged(p.server);
        PlayerStardewDataAPI.incrementStat(p,"childrenTurnedToDoves",offering.children.size());
        var level = p.serverLevel();
        var pos = WitchAreaService.SELFISHNESS_SHRINE;
        level.playSound(null,pos,ModSounds.FIREBALL.get(),SoundSource.BLOCKS,1,1);
        NightShrineConfirmation.showRitual(p, NightShrineConfirmation.Effect.DOVES);
        var goodbye = Component.empty();
        for (int i=0; i<offering.children.size(); i++) {
            goodbye.append(Component.translatable("stardewcraft.family.doves.goodbye",offering.children.get(i).name()));
            double rise = i == 0 ? .094 : .070;
            ServerRealTickTaskScheduler.schedule(p.server,i+1,() -> level.sendParticles(ModParticles.WITCH_RITUAL_DOVE.get(),
                    pos.getX()+1.0,pos.getY()+1.1,pos.getZ()+.5,0,.1875,rise,0,1));
        }
        p.displayClientMessage(goodbye,true);
        p.server.getPlayerList().broadcastSystemMessage(Component.translatable("stardewcraft.family.memory.chat",p.getDisplayName()),false);
        return true;
    }
}
