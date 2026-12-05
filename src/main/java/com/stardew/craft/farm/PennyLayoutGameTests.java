package com.stardew.craft.farm;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.blockentity.WoodenChestBlockEntity;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.WinterDiningTableBlock;
import com.stardew.craft.block.decor.DaylightWindowBlock;
import com.stardew.craft.block.utility.DyeableChairBlock;
import com.stardew.craft.block.utility.SofaBlock;
import com.stardew.craft.block.utility.OutdoorTableBlock;
import net.minecraft.world.phys.BlockHitResult;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.npc.runtime.PennyBedroom;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.block.decor.FurnitureCatalogueBlock;
import com.stardew.craft.block.tv.TVBlock;
import com.stardew.craft.shop.ShopRegistry;
import com.stardew.craft.network.payload.ShopPurchasePayload;
import com.stardew.craft.network.payload.ShopPickupPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import com.mojang.authlib.GameProfile;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class PennyLayoutGameTests {
    @GameTest(templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=1600)
    public static void olderPirateRoomKeepsItsTable(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var farms = FarmInstanceRegistry.get(level.getServer());
        var owner = UUID.randomUUID();
        var farm = farms.createFarm(owner, "Old pirate bedroom", "Juniper", FarmType.STANDARD);
        try {
            var resident = UUID.randomUUID();
            var cabin = FarmhouseExteriorGameTests.furnishedLegacyCabin(h, level, farm, resident);
            var home = SpouseResidence.ofResident(level, farm, resident);
            h.assertTrue(FarmhouseFloorPlan.upgradeCabin(level, farm, cabin, home.cabin(), 2, true), "Upgrade old room");
            BuildingWorldData.get(level.getServer()).finishCabinUpgrade(cabin, 2);
            home = SpouseResidence.ofResident(level, farm, resident);
            var table = PennyBedroomLayout.formerLargeWalnutTable(home);
            table.install(level);
            var gifts = java.util.EnumSet.of(PennyBedroomPacking.Delivery.WALNUT_BENCH, PennyBedroomPacking.Delivery.DECORATIVE_LANTERN);
            h.assertTrue(PennyBedroomPacking.pack(level, home, PennyBedroomPacking.Theme.PIRATE, gifts), "Deliver to old table");
            var display = (TableDisplayBlockEntity)level.getBlockEntity(table.displayPosition());
            h.assertTrue(display.getDisplayItem().is(ModBlocks.DECORATIVE_LANTERN.get().asItem())
                    && packed(level,home).getOrDefault(ModBlocks.WALNUT_BENCH.get(),0)==1, "Old table receives its lantern and bench is boxed");
            display.setDisplayItem(new ItemStack(Items.APPLE));
            h.assertTrue(PennyBedroomPacking.pack(level, home, PennyBedroomPacking.Theme.PIRATE,
                    java.util.EnumSet.of(PennyBedroomPacking.Delivery.DECORATIVE_LANTERN)), "Deliver with occupied old table");
            h.assertTrue(display.getDisplayItem().is(Items.APPLE) && table.cells().stream().allMatch(c -> level.getBlockState(c).is(ModBlocks.WALNUT_TABLE.get()))
                    && packed(level,home).getOrDefault(ModBlocks.DECORATIVE_LANTERN.get(),0)==1, "Apple stays, lantern is boxed, original table remains");
            StardewCraft.LOGGER.info("[OLD-PIRATE] Passed former table stays in place, free and occupied display, one full blocked bench boxed");
            h.succeed();
        } finally { farms.deleteFarm(owner); }
    }

    @GameTest(batch = "starter_plants_follow_farm_type", templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=1200)
    public static void starterPlantsFollowFarmType(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var registry = FarmInstanceRegistry.get(level.getServer());
        var owner = UUID.randomUUID();
        var farm = registry.createFarm(owner,"Wilderness","Juniper",FarmType.WILDERNESS);
        try {
            var home = SpouseResidence.main(farm);
            h.assertTrue(FarmhouseInterior.prepareLayout(level,farm,0),"Build starter house");
            var plant = (com.stardew.craft.block.decor.DesertPrizeFurniture)ModBlocks.BLUE_GLAZE_CACTUS.get();
            var root = home.position(16,1,2);
            var lamp = home.position(7,1,6);
            h.assertTrue(level.getBlockState(lamp).is(ModBlocks.ORNATE_LAMP.get()) && level.getBlockState(lamp.above()).is(ModBlocks.ORNATE_LAMP.get()),
                    "Wilderness gets the two-part ornate lamp at the southwest side");
            level.destroyBlock(lamp,false);
            h.assertTrue(level.getBlockState(root).is(plant) && root.equals(plant.findMainPos(level,root.above(),level.getBlockState(root.above()))),
                    "Original wilderness starter furniture occupies two cells");
            var player = FakePlayerFactory.get(level,new GameProfile(owner,"CactusOwner"));
            player.setPos(root.getCenter().add(-1.5, 0, 1.2));
            player.gameMode.destroyBlock(root.above());
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(root).inflate(2), e -> e.getItem().is(plant.asItem()));
            h.assertTrue(level.isEmptyBlock(root) && level.isEmptyBlock(root.above())
                    && drops.stream().mapToInt(e -> e.getItem().getCount()).sum()==1,"Mine upper stem and receive one pot");
            drops.forEach(net.minecraft.world.entity.Entity::discard);
            var moved = home.position(16,1,4);
            for (var facing : java.util.List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST)) {
                player.setYRot(facing.getOpposite().toYRot());
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(plant));
                var hit = new net.minecraft.world.phys.BlockHitResult(moved.below().getCenter().add(0,.5,0),
                        net.minecraft.core.Direction.UP,moved.below(),false);
                var use = new net.minecraft.world.item.context.UseOnContext(player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);
                h.assertTrue(player.getMainHandItem().useOn(use).consumesAction() && level.getBlockState(moved).getValue(MapDecorStaticBlock.FACING)==facing
                        && level.getBlockState(moved.above()).is(plant),"Place the owned pot facing "+facing);
                if (facing != Direction.EAST) level.destroyBlock(moved, false);
            }
            h.assertTrue(FarmhouseInterior.prepareLayout(level,farm,0) && FarmhouseInterior.prepareLayout(level,farm,1)
                    && level.isEmptyBlock(root) && level.isEmptyBlock(lamp) && level.isEmptyBlock(lamp.above()) && level.getBlockState(moved).is(plant) && level.getBlockState(moved.above()).is(plant),
                    "Entering again and upgrading leave the plant where the owner moved it");
            var cornersOwner = UUID.randomUUID();
            var standardOwner = UUID.randomUUID();
            var hillOwner = UUID.randomUUID();
            var hill = registry.createFarm(hillOwner,"Hilltop","Laurel",FarmType.HILLTOP);
            var corners = registry.createFarm(cornersOwner, "Four Corners", "Juniper", FarmType.FOUR_CORNERS);
            var standard = registry.createFarm(standardOwner, "Standard", "Juniper", FarmType.STANDARD);
            try {
                h.assertTrue(FarmhouseInterior.prepareLayout(level,hill,0),"Prepare hill-top farmhouse");
                var candle = SpouseResidence.main(hill).position(11,1,7);
                h.assertTrue(level.getBlockState(candle).is(ModBlocks.CANDLE_LAMP.get()) && level.getBlockState(candle.above()).is(ModBlocks.CANDLE_LAMP.get()),
                        "Hill-top starter candle by the southern wall");
                level.destroyBlock(candle,false);
                h.assertTrue(FarmhouseInterior.prepareLayout(level,hill,0) && FarmhouseInterior.prepareLayout(level,hill,1)
                        && level.isEmptyBlock(candle) && level.isEmptyBlock(candle.above()),"Starter candle stays collected after entering and upgrading");
                h.assertTrue(FarmhouseInterior.prepareLayout(level, corners, 0), "Build four corners starter");
                var tree = SpouseResidence.main(corners).position(7,1,5);
                var plantBlock = (MapDecorStaticBlock)ModBlocks.OCHRE_POTTED_TREE.get();
                h.assertTrue(level.getBlockState(tree).is(plantBlock) && level.getBlockState(tree.above()).is(plantBlock)
                        && tree.equals(plantBlock.findMainPos(level,tree.above(),level.getBlockState(tree.above()))),"Four Corners golden planter near the southwest corner");
                var gardener = FakePlayerFactory.get(level,new GameProfile(cornersOwner,"TreeOwner"));
                gardener.setPos(tree.getCenter().add(1.5,0,1.2));
                gardener.gameMode.destroyBlock(tree.above());
                var trees = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(tree).inflate(2),e -> e.getItem().is(plantBlock.asItem()));
                h.assertTrue(level.isEmptyBlock(tree) && level.isEmptyBlock(tree.above())
                        && trees.stream().mapToInt(e -> e.getItem().getCount()).sum()==1,"Breaking the leaves returns exactly one whole potted tree");
                var redPot = SpouseResidence.main(corners).position(16, 1, 2);
                h.assertTrue(level.getBlockState(redPot).is(ModBlocks.RED_BOWL_HOUSE_PLANT.get())
                        && level.isEmptyBlock(redPot.above()), "Four Corners receives the single-cell red pot");
                level.destroyBlock(redPot, false);
                h.assertTrue(FarmhouseInterior.prepareLayout(level, corners, 0) && level.isEmptyBlock(redPot),
                        "An emptied Four Corners site remains empty on the second visit");
                h.assertTrue(FarmhouseInterior.prepareLayout(level,corners,1) && level.isEmptyBlock(tree) && level.isEmptyBlock(tree.above()),
                        "Collected golden planter does not regenerate on upgrade");
                var upgraded = SpouseResidence.main(corners);
                var gift = HouseholdFurniture.redecorate(level,upgraded,
                        com.stardew.craft.util.StardewDeterministicRandom.fromSystemSeed(1054));
                h.assertTrue(gift.line()==4486 && gift.localSpot()!=null,"Spouse selected a piece of furniture and found space");
                var planted = upgraded.position(gift.localSpot()).relative(upgraded.interiorFacing(Direction.EAST));
                h.assertTrue(level.getBlockState(planted).is(plantBlock) && level.getBlockState(planted.above()).is(plantBlock)
                        && !planted.equals(tree),"Spouse plants a complete new tree next to their standing spot");
                StardewCraft.LOGGER.info("[GOLDEN-PLANT] Spouse decoration 1377 installed at {}, starter position stays empty at {}",planted,tree);
                level.destroyBlock(planted,false);
                var leaves = HouseholdFurniture.redecorate(level,upgraded,
                        com.stardew.craft.util.StardewDeterministicRandom.fromSystemSeed(2632));
                h.assertTrue(leaves.line()==4486 && leaves.localSpot()!=null,"Morning furnishing has a free standing spot");
                var archingRoot = upgraded.position(leaves.localSpot()).relative(upgraded.interiorFacing(Direction.EAST));
                var archingPlant = ModBlocks.ARCHING_LEAF_PLANTER.get();
                h.assertTrue(level.getBlockState(archingRoot).is(archingPlant) && level.getBlockState(archingRoot.above()).is(archingPlant),
                        "Spouse places both halves of source 1383 in the upgraded farmhouse");
                gardener.setPos(archingRoot.getCenter().add(1.5,0,1.2));
                gardener.gameMode.destroyBlock(archingRoot.above());
                var droppedPlants = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(archingRoot).inflate(2), e -> e.getItem().is(archingPlant.asItem()));
                h.assertTrue(level.isEmptyBlock(archingRoot) && level.isEmptyBlock(archingRoot.above())
                        && droppedPlants.stream().mapToInt(e -> e.getItem().getCount()).sum()==1,"Breaking the arching leaves yields one pot");
                StardewCraft.LOGGER.info("[ARCHING-PLANT] Morning decoration 1383 placed at {}, crown mined for one pot",archingRoot);
                h.assertTrue(FarmhouseInterior.prepareLayout(level, standard, 0)
                        && level.isEmptyBlock(SpouseResidence.main(standard).position(16, 1, 2)),
                        "Standard farm receives neither variant at that spot");
            } finally {
                registry.deleteFarm(hillOwner);
                registry.deleteFarm(cornersOwner);
                registry.deleteFarm(standardOwner);
            }
            StardewCraft.LOGGER.info("[FARM-STARTER-PLANTS] Passed Four Corners golden planter crown mined for one pot and absent after upgrade, Hill-top starter candle collection and upgrade, Wilderness four facings, survival drop and move through upgrade, Four Corners pot and cleared spot on revisit, standard control");
            h.succeed();
        } finally {
            registry.deleteFarm(owner);
        }
    }

    @GameTest(templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=4000)
    public static void pennyDeliversSixBedroomLayouts(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var registry=FarmInstanceRegistry.get(level.getServer());
        var hosts=new java.util.ArrayList<UUID>();
        try {
            int index=0;
            for (var theme:PennyBedroomPacking.Theme.values()) {
                var host=UUID.randomUUID();
                hosts.add(host);
                var farm=registry.createFarm(host,"Bedroom","Juniper",FarmType.STANDARD);
                for(int tier=1;tier<=2;tier++) {
                    var id=UUID.randomUUID();
                    var cabinId=FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,id,farm.getSpawnPoint().east(48+16*index++));
                    var home=SpouseResidence.ofResident(level,farm,id);
                    if(tier==2) {
                        h.assertTrue(FarmhouseFloorPlan.upgradeCabin(level,farm,cabinId,home.cabin(),2,true),"Upgrade nursery");
                        BuildingWorldData.get(level.getServer()).finishCabinUpgrade(cabinId,2);
                        home=SpouseResidence.ofResident(level,farm,id);
                    }
                    var player=FakePlayerFactory.get(level,new GameProfile(id,"Layout"+index));
                    player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(9,1,8)));
                    var data=PlayerDataManager.getPlayerData(player);
                    data.addMailFlag("pennyQuilt"+theme.ordinal());
                    // A home which already received the previous wall/floor update: its later edits must survive.
                    data.addMailFlag("stardewcraft_penny_bedroom_packed");
                    data.addMailFlag("stardewcraft_penny_bedroom_surfaces");
                    var existingRug = com.stardew.craft.port.PortJava.getFirst(PennyBedroomLayout.rugs(theme,tier==2)).create(level,home);
                    boolean packOriginalRug = tier==1 && theme==PennyBedroomPacking.Theme.STRAWBERRY;
                    if (packOriginalRug) {
                        data.removeMailFlag("stardewcraft_penny_bedroom_packed");
                        h.assertTrue(level.addFreshEntity(existingRug),"Place original rug before renovation");
                    }
                    var layout=PennyBedroomLayout.pieces(home,theme,tier==2);
                    var first=com.stardew.craft.port.PortJava.getFirst(layout);
                    var blocked=com.stardew.craft.port.PortJava.getLast(layout);
                    boolean placeGlass = layout.size() > 1 && !(theme == PennyBedroomPacking.Theme.PIRATE && tier == 1);
                    if(placeGlass)level.setBlockAndUpdate(blocked.root(),Blocks.GLASS.defaultBlockState());
                    PennyBedroom.onHomeVisit(player,farm);
                    h.assertTrue(data.hasMailFlag("stardewcraft_penny_bedroom_theme_furniture_1"),"Delivered "+theme+" "+tier);
                    Map<Block,Integer> expected=new HashMap<>(), packed=packed(level,home);
                    expected.put(com.stardew.craft.block.ModBlocks.BED_2.get(),1);
                    if (packOriginalRug) {
                        h.assertTrue(existingRug.isRemoved(),"Original rug removed after return chest installed");
                        expected.merge(existingRug.getCarpetState().getBlock(),1,Integer::sum);
                    }
                    int installed=0;
                    for(var piece:layout) {
                        if(level.getBlockState(piece.root()).equals(piece.state())) {
                            h.assertTrue(piece.cells().stream().allMatch(pos -> level.getBlockState(pos).is(piece.state().getBlock())),
                                    "Every furniture part is present "+piece.root());
                            installed++;
                        } else {
                            expected.merge(piece.state().getBlock(),1,Integer::sum);
                            boolean chimneyHitsCeiling = piece.state().is(com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_stove_fireplace"))
                                    && piece.cells().stream().anyMatch(pos -> level.getBlockState(pos).is(com.stardew.craft.block.ModBlocks.FLOORING_BLOCK.get()));
                            h.assertTrue((piece == blocked && placeGlass) || chimneyHitsCeiling, "Unexpected obstruction for "+piece.state()+" in "+theme+" "+tier);
                        }
                    }
                    var additions = PennyBedroomLayout.roomFurnishings(home,theme,tier==2);
                    for (var piece : additions) {
                        h.assertTrue(piece.cells().stream().allMatch(pos -> level.getBlockState(pos).is(piece.state().getBlock())),
                                "New room furnishing "+theme+" tier "+tier+" "+piece.root()+" expected "+piece.state()+" found "+
                                        piece.cells().stream().map(pos -> level.getBlockState(pos).toString()).toList());
                        if (piece.state().getBlock() instanceof SofaBlock) {
                            h.assertTrue(piece.cells().size()==2 && piece.cells().stream().allMatch(cell -> {
                                var seat = level.getBlockState(cell);
                                return seat.getValue(SofaBlock.COLOR).equals(piece.state().getValue(SofaBlock.COLOR)) &&
                                        seat.getValue(SofaBlock.FACING)==piece.state().getValue(SofaBlock.FACING) &&
                                        seat.getValue(SofaBlock.LEFT_CONNECTED)!=seat.getValue(SofaBlock.RIGHT_CONNECTED);
                            }),"Two connected, separately usable seats with original facing and color");
                        } else h.assertTrue(level.getBlockState(piece.root()).equals(piece.state()),"Furnishing keeps its facing and upholstery");
                    }
                    h.assertTrue(data.hasMailFlag("pennyRefurbished"),"Original renovation receipt");
                    var chairs = PennyBedroomLayout.walnutChairs(home,theme,tier==2);
                    h.assertTrue(chairs.size() == (theme == PennyBedroomPacking.Theme.PIRATE ? tier : 0), "Source walnut chair count");
                    for (var chair : chairs) {
                        h.assertTrue(level.getBlockState(chair.root()).equals(chair.state()) && chair.cells().size()==2
                                && level.getBlockState(chair.root().above()).is(ModBlocks.WALNUT_CHAIR.get()),
                                "Walnut chair and back installed in "+theme+" tier "+tier+" at "+chair.root()+" found "+level.getBlockState(chair.root()));
                    }
                    var flags = PennyBedroomLayout.ceilingFlags(home,theme);
                    h.assertTrue(flags.size()==(theme==PennyBedroomPacking.Theme.STRAWBERRY ? 3 : 0),"Original number of ceiling flag sections");
                    for (var flag : flags)
                        h.assertTrue(level.getBlockState(flag.root()).equals(flag.state()),"Missing flag "+tier+" "+flag.root()+" found "+level.getBlockState(flag.root()));
                    var windows = PennyBedroomLayout.windows(home,theme,tier==2);
                    int expectedWindows = theme==PennyBedroomPacking.Theme.PIRATE || theme==PennyBedroomPacking.Theme.FOREST && tier==1 ? 1 : 0;
                    h.assertTrue(windows.size()==expectedWindows,"Original window count for "+theme+" tier "+tier);
                    for (var window : windows) {
                        h.assertTrue(window.cells().stream().allMatch(pos -> level.getBlockState(pos).is(window.state().getBlock())),
                                "Missing window "+theme+" "+tier+" "+window.root()+" "+window.cells().stream().map(level::getBlockState).toList());
                    }
                    var decor = PennyBedroomLayout.finishingPieces(home,theme,tier==2);
                    for (var piece : decor) {
                        h.assertTrue(piece.cells().stream().allMatch(pos -> level.getBlockState(pos).is(piece.state().getBlock())),
                                "Missing "+piece.state()+" at "+piece.root()+" in "+theme+" tier "+tier+" cells="+piece.cells().stream().map(pos -> level.getBlockState(pos).toString()).toList());
                        if (piece.state().is(com.stardew.craft.block.ModBlocks.BIRCH_TABLE.get())) {
                            h.assertTrue(level.getBlockEntity(piece.root()) instanceof com.stardew.craft.blockentity.TableDisplayBlockEntity table
                                            && table.getDisplayItem().is(com.stardew.craft.block.ModBlocks.SMALL_CRYSTAL.get().asItem())
                                            && table.removeDisplayItem().getCount()==1 && !table.hasDisplayItem(),
                                    "One removable crystal on a functional birch table");
                        }
                    }
                    var bedside=PennyBedroomLayout.bedsideTable(home,theme,tier==2);
                    var ornament=switch (theme) {
                        case FOREST -> com.stardew.craft.block.ModBlocks.TABLE_PLANT.get();
                        case STRAWBERRY -> com.stardew.craft.block.ModBlocks.BEAR_FIGURINE.get();
                        case PIRATE -> com.stardew.craft.block.ModBlocks.SAILBOAT.get();
                    };
                    h.assertTrue(level.getBlockState(bedside.root()).equals(bedside.state())
                                    && level.getBlockEntity(bedside.root()) instanceof com.stardew.craft.blockentity.TableDisplayBlockEntity table
                                    && table.getDisplayItem().is(ornament.asItem()) && table.removeDisplayItem().getCount()==1 && !table.hasDisplayItem(),
                            "One removable "+ornament+" on bedside table "+bedside.root()+" in "+theme+" "+tier+" found "+level.getBlockState(bedside.root()));
                    var area = new net.minecraft.world.phys.AABB(home.position(19,1,1)).minmax(new net.minecraft.world.phys.AABB(home.position(27,1,7)));
                    var rugs = level.getEntitiesOfClass(com.stardew.craft.entity.decor.CarpetEntity.class,area);
                    var rugCounts = new HashMap<Block,Integer>();
                    for (var rug : rugs) rugCounts.merge(rug.getCarpetState().getBlock(),1,Integer::sum);
                    var gifts = PennyBedroomLayout.rugs(theme,tier==2);
                    h.assertTrue(!rugs.isEmpty(),"Placed rugs for "+theme+" "+tier);
                    for (var gift : gifts) {
                        if (rugCounts.getOrDefault(gift.block(),0)>0) rugCounts.merge(gift.block(),-1,Integer::sum);
                        else expected.merge(gift.block(),1,Integer::sum);
                    }
                    h.assertTrue(rugCounts.values().stream().allMatch(count -> count == 0),"No extra rugs");
                    if (theme==PennyBedroomPacking.Theme.STRAWBERRY) {
                        var cactus = PennyBedroomLayout.blueCactus(home);
                        boolean largeStrawberry = tier==2;
                        var hearth = PennyBedroomLayout.elegantFireplace(home,largeStrawberry);
                        h.assertTrue(hearth.cells().size()==8 && hearth.cells().stream().allMatch(cell -> level.getBlockState(cell).is(ModBlocks.ELEGANT_FIREPLACE.get())),
                                "Both strawberry rooms receive 1866 below the ceiling: tier "+tier+" "+hearth.cells().stream().map(cell -> cell.toShortString()+"="+level.getBlockState(cell)).toList());
                        var couch = PennyBedroomLayout.woodsyCouch(home);
                        h.assertTrue(couch.cells().size()==6 && couch.cells().stream().allMatch(cell -> level.getBlockState(cell).is(ModBlocks.WOODSY_COUCH.get())==largeStrawberry),
                                "Only the large strawberry bedroom places the complete woodsy couch: "+couch.cells().stream().map(level::getBlockState).toList());
                        var variegated = PennyBedroomLayout.variegatedHousePlant(home);
                        h.assertTrue(variegated.cells().stream().allMatch(cell -> level.getBlockState(cell).is(ModBlocks.VARIEGATED_HOUSE_PLANT.get())==largeStrawberry),
                                "Only the large strawberry room places 1387 beside the northwestern bedside table: "+variegated.cells().stream().map(level::getBlockState).toList());
                        var archingPot = PennyBedroomLayout.archingLeafPlanter(home);
                        h.assertTrue(archingPot.cells().stream().allMatch(cell -> level.getBlockState(cell).is(ModBlocks.ARCHING_LEAF_PLANTER.get())==largeStrawberry),
                                "The arching plant goes beside the lamp only in the large strawberry room");
                        var goldPot = PennyBedroomLayout.ochrePottedTree(home);
                        h.assertTrue(goldPot.cells().stream().allMatch(cell -> level.getBlockState(cell).is(ModBlocks.OCHRE_POTTED_TREE.get())==largeStrawberry),
                                "Only the large strawberry room receives the golden potted tree");
                        var ornate = PennyBedroomLayout.ornateLamps(home,largeStrawberry);
                        h.assertTrue(ornate.size()==(largeStrawberry ? 2 : 1) && ornate.stream().flatMap(piece -> piece.cells().stream())
                                .allMatch(cell -> level.getBlockState(cell).is(ModBlocks.ORNATE_LAMP.get())),
                                "Full ornate lamps installed in strawberry bedroom tier "+tier+" at "+ornate.stream().map(piece -> piece.root().toShortString()).toList());
                        h.assertTrue(cactus.cells().stream().allMatch(cell -> level.getBlockState(cell).is(ModBlocks.BLUE_GLAZE_CACTUS.get()) == largeStrawberry),
                                "Only the large strawberry bedroom receives the complete cactus");
                        var holly = PennyBedroomLayout.hollyPlanter(home,tier==2);
                        h.assertTrue(holly.cells().size()==2 && holly.cells().stream().allMatch(cell -> level.getBlockState(cell).is(ModBlocks.WINTER_HOLLY_PLANTER.get())),
                                "Both halves of winter holly planter in strawberry room tier "+tier+" at "+holly.root()+" found "+holly.cells().stream().map(level::getBlockState).toList());
                        var diviner = PennyBedroomLayout.divinerTable(home,tier==2);
                        h.assertTrue(diviner.cells().stream().allMatch(cell -> level.getBlockState(cell).is(ModBlocks.DIVINER_TABLE.get()))
                                && level.getBlockEntity(diviner.displayPosition()) instanceof TableDisplayBlockEntity slot
                                && slot.getDisplayItem().is(ModBlocks.RED_BOWL_HOUSE_PLANT.get().asItem()),
                                "Strawberry table with the red bowl plant for tier "+tier+" at "+diviner.root()+" found "
                                        + diviner.cells().stream().map(level::getBlockState).toList());
                        var window=PennyBedroomLayout.strawberryWindow(home);
                        h.assertTrue(window.cells().stream().allMatch(pos -> level.getBlockState(pos).is(window.state().getBlock())),
                                "Strawberry window installed against rear wall");
                    }
                    if (theme == PennyBedroomPacking.Theme.FOREST) {
                        var lamps = PennyBedroomLayout.countryLamps(home,tier==2);
                        h.assertTrue(lamps.size()==tier && lamps.stream().flatMap(lamp -> lamp.cells().stream()).allMatch(pos ->
                                level.getBlockState(pos).is(ModBlocks.COUNTRY_LAMP.get())), "Country lamps tier "+tier+" at "+
                                lamps.stream().map(lamp -> lamp.root()+" "+level.getBlockState(lamp.root())+"/"+level.getBlockState(lamp.root().above())).toList());
                    }
                    if (theme == PennyBedroomPacking.Theme.PIRATE) {
                        var bench = PennyBedroomLayout.walnutBench(home, tier >= 2);
                        h.assertTrue(bench.cells().size() == 4 && bench.cells().stream().allMatch(cell ->
                                level.getBlockState(cell).is(ModBlocks.WALNUT_BENCH.get())), "Pirate bench installed next to the table, tier " + tier
                                + " actual " + bench.cells().stream().map(level::getBlockState).toList());
                    }
                    h.assertTrue(installed>0 && packed.equals(expected),theme+" "+tier+" installed="+installed+" packed="+packed+" expected="+expected);
                    if(placeGlass)h.assertTrue(level.getBlockState(blocked.root()).is(Blocks.GLASS),"Existing renovation protected");
                    if(level.getBlockState(first.root()).is(first.state().getBlock()))level.destroyBlock(first.root(),false);
                    var removed=com.stardew.craft.port.PortJava.getFirst(rugs);
                    removed.discard();
                    PennyBedroom.onHomeVisit(player,farm);
                    h.assertTrue(level.getEntitiesOfClass(com.stardew.craft.entity.decor.CarpetEntity.class,area).size()==rugs.size()-1,
                            "Picked up rug stays picked up after re-entry");
                    h.assertTrue(!level.getBlockState(first.root()).is(first.state().getBlock()) && packed(level,home).equals(packed),
                            "Re-entry preserves removal and never duplicates gifts");
                    if (tier==1) {
                        var table=(com.stardew.craft.blockentity.TableDisplayBlockEntity)level.getBlockEntity(bedside.root());
                        table.setDisplayItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.APPLE));
                        data.removeMailFlag("stardewcraft_penny_bedroom_bedside_table");
                        var previous=packed(level,home);
                        previous.merge(bedside.state().getBlock(),1,Integer::sum);
                        previous.merge(ornament,1,Integer::sum);
                        PennyBedroom.onHomeVisit(player,farm);
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(table.getDisplayItem().is(net.minecraft.world.item.Items.APPLE) && previous.equals(packed(level,home)),
                                "An occupied table keeps its contents; the gift arrives once in the return chest");
                    }
                    if (tier == 1 && theme == PennyBedroomPacking.Theme.FOREST) {
                        var diningTable = com.stardew.craft.port.PortJava.getFirst(decor);
                        var display = (com.stardew.craft.blockentity.TableDisplayBlockEntity) level.getBlockEntity(diningTable.root());
                        display.setDisplayItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.APPLE));
                        var expectedChest = packed(level,home);
                        for (var piece : decor) {
                            expectedChest.merge(piece.state().getBlock(),1,Integer::sum);
                            if (piece.tabletop() != null) expectedChest.merge(piece.tabletop(),1,Integer::sum);
                        }
                        data.removeMailFlag("stardewcraft_penny_bedroom_paintings_tables");
                        PennyBedroom.onHomeVisit(player,farm);
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(display.getDisplayItem().is(net.minecraft.world.item.Items.APPLE) && expectedChest.equals(packed(level,home)),
                                "Resident keeps the apple on the dining table and receives the displaced gifts once");
                    }
                    if (theme == PennyBedroomPacking.Theme.PIRATE) {
                        var painting = com.stardew.craft.port.PortJava.getFirst(decor);
                        var side = painting.cells().stream().filter(pos -> !pos.equals(painting.root())).findFirst().orElseThrow();
                        level.destroyBlock(side,false);
                        h.assertTrue(painting.cells().stream().noneMatch(pos -> level.getBlockState(pos).is(painting.state().getBlock())),
                                "Removing an edge clears the whole ship painting");
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(level.isEmptyBlock(side),"Removed painting stays removed");
                        level.setBlockAndUpdate(side,Blocks.GLASS.defaultBlockState());
                        data.removeMailFlag("stardewcraft_penny_bedroom_paintings_tables");
                        var previous = packed(level,home);
                        PennyBedroom.onHomeVisit(player,farm);
                        previous.merge(painting.state().getBlock(),1,Integer::sum);
                        h.assertTrue(level.getBlockState(side).is(Blocks.GLASS) && previous.equals(packed(level,home)),
                                "Old room receives one packed picture if resident has occupied its edge");
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(previous.equals(packed(level,home)),"No repeat gift");
                    }
                    if (theme == PennyBedroomPacking.Theme.PIRATE) {
                        var bench = PennyBedroomLayout.walnutBench(home, tier >= 2);
                        level.destroyBlock(bench.root(), false);
                        var blockedBack = bench.root().above();
                        level.setBlockAndUpdate(blockedBack, Blocks.GLASS.defaultBlockState());
                        data.removeMailFlag("stardewcraft_penny_bedroom_walnut_bench");
                        var beforeBench = packed(level, home);
                        beforeBench.merge(ModBlocks.WALNUT_BENCH.get(), 1, Integer::sum);
                        PennyBedroom.onHomeVisit(player, farm);
                        PennyBedroom.onHomeVisit(player, farm);
                        h.assertTrue(level.getBlockState(blockedBack).is(Blocks.GLASS) && packed(level, home).equals(beforeBench),
                                "Old pirate room receives one complete bench despite occupied backrest");
                    }
                    if (tier == 1 && theme == PennyBedroomPacking.Theme.STRAWBERRY) {
                        var chair = com.stardew.craft.port.PortJava.getFirst(additions);
                        level.destroyBlock(chair.root(),false);
                        level.setBlockAndUpdate(chair.root(),Blocks.GLASS.defaultBlockState());
                        data.removeMailFlag("stardewcraft_penny_bedroom_palms_anchor_and_seating");
                        PennyBedroom.onHomeVisit(player,farm);
                        PennyBedroom.onHomeVisit(player,farm);
                        var matching = chestItems(level,home).filter(stack -> (stack.is(ModBlocks.DINING_CHAIR_IRON.get().asItem()) || stack.is(com.stardew.craft.item.ModItems.RED_DINER_CHAIR.get())) && com.stardew.craft.item.UpholsteredSeatItem.color(stack)==10).toList();
                        h.assertTrue(level.getBlockState(chair.root()).is(Blocks.GLASS) && matching.size()==1 &&
                                com.stardew.craft.port.PortJava.getFirst(matching).getCount()==1 && PortItemData.getOrDefault(com.stardew.craft.port.PortJava.getFirst(matching), DataComponents.BLOCK_STATE,
                                BlockItemStateProperties.EMPTY).apply(ModBlocks.DINING_CHAIR_IRON.get().defaultBlockState()).getValue(DyeableChairBlock.COLOR)==10,
                                "Occupied old room returns exactly one red diner chair");
                    }
                    if (tier == 2 && theme == PennyBedroomPacking.Theme.FOREST) {
                        var couch = com.stardew.craft.port.PortJava.getFirst(additions);
                        for (var cell : couch.cells()) level.destroyBlock(cell,false);
                        var edge = couch.cells().stream().filter(cell -> !cell.equals(couch.root())).findFirst().orElseThrow();
                        level.setBlockAndUpdate(edge,Blocks.GLASS.defaultBlockState());
                        data.removeMailFlag("stardewcraft_penny_bedroom_palms_anchor_and_seating");
                        PennyBedroom.onHomeVisit(player,farm);
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(level.getBlockState(edge).is(Blocks.GLASS) && !level.getBlockState(couch.root()).is(ModBlocks.SOFA.get()) &&
                                chestItems(level,home).filter(stack -> ItemStack.isSameItemSameTags(stack,couch.furnitureItem()))
                                .mapToInt(ItemStack::getCount).sum()==2,"One blocked cushion returns both matching sofa modules once");
                        // Older completed rooms have their bed receipt and can already have been rearranged.
                        data.removeMailFlag("stardewcraft_penny_bedroom_rugs");
                        var owned = level.getEntitiesOfClass(com.stardew.craft.entity.decor.CarpetEntity.class,area);
                        var before = packed(level,home);
                        var bed = FarmhouseInterior.bedAt(level,home);
                        level.destroyBlock(bed.block(),false);
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(data.hasMailFlag("stardewcraft_penny_bedroom_rugs") && FarmhouseInterior.bedAt(level,home)==null,
                                "Old bedroom gets rugs even after resident removed the bed");
                        for (var kept : owned) h.assertTrue(!kept.isRemoved(),"Resident's rug remains in place");
                        var after = packed(level,home);
                        for (var kept : owned) before.merge(kept.getCarpetState().getBlock(),1,Integer::sum);
                        h.assertTrue(after.equals(before),"Conflicting gifts returned exactly once: "+after+" expected "+before);
                    }
                    if (theme == PennyBedroomPacking.Theme.PIRATE) {
                        var lamp = PennyBedroomLayout.candleLamp(home,tier==2);
                        h.assertTrue(lamp.cells().stream().allMatch(pos -> level.getBlockState(pos).is(ModBlocks.CANDLE_LAMP.get())),
                                "Full pirate candle lamp in tier "+tier+" at "+lamp.root()+": "+lamp.cells().stream().map(level::getBlockState).toList());
                        level.destroyBlock(lamp.root(),false);
                        level.setBlockAndUpdate(lamp.root().above(),Blocks.GLASS.defaultBlockState());
                        var priorLamps=packed(level,home).getOrDefault(ModBlocks.CANDLE_LAMP.get(),0);
                        data.removeMailFlag("stardewcraft_penny_bedroom_candle_lamp");
                        PennyBedroom.onHomeVisit(player,farm);
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(level.getBlockState(lamp.root().above()).is(Blocks.GLASS)
                                && packed(level,home).getOrDefault(ModBlocks.CANDLE_LAMP.get(),0)==priorLamps+1,
                                "One blocked pirate candle lamp returned across two visits");
                        var table = PennyBedroomLayout.walnutTable(home,tier==2);
                        var block = table.state().getBlock();
                        h.assertTrue(table.cells().size()==4 && table.cells().stream().allMatch(pos -> level.getBlockState(pos).is(block)),
                                "Four contiguous walnut table cells in tier "+tier+" at "+table.root()+" "+table.cells().stream().map(level::getBlockState).toList());
                        var holders = table.cells().stream().map(level::getBlockEntity).filter(TableDisplayBlockEntity.class::isInstance).toList();
                        h.assertTrue(holders.size()==1,"Four parts share one display slot");
                        var holder = (TableDisplayBlockEntity)com.stardew.craft.port.PortJava.getFirst(holders);
                        var pirateOrnament = tier==2 ? ModBlocks.DECORATIVE_LANTERN.get() : ModBlocks.RED_BOWL_HOUSE_PLANT.get();
                        var receipt = tier==2 ? "stardewcraft_penny_bedroom_decorative_lantern" : "stardewcraft_penny_bedroom_red_bowl_plant";
                        h.assertTrue(holder.getDisplayItem().is(pirateOrnament.asItem()) && holder.getDisplayItem().getCount()==1,
                                "Correct pirate table ornament for tier "+tier);
                        holder.removeDisplayItem();
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(!holder.hasDisplayItem(),"Removing the gift keeps the tabletop empty");
                        data.removeMailFlag(receipt);
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(holder.removeDisplayItem().is(pirateOrnament.asItem()),"Existing empty table receives just its ornament");
                        holder.setDisplayItem(new ItemStack(Items.APPLE));
                        var prior = packed(level,home);
                        prior.merge(pirateOrnament,1,Integer::sum);
                        data.removeMailFlag(receipt);
                        PennyBedroom.onHomeVisit(player,farm);
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(holder.getDisplayItem().is(Items.APPLE) && packed(level,home).equals(prior),
                                "Decorating an occupied table preserves the apple and returns just one ornament");
                        var edge = table.cells().stream().filter(pos -> !pos.equals(table.root()) && !pos.equals(holder.getBlockPos())).findFirst().orElseThrow();
                        block.playerWillDestroy(level,edge,level.getBlockState(edge),player);
                        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(edge).inflate(4));
                        h.assertTrue(table.cells().stream().allMatch(level::isEmptyBlock) &&
                                drops.stream().filter(e->e.getItem().is(block.asItem())).mapToInt(e->e.getItem().getCount()).sum()==1 &&
                                drops.stream().filter(e->e.getItem().is(Items.APPLE)).mapToInt(e->e.getItem().getCount()).sum()==1,
                                "Breaking a corner returns the table and displayed apple exactly once");
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(table.cells().stream().allMatch(level::isEmptyBlock),"Removed walnut table stays removed");
                        level.setBlockAndUpdate(edge,Blocks.GLASS.defaultBlockState());
                        data.removeMailFlag("stardewcraft_penny_bedroom_walnut_table");
                        var before = packed(level,home);
                        before.merge(block,1,Integer::sum);
                        data.removeMailFlag(receipt);
                        before.merge(pirateOrnament,1,Integer::sum);
                        PennyBedroom.onHomeVisit(player,farm);
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(level.getBlockState(edge).is(Blocks.GLASS) && packed(level,home).equals(before),
                                "Occupied footprint preserves the old room and returns one complete table");
                    }
                    if (!chairs.isEmpty()) {
                        var chair = com.stardew.craft.port.PortJava.getFirst(chairs);
                        var back = chair.root().above();
                        var chairBlock = chair.state().getBlock();
                        chairBlock.playerWillDestroy(level,back,level.getBlockState(back),player);
                        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                                new net.minecraft.world.phys.AABB(chair.root()).inflate(1), e -> e.getItem().is(chairBlock.asItem()));
                        h.assertTrue(drops.stream().mapToInt(e->e.getItem().getCount()).sum()==1 && level.isEmptyBlock(chair.root())
                                && level.isEmptyBlock(back),"Breaking the back in survival drops one intact chair");
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(level.isEmptyBlock(chair.root()),"Moved chair stays moved");
                        level.setBlockAndUpdate(chair.root(),Blocks.GLASS.defaultBlockState());
                        data.removeMailFlag("stardewcraft_penny_bedroom_walnut_chairs");
                        var previous = packed(level,home);
                        previous.merge(chairBlock,chairs.size(),Integer::sum);
                        PennyBedroom.onHomeVisit(player,farm);
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(level.getBlockState(chair.root()).is(Blocks.GLASS) && packed(level,home).equals(previous),
                                "Old save receives each obstructed chair once and keeps its furniture");
                    }
                    if (!flags.isEmpty()) {
                        var middle = flags.get(1);
                        level.destroyBlock(middle.root(),false);
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(level.isEmptyBlock(middle.root()) && level.getBlockState(com.stardew.craft.port.PortJava.getFirst(flags).root()).is(ModBlocks.CEILING_FLAGS.get()) &&
                                level.getBlockState(com.stardew.craft.port.PortJava.getLast(flags).root()).is(ModBlocks.CEILING_FLAGS.get()),"Middle segment is independently removable");
                    }
                    if (!windows.isEmpty()) {
                        var window = com.stardew.craft.port.PortJava.getFirst(windows);
                        level.destroyBlock(window.root(),false);
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(level.isEmptyBlock(window.root()),"Removed window stays removed");
                        level.setBlockAndUpdate(window.root(),Blocks.GLASS.defaultBlockState());
                        data.removeMailFlag("stardewcraft_penny_bedroom_windows");
                        var before = packed(level,home);
                        before.merge(window.state().getBlock(),1,Integer::sum);
                        PennyBedroom.onHomeVisit(player,farm);
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(level.getBlockState(window.root()).is(Blocks.GLASS) && before.equals(packed(level,home)),
                                "Occupied window position receives one packed window without repeating renovation");
                    }
                    if (theme == PennyBedroomPacking.Theme.STRAWBERRY) {
                        var table = PennyBedroomLayout.divinerTable(home,tier==2);
                        var slot = (TableDisplayBlockEntity)level.getBlockEntity(table.displayPosition());
                        h.assertTrue(slot.removeDisplayItem().is(ModBlocks.RED_BOWL_HOUSE_PLANT.get().asItem()),"Take the red bowl plant");
                        slot.setDisplayItem(new ItemStack(Items.APPLE));
                        var before = packed(level,home);
                        var hearth = PennyBedroomLayout.elegantFireplace(home,tier==2);
                        level.destroyBlock(hearth.root(),false);
                        var clockSpace = hearth.root().above(3);
                        level.setBlockAndUpdate(clockSpace,Blocks.BOOKSHELF.defaultBlockState());
                        data.removeMailFlag(PennyBedroomPacking.Delivery.ELEGANT_FIREPLACE.receipt);
                        before.merge(ModBlocks.ELEGANT_FIREPLACE.get(),1,Integer::sum);
                        before.merge(ModBlocks.DIVINER_TABLE.get(),1,Integer::sum);
                        before.merge(ModBlocks.RED_BOWL_HOUSE_PLANT.get(),1,Integer::sum);
                        var holly = PennyBedroomLayout.hollyPlanter(home,tier==2);
                        level.destroyBlock(holly.root(),false);
                        level.setBlockAndUpdate(holly.root().above(),Blocks.GLASS.defaultBlockState());
                        before.merge(ModBlocks.WINTER_HOLLY_PLANTER.get(),1,Integer::sum);
                        if (tier==2) {
                            var cactus = PennyBedroomLayout.blueCactus(home);
                            level.destroyBlock(cactus.root(),false);
                            level.setBlockAndUpdate(cactus.root().above(),Blocks.GLASS.defaultBlockState());
                            before.merge(ModBlocks.BLUE_GLAZE_CACTUS.get(),1,Integer::sum);
                            var couch = PennyBedroomLayout.woodsyCouch(home);
                            level.destroyBlock(couch.root(),false);
                            level.setBlockAndUpdate(home.position(25,2,6),Blocks.BOOKSHELF.defaultBlockState());
                            before.merge(ModBlocks.WOODSY_COUCH.get(),1,Integer::sum);
                            data.removeMailFlag(PennyBedroomPacking.Delivery.WOODSY_COUCH.receipt);
                            var variegated = PennyBedroomLayout.variegatedHousePlant(home);
                            level.destroyBlock(variegated.root(),false);
                            level.setBlockAndUpdate(variegated.root(),Blocks.BARREL.defaultBlockState());
                            var barrel = (net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(variegated.root());
                            barrel.setItem(0,new ItemStack(Items.EMERALD,3));
                            before.merge(ModBlocks.VARIEGATED_HOUSE_PLANT.get(),1,Integer::sum);
                            data.removeMailFlag(PennyBedroomPacking.Delivery.VARIEGATED_HOUSE_PLANT.receipt);
                            var archingPot = PennyBedroomLayout.archingLeafPlanter(home);
                            level.destroyBlock(archingPot.root(),false);
                            level.setBlockAndUpdate(archingPot.root().above(),Blocks.GLASS.defaultBlockState());
                            before.merge(ModBlocks.ARCHING_LEAF_PLANTER.get(),1,Integer::sum);
                            data.removeMailFlag("stardewcraft_penny_bedroom_arching_leaf_planter");
                            var oldPot = PennyBedroomLayout.ochrePottedTree(home);
                            level.destroyBlock(oldPot.root(),false);
                            level.setBlockAndUpdate(oldPot.root().above(),Blocks.GLASS.defaultBlockState());
                            before.merge(ModBlocks.OCHRE_POTTED_TREE.get(),1,Integer::sum);
                            data.removeMailFlag("stardewcraft_penny_bedroom_ochre_potted_tree");
                            data.removeMailFlag("stardewcraft_penny_bedroom_blue_cactus");
                        }
                        var lamps = PennyBedroomLayout.ornateLamps(home,tier==2);
                        for (var lamp : lamps) level.destroyBlock(lamp.root(),false);
                        var blockedOrnateShade = com.stardew.craft.port.PortJava.getFirst(lamps).root().above();
                        level.setBlockAndUpdate(blockedOrnateShade,Blocks.GLASS.defaultBlockState());
                        before.merge(ModBlocks.ORNATE_LAMP.get(),1,Integer::sum);
                        data.removeMailFlag("stardewcraft_penny_bedroom_ornate_lamp");
                        data.removeMailFlag("stardewcraft_penny_bedroom_holly_planter");
                        data.removeMailFlag("stardewcraft_penny_bedroom_diviner_table");
                        PennyBedroom.onHomeVisit(player,farm);
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(level.getBlockState(clockSpace).is(Blocks.BOOKSHELF),"Topmost personal shelf survives two fireplace deliveries");
                        h.assertTrue(level.getBlockState(blockedOrnateShade).is(Blocks.GLASS) && (tier==1 || level.getBlockState(com.stardew.craft.port.PortJava.getLast(lamps).root().above()).is(ModBlocks.ORNATE_LAMP.get())),
                                "Old strawberry room retains glass, free second ornate lamp placed");
                        if (tier==2) {
                            h.assertTrue(level.getBlockState(home.position(25,2,6)).is(Blocks.BOOKSHELF),"Preserve the shelf in the middle of the original couch after two deliveries");
                            var old = PennyBedroomLayout.variegatedHousePlant(home).root();
                            h.assertTrue(level.getBlockEntity(old) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity barrel
                                    && barrel.getItem(0).is(Items.EMERALD) && barrel.getItem(0).getCount()==3,
                                    "The existing barrel and its contents survive repeat deliveries");
                        }
                        h.assertTrue(tier==1 || level.getBlockState(PennyBedroomLayout.archingLeafPlanter(home).root().above()).is(Blocks.GLASS),
                                "Obstructed planter respects the owner's glass after two visits");
                        h.assertTrue(slot.getDisplayItem().is(Items.APPLE) && level.getBlockState(holly.root().above()).is(Blocks.GLASS) && before.equals(packed(level,home)),
                                "Occupied old strawberry room keeps its table and apple and receives both gifts once");
                    }
                    if (theme == PennyBedroomPacking.Theme.FOREST) {
                        var lamps = PennyBedroomLayout.countryLamps(home,tier==2);
                        for (var lamp : lamps) level.destroyBlock(lamp.root(),false);
                        var blockedShade = com.stardew.craft.port.PortJava.getFirst(lamps).root().above();
                        level.setBlockAndUpdate(blockedShade,Blocks.GLASS.defaultBlockState());
                        data.removeMailFlag("stardewcraft_penny_bedroom_country_lamp");
                        var before = packed(level,home);
                        PennyBedroom.onHomeVisit(player,farm);
                        before.merge(ModBlocks.COUNTRY_LAMP.get(),1,Integer::sum);
                        h.assertTrue(level.getBlockState(blockedShade).is(Blocks.GLASS) && before.equals(packed(level,home))
                                && (tier==1 || level.getBlockState(com.stardew.craft.port.PortJava.getLast(lamps).root().above()).is(ModBlocks.COUNTRY_LAMP.get())),
                                "Old forest room keeps blocked upper cell and boxes exactly that lamp");
                        PennyBedroom.onHomeVisit(player,farm);
                        h.assertTrue(before.equals(packed(level,home)),"No repeated country lamp");
                    }
                    StardewCraft.LOGGER.info("[PENNY-LAYOUT] {} tier {}: {} furniture installed, {} rugs laid of {} gifts",theme,tier,installed,rugs.size(),gifts.size());
                }
            }
            StardewCraft.LOGGER.info("[PENNY-LAYOUT] Passed six layouts, elegant fireplaces in both strawberry rooms and boxed once on a blocked chimney, large-room woodsy couch placed or boxed once, 1387 beside the northwest bedside table in large strawberry and boxed once for a stocked barrel, 1383 installed beside the lamp only in the large strawberry room and boxed once for the obstructed old room, golden potted tree only in large strawberry room with one boxed on obstruction, one candle lamp per pirate bedroom and blocked old-room delivery once, ornate lamps 1/2 and blocked shade delivered once, country lamp 1/2 and blocked old-room migration, strawberry diviner tables, pirate table ornaments, blue cactus only in large strawberry bedroom, two-cell planters and one-time boxed plants, occupied old rooms and repeated visits");
            h.succeed();
        } finally { hosts.forEach(registry::deleteFarm); }
    }

    @GameTest(batch = "penny_windows_follow_daylight", templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=2000)
    public static void pennyWindowsFollowDaylight(GameTestHelper h) {
        var level = h.getLevel();
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int season = clock.getCurrentSeason(), minute = clock.getCurrentTime();
        var weather = com.stardew.craft.weather.WeatherManager.getCurrentWeather(level);
        try {
            var root = h.absolutePos(new net.minecraft.core.BlockPos(2,3,2));
            var player = PortGameTests.makeMockPlayer(h, net.minecraft.world.level.GameType.SURVIVAL);
            for (var facing : Direction.Plane.HORIZONTAL) {
                for (var block : java.util.List.of(ModBlocks.PORTHOLE.get(),ModBlocks.CARVED_WINDOW.get(),ModBlocks.ORNATE_WINDOW.get())) {
                    var window = (DaylightWindowBlock)block;
                    var cells = window.placementPositions(root,facing);
                    for (var cell : cells) level.setBlockAndUpdate(cell,Blocks.AIR.defaultBlockState());
                    for (var cell : cells) level.setBlockAndUpdate(cell.relative(facing.getOpposite()),Blocks.OAK_PLANKS.defaultBlockState());
                    var wall = root.relative(facing.getOpposite());
                    var stack = new ItemStack(block,2);
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,stack);
                    var hit = new net.minecraft.world.phys.BlockHitResult(wall.getCenter(),facing,wall,false);
                    var use = new net.minecraft.world.item.context.UseOnContext(player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);
                    if (cells.size()>1) {
                        // The click may anchor either pane; leave only one backing block for the rejection case.
                        var lowerBacking = level.getBlockState(wall.below());
                        level.removeBlock(wall.below(),false);
                        level.removeBlock(wall.above(),false);
                        var attempt = stack.useOn(use);
                        h.assertTrue(!attempt.consumesAction() && stack.getCount()==2,
                                "A lone wall block cannot support "+block+" "+facing+": "+attempt+", count="+stack.getCount()+", cells="+cells);
                        level.setBlockAndUpdate(wall.below(), lowerBacking);
                        level.setBlockAndUpdate(wall.above(),Blocks.OAK_PLANKS.defaultBlockState());
                    }
                    h.assertTrue(stack.useOn(use).consumesAction() && stack.getCount()==1 && cells.stream().allMatch(cell ->
                            level.getBlockState(cell).is(block) && level.getBlockState(cell).getValue(MapDecorStaticBlock.FACING)==facing),
                            "Survival wall placement failed for "+block+" on "+facing);
                    com.stardew.craft.weather.WeatherManager.setWeather(level,"Sun");
                    for (int timeOfYear=0;timeOfYear<4;timeOfYear++) {
                        clock.setCurrentSeason(timeOfYear);
                        int sunset = new int[]{19,19,18,16}[timeOfYear]*60;
                        clock.setCurrentTime(sunset-10);
                        verifyWindow(h,level,root,cells,true);
                        clock.setCurrentTime(sunset);
                        verifyWindow(h,level,root,cells,false);
                    }
                    clock.setCurrentTime(600);
                    for (var rain : java.util.List.of("Rain","Storm","GreenRain")) {
                        com.stardew.craft.weather.WeatherManager.setWeather(level,rain);
                        verifyWindow(h,level,root,cells,false);
                    }
                    com.stardew.craft.weather.WeatherManager.setWeather(level,"Sun");
                    verifyWindow(h,level,root,cells,true);
                    var top = cells.stream().max(java.util.Comparator.comparingInt(net.minecraft.core.BlockPos::getY)).orElseThrow();
                    level.destroyBlock(top,true);
                    h.assertTrue(cells.stream().allMatch(level::isEmptyBlock),"Window comes down as one piece");
                    var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(root).inflate(3),
                            item -> item.getItem().is(block.asItem()));
                    h.assertTrue(drops.stream().mapToInt(item -> item.getItem().getCount()).sum()==1,"One window recovered for "+block+" facing "+facing+" actual "+drops.stream().map(item -> item.getItem().toString()).toList());
                    drops.forEach(net.minecraft.world.entity.Entity::discard);
                    for (var cell : cells) level.removeBlock(cell.relative(facing.getOpposite()),false);
                }
            }
            StardewCraft.LOGGER.info("[PENNY-WINDOW] Passed three windows, four facings, seasonal dusk, wet weather and whole-window removal");
            h.succeed();
        } finally {
            clock.setCurrentSeason(season);
            clock.setCurrentTime(minute);
            com.stardew.craft.weather.WeatherManager.setWeather(level,weather);
        }
    }

    private static void verifyWindow(GameTestHelper h,ServerLevel level,net.minecraft.core.BlockPos root,
                                     java.util.Collection<net.minecraft.core.BlockPos> cells,boolean bright) {
        level.getBlockState(root).tick(level,root,level.random);
        h.assertTrue(cells.stream().allMatch(pos -> level.getBlockState(pos).getValue(DaylightWindowBlock.DAYLIGHT)==bright),
                "Every pane follows time and weather");
        h.assertTrue((level.getBlockState(root).getLightEmission(level,root)>0)==bright,"Only daylight casts window light");
    }

    @GameTest(templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=1600)
    public static void pennyReturnsOverflowToNearbyChests(GameTestHelper helper) {
        var level = helper.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var farms = FarmInstanceRegistry.get(level.getServer());
        var owner = UUID.randomUUID();
        var farm = farms.createFarm(owner, "Return boxes", "Juniper", FarmType.STANDARD);
        try {
            var resident = UUID.randomUUID();
            FarmhouseExteriorGameTests.furnishedLegacyCabin(helper, level, farm, resident);
            var home = SpouseResidence.ofResident(level, farm, resident);
            var available = java.util.List.of(home.position(21,1,7), home.position(22,1,7), home.position(21,1,6));
            for (var pos : available) {
                level.removeBlock(pos, false);
                level.removeBlock(pos.above(), false);
            }
            level.setBlockAndUpdate(home.position(20,1,7), Blocks.GLASS.defaultBlockState());
            level.setBlockAndUpdate(home.position(19,1,7), Blocks.GLASS.defaultBlockState());
            int placed = 0;
            for (var local : net.minecraft.core.BlockPos.betweenClosed(19,1,1,27,4,5)) {
                if (placed == 75) break;
                var pos = home.position(local);
                if (!level.isEmptyBlock(pos)) continue;
                level.setBlockAndUpdate(pos, ModBlocks.OAK_TABLE.get().defaultBlockState());
                var table = (TableDisplayBlockEntity)level.getBlockEntity(pos);
                var keepsake = new ItemStack(Items.DIAMOND);
                PortItemData.set(keepsake, DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Gift " + placed++));
                table.setDisplayItem(keepsake);
            }
            helper.assertTrue(placed == 75, "Prepare three chests of distinct possessions");
            helper.assertTrue(PennyBedroomPacking.pack(level, home, PennyBedroomPacking.Theme.FOREST,
                    java.util.EnumSet.of(PennyBedroomPacking.Delivery.PACK_OLD)), "Return overflow in one decoration");
            var names = new java.util.HashSet<String>();
            for (var pos : available) {
                helper.assertTrue(level.getBlockEntity(pos) instanceof WoodenChestBlockEntity, "Return chest at " + pos);
                var chest = (WoodenChestBlockEntity)level.getBlockEntity(pos);
                for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                    var stack = chest.getItem(slot);
                    if (stack.is(Items.DIAMOND))
                        helper.assertTrue(stack.getCount() == 1 && names.add(stack.getHoverName().getString()), "One copy per gift");
                }
            }
            helper.assertTrue(names.size() == placed && level.getBlockState(home.position(20,1,7)).is(Blocks.GLASS),
                    "All gifts accounted for, obstruction retained");
            StardewCraft.LOGGER.info("[PENNY-RETURN-CHESTS] Passed 75 named keepsakes, three chests, original neighbour order and preserved obstruction");
            helper.succeed();
        } finally {
            farms.deleteFarm(owner);
        }
    }

    @GameTest(templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=2000)
    public static void pennyPacksLongTableAndSofa(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var farms = FarmInstanceRegistry.get(level.getServer());
        var host = UUID.randomUUID();
        try {
            var resident = UUID.randomUUID();
            var farm = farms.createFarm(host,"Dining Room","Juniper",FarmType.STANDARD);
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,resident);
            var home = SpouseResidence.ofResident(level,farm,resident);
            var dining = (WinterDiningTableBlock)ModBlocks.WINTER_DINING_TABLE.get();
            var root = home.position(20,1,5);
            var facing = home.rotation().rotate(Direction.NORTH);
            var cells = dining.placementPositions(root,facing);
            var state = dining.defaultBlockState().setValue(MapDecorStaticBlock.FACING,facing);
            level.setBlockAndUpdate(root,state);
            h.assertTrue(dining.placeExtensions(level,root,state),"Full dining table placed");
            var display = cells.stream().map(level::getBlockEntity).filter(TableDisplayBlockEntity.class::isInstance)
                    .map(TableDisplayBlockEntity.class::cast).findFirst().orElseThrow();
            h.assertTrue(!display.getBlockPos().equals(root),"Display is in middle of the long table");
            var keepsake = new ItemStack(Items.DIAMOND);
            PortItemData.set(keepsake, DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Anniversary"));
            display.setDisplayItem(keepsake);
            var sofa = home.position(26,1,6);
            level.setBlockAndUpdate(sofa,ModBlocks.SOFA.get().defaultBlockState().setValue(SofaBlock.COLOR,13));
            var old = java.util.EnumSet.of(PennyBedroomPacking.Delivery.PACK_OLD);
            h.assertTrue(PennyBedroomPacking.pack(level,home,PennyBedroomPacking.Theme.FOREST,old),"Furniture recovered");
            h.assertTrue(cells.stream().noneMatch(cell -> level.getBlockState(cell).is(dining)) &&
                    !level.getBlockState(sofa).is(ModBlocks.SOFA.get()),"All ten table cells and sofa removed");
            var stacks = chestItems(level,home).toList();
            h.assertTrue(stacks.stream().filter(stack -> stack.is(dining.asItem())).mapToInt(ItemStack::getCount).sum()==1 &&
                    stacks.stream().filter(stack -> ItemStack.isSameItemSameTags(stack,keepsake)).mapToInt(ItemStack::getCount).sum()==1,
                    "One table and one named keepsake returned");
            var seats = stacks.stream().filter(stack -> stack.is(ModBlocks.SOFA.get().asItem())).toList();
            h.assertTrue(seats.size()==1 && com.stardew.craft.port.PortJava.getFirst(seats).getCount()==1 && com.stardew.craft.port.PortItemData.getOrDefault(com.stardew.craft.port.PortJava.getFirst(seats), DataComponents.BLOCK_STATE,BlockItemStateProperties.EMPTY).apply(ModBlocks.SOFA.get().defaultBlockState())
                    .getValue(SofaBlock.COLOR)==13,"Sofa upholstery returned");
            StardewCraft.LOGGER.info("[PENNY-DINING] Passed long table, middle display and dyed sofa recovery");
            h.succeed();
        } finally {
            if (farms.getFarmForPlayer(host)!=null) farms.deleteFarm(host);
        }
    }

    @GameTest(templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=1200)
    public static void pennyReturnsDisplayTablesAndRespectsRiders(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var farms = FarmInstanceRegistry.get(level.getServer());
        var host = UUID.randomUUID();
        try {
            var resident = UUID.randomUUID();
            var farm = farms.createFarm(host,"Tables","Juniper",FarmType.STANDARD);
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,resident);
            var home = SpouseResidence.ofResident(level,farm,resident);
            var player = FakePlayerFactory.get(level,new GameProfile(resident,"FurnitureOwner"));
            player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(9,1,8)));
            var round = (MapDecorStaticBlock)ModBlocks.OAK_ROUND_TABLE.get();
            var center = home.position(21,1,5);
            var facing = home.rotation().rotate(Direction.NORTH);
            var state = round.defaultBlockState().setValue(MapDecorStaticBlock.FACING,facing);
            level.setBlockAndUpdate(center,state);
            h.assertTrue(round.placeExtensions(level,center,state),"Install round table");
            var cells = round.placementPositions(center,facing);
            var keepsake = new ItemStack(Items.PAPER);
            PortItemData.set(keepsake, DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Wedding invitation"));
            for (var cell : cells) {
                h.assertTrue(level.getBlockEntity(cell) instanceof TableDisplayBlockEntity,"Round table display at "+cell+" "+level.getBlockState(cell));
                ((TableDisplayBlockEntity)level.getBlockEntity(cell)).setDisplayItem(keepsake.copy());
            }
            var outdoor = ModBlocks.OUTDOOR_TABLE.get();
            var inside = home.position(19,1,6);
            var outside = home.position(18,1,6);
            level.setBlockAndUpdate(inside,outdoor.defaultBlockState().setValue(OutdoorTableBlock.VARIANT,2));
            level.setBlockAndUpdate(outside,outdoor.defaultBlockState().setValue(OutdoorTableBlock.VARIANT,1));
            h.assertTrue(level.getBlockEntity(inside) instanceof TableDisplayBlockEntity && level.getBlockEntity(outside) instanceof TableDisplayBlockEntity,
                    "Outdoor table displays inside="+level.getBlockState(inside)+"/"+level.getBlockEntity(inside)+" outside="+level.getBlockState(outside)+"/"+level.getBlockEntity(outside));
            ((TableDisplayBlockEntity)level.getBlockEntity(inside)).setDisplayItem(new ItemStack(Items.EMERALD));
            ((TableDisplayBlockEntity)level.getBlockEntity(outside)).setDisplayItem(new ItemStack(Items.GOLD_INGOT));
            var occupied = home.position(25,1,5);
            var desert = (MapDecorStaticBlock)ModBlocks.DESERT_CHAIR.get();
            var chair = desert.defaultBlockState().setValue(MapDecorStaticBlock.FACING,facing);
            level.setBlockAndUpdate(occupied,chair);
            h.assertTrue(desert.placeExtensions(level,occupied,chair),"Install desert chair");
            var visitor = PortGameTests.makeMockPlayer(h, net.minecraft.world.level.GameType.SURVIVAL);
            var back = occupied.above();
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(back), level,visitor,new BlockHitResult(back.getCenter(),facing,back,false));
            h.assertTrue(visitor.isPassenger(),"Sit from chair back before renovation");
            var vehicle = visitor.getVehicle();
            vehicle.tick();
            h.assertTrue(visitor.getVehicle()==vehicle,"Desert chair still supports its occupant after ticking");
            var npcSeat = home.position(25,1,3);
            var diner = (DyeableChairBlock)ModBlocks.DINING_CHAIR_IRON.get();
            var dinerState = diner.defaultBlockState().setValue(DyeableChairBlock.COLOR,3);
            level.setBlockAndUpdate(npcSeat,dinerState);
            h.assertTrue(diner.placeExtensions(level,npcSeat,dinerState),"Install dining chair");
            // The occupant can be any villager. Give this guest a separate identity
            // so the town's real Penny stays in her scheduled or unloaded home.
            var npc = com.stardew.craft.entity.ModEntities.STARDEW_NPC.get().create(level);
            npc.setNpcId("dining_guest_" + resident);
            var data = PlayerDataManager.getPlayerData(player);
            try {
                npc.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(npcSeat).add(0,9.0/16,0));
                h.assertTrue(level.addFreshEntity(npc), "NPC at dining chair seat height");
                data.addMailFlag("pennyQuilt0");
                PennyBedroom.onHomeVisit(player,farm);
                h.assertTrue(data.hasMailFlag("pennyRefurbished") && visitor.getVehicle()==vehicle
                        && level.getBlockState(back).is(desert) && level.getBlockState(npcSeat).equals(dinerState)
                        && npc.blockPosition().equals(npcSeat),"Renovation leaves visitor and NPC on their own chairs");
            } finally {
                npc.discard();
            }
            var stacks = chestItems(level,home).toList();
            h.assertTrue(stacks.stream().filter(stack -> ItemStack.isSameItemSameTags(stack,keepsake))
                    .mapToInt(ItemStack::getCount).sum()==cells.size()
                    && stacks.stream().filter(stack -> stack.is(round.asItem())).mapToInt(ItemStack::getCount).sum()==1
                    && cells.stream().noneMatch(cell -> level.getBlockState(cell).is(round)),"Round table and all named displays recovered exactly once");
            h.assertTrue(stacks.stream().noneMatch(stack -> stack.is(desert.asItem())) && stacks.stream().filter(stack ->
                    stack.is(Items.EMERALD)).mapToInt(ItemStack::getCount).sum()==1,"No claimed chair or lost table display");
            var recovered = stacks.stream().filter(stack -> stack.is(outdoor.asItem())).findFirst().orElseThrow();
            h.assertTrue(recovered.getCount()==1 && !level.getBlockState(inside).is(outdoor)
                    && ((TableDisplayBlockEntity)level.getBlockEntity(outside)).getDisplayItem().is(Items.GOLD_INGOT)
                    && level.getBlockState(outside).getValue(OutdoorTableBlock.CONNECTIONS)==0,"Only the bedroom table cell is packed");
            var target = home.position(17,1,6);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,recovered.split(1));
            var floor = target.below();
            var context = new net.minecraft.world.item.context.UseOnContext(player,net.minecraft.world.InteractionHand.MAIN_HAND,
                    new BlockHitResult(floor.getCenter().add(0,.5,0),Direction.UP,floor,false));
            h.assertTrue(player.getMainHandItem().useOn(context).consumesAction()
                    && level.getBlockState(target).getValue(OutdoorTableBlock.VARIANT)==2
                    && level.getBlockState(outside).getValue(OutdoorTableBlock.CONNECTIONS)!=0,"Recovered wood variant reconnects outside the bedroom");
            visitor.stopRiding();
            PennyBedroom.onHomeVisit(player,farm);
            h.assertTrue(level.getBlockState(occupied).is(desert) && level.getBlockState(target).is(outdoor)
                    && chestItems(level,home).noneMatch(stack -> stack.is(outdoor.asItem())),"Re-entry after dismount does not repeat the renovation");
            player.setPos(target.getCenter().add(0,0,2));
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_AXE));
            ((TableDisplayBlockEntity)level.getBlockEntity(target)).setDisplayItem(new ItemStack(Items.AMETHYST_SHARD));
            var picked = outdoor.getCloneItemStack(level,target,level.getBlockState(target));
            h.assertTrue(player.gameMode.destroyBlock(target),"Mine returned table using the resident's axe");
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(target).inflate(2));
            h.assertTrue(drops.stream().filter(e -> e.getItem().is(outdoor.asItem())).mapToInt(e -> e.getItem().getCount()).sum()==1
                    && drops.stream().anyMatch(e -> ItemStack.isSameItemSameTags(e.getItem(),picked))
                    && PortItemData.getOrDefault(picked, DataComponents.BLOCK_STATE,BlockItemStateProperties.EMPTY).get(OutdoorTableBlock.VARIANT)==2
                    && drops.stream().filter(e -> e.getItem().is(Items.AMETHYST_SHARD)).mapToInt(e -> e.getItem().getCount()).sum()==1,
                    "Creative pick and survival drop preserve timber, loose display drops once");
            StardewCraft.LOGGER.info("[PENNY-TABLES] Passed room boundary, named round table displays, timber variant on re-placement, survival axe and creative pick, guest and NPC seats preserved, repeat visit");
            h.succeed();
        } finally {
            if (farms.getFarmForPlayer(host)!=null) farms.deleteFarm(host);
        }
    }

    @GameTest(templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=2000)
    public static void pennyReturnsBedroomMachines(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var registry = FarmInstanceRegistry.get(level.getServer());
        var host = UUID.randomUUID();
        try {
            var farm = registry.createFarm(host,"Workshop","Juniper",FarmType.STANDARD);
            var id = UUID.randomUUID();
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,id);
            var home = SpouseResidence.ofResident(level,farm,id);
            var player = FakePlayerFactory.get(level,new GameProfile(id,"BedroomResident"));
            player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(9,1,8)));
            var jar = ModBlocks.PRESERVES_JAR.get();
            var press = ModBlocks.CHEESE_PRESS.get();
            var keg = ModBlocks.KEG.get();
            var root = home.position(20,1,5);
            var pressRoot = home.position(24,1,5);
            var outside = home.position(8,1,7);
            var broken = home.position(26,1,6);
            var lamp = ModBlocks.CLASSIC_LAMP.get();
            var lampRoot = home.position(22,1,6);
            var radio = ModBlocks.SAMS_BOOMBOX.get();
            var radioRoot = home.position(22,1,5);
            var oil = ModBlocks.OIL_MAKER.get();
            var oilRoot = home.position(21,1,4);
            var brewing = home.position(20,1,3);
            var finished = home.position(24,1,3);
            for (var entry : Map.of(root,jar,pressRoot,press,outside,keg,broken,press,lampRoot,lamp,radioRoot,radio,oilRoot,oil,brewing,keg,finished,keg).entrySet()) {
                var block = entry.getValue();
                level.setBlockAndUpdate(entry.getKey(),block.defaultBlockState());
                if (!entry.getKey().equals(broken))
                    block.setPlacedBy(level,entry.getKey(),block.defaultBlockState(),player,new ItemStack(block));
            }
            var active = (com.stardew.craft.blockentity.KegBlockEntity)level.getBlockEntity(brewing);
            var ready = (com.stardew.craft.blockentity.KegBlockEntity)level.getBlockEntity(finished);
            for (var machine : java.util.List.of(active,ready))
                h.assertTrue(machine.tryInsert(new ItemStack(com.stardew.craft.item.ModItems.HOPS.get()),player),"Load hops into the keg");
            ready.advanceDays(10);
            long deadline = active.stardewReadyAtAbsoluteMinute();
            ((com.stardew.craft.block.decor.ClassicLampBlock) lamp).paint(player, lampRoot.above(),
                    level.getBlockState(lampRoot.above()), 8);
            for (var pos : java.util.List.of(lampRoot,radioRoot)) {
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(pos), level,player,new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),Direction.SOUTH,pos,false));
            }
            h.assertTrue(level.getBlockState(lampRoot.above()).getLightEmission(level,lampRoot.above())>0,"Lamp is on before removal");
            var data = PlayerDataManager.getPlayerData(player);
            data.addMailFlag("pennyQuilt0");
            PennyBedroom.onHomeVisit(player,farm);
            h.assertTrue(data.hasMailFlag("pennyRefurbished"),"Penny delivered the renovation");
            h.assertTrue(!level.getBlockState(root).is(jar) && !level.getBlockState(pressRoot).is(press)
                    && !level.getBlockState(pressRoot.above()).is(press),"Both types of empty machines packed completely");
            h.assertTrue(level.getBlockState(broken).is(press) && level.getBlockState(outside).is(keg),
                    "Incomplete machine and living-room machine stay in place");
            h.assertTrue(level.getBlockEntity(brewing)==active && active.stardewReadyAtAbsoluteMinute()==deadline && !active.isReady()
                    && level.getBlockEntity(finished)==ready && ready.harvestOne().is(com.stardew.craft.item.ModItems.PALE_ALE.get())
                    && ready.harvestOne().isEmpty(),"Working keg keeps its deadline and finished keg keeps one pale ale");
            var counts = packed(level,home);
            h.assertTrue(counts.getOrDefault(jar,0)==1 && counts.getOrDefault(press,0)==1 && !counts.containsKey(keg),
                    "One complete item per bedroom machine");
            h.assertTrue(counts.getOrDefault(oil,0)==1 && counts.getOrDefault(lamp,0)==1 && counts.getOrDefault(radio,0)==1
                    && !level.getBlockState(lampRoot.above()).is(lamp) && !level.getBlockState(radioRoot).is(radio),
                    "Single-cell oil maker, lit lamp and playing radio are returned without leaving sources");
            var newLocation = home.position(18,1,6);
            h.assertTrue(chestItems(level,home).anyMatch(stack -> stack.is(lamp.asItem())
                    && com.stardew.craft.block.utility.UpholsteredChairBlock.itemFinish(stack) == 9),
                    "Penny returns the painted glass finish on the packed classic lamp");
            var restored = chestItems(level,home).filter(stack -> stack.is(jar.asItem())).findFirst().orElseThrow().split(1);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,restored);
            var use = new net.minecraft.world.item.context.UseOnContext(player,net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(newLocation.below().getCenter().add(0,.5,0),Direction.UP,newLocation.below(),false));
            h.assertTrue(restored.useOn(use).consumesAction() && level.getBlockEntity(newLocation) instanceof
                    com.stardew.craft.blockentity.PreservesJarBlockEntity,"Place the recovered jar from its item");
            var machine = (com.stardew.craft.blockentity.PreservesJarBlockEntity)level.getBlockEntity(newLocation);
            h.assertTrue(machine.tryInsert(new ItemStack(com.stardew.craft.item.ModItems.PARSNIP.get()),player),"Restored jar accepts a crop");
            machine.advanceDays(10);
            h.assertTrue(!machine.harvestOne().isEmpty() && machine.harvestOne().isEmpty(),"Collect one batch from restored jar");
            PennyBedroom.onHomeVisit(player,farm);
            h.assertTrue(level.getBlockState(newLocation).is(jar) && packed(level,home).getOrDefault(jar,0)==0,"No duplicate delivery");
            StardewCraft.LOGGER.info("[PENNY-MACHINES] Jar, oil maker, two-part press, lit lamp and playing radio returned; incomplete and outside machines preserved; brewing deadline unchanged, finished keg yielded one pale ale; restored jar produced one batch");
            h.succeed();
        } finally {
            registry.deleteFarm(host);
        }
    }

    @GameTest(templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=1200)
    public static void televisionsFromRobinAndPenny(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var farms = FarmInstanceRegistry.get(level.getServer());
        var host = UUID.randomUUID();
        var farm = farms.createFarm(host,"Televisions","Juniper",FarmType.STANDARD);
        try {
            var resident = UUID.randomUUID();
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,resident);
            var home = SpouseResidence.ofResident(level,farm,resident);
            var buyer = FakePlayerFactory.get(level,new GameProfile(resident,"TVResident"));
            var owner = FakePlayerFactory.get(level,new GameProfile(host,"TVOwner"));
            var shop = ShopRegistry.get("CarpenterShop");
            var ownerOffers = ShopRegistry.getFilteredItemsForPlayer("CarpenterShop",shop,owner);
            h.assertTrue(ownerOffers.stream().noneMatch(row -> row.itemId().equals("stardewcraft:tv_2")),
                    "An upgraded housemate does not unlock the plasma TV for the owner");
            buyTelevision(h,owner,ModBlocks.TV_1.get(),"stardewcraft:tv_1",700);
            buyTelevision(h,buyer,ModBlocks.TV_2.get(),"stardewcraft:tv_2",4500);
            var floorTV = home.position(21,1,4);
            var plasma = home.position(24,1,4);
            var retro = home.position(22,1,6);
            var boundary = home.position(19,1,6);
            placeTelevision(h,owner,floorTV,Direction.NORTH);
            placeTelevision(h,buyer,plasma,Direction.NORTH);
            buyer.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModBlocks.RETRO_TV.get(),2));
            placeTelevision(h,buyer,retro,Direction.NORTH);
            placeTelevision(h,buyer,boundary,Direction.SOUTH);
            var edge = (TVBlock)ModBlocks.RETRO_TV.get();
            var edgeCells = edge.placementPositions(boundary,Direction.SOUTH);
            h.assertTrue(edgeCells.size()==6 && edgeCells.contains(boundary.west().above(2)),
                    "Retro set spans the bedroom and living room");
            buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(9,1,8)));
            PlayerDataManager.getPlayerData(buyer).addMailFlag("pennyQuilt0");
            PennyBedroom.onHomeVisit(buyer,farm);
            PennyBedroom.onHomeVisit(buyer,farm);
            var returned = packed(level,home);
            for (var tv : java.util.List.of(ModBlocks.TV_1.get(),ModBlocks.TV_2.get(),ModBlocks.RETRO_TV.get()))
                h.assertTrue(returned.getOrDefault(tv,0)==1,"One receiver boxed for "+tv);
            h.assertTrue(edgeCells.stream().allMatch(cell -> level.getBlockState(cell).is(edge)),
                    "Keep every cell of the set that crosses the room boundary");
            h.assertTrue(edge.placementPositions(retro,Direction.NORTH).stream().noneMatch(cell -> level.getBlockState(cell).is(edge)),
                    "No parts left at the packed set's old position");
            h.assertTrue(FurnitureCatalogueBlock.isListed(new ItemStack(ModBlocks.TV_1.get()))
                    && FurnitureCatalogueBlock.isListed(new ItemStack(ModBlocks.TV_2.get()))
                    && !FurnitureCatalogueBlock.isListed(new ItemStack(edge)),"Catalogue lists the two ordinary TVs");
            var packedTV = chestItems(level,home).filter(stack -> stack.is(edge.asItem())).findFirst().orElseThrow().split(1);
            buyer.setItemInHand(InteractionHand.MAIN_HAND,packedTV);
            var newSpot = home.position(12,1,6);
            placeTelevision(h,buyer,newSpot,Direction.NORTH);
            var corner = newSpot.east().above(2);
            h.assertTrue(newSpot.equals(edge.findMainPos(level,corner,level.getBlockState(corner)))
                    && PortBlockInteraction.stateUseWithoutItem(level.getBlockState(corner), level,buyer,new BlockHitResult(corner.getCenter(),Direction.SOUTH,corner,false))
                        .consumesAction(),"The re-placed receiver opens its channels from the upper far corner");
            StardewCraft.LOGGER.info("[PENNY-TV] Passed shared farm with two house tiers, 700g and 4500g purchases, three full sets packed once, boundary preserved, catalogue exclusions and restored TV channels");
            h.succeed();
        } finally {
            farms.deleteFarm(host);
        }
    }

    private static void buyTelevision(GameTestHelper h, ServerPlayer buyer, Block block, String itemId, int price) {
        var offers = ShopRegistry.getFilteredItemsForPlayer("CarpenterShop",ShopRegistry.get("CarpenterShop"),buyer);
        var row = offers.stream().filter(offer -> offer.itemId().equals(itemId)).findFirst().orElseThrow();
        h.assertTrue(row.price()==price,"Carpenter price for "+itemId);
        PlayerStardewDataAPI.setMoney(buyer,price);
        var request = new ShopPurchasePayload("CarpenterShop",offers.indexOf(row),itemId,1);
        var context = com.stardew.craft.port.internal.network.PortPayloadContext.serverPlay(buyer.connection.connection, buyer);
        ShopPurchasePayload.handle(request,context);
        ShopPickupPayload.handle(new ShopPickupPayload(itemId,1,0),context);
        h.assertTrue(PlayerStardewDataAPI.getMoney(buyer)==0 && buyer.getMainHandItem().is(block.asItem()),
                "Purchase and collect "+itemId);
    }

    private static void placeTelevision(GameTestHelper h, ServerPlayer buyer, BlockPos pos, Direction facing) {
        var floor = pos.below();
        buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.relative(facing,3)));
        buyer.setYRot(facing.getOpposite().toYRot());
        var hit = new BlockHitResult(floor.getCenter().add(0,.5,0),Direction.UP,floor,false);
        h.assertTrue(buyer.getMainHandItem().useOn(new UseOnContext(buyer,InteractionHand.MAIN_HAND,hit)).consumesAction(),
                "Place television at "+pos+" facing "+facing);
    }

    private static java.util.stream.Stream<ItemStack> chestItems(ServerLevel level,SpouseResidence home) {
        var items = java.util.stream.Stream.<ItemStack>builder();
        for(int x=19;x<=27;x++)for(int z=1;z<=7;z++)
            if(level.getBlockEntity(home.position(x,1,z)) instanceof WoodenChestBlockEntity chest)
                for(int i=0;i<chest.getContainerSize();i++)
                    if (!chest.getItem(i).isEmpty()) items.add(chest.getItem(i));
        return items.build();
    }

    private static Map<Block,Integer> packed(ServerLevel level,SpouseResidence home) {
        Map<Block,Integer> items=new HashMap<>();
        chestItems(level,home).forEach(stack -> items.merge(Block.byItem(stack.getItem()),stack.getCount(),Integer::sum));
        return items;
    }
}
