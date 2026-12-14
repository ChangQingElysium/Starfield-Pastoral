package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;

final class OfficeSurvey {
    static final String FINALE = "ginger_field_office_finale";
    static final BlockPos BOARD = new BlockPos(180,46,1813);
    static final int PROMPT = 6, QUESTION = 7;
    static final String PREFIX = "stardewcraft.snail.survey.";

    static ResourceLocation ledger(UUID farm) {
        return ResourceLocation.fromNamespaceAndPath("stardewcraft","field_office/" + farm);
    }

    static boolean failedToday(CompoundTag state) {
        return state.contains("failedOn") && state.getInt("failedOn") == StardewTimeManager.get().getAbsoluteDay();
    }

    static void answer(ServerPlayer player, UUID farm, int stage, int number) {
        var storage = player.server.getCommandStorage();
        var state = storage.get(ledger(farm)).copy();
        if (failedToday(state)) {
            OfficeDonations.say(player,PREFIX+"Failed");
            return;
        }
        if (stage != state.getInt("surveys") || stage < 0 || stage > 1) return;
        int min = stage == 0 ? 18 : 11;
        int max = stage == 0 ? 24 : 18;
        if (number < min || number > max) return;
        if (number != (stage == 0 ? FieldSurveySites.FLOWERS : FieldSurveySites.STARFISH)) {
            state.putInt("failedOn", StardewTimeManager.get().getAbsoluteDay());
            storage.set(ledger(farm),state);
            OfficeDonations.say(player,PREFIX+"PurpleFlower_Wrong");
            return;
        }

        var level = player.serverLevel();
        var nuts = GoldenWalnutData.get(player.server,farm);
        var pot = new BlockPos(stage == 0 ? 176 : 185,45,1814)
                .offset(IslandInstanceSlots.translation(level,player.blockPosition()));
        String source = stage == 0 ? "IslandLeftPlantRestored" : "IslandRightPlantRestored";
        if (nuts.found() < 130 && !nuts.isCollected(source)
                && !WalnutDebris.tossToShore(level,pot.above(),pot.offset(stage == 0 ? 1 : -1,0,1),farm)) return;
        nuts.markCollectedNut(source);
        state.putInt("surveys",stage+1);
        storage.set(ledger(farm),state);
        var block = level.getBlockState(pot);
        if (block.is(ModBlocks.EMPTY_TERRACOTTA_POT.get())) {
            level.setBlock(pot,block.setValue(FieldSpecimenPot.SPECIMEN,stage+1),Block.UPDATE_CLIENTS);
        }
        level.playSound(null,pot,ModSounds.LEAFRUSTLE.get(),SoundSource.BLOCKS,1,1);
        if (block.is(ModBlocks.EMPTY_TERRACOTTA_POT.get())) level.scheduleTick(pot,block.getBlock(),3);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,pot.getX()+.5,pot.getY()+.8,pot.getZ()+.5,8,.3,.2,.3,0);
        OfficeDonations.say(player,PREFIX+"PurpleFlower_Correct");
        OfficeDonations.announce(player,farm,Component.translatable(PREFIX+"complete",
                com.stardew.craft.player.PlayerDisplayName.get(player)));
    }

    static void finale(ServerPlayer player) {
        if (!FieldOffice.indoors(player.level(),player.blockPosition())
                || player.isSpectator() || !player.isAlive() || !ServerCutsceneTracker.canStartEvent(player,FINALE)) return;
        var data = PlayerDataManager.getPlayerData(player);
        if (data.hasMailFlag("fieldOfficeFinale") || !data.hasMailFlag("safariGuyIntro")) return;
        var host = FieldOffice.host(player.serverLevel(),player.blockPosition()).filter(ProfessorCave::open);
        if (host.isEmpty()) return;
        var state = player.server.getCommandStorage().get(ledger(host.get().getInstanceId()));
        if (state.getInt("surveys")==2 && state.getInt("pieces")==OfficeDonations.ALL
                && FieldOffice.startScene(player,FINALE)) {
            data.unlockRecipe("ostrich_incubator");
            data.addMailFlag("fieldOfficeFinale");
            PlayerDataEventHandler.syncPlayerData(player,data);
        }
    }
    private OfficeSurvey() {}
}
