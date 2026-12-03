package com.stardew.craft.mining;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.mine.MineBuildingTheme;
import com.stardew.craft.block.mine.MineGroundMaterial;
import com.stardew.craft.block.mine.MineExitBlock;
import com.stardew.craft.block.mine.MineMasonryBlock;
import com.stardew.craft.block.mine.MineStepStoneBlock;
import net.minecraft.core.Direction;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.MineMummyEntity;
import com.stardew.craft.event.MineMonsterSpawnHandler;
import com.stardew.craft.monster.MonsterSpawnContext;
import com.stardew.craft.monster.MonsterState;
import com.stardew.craft.specialorder.SpecialOrderDefinition;
import com.stardew.craft.specialorder.SpecialOrderDefinitions;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.time.StardewTimeManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_ordinary_mine")
@PrefixGameTestTemplate(false)
public final class DangerousMineRulesGameTests {
    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void mineAtmosphereFollowsPhysicalRoomAndSourceBands(GameTestHelper h) {
        var level = h.getLevel();
        var alternate = MineAtmosphere.forRoom(OrdinaryMineLayout.loadNamed(level, "extra_earth_dark_45"), 12, 1);
        var shallow = MineAtmosphere.forRoom(OrdinaryMineLayout.loadNamed(level, "earth_18"), 18, 1);
        var dark = MineAtmosphere.forRoom(OrdinaryMineLayout.loadNamed(level, "earth_10"), 30, 1);
        h.assertTrue(alternate.dark() && alternate.ambientFog() == MineAtmosphere.Fog.NONE
                        && alternate.swarmFog() == MineAtmosphere.Fog.AMBER
                        && shallow.ambientFog() == MineAtmosphere.Fog.NONE && shallow.swarmFog() == MineAtmosphere.Fog.CYAN
                        && dark.ambientFog() == MineAtmosphere.Fog.BLACK && dark.swarmFog() == MineAtmosphere.Fog.AMBER,
                "The source uses floor area for ambient black fog and loaded darkness for swarm color");
        var middle = MineAtmosphere.forRoom(OrdinaryMineLayout.loadNamed(level, "earth_57"), 57, 1);
        var lastFrost = MineAtmosphere.forRoom(OrdinaryMineLayout.loadNamed(level, "earth_70"), 70, 1);
        var skull = MineAtmosphere.forRoom(OrdinaryMineLayout.loadNamed(level, "desert_01"), 150, 1);
        h.assertTrue(middle.jungleAmbience() && middle.ambientFog() == MineAtmosphere.Fog.FOREST
                        && !lastFrost.jungleAmbience() && !lastFrost.dark() && lastFrost.ambientFog() == MineAtmosphere.Fog.FOREST
                        && skull.dark() && skull.swarmFog() == MineAtmosphere.Fog.DESERT,
                "The fog and sound transitions have different boundaries");
        h.assertTrue(new MineAtmosphere(2, false, false).offersMusic(0) && !middle.offersMusic(3_000)
                        && middle.offersMusic(3_001) && !lastFrost.offersMusic(6_700) && !skull.offersMusic(6_700),
                "Entry cues should force floor 2 and gate the other non-elevator lit floors");
        var packet = new com.stardew.craft.network.MineAtmospherePacket(new MineFloorAddress(3, 30), dark, 722);
        var buf = io.netty.buffer.Unpooled.buffer();
        try {
            com.stardew.craft.network.MineAtmospherePacket.STREAM_CODEC.encode(buf, packet);
            h.assertTrue(com.stardew.craft.network.MineAtmospherePacket.STREAM_CODEC.decode(buf).equals(packet),
                    "The client must receive the wing and swarm timer, even when two rooms use the same floor number");
        } finally {
            buf.release();
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void dangerousPopulationKeepsSourceRollOrderAndTileLimits(GameTestHelper h) {
        var earth=OrdinaryMineLayout.loadNamed(h.getLevel(),"earth_18");
        h.assertTrue(population(h,earth,18,1,.9,.9,.01,.9).chooseMonster(5,5).equals("blue_squid")
                && population(h,earth,18,0,.9,.9,.01,.9).chooseMonster(5,5).equals("fly"),"Earth floor used the wrong monster family");
        h.assertTrue(population(h,earth,18,1,.9,.9,.9,.9,.005).chooseMonster(28,6).equals("rock_golem"),"Squid appeared too close to the entry");

        var cave=OrdinaryMineLayout.loadNamed(h.getLevel(),"desert_01");
        double[] rolls={.9,.9,.9,.9,.1};
        h.assertTrue(population(h,cave,123,1,rolls).chooseMonster(4,14).equals("squid_kid")
                && population(h,cave,123,1,rolls).chooseMonster(3,15).equals("big_slime")
                && population(h,cave,123,1,rolls).chooseMonster(4,5).equals("big_slime")
                && population(h,cave,123,0,rolls).chooseMonster(4,14).equals("big_slime"),"Skull Cavern squid ignored the distance, Front layer, or difficulty");
        h.assertTrue(population(h,cave,150,1,.9).chooseMonster(4,14).equals("mummy"),"Dangerous dark band did not load the crypt pool");
        h.assertTrue(population(h,cave,140,1).chooseMonster(4,18).equals("lava_bat"),"Early twentieth floor selected the wrong bat tier");

        var verdant=OrdinaryMineLayout.loadNamed(h.getLevel(),"earth_57");
        var ghosts=population(h,verdant,57,1,.9,.9,.1,.9,.9,.1,.9);
        h.assertTrue(ghosts.chooseMonster(32,5).equals("putrid_ghost")
                && ghosts.chooseMonster(32,5).equals("leaper"),"Putrid Ghost was not limited to one per floor");
        h.assertTrue(population(h,verdant,57,1,.9,.9,.9,.0099).chooseMonster(32,5).equals("stick_bug")
                && population(h,verdant,57,1,.9,.9,.9,.01).chooseMonster(32,5).equals("leaper")
                && population(h,verdant,57,0,.9,.9,.9).chooseMonster(32,5).equals("frost_jelly"),
                "The one-percent Stick Bug roll leaked outside the dangerous ice branch");
        var lava=OrdinaryMineLayout.loadNamed(h.getLevel(),"earth_98");
        h.assertTrue(population(h,lava,98,1,.9,.9,.9,.1).chooseMonster(5,5).equals("shadow_sniper"),"Missing lava sniper branch");
        h.assertTrue(OrdinaryMineEncounters.flyingMonster(18,1).equals("blue_squid")
                && OrdinaryMineEncounters.flyingMonster(18,0).equals("fly"),"Reinforcements ignored room difficulty");
        h.assertTrue(Math.abs(OrdinaryMinePopulation.monsterChance(57,1,.01,true,true)-.06*.6600000262260437)<1e-10
                && OrdinaryMinePopulation.monsterChance(57,0,.01,false,true)==0,"Dangerous density or garlic modifier differs from source");
        h.succeed();
    }

    private static OrdinaryMinePopulation population(GameTestHelper h,OrdinaryMineLayout layout,int floor,int difficulty,double... rolls) {
        return population(h,layout,floor,difficulty,-1,rolls);
    }

    private static OrdinaryMinePopulation population(GameTestHelper h,OrdinaryMineLayout layout,int floor,int difficulty,
                                                       int slot,double[] rolls) {
        var address=new MineFloorAddress(difficulty==0?0:1,floor);
        var data=new MineFloorData();data.setDifficulty(difficulty);
        var random=new LegacyRandomSource(0) {
            private int next;
            @Override public int nextInt(int bound) { return slot<0?super.nextInt(bound):Math.min(slot,bound-1); }
            @Override public double nextDouble() {
                if(next>=rolls.length) throw new IllegalStateException("Unexpected population roll on floor "+floor);
                return rolls[next++];
            }
        };
        return new OrdinaryMinePopulation(h.getLevel(),address,layout,data,random);
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void dangerousStoneNodesPreserveSourceIdentitiesAndHealth(GameTestHelper h) {
        var earth=OrdinaryMineLayout.loadNamed(h.getLevel(),"earth_18");
        var forest=OrdinaryMineLayout.loadNamed(h.getLevel(),"earth_57");
        var lava=OrdinaryMineLayout.loadNamed(h.getLevel(),"earth_98");
        var ore=population(h,earth,18,1,.9,.1,.01).choosePopulatedStone();
        h.assertTrue(ore.equals(new OrdinaryMinePopulation.Node("849",6))
                        && MineStoneMining.stateForSource(ore.source(),ore.health()).isPresent(),
                "Dangerous copper must override the rich stone and keep six HP");
        h.assertTrue(population(h,earth,18,1,.9,.1,.9).choosePopulatedStone()
                        .equals(new OrdinaryMinePopulation.Node("846",5)),
                "Shallow dangerous floor lost the unique rich stone");
        h.assertTrue(population(h,earth,30,1,0,new double[]{.1,.9,.9}).choosePopulatedStone()
                        .equals(new OrdinaryMinePopulation.Node("32",5)),
                "The dark band did not replace the shallow rich stone");
        var twig=population(h,forest,57,1,.9,.1).choosePopulatedStone();
        h.assertTrue(twig.source().equals("294") || twig.source().equals("295"),
                "Dangerous forest omitted the twig roll before iron");
        h.assertTrue(population(h,forest,57,1,.9,.9,.01).choosePopulatedStone()
                        .equals(new OrdinaryMinePopulation.Node("290",6))
                        && population(h,forest,73,1,.9,.01).choosePopulatedStone()
                        .equals(new OrdinaryMinePopulation.Node("290",4)),
                "Forest iron leaked into the last ten frost floors");
        h.assertTrue(population(h,lava,98,1,.9,.01).choosePopulatedStone()
                        .equals(new OrdinaryMinePopulation.Node("764",7))
                        && population(h,lava,98,1,.9,.9,.9,.9,.9,.9).choosePopulatedStone().health()==5,
                "Dangerous lava scatter lost its distinct gold or ordinary stone health");
        h.assertTrue(population(h,lava,98,1,0).choosePopulatedStone().equals(new OrdinaryMinePopulation.Node("95",25)),
                "Radioactive ore must take priority over all regional branches");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void dangerousMineClustersAndForageRespectBiomeAndDifficulty(GameTestHelper h) {
        var earth=OrdinaryMineLayout.loadNamed(h.getLevel(),"earth_18");
        var forest=OrdinaryMineLayout.loadNamed(h.getLevel(),"earth_57");
        var lava=OrdinaryMineLayout.loadNamed(h.getLevel(),"earth_98");
        var skull=OrdinaryMineLayout.loadNamed(h.getLevel(),"desert_01");
        h.assertTrue(population(h,earth,18,1,.01).chooseClusterOre().equals(new OrdinaryMinePopulation.Node("849",6))
                        && population(h,earth,18,0,.01).chooseClusterOre().equals(new OrdinaryMinePopulation.Node("668",2))
                        && population(h,forest,57,1,.01).chooseClusterOre().equals(new OrdinaryMinePopulation.Node("290",6))
                        && population(h,lava,98,1,.01,.01).chooseClusterOre().equals(new OrdinaryMinePopulation.Node("764",8)),
                "Ore clusters use different health and rich-stone rules from scattered ore");
        double[] common={.9,.9,.9,.9,.9};
        int[] coastal={152,393,397,372,392,80};
        for(int slot=0;slot<coastal.length;slot++)
            h.assertTrue(population(h,earth,18,1,slot,common).chooseForage()==coastal[slot],"Wrong shallow forage slot "+slot);
        h.assertTrue(population(h,earth,18,1,.9,.9,.9,.004).chooseForage()==797
                        && population(h,earth,18,1,.9,.9,.9,.9,.079).chooseForage()==394
                        && population(h,earth,30,1,.9,.9,.9).chooseForage()==86,
                "Pearl and rainbow shell overrides must be restricted to the light shallow band");
        int[] woodland={259,404,420,80};
        for(int slot=0;slot<woodland.length;slot++)
            h.assertTrue(population(h,forest,57,1,slot,common).chooseForage()==woodland[slot],"Wrong woodland forage slot "+slot);
        h.assertTrue(population(h,forest,57,1,.9,.9,.9,.079).chooseForage()==422
                        && population(h,forest,73,1,.9,.9,.9).chooseForage()==84
                        && population(h,skull,123,1,.9,.9,.9,.31,.29).chooseForage()==84
                        && population(h,skull,123,0,.9,.9,.26).chooseForage()==80,
                "Forage overrides leaked between the forest, late frost and skull bands");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void dangerousBirthStatsUseSourceMaxAndPreserveSpeciesRules(GameTestHelper h) {
        var level=h.getLevel();
        var pos=Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8,5,8)));
        var cave=new MonsterSpawnContext(MonsterSpawnContext.Source.SKULL_CAVERN,123,false,null,3,2);
        var squid=ModEntities.SQUID_KID.get().create(level);
        squid.moveTo(pos.x,pos.y,pos.z,0,0);squid.initialize(cave);
        h.assertTrue(squid.getHealth()==401 && squid.monsterState().sourceMaxHealth()==401
                && squid.monsterState().stats().getDamage()==33 && squid.monsterState().stats().getResilience()==6,"Squid stats missed a level-two boost");
        var deep=new MonsterSpawnContext(MonsterSpawnContext.Source.ORDINARY_MINE,72,true,null,3,1);
        var skeleton=ModEntities.SKELETON.get().create(level);skeleton.initialize(deep);
        h.assertTrue(skeleton.getHealth()==655 && skeleton.monsterState().sourceMaxHealth()==655,"Skeleton used randomized current HP as max or missed the additional 300");
        var earth=new MonsterSpawnContext(MonsterSpawnContext.Source.ORDINARY_MINE,32,false,null,3,1);
        var golem=ModEntities.ROCK_GOLEM.get().create(level);golem.initialize(earth);
        h.assertTrue(golem.getHealth()==283 && golem.monsterState().stats().getResilience()==20
                && golem.getAttributeValue(Attributes.MOVEMENT_SPEED)==.375,"Rock Golem lost its extra resilience or movement boost");
        var slime=ModEntities.FROST_JELLY.get().create(level);slime.initialize(new MonsterSpawnContext(MonsterSpawnContext.Source.ORDINARY_MINE,57,false,null,3,1));
        var normalSlime=ModEntities.FROST_JELLY.get().create(level);normalSlime.initialize(new MonsterSpawnContext(MonsterSpawnContext.Source.ORDINARY_MINE,57,false,null));
        h.assertTrue(slime.color()==0x00b478 && slime.monsterState().stats().isDangerous()
                && normalSlime.color()!=slime.color() && !normalSlime.monsterState().stats().isDangerous(),"Changed normal slime or missed the dangerous palette");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities",timeoutTicks=240)
    public static void dangerousMummyRetainsHealthAndContactDamageThroughRevivalAndReload(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(8,3,8));
        for(var floor:BlockPos.betweenClosed(pos.offset(-1,-1,-1),pos.offset(1,-1,1))) level.setBlockAndUpdate(floor,Blocks.STONE.defaultBlockState());
        var context=new MonsterSpawnContext(MonsterSpawnContext.Source.SKULL_CAVERN,150,false,null,3,2);
        var mummy=(MineMummyEntity)MineMonsterSpawnHandler.spawnConfiguredMonster(level,"mummy",Vec3.atBottomCenterOf(pos),0,context,entity->entity.setPersistenceRequired());
        h.assertTrue(mummy!=null && mummy.getHealth()==660 && mummy.monsterState().stats().getDamage()==45,"Dangerous mummy did not get source buffs");
        mummy.hurt(level.damageSources().generic(),1_000);
        h.assertTrue(mummy.collapsed() && mummy.getHealth()==660 && mummy.monsterState().stats().getDamage()==0,"Collapse lost dangerous HP or dealt contact damage");
        var saved=mummy.saveWithoutId(new CompoundTag());
        mummy.discard();
        var restored=ModEntities.MUMMY.get().create(level);restored.load(saved);restored.setUUID(UUID.randomUUID());
        h.assertTrue(restored.monsterState().life()==MonsterState.Life.DOWNED && restored.monsterState().stats().isDangerous()
                && restored.monsterState().sourceMaxHealth()==660 && level.addFreshEntity(restored),"Reload lost the dangerous mummy state");
        h.runAtTickTime(220,()->{
            h.assertTrue(restored.monsterState().life()==MonsterState.Life.ALIVE && restored.getHealth()==660
                    && restored.monsterState().stats().getDamage()==45 && restored.monsterState().stats().isDangerous(),"Revival reset dangerous battle stats");
            restored.discard();h.succeed();
        });
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void weeklyDangerOrdersUseTheirOwnDepthAndReward(GameTestHelper h) {
        assertDangerOrder(h, "QiChallenge9", "MINE_HARD", "mines", 120, 50);
        assertDangerOrder(h, "QiChallenge10", "SC_HARD", "skull_cavern", 100, 40);
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void dangerousGroundSupportsCraftedStairs(GameTestHelper h) {
        var coast = MineGroundMaterial.DANGEROUS_COAST;
        var shale = MineGroundMaterial.DANGEROUS_SHALE;
        h.assertTrue(MineBuildingTheme.forStaircaseGround(coast.soil().defaultBlockState()) == MineBuildingTheme.EARTH
                        && MineBuildingTheme.forStaircaseGround(coast.looseSoil().defaultBlockState()) == MineBuildingTheme.EARTH,
                "Dangerous coastal floor should support stairs");
        h.assertTrue(MineBuildingTheme.forStaircaseGround(shale.soil().defaultBlockState()) == MineBuildingTheme.EARTH_DARK
                        && MineBuildingTheme.forStaircaseGround(shale.looseSoil().defaultBlockState()) == MineBuildingTheme.EARTH_DARK,
                "Dangerous shale floor should support stairs");
        h.assertTrue(MineBuildingTheme.forStaircaseGround(coast.wall().defaultBlockState()) == null
                        && MineBuildingTheme.forStaircaseGround(shale.wall().defaultBlockState()) == null,
                "Adding danger soils permitted placing stairs on a wall");
        h.succeed();
    }

    private static void assertDangerOrder(GameTestHelper h, String id, String rule, String mine, int depth, int gems) {
        var definition = SpecialOrderDefinitions.get(id);
        h.assertTrue(definition != null && definition.qiChallenge() && definition.repeatable()
                        && definition.duration() == SpecialOrderDefinition.Duration.WEEK
                        && definition.specialRules().equals(List.of(rule)),
                "Missing or invalid weekly offer " + id);
        var goal = com.stardew.craft.port.PortJava.getFirst(definition.objectives());
        h.assertTrue(definition.objectives().size() == 1 && goal.type() == SpecialOrderDefinition.ObjectiveType.REACH_MINE_FLOOR
                        && goal.targetName().equals(mine) && goal.requiredCount() == depth,
                "Offer counts the wrong mine or depth: " + id);
        var reward = com.stardew.craft.port.PortJava.getFirst(definition.rewards());
        h.assertTrue(definition.rewards().size() == 1 && reward.type() == SpecialOrderDefinition.RewardType.GEMS
                        && reward.amount() == gems, "Wrong reward: " + id);
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void dangerousMinesPreservePersonalElevatorAndShareOrderProgress(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        var registry = FarmInstanceRegistry.get(server);
        var owner = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"DangerousMineOwner"));
        var partner = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"DangerousMinePartner"));
        var visitor = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"DangerousMineVisitor"));
        var farm = registry.createFarm(owner.getUUID(),"Owner","Dangerous Mine Test",FarmType.STANDARD);
        var otherFarm = registry.createFarm(visitor.getUUID(),"Visitor","Other Mine Test",FarmType.STANDARD);
        var rules = List.of("MINE_HARD");
        int day = StardewTimeManager.get().getAbsoluteDay();
        try {
            h.assertTrue(registry.addMember(owner.getUUID(),partner.getUUID()), "Missing farm partner");
            var playerProgress = MiningDataManager.getPlayerData(owner);
            playerProgress.setCurrentFloor(40);
            h.assertTrue(DangerousMines.mayStart(server,farm.getInstanceId(),rules), "Initial order refused");
            DangerousMines.onAccepted(server,farm.getInstanceId(),rules,day+7);

            var room = DangerousMines.destination(owner,5);
            h.assertTrue(room.wing()>0 && DangerousMines.destination(partner,5).equals(room),
                    "The same farm did not enter the same dangerous mine");
            h.assertTrue(DangerousMines.destination(visitor,5).wing()==0 && DangerousMines.destination(owner,121).wing()==0,
                    "Other farm or the other mine changed difficulty");
            h.assertTrue(DangerousMines.elevatorDepth(owner)==0 && DangerousMines.elevatorDepth(partner)==0,
                    "The challenge reused personal elevator access");

            OrdinaryMineRuntime.ensure(level,room);
            var generation = MineFloorDataManager.get(level).getFloorData(room);
            h.assertTrue(generation.difficulty()==1, "Generated floor did not store the active difficulty");
            var landing = BlockPos.containing(OrdinaryMineLayout.load(level,room).spawn(room));
            partner.moveTo(landing.getX()+.5,landing.getY(),landing.getZ()+.5,0,0);
            h.assertTrue(!DangerousMines.canUseRoom(visitor,room) &&
                    !DangerousMines.countsForOrder(owner,MineFloorAddress.normal(5),rules),
                    "Foreign farm entered the room or normal mode earned progress");
            h.assertTrue(DangerousMines.recordArrival(partner,room), "Valid participant and generation rejected");
            h.assertTrue(DangerousMines.elevatorDepth(owner)==5 && DangerousMines.elevatorDepth(partner)==5,
                    "Partner's descent did not open the shared elevator");
            h.assertTrue(!DangerousMines.mayStart(server,farm.getInstanceId(),rules), "Duplicate active order allowed");

            playerProgress.setCurrentFloor(120,DangerousMines.recordsPersonalDepth(owner,120));
            h.assertTrue(playerProgress.getMaxFloorReached()==40, "Dangerous descent overwrote the normal personal record");
            DangerousMines.onCompleted(server,farm.getInstanceId(),rules);
            var original = DangerousMineData.get(server);
            var saved = DangerousMineData.load(original.save(new CompoundTag()),level.registryAccess());
            var restored = saved.farm(farm.getInstanceId());
            h.assertTrue(restored.wing()==room.wing() && restored.mines().difficulty(day)==1
                    && DangerousMines.elevatorDepth(restored,40,day)==5, "Save lost the active end-of-day challenge");
            saved.advanceDay(day+1);
            h.assertTrue(DangerousMines.destination(restored,5,day+1).wing()==0
                    && DangerousMines.elevatorDepth(restored,40,day+1)==40, "Completion did not restore normal entrance and elevator");
        } finally {
            registry.deleteFarm(owner.getUUID());
            registry.deleteFarm(otherFarm.getOwnerUUID());
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void dangerousSkullExpiryRetainsShrineAndFarmAssignment(GameTestHelper h) {
        var registry = h.getLevel().registryAccess();
        var original = new DangerousMineData();
        var id = UUID.randomUUID();
        var first = original.allocate(id);
        var second = original.allocate(UUID.randomUUID());
        h.assertTrue(first.wing()!=second.wing(), "Different farms got the same cave");
        h.assertTrue(!first.skull().toggleTomorrow(7), "Uncleared skull shrine could be turned on");
        first.skull().unlockShrine(7);
        h.assertTrue(first.skull().toggleTomorrow(7) && first.skull().difficulty(7)==0
                && first.skull().difficulty(8)==1, "Shrine did not toggle only after the next day starts");
        original.advanceDay(8);
        first.skull().start(15);
        h.assertTrue(first.skull().difficulty(8)==2 && SkullShrine.action(first.skull(),8,true)==SkullShrine.Use.CHALLENGE,
                "Skull shrine and order did not combine or allowed toggling during challenge");
        var restored = DangerousMineData.load(original.save(new CompoundTag()),registry);
        first = restored.farm(id);
        restored.advanceDay(15);
        h.assertTrue(first.skull().difficulty(15)==1 && first.mines().difficulty(15)==0,
                "Expired Skull challenge removed the shrine setting or changed ordinary mines");
        h.assertTrue(restored.owner(first.wing()).equals(id) && restored.allocate(UUID.randomUUID()).wing()>second.wing(),
                "Saved farm identity did not keep its unique assignment");
        h.assertTrue(first.skull().toggleTomorrow(15) && first.skull().difficulty(16)==0,
                "Shrine could not restore regular difficulty the next day");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void skullShrineAppearanceFollowsEachFarmsPendingChoice(GameTestHelper h) {
        var ours = new DangerousMineData.Mine();
        var other = new DangerousMineData.Mine();
        h.assertTrue(SkullShrine.action(ours,2,false)==SkullShrine.Use.LOCKED,"Shrine must be earned");
        ours.unlockShrine(2);
        h.assertTrue(SkullShrine.action(ours,2,false)==SkullShrine.Use.ASK_TO_ENABLE,"Activation needs confirmation");
        h.assertTrue(ours.toggleTomorrow(2) && SkullShrine.lit(ours,2,false)
                && ours.difficulty(2)==0 && !SkullShrine.lit(other,2,false),
                "Queued activation affected current or foreign difficulty");
        h.assertTrue(SkullShrine.action(ours,2,false)==SkullShrine.Use.PENDING_ENABLE,
                "Repeated click queued a second activation");
        ours.advanceDay(3);
        h.assertTrue(ours.difficulty(3)==1 && SkullShrine.action(ours,3,false)==SkullShrine.Use.DISABLE,
                "Active shrine did not offer deactivation");
        h.assertTrue(ours.toggleTomorrow(3) && !SkullShrine.lit(ours,3,false)
                && SkullShrine.action(ours,3,false)==SkullShrine.Use.CANCEL_DISABLE,
                "Queued deactivation did not extinguish the model");
        h.assertTrue(ours.cancelToggle(3) && SkullShrine.lit(ours,3,false) && ours.difficulty(4)==1,
                "Cancelling did not keep the night-time shrine setting");
        h.assertTrue(SkullShrine.action(other,3,true)==SkullShrine.Use.CHALLENGE && SkullShrine.lit(other,3,true),
                "Active Qi challenge did not light or lock the altar");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void skullCavernFlyingEncountersUseTheRoomsDifficulty(GameTestHelper h) {
        var level = h.getLevel();
        var farmId = UUID.randomUUID();
        var farm = DangerousMineData.get(level.getServer()).allocate(farmId);
        int day = StardewTimeManager.get().getAbsoluteDay();
        farm.skull().start(day + 7);
        var normal = MineFloorAddress.normal(123);
        var dangerous = new MineFloorAddress(farm.wing(), normal.number());
        for (var room : List.of(normal, dangerous)) {
            OrdinaryMineRuntime.ensure(level, room);
            var layout = OrdinaryMineLayout.load(level, room);
            var origin = layout.origin(room);
            for (int x = origin.getX() >> 4; x <= (origin.getX() + layout.size.getX()) >> 4; x++) {
                for (int z = origin.getZ() >> 4; z <= (origin.getZ() + layout.size.getZ()) >> 4; z++) {
                    level.getChunk(x, z);
                }
            }
            var data = MineFloorDataManager.get(level).getFloorData(room);
            int previousCount = data.getEnemyCount();
            var flier = OrdinaryMineEncounters.spawnFlying(level, room, data);
            boolean hard = room.equals(dangerous);
            h.assertTrue(data.getEnemyCount() == previousCount + 1, "The edge encounter did not spawn exactly one flier in " + room);
            h.assertTrue(flier != null && flier.getType() == (hard
                    ? com.stardew.craft.entity.ModEntities.ROYAL_SERPENT.get() : com.stardew.craft.entity.ModEntities.SERPENT.get()),
                    "Room difficulty selected the wrong species");
            var serpent = (com.stardew.craft.entity.monster.MineSerpentEntity)flier;
            var context = serpent.monsterState().context();
            h.assertTrue(context.address().equals(room) && context.generation().equals(data.generationId())
                    && context.difficulty() == (hard ? 1 : 0) && serpent.getTags().contains("sd_focused_on_farmers"),
                    "The reinforcement did not belong to its generated room");
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void challengeShrineChangesOvernightAndKeepsASeparateBottomRoom(GameTestHelper h) {
        var first = new DangerousMineData();
        var id = UUID.randomUUID();
        var farm = first.allocate(id);
        var secondFarm = first.allocate(UUID.randomUUID());
        var mines = farm.mines();
        int day = 12;
        var normal = MineFloorAddress.normal(120);
        var privateRoom = new MineFloorAddress(farm.wing(), 120);
        h.assertTrue(DangerousMines.destination(farm, 120, day).equals(normal), "Premature bottom room");
        mines.start(day + 6);
        h.assertTrue(DangerousMines.destination(farm, 120, day).equals(privateRoom), "Qi challenge sent the farm to the public mine");
        mines.unlockShrine(day + 1);
        mines.finish(day);
        h.assertTrue(MineChallengeShrine.action(mines, day) == MineChallengeShrine.Action.QI_CHALLENGE,
                "Shrine can be toggled immediately after finishing the order");
        first.advanceDay(day + 1);
        h.assertTrue(MineChallengeShrine.action(mines, day + 1) == MineChallengeShrine.Action.ASK_TO_ENABLE
                && !MineChallengeShrine.lit(mines, day + 1) && DangerousMines.destination(farm, 120, day + 1).equals(privateRoom)
                && DangerousMines.destination(secondFarm, 120, day + 1).equals(normal), "Unlock or farm isolation lost overnight");
        h.assertTrue(mines.toggleTomorrow(day + 1) && MineChallengeShrine.lit(mines, day + 1) && mines.difficulty(day + 1) == 0,
                "Flame should turn on before mine difficulty changes");
        h.assertTrue(MineChallengeShrine.action(mines, day + 1) == MineChallengeShrine.Action.PENDING,
                "Repeat interaction could toggle the shrine a second time");
        var provider = h.getLevel().registryAccess();
        var restored = DangerousMineData.load(first.save(new CompoundTag()), provider);
        restored.advanceDay(day + 2);
        var savedFarm = restored.farm(id);
        mines = savedFarm.mines();
        h.assertTrue(mines.difficulty(day + 2) == 1 && MineChallengeShrine.lit(mines, day + 2)
                && MineChallengeShrine.action(mines, day + 2) == MineChallengeShrine.Action.ASK_TO_DISABLE,
                "Activation didn't survive reload and overnight");
        h.assertTrue(mines.toggleTomorrow(day + 2) && !MineChallengeShrine.lit(mines, day + 2) && mines.difficulty(day + 2) == 1,
                "Restoring the seal removed danger before overnight");
        restored.advanceDay(day + 3);
        h.assertTrue(DangerousMines.destination(savedFarm, 120, day + 3).equals(privateRoom)
                && DangerousMines.destination(savedFarm, 119, day + 3).wing() == 0 && savedFarm.skull().difficulty(day + 3) == 0,
                "Deactivation lost the private altar or changed other floors");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities")
    public static void dangerousSlateUsesItsOwnConnectionsAndSurvivesPickup(GameTestHelper h) {
        var level=h.getLevel();
        var paving=ModBlocks.MINE_MASONRY.get();
        var soil=ModBlocks.MINE_DANGER_SHALE_SOIL.get().defaultBlockState();
        var center=h.absolutePos(new BlockPos(8,3,8));
        for(var pos : List.of(center,center.north(),center.east(),center.north().east()))
            level.setBlock(pos.below(),soil,3);
        var theme=MineBuildingTheme.PROPERTY;
        var slate=MineMasonryBlock.SLATE;
        var wear=MineMasonryBlock.VARIANT;
        var connections=MineMasonryBlock.CONNECTIONS;
        var state=paving.defaultBlockState().setValue(theme,MineBuildingTheme.EARTH_DARK)
                .setValue(slate,true).setValue(wear,1);
        level.setBlock(center,state,3);
        level.setBlock(center.north(),state,3);
        level.setBlock(center.east(),state.setValue(wear,0),3);
        level.setBlock(center.north().east(),state.setValue(slate,false),3);
        h.assertTrue(level.getBlockState(center).getValue(connections)==3,"Ordinary dark paving must not bridge the slate corner");
        level.setBlock(center.north().east(),state,3);
        h.assertTrue(level.getBlockState(center).getValue(connections)==19,"Both slate wear states must remain connected");
        var picked=paving.getCloneItemStack(level,center,level.getBlockState(center));
        var drops=Block.getDrops(level.getBlockState(center),level,center,null);
        h.assertTrue(drops.size()==1 && ItemStack.isSameItemSameTags(picked,com.stardew.craft.port.PortJava.getFirst(drops)),
                "Loot and pick block must preserve the same slate state");
        var plainDrops=Block.getDrops(state.setValue(slate,false),level,center,null);
        h.assertTrue(plainDrops.size()==1 && PortItemData.get(com.stardew.craft.port.PortJava.getFirst(plainDrops), DataComponents.BLOCK_STATE).get(slate)==null,
                "Normal paving drops should stack with legacy items");
        var player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"SlateCheck"));
        player.getAbilities().instabuild=true;
        level.removeBlock(center,false);
        player.setItemInHand(InteractionHand.MAIN_HAND,picked);
        var hit=new BlockHitResult(Vec3.atCenterOf(center),
                Direction.UP,center,false);
        var context=new BlockPlaceContext(player,InteractionHand.MAIN_HAND,picked,hit);
        h.assertTrue(((BlockItem)picked.getItem()).place(context).consumesAction(),"Could not place picked slate");
        var placed=level.getBlockState(center);
        h.assertTrue(placed.getValue(slate) && placed.getValue(wear)==1 && placed.getValue(connections)==19
                        && placed.getCollisionShape(level,center).max(Direction.Axis.Y)==1.0/16
                        && level.getBlockState(center.below())==soil,
                "Slate placement lost its finish, shallow collision or soil");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities",timeoutTicks=300)
    public static void dangerousAscentRevealsRockAndKeepsFourConnectedSections(GameTestHelper h) {
        var level=h.getLevel();
        var server=level.getServer();
        var farms=FarmInstanceRegistry.get(server);
        var player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"ShaleAscent"));
        var farm=farms.createFarm(player.getUUID(),"Owner","Shale Ascent Test",FarmType.STANDARD);
        try {
            var day=StardewTimeManager.get().getAbsoluteDay();
            DangerousMines.onAccepted(server,farm.getInstanceId(),List.of("MINE_HARD"),day+7);
            var room=DangerousMines.destination(player,30);
            OrdinaryMineRuntime.ensure(level,room);
            var data=MineFloorDataManager.get(level).getFloorData(room);
            var layout=OrdinaryMineLayout.load(level,room);
            var root=layout.position(room,6,5);
            for(int tier=0;tier<4;tier++) {
                var at=root.above(tier);
                var exit=level.getBlockState(at);
                h.assertTrue(exit.is(ModBlocks.MINE_EXIT.get()) && exit.getValue(MineExitBlock.TIER)==tier
                        && exit.getValue(MineExitBlock.FACING)==Direction.SOUTH && exit.getValue(MineExitBlock.SHALE),
                        "An ascent section lost its anchor or the shale finish");
                h.assertTrue(level.getBlockState(at.east()).isAir() && level.getBlockState(at.west()).isAir()
                        && level.getBlockState(at.north()).is(ModBlocks.MINE_DANGER_SHALE_WALL.get()),
                        "The ascent opening lost its clear sides or rock backing");
            }
            var tread=root.south();
            var style=level.getBlockState(tread);
            var drops=Block.getDrops(style,level,tread,null);
            h.assertTrue(style.is(ModBlocks.MINE_STEP_STONE.get()) && style.getValue(MineStepStoneBlock.SHALE)
                    && drops.size()==1 && Boolean.TRUE.equals(PortItemData.get(com.stardew.craft.port.PortJava.getFirst(drops), DataComponents.BLOCK_STATE).get(MineStepStoneBlock.SHALE)),
                    "Entrance tread finish did not survive break and pickup");
            var id=data.generationId();
            OrdinaryMineRuntime.ensure(level,room);
            h.assertTrue(MineFloorDataManager.get(level).getFloorData(room).generationId().equals(id),"Reentry rebuilt the room");
        } finally {
            farms.deleteFarm(farm.getOwnerUUID());
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_ordinary_mine",template="ring_utilities",timeoutTicks=300)
    public static void challengeShrineInstallsOnlyInTheRevealedFarmRoom(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        var registry = FarmInstanceRegistry.get(server);
        var farmer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ShrineFarmOwner"));
        var visitor = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ShrineOtherFarm"));
        var farm = registry.createFarm(farmer.getUUID(), "Owner", "Shrine Test", FarmType.STANDARD);
        var guest = registry.createFarm(visitor.getUUID(), "Guest", "Foreign Shrine Test", FarmType.STANDARD);
        var block = com.stardew.craft.block.ModBlocks.MINE_CHALLENGE_SHRINE.get();
        int day = StardewTimeManager.get().getAbsoluteDay();
        try {
            DangerousMines.onAccepted(server, farm.getInstanceId(), List.of("MINE_HARD"), day + 7);
            var room = DangerousMines.destination(farmer, 120);
            var common = DangerousMines.destination(visitor, 120);
            OrdinaryMineRuntime.ensure(level, common);
            OrdinaryMineRuntime.ensure(level, room);
            var normalRoot = MineChallengeShrine.root(OrdinaryMineLayout.load(level, common), common);
            var root = MineChallengeShrine.root(OrdinaryMineLayout.load(level, room), room);
            h.assertTrue(level.getBlockState(root).isAir() && level.getBlockState(normalRoot).isAir(),
                    "Hidden shrine reserved actual collision before arrival");
            var mine = DangerousMines.stateFor(farmer).mines();
            // GameTestServer lacks the mine dimension. Seed the reached-bottom
            // state, then verify placement in the actual generated room template.
            mine.unlockShrine(day + 1);
            MineChallengeShrine.refresh(level, room);
            h.assertTrue(level.getBlockState(normalRoot).isAir() && !DangerousMines.canUseRoom(visitor, room),
                    "Foreign farm could see or enter the unlocked shrine room");
            var layout = OrdinaryMineLayout.load(level, room);
            for (int i = 0; i < block.sectionCount(); i++) {
                var pos = block.sectionAt(root, net.minecraft.core.Direction.SOUTH, i);
                var state = level.getBlockState(pos);
                h.assertTrue(state.is(block) && block.anchor(state, pos).equals(root)
                        && MineChallengeShrine.isPart(layout, room, pos) && state.getLightEmission() == 0,
                        "Revealed shrine assembled a lit or mismatched section");
            }
            h.assertTrue(MineChallengeShrine.action(mine, day) == MineChallengeShrine.Action.QI_CHALLENGE,
                    "Same-day reveal failed to lock the controls");
            // Advance the state for this fixture alone. Other tests use the same server day.
            mine.finish(day - 1);
            mine.unlockShrine(day);
            h.assertTrue(mine.toggleTomorrow(day), "Rested shrine prevented activation");
            MineChallengeShrine.refresh(level, room);
            int emitters = 0;
            for (int i = 0;i < block.sectionCount(); i++) {
                var pos = block.sectionAt(root, net.minecraft.core.Direction.SOUTH, i);
                var state = level.getBlockState(pos);
                if (state.getLightEmission() > 0) emitters++;
            }
            h.assertTrue(emitters == 2 && level.getBlockState(normalRoot).isAir(), "The blue fire leaked or used the wrong number of emitters");
        } finally {
            registry.deleteFarm(farm.getOwnerUUID());
            registry.deleteFarm(guest.getOwnerUUID());
        }
        h.succeed();
    }
}
