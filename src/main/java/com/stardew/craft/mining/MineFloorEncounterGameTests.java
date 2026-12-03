package com.stardew.craft.mining;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.mine.MineLadderBlock;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.monster.MonsterSpawnContext;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_ordinary_mine")
@PrefixGameTestTemplate(false)
public final class MineFloorEncounterGameTests {
    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void combatRoomRollExcludesSpecialMapsAndKeepsCavernThreshold(GameTestHelper h) {
        h.assertTrue(MineFloorEncounter.choose(18,18,false,random(.0439,true,false))==MineFloorEncounter.MONSTERS
                && MineFloorEncounter.choose(18,18,false,random(.044,true,false))==MineFloorEncounter.STANDARD,
                "Wrong 4.4 percent boundary");
        h.assertTrue(MineFloorEncounter.choose(18,18,false,random(.01,false,false))==MineFloorEncounter.SLIMES,
                "Ordinary slime room branch lost");
        for(int map:new int[]{5,10,19,30,45,47,50,51}) {
            h.assertTrue(MineFloorEncounter.choose(18,map,false,random(0,true,true))==MineFloorEncounter.STANDARD,
                    "Special map was infected: "+map);
        }
        h.assertTrue(MineFloorEncounter.choose(18,18,true,random(0,true,true))==MineFloorEncounter.STANDARD,
                "Garlic exclusion ignored");
        h.assertTrue(MineFloorEncounter.choose(126,18,false,random(.01,false,true))==MineFloorEncounter.SLIMES
                && MineFloorEncounter.choose(127,18,false,random(.01,false,true))==MineFloorEncounter.PREHISTORIC,
                "Prehistoric override started on the wrong cavern depth");

        var original=new MineFloorData();
        var mob=UUID.randomUUID();
        original.setEncounter(MineFloorEncounter.PREHISTORIC);
        original.addGeneratedMonster(mob);
        var saved=original.toNBT();
        var restored=MineFloorData.fromNBT(saved);
        h.assertTrue(restored.encounter()==MineFloorEncounter.PREHISTORIC && restored.isMonsterArea()
                && restored.getEnemyCount()==1 && restored.removeGeneratedMonster(mob),"Encounter or outstanding enemy lost during reload");
        saved.remove("encounter");
        h.assertTrue(MineFloorData.fromNBT(saved).encounter()==MineFloorEncounter.MONSTERS,
                "Legacy clear-floor save did not load");
        h.succeed();
    }

    private static LegacyRandomSource random(double chance,boolean first,boolean second) {
        return new LegacyRandomSource(0) {
            private boolean readFirst;
            @Override public double nextDouble() { return chance; }
            @Override public boolean nextBoolean() {
                boolean value=readFirst?second:first;
                readFirst=true;
                return value;
            }
        };
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void specialRoomPoolsUseTheirOwnSpeciesAndHardFlyConstructor(GameTestHelper h) {
        var level=h.getLevel();
        var slime=new MineFloorData();slime.setEncounter(MineFloorEncounter.SLIMES);
        var earth=OrdinaryMineLayout.loadNamed(level,"earth_22");
        h.assertTrue(new OrdinaryMinePopulation(level,MineFloorAddress.normal(22),earth,slime,random(.19,false,false))
                .chooseMonster(5,5).equals("big_slime"),"Normal slime floor did not use its big slime roll");
        slime.setDifficulty(1);
        h.assertTrue(new OrdinaryMinePopulation(level,new MineFloorAddress(14,22),earth,slime,random(.95,false,false))
                .chooseMonster(5,5).equals("blue_squid"),"Dangerous slime floor used a normal roster");
        var frost=OrdinaryMineLayout.loadNamed(level,"earth_57");
        h.assertTrue(new OrdinaryMinePopulation(level,new MineFloorAddress(14,57),frost,slime,random(.95,false,false))
                .chooseMonster(5,5).equals("leaper"),"Dangerous frost slime room lost its jumping spiders");
        slime.setDifficulty(0);
        h.assertTrue(new OrdinaryMinePopulation(level,MineFloorAddress.normal(57),frost,slime,random(.95,false,false))
                .chooseMonster(5,5).equals("frost_jelly"),"Jumping spiders leaked into the ordinary mine");
        var dino=new MineFloorData();dino.setEncounter(MineFloorEncounter.PREHISTORIC);
        var desert=OrdinaryMineLayout.loadNamed(level,"desert_18");
        h.assertTrue(new OrdinaryMinePopulation(level,MineFloorAddress.normal(147),desert,dino,random(.9,false,false))
                .chooseMonster(5,5).equals("pepper_rex"),"Prehistoric floor did not use Pepper Rex as its main species");
        var fly=ModEntities.FLY.get().create(level);
        try {
            fly.useHardConstructor();
            fly.initialize(new MonsterSpawnContext(MonsterSpawnContext.Source.WORLD,147,false,null));
            h.assertTrue(fly.getHealth()==66 && fly.monsterState().sourceMaxHealth()==66
                    && fly.monsterState().stats().getDamage()==12 && fly.hardConstructor(),"Prehistoric Fly used the normal stats");
            var copy=ModEntities.FLY.get().create(level);
            copy.load(fly.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
            h.assertTrue(copy.hardConstructor() && copy.getHealth()==66,"Prehistoric Fly lost its appearance or stats on reload");
            copy.discard();
        } finally { fly.discard(); }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void clearRoomCreatesOneOrdinaryExitAndKeepsOtherGenerationLocked(GameTestHelper h) {
        var level=h.getLevel();
        var room=new MineFloorAddress(13,141);
        var other=room.onFloor(142);
        var layout=OrdinaryMineLayout.loadNamed(level,"desert_18");
        var leaving=clearRoomData(level,room,layout);
        var waiting=clearRoomData(level,other,layout);
        var last=UUID.randomUUID();
        var another=UUID.randomUUID();
        leaving.addGeneratedMonster(last);
        waiting.addGeneratedMonster(another);
        var entry=layout.metadata.getAsJsonArray("entry_tile");
        var place=layout.position(room,entry.get(0).getAsInt(),entry.get(1).getAsInt());
        level.getChunkAt(place);
        level.setBlockAndUpdate(place.below(),OrdinaryMineRuntime.themeForLayout(level,room).soil().defaultBlockState());
        level.setBlockAndUpdate(place,Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(place.above(),Blocks.AIR.defaultBlockState());
        h.assertTrue(!OrdinaryMineRuntime.openCombatExit(level,room,leaving,place),
                "Living mob did not block the exit");
        leaving.removeGeneratedMonster(last);
        // Choose an impossible last hit cell to exercise the solid entry landing fallback.
        var blocked=place.offset(-80,0,-30);
        h.assertTrue(OrdinaryMineRuntime.openCombatExit(level,room,leaving,blocked),"No entrance fallback");
        var state=level.getBlockState(place.below());
        h.assertTrue(state.is(ModBlocks.MINE_LADDER.get()) && !state.getValue(MineLadderBlock.SHAFT)
                && leaving.getLadderPos().equals(place.below()),"Clear-room exit became a shaft or used the wrong tile");
        h.assertTrue(!OrdinaryMineRuntime.openCombatExit(level,room,leaving,null)
                && !OrdinaryMineRuntime.openCombatExit(level,other,waiting,null) && !waiting.hasLadderFound(),
                "Clearing a room opened a foreign room or placed a second exit");
        h.succeed();
    }

    private static MineFloorData clearRoomData(net.minecraft.server.level.ServerLevel level,MineFloorAddress room,OrdinaryMineLayout layout) {
        var data=new MineFloorData();
        data.setEncounter(MineFloorEncounter.MONSTERS);
        data.setLayoutName(layout.name);
        data.setGenerationVersion(OrdinaryMineRuntime.VERSION);
        MineFloorDataManager.get(level).setFloorData(room,data);
        return data;
    }
}
