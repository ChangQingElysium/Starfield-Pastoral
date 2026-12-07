package com.stardew.craft.mining;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.FarmTwigBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.mine.*;
import com.stardew.craft.event.MineMonsterSpawnHandler;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.SkillType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** MineShaft.populateLevel branches in source tile order. */
public final class OrdinaryMinePopulation {
    private final ServerLevel level;
    private final MineFloorAddress address;
    private final int floor;
    private final OrdinaryMineLayout layout;
    private final MineFloorData data;
    private final RandomSource random;
    private final Map<BlockPos,BlockState> stones = new LinkedHashMap<>();
    private final Set<BlockPos> occupied = new HashSet<>();
    private final Set<BlockPos> objects = new LinkedHashSet<>();
    private final double luck, mining;
    private final double radioactiveChance;
    private final boolean bottom;
    private final MineBuildingTheme theme;
    private final boolean sourceDark;
    private final boolean loadedDark;
    private final boolean festival;
    private final com.stardew.craft.festival.desert.DesertFestivalMineService.MineData festivalTeam;
    private boolean statuePlaced;
    private final BlockPos[] quarrySpots;
    private boolean ghostAdded;
    private boolean prismaticAdded;
    private int selectedDustConstructor=-1;

    OrdinaryMinePopulation(ServerLevel level,MineFloorAddress address,OrdinaryMineLayout layout,MineFloorData data) {
        this(level,address,layout,data,level.random);
    }

    OrdinaryMinePopulation(ServerLevel level,MineFloorAddress address,OrdinaryMineLayout layout,MineFloorData data,RandomSource random) {
        this(level,address,layout,data,random,null);
    }

    OrdinaryMinePopulation(ServerLevel level,MineFloorAddress address,OrdinaryMineLayout layout,MineFloorData data,
                           RandomSource random,net.minecraft.server.level.ServerPlayer entrant) {
        festival=address.number()>120 && com.stardew.craft.festival.desert.DesertFestivalService.isFestivalDay();
        festivalTeam=festival ? com.stardew.craft.festival.desert.DesertFestivalMineService.generationScore(entrant) : null;
        this.level=level; this.address=address; this.floor=address.number(); this.layout=layout; this.data=data; this.random=random;
        quarrySpots=new BlockPos[data.quarry()?layout.width*layout.depth/100:0];
        for(int i=0;i<quarrySpots.length;i++) quarrySpots[i]=new BlockPos(random.nextInt(layout.width),0,random.nextInt(layout.depth));
        theme=layout.metadata.has("building_theme")?MineBuildingTheme.valueOf(layout.metadata.get("building_theme").getAsString().toUpperCase(Locale.ROOT)):OrdinaryMineRuntime.theme(floor);
        loadedDark=MineAtmosphere.loadedDark(layout,floor,data.difficulty());
        sourceDark=MineAtmosphere.isDarkArea(floor,loadedDark);
        var players=address.party(level);
        luck=players.stream().mapToDouble(PlayerStardewDataAPI::getDailyLuck).average().orElse(0);
        mining=players.stream().mapToInt(p->PlayerStardewDataAPI.getSkillLevel(p,SkillType.MINING)).average().orElse(0);
        bottom=players.stream().anyMatch(p->MiningDataManager.getPlayerData(p).getMaxFloorReached()>=120);
        if(data.difficulty()>0 && floor%5!=0) {
            var local=level.players().stream().filter(p->MineFloorAddress.at(p.blockPosition()).equals(address)).toList();
            double daily=local.stream().mapToDouble(PlayerStardewDataAPI::getDailyLuck).average().orElse(0);
            double buffs=local.stream().mapToInt(PlayerStardewDataAPI::getLuckBuffLevel).average().orElse(0);
            radioactiveChance=radioactiveChance(floor,data.difficulty(),daily,buffs);
        } else radioactiveChance=0;
    }
    private boolean clear(int x,int z,boolean stoneOnly) {
        var c=layout.cell(x,z);
        if(c==null || !c.reachable() || !c.solid() || (stoneOnly && !c.candidate())) return false;
        BlockPos p=layout.position(address,x,z);
        return !occupied.contains(p) && level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir();
    }
    private BlockPos pos(int x,int z) { return layout.position(address,x,z); }
    private void stone(int x,int z,Node node) { stone(x,z,node,true); }
    private void stone(int x,int z,Node node,boolean initialPopulation) {
        BlockPos p=pos(x,z); BlockState state=MineStoneMining.stateForSource(node.source(),node.health()).orElseThrow();
        if(!data.quarry()) state=TintedMineStoneBlock.inRoom(state,floor,data.difficulty(),sourceDark);
        // Presentation uses a coordinate hash, not the gameplay RNG stream.
        state=state.setValue(MineStoneBlock.FACING,Direction.from2DDataValue(Math.floorMod(x*31+z*17,4)));
        if(level.setBlock(p,state,2)) { stones.put(p,state); occupied.add(p); objects.add(p); data.addGeneratedStone(p,initialPopulation); }
    }
    public record Node(String source,int health) {}
    static double radioactiveChance(int floor,int difficulty,double dailyLuck,double luckLevel) {
        return difficulty*.001+(double)((float)floor/100000f)+dailyLuck/13.0+luckLevel*.0001500000071246177;
    }

    Node choosePopulatedStone() {
        // Source createLitterObject checks the radioactivity branch before all other stone rolls.
        if(data.difficulty()>0 && floor%5!=0 && random.nextDouble()<radioactiveChance) return new Node("95",25);
        return chooseStone(floor,luck,mining,bottom,random,sourceDark,data.difficulty()>0,festival ? festivalRating() : -1);
    }
    public static boolean dark(int f) { return f < 120 && f%40>=30; }
    public static Node chooseStone(int f,double luck,double mining,boolean bottom,RandomSource r) {
        return chooseStone(f,luck,mining,bottom,r,dark(f),false,-1);
    }
    private static Node chooseStone(int f,double luck,double mining,boolean bottom,RandomSource r,boolean sourceDark,boolean dangerous,int festivalRating) {
        int which,hp=1;
        if(f>120) {
            hp=5;
            which=r.nextBoolean()?(r.nextBoolean()?32:38):(r.nextBoolean()?40:42);
            int depth=f-120;
            double ore=.02+depth*.0005;
            double boost=0;
            if(f>=130) {
                ore+=.01*((Math.min(100,depth)-10)/10.0);
                boost=Math.min(.004,.001*((depth-10)/10.0));
            }
            if(depth>100)boost+=depth/1000000.0;
            if(r.nextDouble()<ore) {
                if(festivalRating>=0 && r.nextDouble()<.13+festivalRating*.005) return eggStone(r);
                if(r.nextDouble()<Math.min(100,depth)*(.0003+boost))return new Node("765",16);
                if(r.nextDouble()<.01+(f-Math.min(150,depth))*.0005)return new Node("764",8);
                if(r.nextDouble()<Math.min(.5,.1+(f-Math.min(200,depth))*.005))return new Node("290",4);
                return new Node("751",2);
            }
        } else if(dangerous && f<40) {
            hp=5;
            which=33+r.nextInt(4);
            boolean rich=r.nextDouble()<.33;
            if(sourceDark) which=32+r.nextInt(7);
            if(f!=1 && f%5!=0 && r.nextDouble()<.029) return new Node("849",6);
            if(rich && !sourceDark) return new Node("846",5);
        } else if(dangerous && f<70) {
            hp=5;
            which=39+r.nextInt(3);
            if(r.nextDouble()<.15) return new Node(r.nextBoolean()?"294":"295",0);
            if(f%5!=0 && r.nextDouble()<.029) return new Node("290",6);
        } else if(dangerous && f>=80) {
            hp=5;
            which=r.nextBoolean()?32:38;
            if(sourceDark) which=32+r.nextInt(7);
            if(f%5!=0 && r.nextDouble()<.029) return new Node("764",7);
        } else if(f<40) {
            which=31+r.nextInt(11);
            if(f%40>=30) which=r.nextBoolean()?34:36;
            else if(which>=33 && which<38) which=r.nextBoolean()?32:38;
            if(f!=1 && f%5!=0 && r.nextDouble()<.029) return new Node("751",3);
        } else if(f<80) {
            which=47+r.nextInt(7); hp=3;
            if(f%5!=0 && r.nextDouble()<.029) return new Node("290",4);
        } else {
            hp=4;
            which=r.nextDouble()<.3 && !sourceDark ? (r.nextBoolean()?38:32)
                    : r.nextDouble()<.3 ? 55+r.nextInt(3) : (r.nextBoolean()?760:762);
            if(f%5!=0 && r.nextDouble()<.029) return new Node("764",8);
        }
        double modifier=luck+mining*.005;
        double gem=f==1 || (f<=120 && f%5==0) ? 0 : .0015;
        if(f>50 && r.nextDouble()<.00025+f/120000.0+.0005*modifier/2) { which=2;hp=10; }
        else if(gem!=0 && r.nextDouble()<gem+gem*modifier+f/24000.0) return new Node(gem(f,bottom,r),5);
        if(r.nextDouble()<.001/2+.001*mining*.008+.001*(luck/2)) which=44;
        if(f>100 && r.nextDouble()<.00005+.00005*mining*.008+.00005*(luck/2)) which=46;
        which+=which%2;
        if(r.nextDouble()<.1 && !(f>=40 && f<80)) {
            String source=r.nextBoolean()?"668":"670"; r.nextBoolean(); return new Node(source,2);
        }
        return new Node(Integer.toString(which),hp);
    }
    private static Node eggStone(RandomSource random) { return new Node("CalicoEggStone_" + random.nextInt(3),8); }

    private int festivalRating() { return festivalTeam == null ? 0 : festivalTeam.runRating(); }

    private int effect(int id) { return festivalTeam == null ? 0 : festivalTeam.statueEffectAmount(id); }

    private static String gem(int f,boolean bottom,RandomSource r) {
        int g=59+r.nextInt(11);g+=g%2;
        if(!bottom) {
            if(f<40 && g!=66 && g!=68) g=r.nextBoolean()?66:68;
            else if(f<80 && (g==64 || g==60)) g=new int[]{66,70,68,62}[r.nextInt(4)];
        }
        return switch(g) { case 66->"8";case 68->"10";case 60->"12";case 70->"6";case 64->"4";case 62->"14";default->"40"; };
    }
    public void populate() {
        if(floor<=0 || (floor<=120 && floor%10==0) || data.isTreasureRoom()) return;
        double stoneChance=(10+random.nextInt(20))/100.0;
        double monsterChance=.002+random.nextInt(200)/10000.0;
        double itemChance=floor==1 || (floor<=120 && floor%5==0) ? 0 : .0025;
        if(floor==1) monsterChance=0;
        boolean clearRoom=data.isMonsterArea();
        if(clearRoom) {
            stoneChance=0;
            monsterChance=.025;
            itemChance=data.encounter()==MineFloorEncounter.PREHISTORIC?.004:.001;
        }
        // The source ignores oil of garlic in dangerous mines and scales the middle region after musk.
        boolean musk=address.party(level).stream().anyMatch(p->p.hasEffect(com.stardew.craft.effect.ModMobEffects.MONSTER_MUSK.get()));
        boolean garlic=address.party(level).stream().anyMatch(p->p.hasEffect(com.stardew.craft.effect.ModMobEffects.AVOID_MONSTERS.get()));
        monsterChance=monsterChance(floor,data.difficulty(),monsterChance,musk,garlic);
        if (festivalTeam != null) {
            int invasions=effect(0)+effect(1)+effect(2)+effect(3);
            monsterChance=(monsterChance+invasions*.01)*(1+effect(7)*.2);
        }
        if(data.quarry()) {
            stoneChance*=2;
            monsterChance=.02;
            itemChance=.0001;
        }
        populateEdges();
        int platforms=0; var progress=OrdinaryMineProgress.get(level); int limit=progress.platformLimit(address);
        for(var c:layout.cells) {
            int x=c.x(),z=c.z();
            if(clear(x,z,true)) {
                if(random.nextDouble()<=stoneChance) {
                    if(data.quarry()) {
                        var p=pos(x,z);
                        var node=QuarryStones.select(new BlockPos(x,0,z),quarrySpots,
                                objects.contains(p.west()) || objects.contains(p.north()) || objects.contains(p.east()) || objects.contains(p.south()),luck,random);
                        if(node!=null) stone(x,z,node);
                    } else if(floor>=40 && floor<80 && random.nextDouble()<.15) {
                        placeDebris(x,z,random.nextInt(3));
                    } else {
                        Node node=choosePopulatedStone();
                        if(node.source().equals("294") || node.source().equals("295"))
                            placeTwig(x,z,node.source().equals("294")?0:1);
                        else stone(x,z,node);
                    }
                } else if(random.nextDouble()<=monsterChance && layout.distanceFromEntry(x,z)>5) {
                    if(data.quarry()) spawn(x,z,chooseMonster(x,z),random.nextDouble()<.00175);
                    else spawnGroup(x,z);
                } else if(random.nextDouble()<=itemChance) forage(x,z);
                else if(random.nextDouble()<=.005 && !clearRoom && (data.quarry() || !sourceDark && (data.difficulty()==0 || dangerousForest())))
                    placeClump(x,z);
            } else if(c.back()==257 && clear(x,z,false) && random.nextDouble()<.4 && (limit<0 || platforms<limit)) {
                if(barrel(x,z)) platforms++;
            } else if((!data.quarry() || !garlic) && random.nextDouble()<=monsterChance && clear(x,z,false) && layout.distanceFromEntry(x,z)>5) {
                String monster=chooseMonster(x,z);spawn(x,z,monster,random.nextDouble()<.01);
            }
        }
        progress.initializePlatforms(address,platforms);
        clearings();
        if(!data.quarry()) areaDebrisClusters();
        if(random.nextDouble()<.95 && !clearRoom && floor>1 && floor%5!=0) {
            int x=random.nextInt(layout.width),z=random.nextInt(layout.depth);
            if(clear(x,z,true)) OrdinaryMineRuntime.placeLadder(level,address,pos(x,z),data);
        }
        // MineShaft L1715: no ore clumps on any multiple-of-5 level, skull caverns included.
        if(clearRoom && data.getEnemyCount()<=1) spawnReinforcement();
        if(floor%5!=0 && floor>2 && (!clearRoom || data.encounter()==MineFloorEncounter.PREHISTORIC)) oreClusters();
        // Source stonesLeft counts the initial stone pass; recursively added ores are tracked
        // for one-time removal but do not inflate the source discovery budget.
        MineFloorDataManager.get(level).setFloorData(address,data);
    }

    static double monsterChance(int floor,int difficulty,double chance,boolean musk,boolean garlic) {
        chance+=.02*difficulty;
        if(difficulty==0 && garlic && floor<=120) return musk?chance:0;
        if(musk) chance*=2;
        return difficulty>0 && floor>=40 && floor<80 ? chance*.6600000262260437 : chance;
    }
    private boolean barrel(int x,int z) {
        if(MineBarrelBlock.placeRandom(level,pos(x,z),level.random,theme)) { occupied.add(pos(x,z));objects.add(pos(x,z));return true; }
        return false;
    }
    private boolean dangerousForest() {
        return data.difficulty()>0 && floor>=40 && floor<70;
    }

    private void placeClump(int x,int z) {
        if(!clear(x+1,z,true) || !clear(x,z+1,true) || !clear(x+1,z+1,true)) return;
        BlockState state;
        if(!data.quarry() && dangerousForest()) {
            // Choose the regular rock candidate before the dangerous replacement, as in populateLevel.
            random.nextBoolean();
            state=(random.nextDouble()<.1?ModBlocks.HOLLOW_LOG.get():ModBlocks.LARGE_STUMP.get()).defaultBlockState();
        } else {
            String id=(!data.quarry() && floor>=40 && floor<80) ? (random.nextBoolean()?"C756":"C758") : (random.nextBoolean()?"C752":"C754");
            state=MineRockClumpMining.stateForSource(id).orElseThrow();
        }
        var block=(MapDecorStaticBlock)state.getBlock();
        BlockPos main=pos(x,z);
        var footprint=block.placementPositions(main,state.getValue(MapDecorStaticBlock.FACING));
        for(var cell:footprint)
            if(!clear(x+cell.getX()-main.getX(),z+cell.getZ()-main.getZ(),true)) return;
        if(!state.canSurvive(level,main) || !level.setBlock(main,state,2)) return;
        if(block.placeExtensions(level,main,state)) occupied.addAll(footprint);
        else MapDecorStaticBlock.runWithDropsSuppressed(()->level.removeBlock(main,false));
    }
    private void populateEdges() {
        boolean prehistoric = data.encounter() == MineFloorEncounter.PREHISTORIC;
        if (data.isMonsterArea() && !prehistoric) return;
        if (floor <= 1 || (floor <= 120 && floor % 5 == 0) || (!random.nextBoolean() && !prehistoric)) return;
        int attempts = random.nextInt(5) + (int)(luck * 20);
        if (prehistoric) attempts += layout.width * layout.depth / 40;
        double northChance = .33;
        if (floor > 131 && com.stardew.craft.festival.desert.DesertFestivalService.isFestivalDay())
            northChance += (1f - 130f / floor) / 2f;
        for (int i = 0; i < attempts; i++) {
            int x,z,dx,dz;
            if (random.nextDouble() < northChance) { x=random.nextInt(layout.width);z=0;dx=0;dz=1; }
            else if (random.nextBoolean()) { x=0;z=random.nextInt(layout.depth);dx=1;dz=0; }
            else { x=layout.width-1;z=random.nextInt(layout.depth);dx=-1;dz=0; }
            while (x>=0 && x<layout.width && z>=0 && z<layout.depth) {
                x += dx;
                z += dz;
                if (!clear(x,z,true)) continue;
                if (prehistoric) {
                    BlockPos cell = pos(x,z);
                    var plant = ModBlocks.PREHISTORIC_PLANT.get().defaultBlockState()
                            .setValue(com.stardew.craft.gingerisland.CaveCosmeticPlantBlock.VARIANT,random.nextInt(3))
                            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,
                                    Direction.from2DDataValue((int)(net.minecraft.util.Mth.getSeed(cell) >>> 16) & 3));
                    if (level.setBlock(cell,plant,2)) occupied.add(cell);
                } else if (!statuePlaced && festival && layout.blocksSight(x,z-1) && placeStatue(x,z)) {
                    statuePlaced=true;
                } else barrel(x,z);
                break;
            }
        }
    }
    private boolean placeStatue(int x,int z) {
        var statue=(MapDecorStaticBlock)ModBlocks.CALICO_STATUE.get();
        var main=pos(x,z);
        var state=statue.defaultBlockState().setValue(MapDecorStaticBlock.FACING,Direction.SOUTH);
        if (!state.canSurvive(level,main) || !level.setBlock(main,state,2)) return false;
        if (!statue.placeExtensions(level,main,state)) {
            MapDecorStaticBlock.runWithDropsSuppressed(()->level.removeBlock(main,false));
            return false;
        }
        occupied.addAll(statue.placementPositions(main,Direction.SOUTH));
        return true;
    }

    private void forage(int x,int z) {
        int source=chooseForage();
        if(source==107 || source==372 || source==797) {
            ItemStack stack=switch(source) {
                case 107 -> ModItems.DINOSAUR_EGG.get().getDefaultInstance();
                case 372 -> ModItems.CLAM.get().getDefaultInstance();
                default -> ModItems.PEARL.get().getDefaultInstance();
            };
            BlockPos cell=pos(x,z);
            Vec3 p=Vec3.atBottomCenterOf(cell);
            var item=new ItemEntity(level,p.x,p.y+.08,p.z,stack);
            item.setDeltaMovement(Vec3.ZERO);
            item.setUnlimitedLifetime();
            if(level.addFreshEntity(item)) occupied.add(cell);
            return;
        }
        Block block=switch(source) {
            case 80 -> ModBlocks.QUARTZ.get();
            case 82 -> ModBlocks.FIRE_QUARTZ.get();
            case 84 -> ModBlocks.FROZEN_TEAR.get();
            case 86 -> ModBlocks.EARTH_CRYSTAL.get();
            case 152 -> ModBlocks.FORAGE_SEAWEED.get();
            case 259 -> ModBlocks.FORAGE_FIDDLEHEAD_FERN.get();
            case 392 -> ModBlocks.FORAGE_NAUTILUS_SHELL.get();
            case 393 -> ModBlocks.FORAGE_CORAL.get();
            case 394 -> ModBlocks.FORAGE_RAINBOW_SHELL.get();
            case 397 -> ModBlocks.FORAGE_SEA_URCHIN.get();
            case 404 -> ModBlocks.FORAGE_COMMON_MUSHROOM.get();
            case 420 -> ModBlocks.FORAGE_RED_MUSHROOM.get();
            case 422 -> ModBlocks.FORAGE_PURPLE_MUSHROOM.get();
            default -> throw new IllegalStateException("Unexpected mine forage " + source);
        };
        var state = block.defaultBlockState();
        if (block instanceof MineralNodeBlock) {
            // Pick a stable visual direction without advancing the mine's population RNG.
            var facing = Direction.from2DDataValue((int)(net.minecraft.util.Mth.getSeed(pos(x,z)) >>> 16) & 3);
            state = state.setValue(MineralNodeBlock.FACING, facing);
        }
        placeObject(x,z,state);
    }
    int chooseForage() {
        if(data.encounter()==MineFloorEncounter.PREHISTORIC) return random.nextDouble()<.06?107:259;
        if(random.nextDouble()<.05 && floor>80) return 422;
        if(random.nextDouble()<.1 && floor>20 && !(floor>=40 && floor<80)) return 420;
        boolean dangerous=data.difficulty()>0;
        if(random.nextDouble()>=.25 && !dangerous) return 80;
        if(floor<40) {
            if(!dangerous || sourceDark) return 86;
            int selected=switch(random.nextInt(6)) {
                case 0 -> 152;
                case 1 -> 393;
                case 2 -> 397;
                case 3 -> 372;
                case 4 -> 392;
                default -> 80;
            };
            if(random.nextDouble()<.005) return 797;
            return random.nextDouble()<.08?394:selected;
        }
        if(floor<80) {
            if(!dangerousForest()) return 84;
            int selected=switch(random.nextInt(4)) {
                case 0 -> 259;
                case 1 -> 404;
                case 2 -> 420;
                default -> 80;
            };
            return random.nextDouble()<.08?422:selected;
        }
        if(floor>120 && random.nextDouble()<.3) return 86;
        return floor>120 && random.nextDouble()<.3?84:82;
    }
    private void placeObject(int x,int z,BlockState state) {
        BlockPos cell=pos(x,z);
        if(level.setBlock(cell,state,2)) {
            occupied.add(cell);
            objects.add(cell);
        }
    }
    private void placeTwig(int x,int z,int variant) {
        var state=ModBlocks.FARM_TWIG.get().defaultBlockState().setValue(FarmTwigBlock.VARIANT,variant)
                .setValue(FarmTwigBlock.FOREST,dangerousForest())
                .setValue(FarmTwigBlock.FACING,Direction.from2DDataValue(Math.floorMod(x*31+z*17,4)));
        if(state.canSurvive(level,pos(x,z))) placeObject(x,z,state);
    }
    private void placeDebris(int x,int z,int variant) {
        // The woodland floor replaces ice fragments 319..321 with weeds 313..315.
        var debris=dangerousForest()
                ? ModBlocks.MINE_EARTH_WEEDS.get().defaultBlockState().setValue(MineGroundWeedsBlock.VARIANT,variant)
                : ModBlocks.MINE_ICE_DEBRIS.get().defaultBlockState().setValue(MineIceDebrisBlock.VARIANT,variant);
        placeObject(x,z,debris);
    }
    private void areaDebrisClusters() {
        // MineShaft.tryToAddAreaUniques: earth 11..29, frost (10%), non-dark lava.
        boolean earth=floor>10 && floor<30, frost=floor>=40 && floor<80, lava=floor>=80 && floor<=120;
        if(!earth && !lava && (!frost || random.nextDouble()>=.1)) return;
        if(sourceDark || data.isMonsterArea()) return;
        if(data.difficulty()>0 && lava) return;
        Block block=(earth || dangerousForest())?ModBlocks.MINE_EARTH_WEEDS.get():lava?ModBlocks.MINE_LAVA_WEEDS.get():ModBlocks.MINE_ICE_DEBRIS.get();
        var debris=block.defaultBlockState();
        if(earth && data.difficulty()>0) debris=debris.setValue(MineGroundWeedsBlock.COAST,true);
        if(dangerousForest()) debris=debris.setValue(MineGroundWeedsBlock.FOREST,true);
        int tries=7+random.nextInt(17);
        for(int i=0;i<tries;i++) {
            int x=random.nextInt(layout.width),z=random.nextInt(layout.depth);
            areaDebrisCluster(x,z,1.0,(10+random.nextInt(30))/100.0,debris);
        }
    }
    private void areaDebrisCluster(int x,int z,double growth,double decay,BlockState debris) {
        // Utility.recursiveObjectPlacement excludes missing Type and Dirt, not rock floors.
        if(!clear(x,z,false) || layout.cell(x,z).type().isEmpty() || layout.cell(x,z).type().equals("Dirt")) return;
        // The source doubles failChance (.29): 42% of valid visits place a debris object.
        if(random.nextDouble()>=.58) {
            var variant=debris.getBlock() instanceof MineIceDebrisBlock?MineIceDebrisBlock.VARIANT:MineGroundWeedsBlock.VARIANT;
            if(level.setBlock(pos(x,z),debris.setValue(variant,random.nextInt(3)),2)) {
                occupied.add(pos(x,z));objects.add(pos(x,z));
            }
        }
        growth-=decay;
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}})
            if(random.nextDouble()<growth) areaDebrisCluster(x+d[0],z+d[1],growth,decay,debris);
    }
    private int bugFacing;
    String chooseMonster(int x,int z) {
        selectedDustConstructor=-1;
        if(data.quarry()) {
            if(floor%2==0) return "sludge";
            return x<70 ? "haunted_skull" : random.nextBoolean() ? "skeleton" : "skeleton_mage";
        }
        double distance=layout.distanceFromEntry(x,z);
        boolean dangerous=data.difficulty()>0;
        var tile=layout.cell(x,z);
        if(data.encounter()==MineFloorEncounter.PREHISTORIC) {
            if(random.nextDouble()<.1) return "iridium_bat";
            return random.nextDouble()<.1?"fly":"pepper_rex";
        }
        if(data.encounter()==MineFloorEncounter.SLIMES) {
            if(!dangerous) {
                if(random.nextDouble()<.2) return "big_slime";
                return floor<40?"green_slime":floor<80?"frost_jelly":"sludge";
            }
            if(floor<20) return "green_slime";
            if(floor<30) return "blue_squid";
            if(floor<40) return "rock_golem";
            if(floor<50) return random.nextDouble()<.15 && distance>=10?"fly":"grub";
            if(floor<70) return "leaper";
        }
        if(floor>120) {
            if(loadedDark)return random.nextDouble()<.18 && distance>8?"carbon_ghost":"mummy";
            if(floor%20==0 && distance>10)return floor>=171 || !dangerous?"iridium_bat":"lava_bat";
            if(floor%16==0 && !data.isMonsterArea()){bugFacing=random.nextInt(4);return "bug";}
            if(random.nextDouble()<.33 && distance>10)return OrdinaryMineEncounters.skullSerpent(data.difficulty());
            if(random.nextDouble()<.33 && distance>10 && floor>=171)return "iridium_bat";
            if(floor>=126 && distance>10 && random.nextDouble()<.04 && !data.isMonsterArea())return "pepper_rex";
            if(random.nextDouble()<.33 && !data.isMonsterArea()){bugFacing=random.nextInt(4);return "bug";}
            if(random.nextDouble()<.25)return "sludge";
            if(floor>=146 && random.nextDouble()<.25)return "iridium_crab";
            if(dangerous && random.nextDouble()<.2 && distance>8 && tile.back()>=0 && !tile.front())return "squid_kid";
            return "big_slime";
        }
        if(floor<40) {
            if(random.nextDouble()<.25 && !data.isMonsterArea()) {bugFacing=random.nextInt(4);return "bug";}
            if(floor<15) {
                if(tile.diggable()) return "duggy";
                return random.nextDouble()<.15?"rock_crab":"green_slime";
            }
            if(floor<=30) {
                if(tile.diggable()) return "duggy";
                if(random.nextDouble()<.15) return "rock_crab";
                if(random.nextDouble()<.05 && distance>10 && !dangerous) return "fly";
                if(random.nextDouble()<.45) return "green_slime";
                if(!dangerous) return "grub";
                if(distance>9) return "blue_squid";
                return random.nextDouble()<.01?"rock_golem":"green_slime";
            }
            if(random.nextDouble()<.1 && distance>10) return "bat";
            return dangerous && random.nextDouble()<.1?"carbon_ghost":"rock_golem";
        }
        if(floor<80) {
            if(floor>=70 && (random.nextDouble()<.75 || dangerous)) {
                if(random.nextDouble()<.75 || !dangerous) return dangerous && random.nextBoolean()?"skeleton_mage":"skeleton";
                return "haunted_skull";
            }
            if(random.nextDouble()<.3) {selectedDustConstructor=random.nextDouble()<.8?1:0;return "dust_sprite";}
            if(random.nextDouble()<.3 && distance>10) return "frost_bat";
            if(!ghostAdded && floor>50 && random.nextDouble()<.3 && distance>10) {ghostAdded=true;return dangerous?"putrid_ghost":"ghost";}
            if(dangerous) {
                if(random.nextDouble()<.01) return "stick_bug";
                if(floor>=50) return "leaper";
                if(random.nextDouble()<.7) return "grub";
            }
            return "frost_jelly";
        }
        if(sourceDark && random.nextDouble()<.25) return "lava_bat";
        if(random.nextDouble()<(dangerous?.05:.15)) return "sludge";
        if(random.nextDouble()<.15) return "metal_head";
        if(random.nextDouble()<.25) return "shadow_brute";
        if(dangerous && random.nextDouble()<.25) return "shadow_sniper";
        if(random.nextDouble()<.25) return "shadow_shaman";
        if(random.nextDouble()<.25) return "lava_crab";
        if(random.nextDouble()<.2 && distance>8 && floor>=90 && (!dangerous || tile.back()>=0 && !tile.front())) return "squid_kid";
        return "sludge";
    }
    private static final int[] INVASIONS={3,0,1,2};

    private void spawnGroup(int x,int z) {
        String monster=null;
        int invasionDifficulty=0;
        if (festivalTeam != null) {
            for (int id : INVASIONS) {
                if (effect(id)==0 || random.nextDouble()>=.15) continue;
                monster=switch(id) {
                    case 3 -> floor>=171 ? "iridium_bat" : "lava_bat";
                    case 0 -> "carbon_ghost";
                    case 1 -> "serpent";
                    default -> random.nextDouble()<.33 ? "haunted_skull" : random.nextBoolean()?"skeleton_mage":"skeleton";
                };
                invasionDifficulty=id==2?1:0;
            }
        }
        if(monster==null) monster=chooseMonster(x,z);
        int dustConstructor=selectedDustConstructor;selectedDustConstructor=-1;
        if(!MineMonsterSpawnHandler.isImplemented(monster)) return;
        double chance=switch(monster) {
            case "grub" -> .4;
            case "dust_sprite" -> .6;
            case "leaper" -> (data.difficulty()+1)*.3f;
            default -> 0;
        };
        if(chance>0) for(int[] d:new int[][]{{-1,0},{1,0},{0,-1},{0,1}}) if(random.nextDouble()<chance && clear(x+d[0],z+d[1],true)) spawn(x+d[0],z+d[1],monster);
        selectedDustConstructor = dustConstructor;
        int layers = 0;
        if ((monster.equals("green_slime") || monster.equals("frost_jelly") || monster.equals("sludge"))
                && data.difficulty() > 0 && random.nextDouble() < Math.min(data.difficulty() * .1f, .5f)) {
            layers = random.nextDouble() < .01f ? 4 : 2;
        }
        boolean special = random.nextDouble() < .00175;
        var mob = spawn(x, z, monster, special, invasionDifficulty);
        if (mob instanceof com.stardew.craft.entity.monster.GreenSlimeEntity slime) {
            slime.setExtraLayers(layers);
            if (!prismaticAdded && MineMonsterSpawnHandler.rollPrismaticSlime(level, floor, slime)) {
                slime.makePrismatic();
                // MineShaft rolls this independent special item after the prism conversion.
                if (special) slime.addTag(OrdinaryMineSpecialLoot.TAG);
                prismaticAdded = true;
            }
        }
    }
    private void spawn(int x,int z,String monster) { spawn(x,z,monster,false); }
    private void spawn(int x,int z,String monster,boolean special) {
        spawn(x,z,monster,special,0);
    }
    private net.minecraft.world.entity.Mob spawn(int x,int z,String monster,boolean special,int invasionDifficulty) {
        if(data.quarry() && (monster.equals("skeleton") || monster.equals("skeleton_mage"))) invasionDifficulty=random.nextInt(1,3);
        boolean assassin=monster.equals("bug") && effect(4)>0;
        boolean mummy=monster.equals("mummy") && effect(9)>0;
        var context=com.stardew.craft.monster.MonsterSpawnContext.mine(level,address,data);
        if (mummy || invasionDifficulty>0) context=new com.stardew.craft.monster.MonsterSpawnContext(
                context.source(),floor,context.bottomReached(),context.generation(),address.wing(),mummy?2:invasionDifficulty);
        var mob=MineMonsterSpawnHandler.spawnConfiguredMonster(level,assassin?"assassin_bug":monster,Vec3.atBottomCenterOf(pos(x,z)),monster.equals("bug")?bugFacing*90-180:0,context,m->{
            if(data.quarry() && m instanceof com.stardew.craft.entity.monster.GreenSlimeEntity slime) {
                var tile=new BlockPos(x,0,z);
                slime.quarryMineral(Arrays.stream(quarrySpots).anyMatch(spot->spot.distSqr(tile)<16));
            }
            if(mummy && m instanceof com.stardew.craft.entity.monster.MineMummyEntity entity)entity.enableFestivalSpeed();if(m instanceof com.stardew.craft.entity.monster.MineDustSpiritEntity dust && selectedDustConstructor>=0)dust.sourceChargingConstructor(selectedDustConstructor==1);m.setPersistenceRequired();m.addTag(OrdinaryMineRuntime.MOB_TAG);if(special)m.addTag(OrdinaryMineSpecialLoot.TAG);},m->{
            if(data.encounter()==MineFloorEncounter.PREHISTORIC && m instanceof com.stardew.craft.entity.monster.MineFlyEntity fly)
                fly.useHardConstructor();
        });
        if (mob != null) {
            occupied.add(pos(x,z));
            data.addGeneratedMonster(mob.getUUID());
        }
        return mob;
    }
    private void spawnReinforcement() {
        var entry=layout.metadata.getAsJsonArray("entry_tile");
        int x=entry.get(0).getAsInt()+4,z=entry.get(1).getAsInt()+4;
        layout.cells.stream().filter(c->layout.distanceFromEntry(c.x(),c.z())>2 && clear(c.x(),c.z(),false))
                .min(Comparator.comparingDouble(c->Math.hypot(c.x()-x,c.z()-z)))
                .ifPresent(c->spawn(c.x(),c.z(),"bat"));
    }
    private void clearings() {
        int tries=data.getStonesLeft()/35;
        for(int i=0;i<tries && !stones.isEmpty();i++) {
            BlockPos center=new ArrayList<>(objects).get(random.nextInt(objects.size()));
            if(!stones.containsKey(center))continue;
            int radius=3+random.nextInt(5);boolean monsters=random.nextDouble()<.1;
            for(int x=center.getX()-radius/2;x<center.getX()+radius/2;x++) for(int z=center.getZ()-radius/2;z<center.getZ()+radius/2;z++) {
                BlockPos p=new BlockPos(x,center.getY(),z); if(stones.remove(p)==null) continue;
                level.removeBlock(p,false);occupied.remove(p);objects.remove(p);data.removeGeneratedStone(p);
                int tx=x-layout.origin(address).getX()-layout.tileX,tz=z-layout.origin(address).getZ()-layout.tileZ;
                if(layout.distanceFromEntry(tx,tz)>5 && monsters && random.nextDouble()<.12) spawn(tx,tz,chooseMonster(tx,tz));
            }
        }
    }
    private void oreClusters() {
        if(random.nextDouble()>=.55+luck) return;
        int x=random.nextInt(layout.width),z=random.nextInt(layout.depth);
        for(int tries=0;tries<1 || random.nextDouble()<.25+luck;tries++) {
            if(clear(x,z,false) && !layout.cell(x,z).diggable()) {
                cluster(x,z,chooseClusterOre(),.95);
            }
            x=random.nextInt(layout.width);z=random.nextInt(layout.depth);
        }
    }
    Node chooseClusterOre() {
        if(data.quarry()) return random.nextDouble()<.25 ? new Node("668",2) : new Node("751",3);
        Node ore=new Node("751",3);
        if(floor<40) {
            if(data.difficulty()>0) ore=new Node("849",6);
        } else if(floor<80) {
            if(data.difficulty()>0) ore=new Node("290",6);
            else if(random.nextDouble()<.8) ore=new Node("290",4);
        } else if(floor<=120) {
            if(random.nextDouble()<.8) ore=new Node("764",8);
        } else {
            if(festival && random.nextDouble()<.25+festivalRating()*.05) ore=eggStone(random);
            else ore=random.nextDouble()<.02?new Node("765",16):new Node("764",8);
        }
        if(random.nextDouble()<.25 && !(floor>=40 && floor<80) && data.difficulty()==0) {
            random.nextBoolean();
            return new Node("668",2);
        }
        return ore;
    }
    private void cluster(int x,int z,Node ore,double growth) {
        if(!clear(x,z,false) || layout.cell(x,z).type().isEmpty() || layout.cell(x,z).diggable()) return;
        if(random.nextDouble()>=.1) {
            Node placed=ore.source().equals("668")?new Node(random.nextInt(2)==0?"668":"670",ore.health()):ore;
            if(MineStoneMining.isCalicoStone(ore.source())) placed=eggStone(random);
            else if(!ore.source().equals("668"))random.nextInt(1);
            stone(x,z,placed,false);
        }
        growth-=.3;
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) if(random.nextDouble()<growth) cluster(x+d[0],z+d[1],ore,growth);
    }
}
