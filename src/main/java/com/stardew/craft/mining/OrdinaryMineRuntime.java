package com.stardew.craft.mining;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.mine.*;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.interior.InteriorSubspaceManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import java.util.*;

/** The approved ordinary and Skull Cavern layout runtime.  */
@EventBusSubscriber(modid=StardewCraft.MODID)
public final class OrdinaryMineRuntime {
    public static final int VERSION=1004;
    public static final String MOB_TAG="stardewcraft_ordinary_mine_mob";
    private static final ThreadLocal<Boolean> REBUILDING=ThreadLocal.withInitial(()->false);
    private static final Map<ServerLevel,Map<MineFloorAddress,Long>> active=new WeakHashMap<>();
    public static boolean isRebuilding() { return REBUILDING.get(); }
    public static boolean handles(int floor) { return floor>=SkullCavernRuntime.LOBBY; }
    public static int floorAt(BlockPos pos) { return Math.max(SkullCavernRuntime.LOBBY,Math.round((pos.getZ()-14)/(float)MiningCoordinates.FLOOR_SPACING)); }
    public static MineBuildingTheme theme(int floor) {
        if(floor>120 || floor==SkullCavernRuntime.LOBBY) return MineBuildingTheme.DESERT;
        boolean dark=OrdinaryMinePopulation.dark(floor);
        return floor<40 ? (dark?MineBuildingTheme.EARTH_DARK:MineBuildingTheme.EARTH)
                : floor<80 ? (dark?MineBuildingTheme.FROST_DARK:MineBuildingTheme.FROST)
                : (dark?MineBuildingTheme.LAVA_DARK:MineBuildingTheme.LAVA);
    }
    public static MineBuildingTheme themeForLayout(ServerLevel level,int floor) {
        return themeForLayout(level,MineFloorAddress.normal(floor));
    }
    public static MineBuildingTheme themeForLayout(ServerLevel level,MineFloorAddress floor) {
        return themeForLayout(OrdinaryMineLayout.load(level,floor),floor.number());
    }
    private static MineBuildingTheme themeForLayout(OrdinaryMineLayout layout,int floor) {
        return layout.metadata.has("building_theme")
                ? MineBuildingTheme.valueOf(layout.metadata.get("building_theme").getAsString().toUpperCase(Locale.ROOT)) : theme(floor);
    }
    public static String chooseLayout(ServerLevel level,int floor) {
        return chooseLayout(level,MineFloorAddress.normal(floor));
    }
    private static String chooseLayout(ServerLevel level,MineFloorAddress address) {
        int floor=address.number();
        if(floor==SkullCavernRuntime.LOBBY) return "skull_lobby";
        if(floor>120) return SkullCavernRuntime.chooseLayout(level,address);
        String base=OrdinaryMineLayout.nameForFloor(floor);
        if(floor<=1 || floor%5==0 || level.getServer().getPlayerList().getPlayers().stream()
                .noneMatch(p->MiningDataManager.getPlayerData(p).getMaxFloorReached()>=120)) return base;
        var r=StardewDeterministicRandom.createFromDoubles(StardewTimeManager.get().getAbsoluteDay(),level.getSeed()/2L,1293857+floor*400,0,0);
        if(r.nextDouble()>=.06) return base;
        int map=40+r.nextInt(21);
        if(Set.of(40,47,50,51).contains(map) && r.nextDouble()<.75) map=40+r.nextInt(21);
        if(map==53) map=52+r.nextInt(9);
        if(map==40 && floor>=40 && floor<80) map=52+r.nextInt(9);
        String theme=theme(floor).id();
        if(map==45 && !theme.endsWith("dark")) theme+="_dark";
        String candidate="extra_"+theme+"_"+map;
        // Layouts lacking approved ordinary architecture (e.g. prehistoric 48/53) stay on
        // the normal layout. Never synthesize a special floor or substitute another roll.
        var resource=new ResourceLocation("stardewcraft","mine_layouts/"+candidate+".json");
        return level.getServer().getResourceManager().getResource(resource).isPresent()?candidate:base;
    }
    @SubscribeEvent public static void dataReload(net.minecraftforge.event.OnDatapackSyncEvent event) {
        if(event.getPlayer()==null) OrdinaryMineLayout.clearCache();
    }
    @SubscribeEvent public static void login(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        QuarryInstallation.recoverLogin(p);
        if (QuarryMineGround.inside(p.level(),p.blockPosition()))
            QuarryMine.get(p.serverLevel()).ensurePopulation(p.serverLevel());
        var mine=p.getServer().getLevel(ModMiningDimensions.STARDEW_MINING);
        if(mine==null)return;
        OrdinaryMineProgress.get(mine).reconnect(p.getUUID());
        if(p.serverLevel()==mine) {
            int number=MiningDataManager.getPlayerData(p).getCurrentFloor();
            if(handles(number)) {
                var floor=MineFloorAddress.at(p.blockPosition());
                if (floor.number()>0 && !DangerousMines.canUseRoom(p,floor)) {
                    DangerousMines.returnToLobby(p,floor.number());
                } else {
                    floor=floor.onFloor(number);
                    var data=MineFloorDataManager.get(mine).getFloorData(floor);
                    boolean rebuilt=data==null || data.getGenerationVersion()!=VERSION;
                    ensure(mine,floor);
                    if(rebuilt) MiningCoordinates.teleportPlayerToFloor(p,mine,floor);
                }
            }
        }
        if(p.serverLevel()==mine && MiningDataManager.getPlayerData(p).getCurrentFloor()>120)SkullCavernSessionManager.onPlayerEnter(p);
        MineRewardClaimManager.get(mine).sync(p);
    }
    @SubscribeEvent public static void logout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if(event.getEntity() instanceof ServerPlayer p && p.level().dimension()==ModMiningDimensions.STARDEW_MINING) {
            var floor=MineFloorAddress.at(p.blockPosition());
            OrdinaryMineProgress.get(p.serverLevel()).disconnect(p.getUUID(),floor,StardewTimeManager.get().getAbsoluteDay());
        }
    }
    public static void ensure(ServerLevel level,int floor) {
        ensure(level,MineFloorAddress.normal(floor));
    }
    public static void ensure(ServerLevel level,MineFloorAddress address) {
        ensure(level,address,null);
    }
    public static void ensure(ServerLevel level,MineFloorAddress address,net.minecraft.server.level.ServerPlayer entrant) {
        int floor=address.number();
        int difficulty=DangerousMines.difficulty(level,address);
        var manager=MineFloorDataManager.get(level); var previous=manager.getFloorData(address);
        if(previous!=null && previous.getGenerationVersion()==VERSION && previous.difficulty()==difficulty
                && (floor<=0 || !manager.needsGeneration(address) || occupied(level,address))) {
            refreshRoomAppearance(level,address,previous);
            refreshShaleArchitecture(level,address,previous);
            MineChallengeShrine.refresh(level, address);
            active.computeIfAbsent(level,k->new HashMap<>()).putIfAbsent(address,level.getGameTime()); return;
        }
        var layout=OrdinaryMineLayout.loadNamed(level,chooseLayout(level,address));
        // Preflight both resources before touching a world.
        var template=level.getStructureManager().get(new ResourceLocation("stardewcraft","mine_layouts/"+layout.name))
                .orElseThrow(()->new IllegalStateException("Missing mine architecture " + layout.name));
        if(!template.getSize().equals(layout.size)) throw new IllegalStateException("Mine layout/template size mismatch " + layout.name);
        BlockPos origin=layout.origin(address);
        for(int x=origin.getX()>>4;x<=(origin.getX()+layout.size.getX())>>4;x++)
            for(int z=origin.getZ()>>4;z<=(origin.getZ()+layout.size.getZ())>>4;z++) {
                var chunk=level.getChunk(x,z);
                com.stardew.craft.dimension.MineBiomePatcher.patchChunk(level,chunk,floor);
            }
        var templateBounds=new AABB(net.minecraft.world.phys.Vec3.atLowerCornerOf(origin),net.minecraft.world.phys.Vec3.atLowerCornerOf(origin.offset(layout.size)));
        AABB previousBounds=null;
        if(previous!=null && !previous.getLayoutName().isEmpty()) {
            var old=OrdinaryMineLayout.loadNamed(level,previous.getLayoutName());var oldOrigin=old.origin(address);
            previousBounds=new AABB(net.minecraft.world.phys.Vec3.atLowerCornerOf(oldOrigin),net.minecraft.world.phys.Vec3.atLowerCornerOf(oldOrigin.offset(old.size)));
        }
        var bounds=(previousBounds==null?templateBounds:templateBounds.minmax(previousBounds)).inflate(2);
        var data=new MineFloorData();data.setLayoutName(layout.name);data.setDifficulty(difficulty);
        data.setTreasureRoom(floor>120 && (layout.name.equals("desert_10") || layout.name.startsWith("desert_reward_")));
        data.setEncounter(MineFloorEncounter.choose(level,address,layout,data,entrant));
        REBUILDING.set(true);
        try {
            if(previousBounds!=null) {
                for(int x=(int)Math.floor(previousBounds.minX)>>4;x<=((int)Math.floor(previousBounds.maxX)-1)>>4;x++)
                    for(int z=(int)Math.floor(previousBounds.minZ)>>4;z<=((int)Math.floor(previousBounds.maxZ)-1)>>4;z++)level.getChunk(x,z);
                // A smaller alternate layout must not leave pieces of the previous cave outside it.
                for(BlockPos p:BlockPos.betweenClosed(BlockPos.containing(previousBounds.minX,previousBounds.minY,previousBounds.minZ),
                        BlockPos.containing(previousBounds.maxX-1,previousBounds.maxY-1,previousBounds.maxZ-1))) {
                    if(!templateBounds.contains(net.minecraft.world.phys.Vec3.atCenterOf(p)) && !level.getBlockState(p).isAir())
                        level.setBlock(p,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS);
                }
            }
            for(Entity entity:level.getEntities((Entity)null,bounds,e->!(e instanceof net.minecraft.world.entity.player.Player))) entity.discard();
            // All approved files include air. Known-shape avoids dropping wall decorations while the
            // structure is incomplete; light is still queued by ServerLevel.setBlock.
            if(!template.placeInWorld(level,origin,origin,new StructurePlaceSettings().setIgnoreEntities(false),level.random,
                    Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS))
                throw new IllegalStateException("Failed placing " + layout.name);
            var theme=themeForLayout(layout,floor);
            var groundMaterial=roomGround(theme,data,floor);
            for(BlockPos p:BlockPos.betweenClosed(origin,origin.offset(layout.size).offset(-1,-1,-1))) {
                // Actual floor 30 reuses map 10, but loads the dark earth tilesheet.
                var before=level.getBlockState(p);
                var state=floor==30?darkEarthRewardState(before):before;
                if(data.quarry()) state=QuarryMineGround.roomState(state,theme,layout,origin,p);
                else if(groundMaterial!=null) state=roomGroundState(state,theme,groundMaterial,layout,origin,p);
                if(state!=before) level.setBlock(p,state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
                if(!state.isAir()) data.markArchitecture(architectureIndex(layout,origin,p));
            }
            if (data.quarry()) QuarryMineGround.relief(level,address,layout);
            if (groundMaterial == MineGroundMaterial.PREHISTORIC) {
                placeMissingPrehistoricVines(level, address, layout, data);
                placePrehistoricCanopy(level,address,layout,data);
            }
            if(groundMaterial==MineGroundMaterial.DANGEROUS_SHALE) updateShaleArchitecture(level,address,layout,data);
            if(previous!=null)MineRewardClaimManager.get(level).forgetTemporaryKeys(previous.treasureKeys());
            if (floor>120 && entrant!=null && com.stardew.craft.festival.desert.DesertFestivalMineService.isActive())
                data.setFestivalFarmId(com.stardew.craft.festival.desert.DesertFestivalMineService.farmScoreId(entrant));
            manager.setFloorData(address,data);
            MineChallengeShrine.refresh(level, address);
            if(address.wing()==0 && floor==0) {
                var exit=layout.metadata.getAsJsonArray("surface_exit");
                InteriorSubspaceManager.placePortalTriggerArea(level,layout.position(address,exit.get(0).getAsInt(),exit.get(1).getAsInt()),2,1,1,
                        "sdv_portal_marker:mine_exit","sdv_portal_target:mine_exit");
            } else if(address.wing()==0 && floor==SkullCavernRuntime.LOBBY) {
                var exit=layout.metadata.getAsJsonArray("surface_exit");
                InteriorSubspaceManager.placePortalTriggerArea(level,layout.position(address,exit.get(0).getAsInt(),exit.get(1).getAsInt()),2,1,1,
                        "sdv_portal_marker:skull_cavern_exit","sdv_portal_target:skull_cavern_exit");
            } else if(floor>0) {
                new OrdinaryMinePopulation(level,address,layout,data,level.random,entrant).populate();
                if(floor>120) SkullCavernRuntime.placeTreasureChests(level,address,layout,data);
                else if(MineChestLootTable.isChestFloor(floor)) {
                    BlockPos chest=layout.position(address,9,floor%20==0 && floor%40!=0 ? 13:9);
                    level.setBlock(chest,ModBlocks.MINE_CHEST.get().defaultBlockState().setValue(MineChestBlock.FACING,Direction.SOUTH),2);
                }
                if(layout.metadata.has("downward_entries")) for(var entry:layout.metadata.getAsJsonArray("downward_entries")) {
                    var p=entry.getAsJsonObject().getAsJsonArray("relative");
                    BlockPos ladder=origin.offset(p.get(0).getAsInt(),p.get(1).getAsInt(),p.get(2).getAsInt());
                    if(level.getBlockState(ladder).is(ModBlocks.MINE_LADDER.get())) {data.setLadderFound(true);data.setLadderPos(ladder);}
                }
            }
            restoreCoalCaches(level,address,layout);
            data.markDangerousAppearanceUpdated();
            if (groundMaterial == MineGroundMaterial.PREHISTORIC) data.markPrehistoricAppearanceUpdated();
            data.markShaleArchitectureChecked();
            data.setGenerationVersion(VERSION);manager.setFloorData(address,data);manager.markGenerated(address);
            active.computeIfAbsent(level,k->new HashMap<>()).put(address,level.getGameTime());
        } finally { REBUILDING.remove(); }
        refreshLights(level,layout,address);
        StardewCraft.LOGGER.info("[MINE] Approved {} floor {} ({}): {} stones, {} monsters",layout.name,floor,data.encounter(),data.getStonesLeft(),data.getEnemyCount());
    }
    static MineGroundMaterial roomGround(MineBuildingTheme theme,MineFloorData data,int floor) {
        if(data.quarry()) return null;
        if(floor>120 && data.encounter()==MineFloorEncounter.PREHISTORIC) return MineGroundMaterial.PREHISTORIC;
        if(data.difficulty()==0 || floor<=0 || floor>=40 || data.encounter()==MineFloorEncounter.SLIMES) return null;
        return theme==MineBuildingTheme.EARTH_DARK || floor>=30 ?
                MineGroundMaterial.DANGEROUS_SHALE : MineGroundMaterial.DANGEROUS_COAST;
    }

    private static BlockState roomGroundState(BlockState state, MineBuildingTheme theme, MineGroundMaterial material,
                                             OrdinaryMineLayout layout, BlockPos origin, BlockPos pos) {
        if (material == MineGroundMaterial.PREHISTORIC && state.is(ModBlocks.DESERT_WALL_CRUST.get())) {
            var vine = ModBlocks.PREHISTORIC_VINE.get().withPropertiesOf(state);
            if (vine.getValue(MineWallDecorationBlock.FACING) != Direction.SOUTH) return vine;
            // The lower sprite of either source vine sits one map tile behind its MC wall attachment.
            var foot = layout.cell(pos.getX() - origin.getX() - layout.tileX, pos.getZ() - origin.getZ() - layout.tileZ - 1);
            if (foot == null || (foot.buildings() != 55 && foot.buildings() != 56)) return vine;
            int family = foot.buildings() == 56 ? 1 : 0;
            return vine.setValue(MineWallDecorationBlock.VARIANT, (vine.getValue(MineWallDecorationBlock.VARIANT) & 2) + family);
        }
        if (material == MineGroundMaterial.PREHISTORIC && state.is(theme.soil())) {
            var grass = material.soil().defaultBlockState();
            if (pos.getY() != origin.getY() + layout.tileY - 1) return grass;
            var cell = layout.cell(pos.getX() - origin.getX() - layout.tileX, pos.getZ() - origin.getZ() - layout.tileZ);
            if (cell == null) return grass;
            // Back-layer sprites carrying the dark green fringe of the mine_dino tilesheet.
            return switch (cell.back()) {
                case 185, 186, 188, 198, 199, 200, 201, 202, 203, 217, 218, 219, 233, 234, 235 ->
                        grass.setValue(MineSoilBlock.VARIANT, 1);
                default -> grass;
            };
        }
        if(material==MineGroundMaterial.DANGEROUS_SHALE) {
            if(state.is(ModBlocks.MINE_TIMBER_SUPPORT.get())) return state.setValue(MineTimberSupportBlock.WEATHERED,true);
            if(state.is(ModBlocks.MINE_MASONRY.get())) return dangerousSlate(state);
        }
        return switch(theme.rank(state)) {
            case 0 -> material.wall().withPropertiesOf(state);
            case 1 -> material.soil().withPropertiesOf(state);
            case 2 -> material.looseSoil().withPropertiesOf(state);
            default -> state;
        };
    }

    private static void placeMissingPrehistoricVines(ServerLevel level, MineFloorAddress address, OrdinaryMineLayout layout, MineFloorData data) {
        var origin = layout.origin(address);
        Set<BlockPos> authored = new HashSet<>();
        var decorations = layout.metadata.getAsJsonArray("wall_decorations");
        if (decorations != null) for (var entry : decorations) {
            var row = entry.getAsJsonObject();
            var xy = row.getAsJsonArray("tile");
            if (row.get("facing").getAsString().equals("south"))
                authored.add(layout.position(address, xy.get(0).getAsInt(), xy.get(1).getAsInt()));
        }
        for (var tile : layout.cells) {
            if (tile.buildings() != 55 && tile.buildings() != 56) continue;
            var foot = layout.cell(tile.x(), tile.z() + 1);
            if (foot == null || !foot.reachable() || !foot.solid()) continue;
            var base = layout.position(address, foot.x(), foot.z());
            if (authored.contains(base)) continue;
            // Prefer the topmost run of free cells with a continuous template wall behind them.
            // Lamps and other occupied cells bound the run, even when revisiting an old room.
            int bottom = 0, length = 0, run = 0;
            for (int dy = 0; dy < 4; dy++) {
                var pos = base.above(dy);
                var wall = pos.north();
                if (!level.isEmptyBlock(pos) || !data.isArchitecture(architectureIndex(layout, origin, wall))
                        || !level.getBlockState(wall).isFaceSturdy(level, wall, Direction.SOUTH)) {
                    run = 0;
                    continue;
                }
                if (++run >= length) {
                    length = run;
                    bottom = dy - run + 1;
                }
            }
            for (int i = 0; i < length; i++) {
                var pos = base.above(bottom + i);
                int variant = tile.buildings() - 55 + 2 * Math.floorMod(tile.x() + i, 2);
                var state = ModBlocks.PREHISTORIC_VINE.get().defaultBlockState().setValue(MineWallDecorationBlock.FACING, Direction.SOUTH)
                        .setValue(MineWallDecorationBlock.VARIANT, variant)
                        .setValue(MineWallDecorationBlock.ABOVE, i + 1 < length).setValue(MineWallDecorationBlock.BELOW, i > 0);
                if (level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE))
                    data.markArchitecture(architectureIndex(layout, origin, pos));
            }
        }
    }

    private static void placePrehistoricCanopy(ServerLevel level, MineFloorAddress address, OrdinaryMineLayout layout, MineFloorData data) {
        var roots = layout.metadata.getAsJsonArray("prehistoric_canopy");
        if (roots == null) return;
        var origin = layout.origin(address);
        Set<BlockPos> placed = new HashSet<>();
        var canopy = ModBlocks.MINE_CANOPY.get();
        for (var entry : roots) {
            var row = entry.getAsJsonObject();
            var tile = row.getAsJsonArray("tile");
            var pos = layout.position(address,tile.get(0).getAsInt(),tile.get(1).getAsInt()).above(row.get("height").getAsInt());
            var ceiling = pos.above();
            if (!level.isEmptyBlock(pos) || !data.isArchitecture(architectureIndex(layout,origin,ceiling))
                    || !level.getBlockState(ceiling).is(MineGroundMaterial.PREHISTORIC.wall())) continue;
            var state = canopy.defaultBlockState()
                    .setValue(MineCanopyBlock.PREHISTORIC,true)
                    .setValue(MineCanopyBlock.VARIANT,row.get("variant").getAsInt())
                    .setValue(MineCanopyBlock.FACING,Direction.byName(row.get("facing").getAsString()));
            if (level.setBlock(pos,state,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) {
                data.markArchitecture(architectureIndex(layout,origin,pos));
                placed.add(pos);
            }
        }
        // Non-ticking chunks also need the correct joining rhizomes at first render.
        for (var pos : placed) {
            var state = level.getBlockState(pos);
            var joined = canopy.connections(state,level,pos);
            if (joined != state) level.setBlock(pos,joined,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    private static BlockState dangerousSlate(BlockState state) {
        return state.setValue(MineBuildingTheme.PROPERTY,MineBuildingTheme.EARTH_DARK).setValue(MineMasonryBlock.SLATE,true);
    }

    private static void refreshRoomAppearance(ServerLevel level, MineFloorAddress address, MineFloorData data) {
        int floor = address.number();
        if(data.quarry()) return;
        boolean prehistoric = floor > 120 && data.encounter() == MineFloorEncounter.PREHISTORIC;
        if (prehistoric) {
            if (data.prehistoricAppearanceRevision() >= MineFloorData.PREHISTORIC_CANOPY_REVISION) return;
        } else if (data.dangerousAppearanceUpdated() || data.difficulty() <= 0 || floor <= 0 || floor > 120) return;
        var layout = OrdinaryMineLayout.load(level, address);
        boolean dark = MineAtmosphere.forRoom(layout, floor, data.difficulty()).dark();
        var theme = themeForLayout(layout, floor);
        var ground = roomGround(theme, data, floor);
        if (ground != null && (!prehistoric || data.prehistoricAppearanceRevision() < MineFloorData.PREHISTORIC_VINES_REVISION)) {
            var templateId = new ResourceLocation("stardewcraft", "mine_layouts/" + layout.name);
            var template = level.getStructureManager().get(templateId);
            if (template.isEmpty()) return;
            var origin = layout.origin(address);
            var settings = new StructurePlaceSettings();
            var source = floor == 30 ? MineBuildingTheme.EARTH : theme;
            List<Block> materials = new ArrayList<>();
            if (!prehistoric || data.prehistoricAppearanceRevision() < 1)
                materials.addAll(List.of(source.soil(), source.looseSoil(), source.wall()));
            if (prehistoric) materials.add(ModBlocks.DESERT_WALL_CRUST.get());
            for (Block material : materials) {
                for (var cell : template.get().filterBlocks(origin, settings, material)) {
                    var pos = cell.pos();
                    if (!data.isArchitecture(architectureIndex(layout, origin, pos))) continue;
                    var before = level.getBlockState(pos);
                    var expected = floor == 30 ? darkEarthRewardState(cell.state()) : cell.state();
                    boolean savedDig = prehistoric && before.is(expected.getBlock()) && before.is(source.looseSoil())
                            && before.getValue(DiggableMineSoilBlock.DUG);
                    if (before != expected && before != cell.state() && !savedDig) continue;
                    var after = roomGroundState(savedDig ? before : expected, theme, ground, layout, origin, pos);
                    if (before != after) level.setBlock(pos, after, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
        if (prehistoric) {
            if (data.prehistoricAppearanceRevision() < MineFloorData.PREHISTORIC_VINES_REVISION)
                placeMissingPrehistoricVines(level, address, layout, data);
            placePrehistoricCanopy(level,address,layout,data);
            data.markPrehistoricAppearanceUpdated();
            MineFloorDataManager.get(level).setDirty();
            return;
        }
        for (long cell : data.generatedStonePositions()) {
            BlockPos pos = BlockPos.of(cell);
            BlockState before = level.getBlockState(pos);
            BlockState after = TintedMineStoneBlock.inRoom(before, floor, data.difficulty(), dark);
            if (after != before) level.setBlock(pos, after, Block.UPDATE_CLIENTS);
        }
        data.markDangerousAppearanceUpdated();
        MineFloorDataManager.get(level).setDirty();
    }

    private static void refreshShaleArchitecture(ServerLevel level,MineFloorAddress address,MineFloorData data) {
        if(data.shaleArchitectureChecked() || data.difficulty()<=0 || address.number()<=0 || address.number()>=40) return;
        var layout=OrdinaryMineLayout.load(level,address);
        if(roomGround(themeForLayout(layout,address.number()),data,address.number())==MineGroundMaterial.DANGEROUS_SHALE
                && updateShaleArchitecture(level,address,layout,data)) {
            MineFloorDataManager.get(level).setDirty();
        }
        data.markShaleArchitectureChecked();
    }

    private static boolean updateShaleArchitecture(ServerLevel level,MineFloorAddress address,OrdinaryMineLayout layout,MineFloorData data) {
        var origin=layout.origin(address);
        boolean openedApproach=false;
        for(var tile:layout.cells) {
            var pos=layout.position(address,tile.x(),tile.z());
            if(!data.isArchitecture(architectureIndex(layout,origin,pos))) continue;
            var state=level.getBlockState(pos);
            if(state.is(ModBlocks.MINE_MASONRY.get()) && !state.getValue(MineMasonryBlock.SLATE))
                level.setBlock(pos,dangerousSlate(state),Block.UPDATE_CLIENTS);
            else if(state.is(ModBlocks.MINE_STEP_STONE.get()) && !state.getValue(MineStepStoneBlock.SHALE)) {
                var themed=state.setValue(MineStepStoneBlock.THEME,MineLadderBlock.Theme.EARTH_DARK).setValue(MineStepStoneBlock.SHALE,true);
                level.setBlock(pos,themed,Block.UPDATE_CLIENTS);
            } else if(state.is(ModBlocks.MINE_EXIT.get()) && state.getValue(MineExitBlock.TIER)==0) {
                openedApproach |= updateShaleAscent(level,layout,origin,data,pos,state.getValue(MineExitBlock.FACING));
            } else if(state.getBlock() instanceof ElevatorBlock elevator && state.getValue(ElevatorBlock.SECTION)==0
                    && pos.equals(elevator.findMainPos(level,pos,state))) {
                elevator.applyShaleFinish(level,pos,state);
            }
        }
        return openedApproach;
    }

    private static boolean updateShaleAscent(ServerLevel level,OrdinaryMineLayout layout,BlockPos origin,
                                            MineFloorData data,BlockPos root,Direction facing) {
        boolean opened=false;
        for(int tier=0;tier<4;tier++) {
            var at=root.above(tier);
            var state=level.getBlockState(at);
            if(!data.isArchitecture(architectureIndex(layout,origin,at)) || !state.is(ModBlocks.MINE_EXIT.get())
                    || state.getValue(MineExitBlock.TIER)!=tier || state.getValue(MineExitBlock.FACING)!=facing) continue;
            var themed=state.setValue(MineExitBlock.THEME,MineLadderBlock.Theme.EARTH_DARK).setValue(MineExitBlock.SHALE,true);
            if(themed!=state) level.setBlock(at,themed,Block.UPDATE_CLIENTS);
            if(layout.name.equals("earth_10")) {
                opened |= removeMapleJamb(level,layout,origin,data,at.relative(facing.getClockWise()),facing);
                opened |= removeMapleJamb(level,layout,origin,data,at.relative(facing.getCounterClockWise()),facing);
            }
        }
        return opened;
    }

    private static boolean removeMapleJamb(ServerLevel level,OrdinaryMineLayout layout,BlockPos origin,
                                            MineFloorData data,BlockPos pos,Direction facing) {
        int index=architectureIndex(layout,origin,pos);
        if(!data.isArchitecture(index) || !level.getBlockState(pos).is(ModBlocks.MAPLE_LOG.get())
                || !level.getBlockState(pos.relative(facing.getOpposite())).is(ModBlocks.MINE_DANGER_SHALE_WALL.get())) return false;
        if(!level.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_SUPPRESS_DROPS)) return false;
        data.clearArchitecture(index);
        return true;
    }
    @SuppressWarnings({"rawtypes","unchecked"})
    private static BlockState darkEarthRewardState(BlockState state) {
        var from=MineBuildingTheme.EARTH;var to=MineBuildingTheme.EARTH_DARK;
        if(state.is(from.soil()))state=to.soil().withPropertiesOf(state);
        else if(state.is(from.looseSoil()))state=to.looseSoil().withPropertiesOf(state);
        else if(state.is(from.wall()))state=to.wall().withPropertiesOf(state);
        var property=state.getBlock().getStateDefinition().getProperty("theme");
        if(property!=null) {
            var value=property.getValue(to.id());
            if(value.isPresent())state=state.setValue((net.minecraft.world.level.block.state.properties.Property)property,(Comparable)value.get());
        }
        return state;
    }
    private static boolean occupied(ServerLevel level,MineFloorAddress floor) {
        return level.players().stream().anyMatch(p->MineFloorAddress.at(p.blockPosition()).equals(floor));
    }
    public static java.util.concurrent.CompletableFuture<Void> refreshLights(ServerLevel level,int floor) {
        return refreshLights(level,MineFloorAddress.normal(floor));
    }
    public static java.util.concurrent.CompletableFuture<Void> refreshLights(ServerLevel level,MineFloorAddress floor) {
        return refreshLights(level,OrdinaryMineLayout.load(level,floor),floor);
    }
    public static MineLadderBlock.Theme entranceTheme(net.minecraft.world.level.BlockGetter level,BlockPos pos,int floor) {
        for(BlockPos sample:new BlockPos[]{pos,pos.below(),pos.north(),pos.south(),pos.east(),pos.west()})
            for(var theme:MineBuildingTheme.values())
                if(theme.rank(level.getBlockState(sample))>=0) return MineLadderBlock.Theme.valueOf(theme.name());
        return MineLadderBlock.Theme.valueOf(theme(floor).name());
    }
    public static java.util.concurrent.CompletableFuture<Void> refreshLights(ServerLevel level,OrdinaryMineLayout layout,int floor) {
        return refreshLights(level,layout,MineFloorAddress.normal(floor));
    }
    private static java.util.concurrent.CompletableFuture<Void> refreshLights(ServerLevel level,OrdinaryMineLayout layout,MineFloorAddress floor) {
        BlockPos origin=layout.origin(floor);
        var engine=level.getChunkSource().getLightEngine();
        for(BlockPos p:BlockPos.betweenClosed(origin,origin.offset(layout.size).offset(-1,-1,-1)))
            engine.checkBlock(p); // Include removed emitters and occlusion changes.
        var chunks=new ArrayList<net.minecraft.world.level.chunk.ChunkAccess>();
        var pending=new ArrayList<java.util.concurrent.CompletableFuture<?>>();
        for(int x=origin.getX()>>4;x<=(origin.getX()+layout.size.getX()-1)>>4;x++)
            for(int z=origin.getZ()>>4;z<=(origin.getZ()+layout.size.getZ()-1)>>4;z++) {
                chunks.add(level.getChunk(x,z));pending.add(com.stardew.craft.port.PortLevels.waitForPendingTasks(engine,x,z));
            }
        engine.tryScheduleUpdate();
        return java.util.concurrent.CompletableFuture.allOf(pending.toArray(java.util.concurrent.CompletableFuture[]::new)).thenRunAsync(()->{
            var map=level.getChunkSource().chunkMap;
            map.resendBiomesForChunks(chunks);
            for(var chunk:chunks) {
                var packet=new net.minecraft.network.protocol.game.ClientboundLightUpdatePacket(chunk.getPos(),engine,null,null);
                for(var player:map.getPlayers(chunk.getPos(),false)) player.connection.send(packet);
            }
        },level.getServer());
    }
    private static int architectureIndex(OrdinaryMineLayout layout,BlockPos origin,BlockPos p) {
        int x=p.getX()-origin.getX(),y=p.getY()-origin.getY(),z=p.getZ()-origin.getZ();
        if(x<0 || y<0 || z<0 || x>=layout.size.getX() || y>=layout.size.getY() || z>=layout.size.getZ()) return -1;
        return x+layout.size.getX()*(z+layout.size.getZ()*y);
    }
    public static boolean isArchitecture(ServerLevel level,BlockPos p) {
        if(level.dimension()!=ModMiningDimensions.STARDEW_MINING) return false;
        var floor=MineFloorAddress.at(p);
        var data=MineFloorDataManager.get(level).getFloorData(floor);if(data==null || data.getLayoutName().isEmpty())return false;
        var layout=OrdinaryMineLayout.load(level,floor);
        return data.isArchitecture(architectureIndex(layout,layout.origin(floor),p))
                || level.getBlockState(p).is(com.stardew.craft.block.ModBlocks.MINE_CHALLENGE_SHRINE.get())
                && MineChallengeShrine.isPart(layout, floor, p);
    }
    @SubscribeEvent public static void protectArchitecture(net.minecraftforge.event.level.BlockEvent.BreakEvent event) {
        if(event.getLevel() instanceof ServerLevel level && !event.getPlayer().isCreative() && isArchitecture(level,event.getPos())) event.setCanceled(true);
    }
    @SubscribeEvent public static void protectArchitectureClick(net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isCreative()
                && (isArchitecture(player.serverLevel(), event.getPos())
                    || QuarryMineGround.isLoose(player.serverLevel(), event.getPos()))) {
            event.setCanceled(true);
            if (event.getAction() == net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.Action.START)
                DiggableMineSoilBlock.flatten(player, event.getPos());
        }
    }
    @SubscribeEvent public static void protectArchitectureExplosion(net.minecraftforge.event.level.ExplosionEvent.Detonate event) {
        if(event.getLevel() instanceof ServerLevel level && level.dimension()==ModMiningDimensions.STARDEW_MINING)
            event.getAffectedBlocks().removeIf(p->isArchitecture(level,p));
    }
    public static boolean placeLadder(ServerLevel level,int floor,BlockPos standing,MineFloorData data) {
        return placeLadder(level,MineFloorAddress.normal(floor),standing,data,true);
    }
    public static boolean placeLadder(ServerLevel level,MineFloorAddress floor,BlockPos standing,MineFloorData data) {
        return placeLadder(level,floor,standing,data,true);
    }
    private static boolean placeLadder(ServerLevel level,MineFloorAddress floor,BlockPos standing,MineFloorData data,boolean fromStone) {
        if(floor.number()<=0 || floor.number()==120 || !level.getBlockState(standing).isAir() || !level.getBlockState(standing.above()).isAir()) return false;
        BlockPos support=standing.below();
        var floorState=level.getBlockState(support);
        var theme=themeForLayout(level,floor);
        var material=roomGround(theme,data,floor.number());
        if(!QuarryMineGround.quarrySurface(floorState) && theme.rank(floorState)<1 && (material==null || material.rank(floorState)<1)) return false;
        var state=ModBlocks.MINE_LADDER.get().defaultBlockState().setValue(MineLadderBlock.THEME,data.quarry()?MineLadderBlock.Theme.EARTH:MineLadderBlock.Theme.valueOf(theme.name()));
        if(floor.number()>120 && !data.isMonsterArea()) state=state.setValue(MineLadderBlock.SHAFT,level.random.nextDouble()<.2);
        if(!level.setBlock(support,state,3)) return false;
        if(fromStone) data.setStoneLadderSpawned(true);
        data.setLadderFound(true);data.setLadderPos(support);MineFloorDataManager.get(level).setFloorData(floor,data);
        var sounds=data.isMonsterArea()?com.stardew.craft.sound.ModSounds.NEW_ARTIFACT:com.stardew.craft.sound.ModSounds.HOE_HIT;
        level.playSound(null,support,sounds.get(),net.minecraft.sounds.SoundSource.BLOCKS,1,1);
        return true;
    }

    /** An accepted final death has retired its population ID before attempting the exit. */
    public static boolean openCombatExit(ServerLevel level,MineFloorAddress floor,MineFloorData data,BlockPos lastKill) {
        var manager=MineFloorDataManager.get(level);
        if(!data.isMonsterArea() || data.getEnemyCount()!=0 || data.getGenerationVersion()!=VERSION
                || manager.getFloorData(floor)!=data || data.hasLadderFound()) return false;
        var layout=OrdinaryMineLayout.load(level,floor);
        var origin=layout.origin(floor);
        boolean placed=false;
        if(lastKill!=null && MineFloorAddress.at(lastKill).equals(floor)) {
            int x=lastKill.getX()-origin.getX()-layout.tileX,z=lastKill.getZ()-origin.getZ()-layout.tileZ;
            var cell=layout.cell(x,z);
            if(cell!=null && cell.reachable() && cell.solid() && cell.type().equals("Stone"))
                placed=placeLadder(level,floor,layout.position(floor,x,z),data,false);
        }
        if(!placed) {
            var entry=layout.metadata.getAsJsonArray("entry_tile");
            var at=layout.position(floor,entry.get(0).getAsInt(),entry.get(1).getAsInt());
            placed=placeLadder(level,floor,at,data,false);
        }
        if(!placed) {
            // A visitor may have claimed the entrance cell with a placed object.
            // Search the same connected floor without replacing that object's space.
            var nearby=layout.cells.stream().filter(c->c.reachable() && c.solid())
                    .sorted(java.util.Comparator.comparingDouble(c->layout.distanceFromEntry(c.x(),c.z()))).toList();
            for(var cell:nearby) if(placeLadder(level,floor,layout.position(floor,cell.x(),cell.z()),data,false)) {
                placed=true;
                break;
            }
        }
        if(placed) level.players().stream().filter(player->MineFloorAddress.at(player.blockPosition()).equals(floor)).forEach(player->
                com.stardew.craft.network.GlobalHudMessagePayload.sendTo(player,net.minecraft.network.chat.Component.translatable("stardewcraft.mines.combat_exit")));
        return placed;
    }

    /** checkStoneForItems: skip one draw, decrement once, roll ladder, then share RNG with loot. */
    public static net.minecraft.util.RandomSource nodeDropRandom(ServerLevel level,ServerPlayer player,BlockPos pos) {
        if(level.dimension()!=ModMiningDimensions.STARDEW_MINING) return level.random;
        var floor=MineFloorAddress.at(pos);var manager=MineFloorDataManager.get(level);var data=manager.getFloorData(floor);
        if(data==null || data.getGenerationVersion()!=VERSION || !data.removeGeneratedStone(pos)) return level.random;
        manager.setFloorData(floor,data);
        var layout=OrdinaryMineLayout.load(level,floor);var o=layout.origin(floor);
        int x=pos.getX()-o.getX()-layout.tileX,z=pos.getZ()-o.getZ()-layout.tileZ;
        var r=StardewDeterministicRandom.createFromDoubles(StardewTimeManager.get().getAbsoluteDay(),level.getSeed()/2L,x*1000,z,floor.number()).asMinecraftSource();
        r.nextDouble();
        // Source checkStoneForItems uses the observing farmer's DailyLuck even when DustSpirit
        // destroys a stone with who=null. MC stores luck per player; use the nearest floor observer.
        ServerPlayer luckOwner=player;
        if(luckOwner==null) luckOwner=level.players().stream().filter(p->!p.isSpectator()&&MineFloorAddress.at(p.blockPosition()).equals(floor))
                .min(java.util.Comparator.comparingDouble(p->p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos)))).orElse(null);
        double chance=LadderProbabilityCalculator.calculateProbability(data.getStonesLeft(),player==null?0:PlayerStardewDataAPI.getLuckBuffLevel(player),
                luckOwner==null?0:PlayerStardewDataAPI.getDailyLuck(luckOwner),data.getEnemyCount(),player!=null && player.hasEffect(com.stardew.craft.effect.ModMobEffects.DWARF_STATUE_1.get()));
        if(!data.hasStoneLadderSpawned() && floor.number()!=120 && !data.isMonsterArea() && (player==null || !player.isCreative()) && (data.getStonesLeft()==0 || r.nextDouble()<chance)) {
            level.getServer().tell(new net.minecraft.server.TickTask(level.getServer().getTickCount()+1,()->{
                if(manager.getFloorData(floor)==data && !data.hasStoneLadderSpawned()) placeLadder(level,floor,pos,data);
            }));
        }
        return r;
    }
    public static boolean monsterKilled(ServerLevel level,ServerPlayer player,BlockPos pos) {
        if(level.dimension()!=ModMiningDimensions.STARDEW_MINING) return false;
        var floor=MineFloorAddress.at(pos);var data=MineFloorDataManager.get(level).getFloorData(floor);
        if(data==null || data.getGenerationVersion()!=VERSION) return false;
        if(floor.number()==120 || data.isMonsterArea()) return true;
        double chance=.15+(player.hasEffect(com.stardew.craft.effect.ModMobEffects.DWARF_STATUE_1.get())?.07:0);
        if(level.random.nextDouble()<chance) {
            var layout=OrdinaryMineLayout.load(level,floor);var o=layout.origin(floor);
            // Original normal floors use the kill tile, not a random nearby room or a ceiling.
            BlockPos p=new BlockPos(pos.getX(),o.getY()+layout.tileY,pos.getZ());
            var cell=layout.cell(p.getX()-o.getX()-layout.tileX,p.getZ()-o.getZ()-layout.tileZ);
            if(cell!=null && cell.type().equals("Stone")) placeLadder(level,floor,p,data,false);
        }
        return true;
    }
    public static void barrelBroken(ServerLevel level,BlockPos pos) {
        if(isRebuilding() || level.dimension()!=ModMiningDimensions.STARDEW_MINING) return;
        var floor=MineFloorAddress.at(pos);if(floor.number()<=0) return;
        var layout=OrdinaryMineLayout.load(level,floor);var o=layout.origin(floor);
        var cell=layout.cell(pos.getX()-o.getX()-layout.tileX,pos.getZ()-o.getZ()-layout.tileZ);
        if(cell!=null && cell.back()==257) OrdinaryMineProgress.get(level).breakPlatform(floor);
    }
    public static String cacheKey(int floor,BlockPos p) { return cacheKey(MineFloorAddress.normal(floor),p); }
    private static String cacheKey(MineFloorAddress floor,BlockPos p) { return floor.savedKey()+":"+p.getX()+","+p.getY()+","+p.getZ(); }
    public static void coalCacheOpened(ServerLevel level,BlockPos pos) {
        var floor=MineFloorAddress.at(pos);
        if(level.dimension()==ModMiningDimensions.STARDEW_MINING && floor.number()>0)
            OrdinaryMineProgress.get(level).emptyCache(cacheKey(floor,pos));
    }
    private static void restoreCoalCaches(ServerLevel level,MineFloorAddress floor,OrdinaryMineLayout layout) {
        if(floor.number()<=0) return;
        var progress=OrdinaryMineProgress.get(level);var origin=layout.origin(floor);
        for(BlockPos p:BlockPos.betweenClosed(origin,origin.offset(layout.size).offset(-1,-1,-1))) {
            var s=level.getBlockState(p);
            if(s.getBlock() instanceof MineCoalBackpackBlock block) {
                BlockPos main=block.findMainPos(level,p,s);
                if(main!=null && progress.cacheEmpty(cacheKey(floor,main))) level.setBlock(p,s.setValue(MineCoalBackpackBlock.OPEN,true),2);
            }
        }
        var data=MineFloorDataManager.get(level).getFloorData(floor);
        for(var cart:level.getEntitiesOfClass(com.stardew.craft.entity.minecart.CoalMinecartEntity.class,new AABB(net.minecraft.world.phys.Vec3.atLowerCornerOf(origin),net.minecraft.world.phys.Vec3.atLowerCornerOf(origin.offset(layout.size))))) {
            if(data!=null) cart.setMineGeneration(data.generationId());
            if(progress.cacheEmpty(cacheKey(floor,cart.blockPosition()))) cart.setLoaded(false);
        }
    }
    /**
     * A rebuild discards only loaded entities. A cart saved with the floor's chunks loads afterwards
     * and would sit on the new cart, swallowing clicks, so carts of an older build stay out.
     */
    public static boolean staleCoalCart(ServerLevel level,com.stardew.craft.entity.minecart.CoalMinecartEntity cart) {
        if(cart.mineGeneration()==null)
            return !level.getEntitiesOfClass(com.stardew.craft.entity.minecart.CoalMinecartEntity.class,cart.getBoundingBox(),
                    other->other!=cart && other.blockPosition().equals(cart.blockPosition())).isEmpty();
        var data=MineFloorDataManager.get(level).getFloorData(MineFloorAddress.at(cart.blockPosition()));
        return data==null || !cart.mineGeneration().equals(data.generationId());
    }
    @SubscribeEvent public static void coalCartLoaded(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if(event.loadedFromDisk() && event.getLevel() instanceof ServerLevel level && level.dimension()==ModMiningDimensions.STARDEW_MINING
                && event.getEntity() instanceof com.stardew.craft.entity.minecart.CoalMinecartEntity cart && staleCoalCart(level,cart))
            event.setCanceled(true);
    }
    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if(!(event.getLevel() instanceof ServerLevel level) || level.dimension()!=ModMiningDimensions.STARDEW_MINING || level.getGameTime()%20!=0) return;
        DangerousMines.checkOccupants(level);
        var floors=active.computeIfAbsent(level,k->new HashMap<>());
        var manager=MineFloorDataManager.get(level);
        // Register saved floors too, so a restart cannot leave unvisited floors immune to refresh.
        for(var f:manager.floorAddresses()) {
            if(f.number()<=0)continue;
            var data=manager.getFloorData(f);
            if(data!=null && data.getGenerationVersion()==VERSION) floors.putIfAbsent(f,level.getGameTime());
        }
        var deepest=OrdinaryMineProgress.get(level).deepestDisconnectedByWing(StardewTimeManager.get().getAbsoluteDay());
        for(var player:level.players()) {
            var floor=MineFloorAddress.at(player.blockPosition());
            deepest.merge(floor.wing(),floor.number(),Math::max);
            var data=manager.getFloorData(floor);
            if(data==null) continue;
            if(data.getGenerationVersion()==VERSION) {
                refreshRoomAppearance(level,floor,data);
                refreshShaleArchitecture(level,floor,data);
            }
            if(data.isMonsterArea() && data.getEnemyCount()==0) openCombatExit(level,floor,data,null);
        }
        for(var iterator=floors.entrySet().iterator();iterator.hasNext();) {
            var entry=iterator.next();var floor=entry.getKey();
            if(floor.number()>0 && floor.number()>deepest.getOrDefault(floor.wing(),0) && level.getGameTime()-entry.getValue()>40 && !occupied(level,floor)) {
                var data=manager.getFloorData(floor);if(data!=null) {data.setGenerationVersion(0);manager.setFloorData(floor,data);}
                iterator.remove();
            }
        }
    }
}
