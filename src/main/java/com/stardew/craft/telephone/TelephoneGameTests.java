package com.stardew.craft.telephone;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.tv.TVChannelData;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.secretnote.SecretNoteStoryFlags;
import com.stardew.craft.time.StardewTimeManager;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.stardew.craft.telephone.ShopPhoneCalls.Number.*;

@GameTestHolder("stardewcraft_guild_regressions")
@PrefixGameTestTemplate(false)
public final class TelephoneGameTests {
    @GameTest(templateNamespace="stardewcraft_guild_regressions", template="empty")
    public static void hoursAndSpecialSchedules(GameTestHelper h) {
        for (var n : java.util.List.of(ROBIN, CLINT, PIERRE, MARNIE, GUS)) {
            int opens = n == GUS ? 12 : 9;
            int closes = n == GUS ? 24 : n == CLINT || n == MARNIE ? 16 : 17;
            for (int minute : new int[]{opens*60-1, opens*60, closes*60-1, closes*60}) {
                boolean open = minute >= opens*60 && minute < closes*60;
                var line = ShopPhoneCalls.greeting(n, false, "spring", minute, 0, false, false, true, true);
                h.assertTrue(line.machine() != open && (!open || line.line().equals("open_rare")), n+" boundary "+minute);
            }
            h.assertTrue(ShopPhoneCalls.greeting(n, true, "", 800, 2, true, false, true, false).machine(), n+" festival precedence");
        }
        h.assertTrue(ShopPhoneCalls.greeting(CLINT,false,"friday",0,1,false,false,false,false).line().equals("working_oneday"),"Clint must report the tool before his absence");
        h.assertTrue(ShopPhoneCalls.greeting(ROBIN,false,"tuesday",0,3,false,false,false,false).line().equals("working"),"Robin needs to report construction first");
        h.assertTrue(ShopPhoneCalls.greeting(ROBIN,false,"tuesday",600,0,false,false,false,false).line().equals("workout"),"exercise day");
        h.assertTrue(ShopPhoneCalls.greeting(GUS,false,"fall_4",1000,0,false,false,true,false).machine(),"Gus at clinic");
        h.assertTrue(ShopPhoneCalls.greeting(GUS,false,"fall_4",1020,0,false,false,false,false).line().equals("open_nodishoftheday"),"Gus returned from clinic");
        h.assertTrue(ShopPhoneCalls.greeting(PIERRE,false,"spring",600,0,false,true,true,false).machine()
                && !ShopPhoneCalls.greeting(PIERRE,false,"spring",600,0,true,true,true,false).machine(),"Wednesday restoration");
        for (String key : java.util.List.of("Mon","Tue","winter_18","fall_18"))
            h.assertTrue(ShopPhoneCalls.greeting(MARNIE,false,key,600,0,false,false,false,false).line().equals("closedday"),"Marnie "+key);
        h.assertTrue(!ShopPhoneCalls.options(ROBIN,3).contains("checkhousecost") && ShopPhoneCalls.options(ROBIN,2).contains("checkhousecost"),"final house upgrade");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_guild_regressions", template="empty")
    public static void incomingCallsFromSavedLineArePersonalAndOnceOnly(GameTestHelper h) {
        var level = h.getLevel();
        var clock = StardewTimeManager.get();
        var names = java.util.List.of("vincent","lewis","pierre","foreign","bear","hatmouse","cursed","robocaller");
        for (int i=0; i<names.size(); i++) {
            var who = UUID.randomUUID();
            var player = FakePlayerFactory.get(level, new GameProfile(who,"PhoneCall" + i));
            var data = PlayerDataManager.getPlayerData(player);
            try {
                long slot = clock.getAbsoluteDay()*256L + clock.getCurrentTime()/10;
                var line = new CompoundTag(); line.putInt("Call",i); line.putLong("Checked",slot); line.putLong("Started",slot);
                var saved = new CompoundTag(); saved.put(who.toString(),line);
                var calls = TelephoneCalls.load(saved,level.registryAccess());
                if (i == 4 || i == 6) {
                    h.assertTrue(!calls.answer(player),"Special call rang without prerequisite");
                    if (i == 4) EventSeenData.get(level).markSeen(who, SecretNoteStoryFlags.BEAR_KNOWLEDGE_EVENT);
                    else {
                        data.setStat("childrenTurnedToDoves",1);
                        h.assertTrue(TVChannelData.canWatchCursed(data,2,26) && !TVChannelData.canWatchCursed(data,2,25),"Cursed TV date");
                        data.addMailFlag("cursed_doll");
                        h.assertTrue(!TVChannelData.canWatchCursed(data,2,26),"TV program repeated");
                    }
                }
                h.assertTrue(calls.answer(player) && data.hasMailFlag("stardewcraft.phone.received."+names.get(i))
                        && !calls.answer(player),"Missing or repeated incoming call "+names.get(i));
            } finally {
                EventSeenData.get(level).clearSeen(who);
                PlayerDataManager.get().removePlayerData(who);
            }
        }
        h.succeed();
    }
}
