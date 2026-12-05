package com.stardew.craft.npc.runtime;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.MarniePortraitBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.*;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class LeahForestPaintingGameTests {
    private static final String LESSON = LeahPaintingLesson.EVENT;

    @GameTest(batch = "painting_lesson_branches_and_public_ranch_wall", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=600)
    public static void paintingLessonBranchesAndPublicRanchWall(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int time=clock.getCurrentTime(), season=clock.getCurrentSeason(), day=clock.getCurrentDay();
        String weather=WeatherManager.getCurrentWeather(level);
        var friends=NpcFriendshipDataManager.get(level);
        var original=EventSeenData.get(level);
        var seen=new EventSeenData();
        var storage=level.getServer().overworld().getDataStorage();
        storage.set("stardew_events_seen",seen);
        var site=MarniePortraitBlock.SITE;
        var block=ModBlocks.MARNIE_PORTRAIT.get();
        var backup=new LinkedHashMap<BlockPos,BlockState>();
        var cells=block.placementPositions(site, Direction.SOUTH);
        cells.forEach(p -> backup.put(p,level.getBlockState(p)));
        var people=new ArrayList<ServerPlayer>();
        try {
            h.assertTrue(cells.size()==4 && cells.stream().allMatch(p -> level.getBlockState(p.north())
                    .isFaceSturdy(level,p.north(),Direction.SOUTH)),"Four supported cells above the actual pregen dresser");
            for(var p:cells) {
                h.assertTrue(backup.get(p).isAir() || backup.get(p).is(block),"Existing furniture at " + p);
                MapDecorStaticBlock.replaceStructureCell(level,p,Blocks.AIR.defaultBlockState(),2);
            }
            clock.setCurrentSeason(3);clock.setCurrentDay(7);clock.setCurrentTime(690);
            WeatherManager.setWeather(level,"Snow");
            var visitor=MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"RanchGuest",packet -> {});
            visitor.setPos(-83.5,34,10.5);
            // The first two leave before choosing. Later spouses exercise all three source styles,
            // in reverse priority to prove shared-world precedence on remarriage.
            for(int route=0;route<7;route++) {
                var messages=new ArrayList<CustomPacketPayload>();
                var spouse=MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Painter"+route,messages::add);
                people.add(spouse);
                spouse.setPos(-110.5,64,60.5);
                friends.getOrCreate(spouse.getUUID(),"leah").addPoints(3500,3749);
                h.assertTrue(friends.engage(spouse.getUUID(),"leah",clock.getAbsoluteDay())
                        && friends.finishWedding(spouse.getUUID(),clock.getAbsoluteDay()),"Set up married household");
                if(route==0) h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,LESSON),"Requires farm invitation");
                seen.markSeen(spouse.getUUID(),"3911124");
                var topics=NpcDialogueEventData.get(spouse.server);
                if(route==0) {
                    topics.startForToday(spouse.getUUID(),"leahPaint");
                    h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,LESSON),"Same-day exclusion");
                    topics.onNewDay();
                    for(int outside:new int[]{680,850}) {
                        clock.setCurrentTime(outside);
                        h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,LESSON),"Time outside 11:30–14:00");
                    }
                    clock.setCurrentTime(690);WeatherManager.setWeather(level,"Storm");
                    h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,LESSON),"Rain excludes lesson");
                    WeatherManager.setWeather(level,"Snow");
                }
                if(route==1 || route==3) spouse.getInventory().add(ModItems.FIRST_PAINTING.toStack());
                clock.setCurrentTime(route%2==0?690:840);
                if (route==6) {
                    for (int slot=0; slot<36; slot++) spouse.getInventory().setItem(slot,
                            new net.minecraft.world.item.ItemStack(Blocks.COBBLESTONE.asItem(),64));
                }
                var entry=spouse.position();
                h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(spouse,LESSON),"Winter Sunday forest entry at boundary");
                long session=start(messages);
                var context=MarriageRecoveryGameTests.context(spouse);
                int question=token("question"),prize=token("first_painting_prize");
                int style=route>=5?2:Math.max(0,4-route);
                accept(spouse,session,token("scene_location"),"scene_location","-110.5,64.0,61.5");
                h.assertTrue(Math.abs(spouse.getZ()-61.5)<.01,"Player reaches forest set");
                if(route>=2) {
                    if(route==2) level.setBlockAndUpdate(site.above(),Blocks.CHEST.defaultBlockState());
                    accept(spouse,session,question,"choose_marnie_portrait",Integer.toString(style));
                    if(route==2) {
                        h.assertTrue(level.getBlockState(site.above()).is(Blocks.CHEST) && level.getBlockState(site).isAir(),
                                "Pending installation preserves an occupied wall");
                        level.removeBlock(site.above(),false);
                        MarniePortraitBlock.install(level,MarniePortraitBlock.selected(seen));
                    }
                    int expected=route>=5?0:style;
                    h.assertTrue(MarniePortraitBlock.selected(seen)==expected && messages.stream().anyMatch(p ->
                            p instanceof CutsceneAnchorPayload anchor && anchor.name().equals(LeahPaintingLesson.PORTRAIT)
                                    && anchor.x()==expected),"Held portrait matches world choice");
                    h.assertTrue(cells.stream().allMatch(p -> visitor.serverLevel().getBlockState(p).is(block)
                            && visitor.serverLevel().getBlockState(p).getValue(MarniePortraitBlock.STYLE)==expected),
                            "Ranch wall route "+route+", chunk loaded "+level.hasChunkAt(site)+", cells "+cells.stream().map(p -> p+"="+visitor.serverLevel().getBlockState(p)).toList());
                    h.assertFalse(ServerCutsceneTracker.authorizeAction(spouse,session,LESSON,question,
                            "choose_marnie_portrait",Integer.toString((style+1)%3)),"Cannot trigger a second answer");
                    if(route>=3) {
                        accept(spouse,session,prize,"first_painting_prize","");
                        if(route==5) {
                            ServerCutsceneTracker.clear(spouse);
                            h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(spouse,LESSON),"Reconnect before finishing");
                            session=start(messages);
                            accept(spouse,session,question,"choose_marnie_portrait","2");
                            accept(spouse,session,prize,"first_painting_prize","");
                        }
                        accept(spouse,session,token("queue_npc_dialogue"),"queue_npc_dialogue","leah:event.leah.lesson.after");
                    }
                }
                MarkEventSeenPayload.handle(new MarkEventSeenPayload(LESSON,session,route<3),context);
                if (route==6) verifyFullPack(h,spouse);
                h.assertTrue(spouse.getInventory().countItem(ModItems.FIRST_PAINTING.get())==(route==3?2:route==6?0:1),"Personal award count route "+route);
                if(route<2) h.assertTrue(MarniePortraitBlock.selected(seen)==-1 && level.getBlockState(site).isAir(),
                        "Skipping before the question never invents a style");
                h.assertTrue(seen.hasSeen(spouse.getUUID(),"3091462") && !seen.hasSeen(visitor.getUUID(),"3091462")
                        && !ServerCutsceneTracker.requestEnterAreaEvent(spouse,LESSON),"Personal completion and replay");
                h.assertTrue("event.leah.lesson.after".equals(topics.peekQueuedDialogue(spouse.getUUID(),"leah"))==(route>=3),
                        "Ending dialogue only after normal viewing");
                h.assertTrue(spouse.position().distanceToSqr(entry)<.01,"Return to original forest entry");
                friends.clearPlayer(spouse.getUUID());
            }
            var reloaded=EventSeenData.load(seen.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            h.assertTrue(MarniePortraitBlock.selected(reloaded)==0 && reloaded.hasWorldState("m_painting1")
                    && reloaded.hasWorldState("m_painting2"),"All choices survive a save and reload");
            h.assertTrue(visitor.getInventory().countItem(ModItems.FIRST_PAINTING.get())==0,"Visitor receives no reward");
            com.stardew.craft.StardewCraft.LOGGER.info("[LEAH-FOREST] Passed forest entry, seven award/skip/reconnect/overflow routes, three original portrait styles, guest view, blocked wall recovery, and shared save reload");
        } finally {
            for(var person:people) {
                ServerCutsceneTracker.clear(person);friends.clearPlayer(person.getUUID());
            }
            backup.forEach((p,state) -> MapDecorStaticBlock.replaceStructureCell(level,p,state,2));
            storage.set("stardew_events_seen", original);
            clock.setCurrentSeason(season);clock.setCurrentDay(day);clock.setCurrentTime(time);WeatherManager.setWeather(level,weather);
        }
        h.succeed();
    }

    private static void verifyFullPack(GameTestHelper h, ServerPlayer painter) {
        var restored = new net.neoforged.neoforge.common.util.FakePlayer(painter.serverLevel(), painter.getGameProfile()) {
            @Override public java.util.OptionalInt openMenu(net.minecraft.world.MenuProvider provider) {
                containerMenu = provider.createMenu(2,getInventory(),this);
                return java.util.OptionalInt.of(2);
            }
        };
        restored.load(painter.saveWithoutId(new CompoundTag()));
        NpcGiftReturns.openPending(restored);
        h.assertTrue(restored.containerMenu instanceof com.stardew.craft.gingerisland.ParcelOverflowMenu,
                "A full backpack preserves the painting until the next login");
        var menu=(com.stardew.craft.gingerisland.ParcelOverflowMenu)restored.containerMenu;
        var gift=menu.getContainer().removeItemNoUpdate(0);
        h.assertTrue(gift.is(ModItems.FIRST_PAINTING.get()) && gift.getCount()==1,"One painting in the recovery menu");
        restored.containerMenu=restored.inventoryMenu;
        NpcGiftReturns.openPending(restored);
        h.assertTrue(restored.containerMenu==restored.inventoryMenu,"Claimed painting cannot be reopened");
    }

    private static int token(String name) {
        var commands=EventRegistry.getById(LESSON).rawCommands();
        for(int i=0;i<commands.size();i++) if(commands.get(i).get("cmd").getAsString().equals(name)) return i;
        throw new IllegalStateException(name);
    }

    private static void accept(ServerPlayer player,long session,int token,String action,String value) {
        CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(LESSON,session,token,action,value),
                MarriageRecoveryGameTests.context(player));
    }

    private static long start(java.util.List<CustomPacketPayload> messages) {
        return messages.stream().filter(TriggerEventPayload.class::isInstance).map(TriggerEventPayload.class::cast)
                .filter(p -> LESSON.equals(p.eventId())).reduce((first,last) -> last).orElseThrow().sessionId();
    }
}
