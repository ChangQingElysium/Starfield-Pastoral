package com.stardew.craft.communitycenter;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.communitycenter.block.CinemaConcessionCabinetBlock;
import com.stardew.craft.communitycenter.block.CinemaConcessionCabinetBlock.Section;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.SlabType;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.FlooringBlock;
import com.stardew.craft.block.utility.SofaBlock;
import com.stardew.craft.block.utility.JojaCounterBlock;
import com.stardew.craft.communitycenter.block.CinemaCheckoutBlock;
import com.stardew.craft.communitycenter.block.CinemaLoungeTableBlock;
import com.stardew.craft.communitycenter.block.CinemaCraneBlock;
import com.stardew.craft.communitycenter.block.CinemaWainscotBlock;
import com.stardew.craft.communitycenter.block.CinemaCounterMachineBlock;
import com.stardew.craft.communitycenter.block.CinemaFoyerSignBlock;
import com.stardew.craft.communitycenter.block.CinemaFoyerSignBlock.Design;
import net.minecraft.core.Direction;
import com.stardew.craft.block.terrain.TerrainWorldUpgrade;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.communitycenter.state.FarmCinema.Site;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.event.InteriorPortalInteractionEvents;
import com.stardew.craft.festival.ActiveFestivalHandlers;
import com.stardew.craft.interior.door.DoorConnection;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Each town frontage leads to its own furnished foyer directly below the entrance chunks. */
@EventBusSubscriber(modid = "stardewcraft")
public enum CinemaAdmission {
    STORE(340018, Site.FORMER_STORE, "arcade_foyer", new BlockPos(100,-24,-30), new Vec3(109,66,-20.50)),
    CENTER(340019, Site.FORMER_COMMUNITY_CENTER, "timber_foyer", new BlockPos(45,-24,-63), new Vec3(54,67,-51.50));

    public final int portal;
    public final DoorConnection door;
    private final Site site;
    private final BlockPos origin;
    private final ResourceLocation template;
    private record Open(CinemaAdmission venue, UUID farm, long until) {}
    private static final Map<ServerPlayer, Open> opened = new WeakHashMap<>();

    private static final Map<ServerPlayer, Open> returnDoors = new WeakHashMap<>();

    CinemaAdmission(int portal, Site site, String template, BlockPos origin, Vec3 street) {
        this.portal = portal;
        this.site = site;
        this.origin = origin;
        this.template = new ResourceLocation("stardewcraft","cinema/" + template);
        this.door = new DoorConnection(street, Vec3.atLowerCornerOf(origin).add(9,2,14.90),1.85,-1,1,2);
    }

    public BlockPos origin() { return origin; }
    Site site() { return site; }

    public static CinemaAdmission forPortal(int portal) {
        return portal == STORE.portal ? STORE : portal == CENTER.portal ? CENTER : null;
    }

    public boolean hasVisit(ServerPlayer player) {
        return CinemaAuditorium.admitted(player, this);
    }

    public boolean needsExitQuestion(ServerPlayer player) {
        return hasVisit(player) && !CinemaAttendance.watched(player);
    }

    public boolean inside(ServerPlayer player) {
        var p = player.blockPosition();
        return player.level().dimension() == ModDimensions.STARDEW_VALLEY
                && p.getX() >= origin.getX() && p.getX() < origin.getX()+18
                && p.getZ() >= origin.getZ() && p.getZ() < origin.getZ()+16
                && p.getY() > origin.getY() && p.getY() < origin.getY()+6;
    }

    public static String boxOfficeClosure(ServerPlayer p) {
        var clock = StardewTimeManager.get();
        if (ActiveFestivalHandlers.isParticipant(p)) return "stardewcraft.cinema.festival";
        return clock.getCurrentTime() > 21*60 ? "stardewcraft.cinema.box_closed" : null;
    }

    private static String refusal(ServerPlayer player) {
        if (CinemaAttendance.watched(player)) return "stardewcraft.cinema.invite.week_complete";
        if (ActiveFestivalHandlers.isParticipant(player)) return "stardewcraft.cinema.festival";
        var minutes = StardewTimeManager.get().getCurrentTime();
        if (minutes < 9*60 || minutes > 21*60) return "stardewcraft.cinema.hours";
        if (player.getInventory().countItem(ModItems.MOVIE_TICKET.get()) == 0) return "stardewcraft.cinema.ticket_needed";
        return null;
    }

    public boolean canEnter(ServerPlayer player) {
        var pass = opened.get(player);
        return pass != null && pass.venue == this && player.level().dimension() == ModDimensions.STARDEW_VALLEY
                && pass.until >= player.level().getGameTime() && pass.farm.equals(CommunityCenterOwnership.progressKey(player.getUUID()))
                && CinemaBoxOfficeView.openSite(player) == site && refusal(player) == null && !CinemaScreenings.busyAtEntrance(player, this);
    }

    public BlockPos lobbyDoor() {
        return origin.offset(8, 1, 14);
    }

    public boolean lobbyDoorCell(BlockPos pos) {
        return pos.getZ() == origin.getZ()+14 && pos.getX() >= origin.getX()+8 && pos.getX() <= origin.getX()+9
                && pos.getY() >= origin.getY()+1 && pos.getY() <= origin.getY()+2;
    }

    public boolean returnDoorOpen(ServerPlayer player) {
        var pass = returnDoors.get(player);
        if (pass == null || pass.venue != this) return false;
        double distance = Math.min(player.position().distanceToSqr(door.inside()), player.position().distanceToSqr(door.outside()));
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY || distance > 25
                || player.level().getGameTime() > pass.until && distance > 2.25
                || !pass.farm.equals(CommunityCenterOwnership.progressKey(player.getUUID()))) {
            returnDoors.remove(player);
            return false;
        }
        return true;
    }

    private void openReturn(ServerPlayer player, int ticks) {
        returnDoors.put(player, new Open(this, CommunityCenterOwnership.progressKey(player.getUUID()), player.level().getGameTime()+ticks));
    }

    public static BlockState lobbyCollision(ServerPlayer player, BlockPos pos, BlockState state) {
        if (!state.is(ModBlocks.SHOP_GLASS_DOOR.get()) || player.level().dimension() != ModDimensions.STARDEW_VALLEY) return state;
        for (var venue : values()) {
            if (venue.lobbyDoorCell(pos)) return state.setValue(DoorBlock.OPEN, venue.returnDoorOpen(player) || venue.canEnter(player));
        }
        return state;
    }

    // The portal is two blocks tall. Continue the two wall courses behind its lintel,
    // including in previously generated foyers where the door pair already exists.
    private static void finishLobbyExit(ServerLevel level, BlockPos base) {
        for (int y = 2; y <= 3; y++) {
            var left = base.offset(0, y, 1);
            var panel = level.getBlockState(left.west());
            if (!panel.is(ModBlocks.CINEMA_FOYER_WAINSCOT.get()) || panel != level.getBlockState(left.east(2))) continue;
            for (var pos : java.util.List.of(left, left.east())) {
                if (level.isEmptyBlock(pos)) level.setBlock(pos, panel, 2);
            }
        }
    }

    void finishLobby(ServerLevel level) {
        var base = lobbyDoor();
        finishLobbyExit(level, base);
        if (serviceLayout(level)) {
            // Only repair the relocated counter's unoccupied half, preserving the route and facing.
            var main = origin.offset(6, 2, 1);
            var fountain = level.getBlockState(main);
            if (fountain.is(ModBlocks.CINEMA_SODA_FOUNTAIN.get())
                    && fountain.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN
                    && fountain.getValue(MapDecorStaticBlock.FACING) == Direction.SOUTH
                    && level.isEmptyBlock(main.west())) {
                level.setBlock(main.west(), fountain.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION), 2);
            }
        }
        // Only install the double door when all four cells are free.
        for (var pos : BlockPos.betweenClosed(base, base.offset(1,1,0)))
            if (!level.isEmptyBlock(pos)) return;
        for (int x = 0; x < 2; x++) {
            var state = ModBlocks.SHOP_GLASS_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH)
                    .setValue(DoorBlock.HINGE, x == 0 ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT);
            int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
            level.setBlock(base.east(x), state, flags);
            level.setBlock(base.east(x).above(), state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), flags);
        }
    }

    public boolean replacesStore(ServerPlayer player) {
        return this == STORE && player.level().dimension() == ModDimensions.STARDEW_VALLEY
                && CinemaBoxOfficeView.openSite(player) == site;
    }

    private BlockPos checkout(int z) {
        return origin.offset(this == STORE ? 4 : 14, 2, z);
    }

    boolean serviceLayout(net.minecraft.world.level.BlockGetter level) {
        var cornerstone = level.getBlockState(origin);
        return cornerstone.is(Blocks.WAXED_OXIDIZED_CUT_COPPER_SLAB) && cornerstone.getValue(SlabBlock.TYPE) == SlabType.DOUBLE;
    }

    private BlockPos servicePoint(ServerLevel level, int station) {
        if (!serviceLayout(level)) return checkout(station);
        return origin.offset(this == STORE ? 11 - station : station, 2, 4);
    }

    BlockPos register(ServerLevel level) {
        return servicePoint(level, this == STORE ? 5 : 7);
    }

    boolean isConcessionPoint(ServerLevel level, BlockPos pos) {
        if (!pos.equals(servicePoint(level, 5)) && !pos.equals(servicePoint(level, 6)) && !pos.equals(servicePoint(level, 7))) return false;
        var fixture = level.getBlockState(pos);
        return fixture.is(ModBlocks.CINEMA_CONCESSION.get())
                || (pos.equals(register(level)) && fixture.is(ModBlocks.CINEMA_CHECKOUT_REGISTER.get()));
    }

    boolean serves(ServerPlayer buyer, BlockPos pos) {
        return inside(buyer) && !buyer.isSpectator() && isConcessionPoint(buyer.serverLevel(), pos)
                && PortEntities.canInteractWithBlock(buyer, pos, 0) && CinemaBoxOfficeView.openSite(buyer) == site;
    }

    private void furnishOldCounter(ServerLevel level) {
        var slab = this == STORE ? Blocks.SMOOTH_QUARTZ_SLAB : Blocks.SPRUCE_SLAB;
        for (boolean pizza : new boolean[]{false, true}) {
            var pos = checkout(pizza ? 5 : 7);
            if (!stockStand(level, pos)) continue;
            var top = level.getBlockState(pos);
            // Previous foyers have an ordinary bottom slab. Also recognize the raised
            // sample pedestal by its exact block pair when updating a development save.
            var above = level.getBlockState(pos.above());
            if (top == slab.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                    net.minecraft.world.level.block.state.properties.SlabType.DOUBLE)
                    && above.is(ModBlocks.CINEMA_CONCESSION.get())
                    && above.getValue(com.stardew.craft.communitycenter.block.CinemaConcessionBlock.PIZZA) == pizza) {
                level.removeBlock(pos.above(), false);
            } else if (top != slab.defaultBlockState() || !above.isAir()) continue;
            level.setBlockAndUpdate(pos, ModBlocks.CINEMA_CONCESSION.get().defaultBlockState()
                    .setValue(com.stardew.craft.communitycenter.block.CinemaConcessionBlock.PIZZA, pizza)
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,
                            this == STORE ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST));
        }
    }

    public BlockPos craneOrigin(net.minecraft.world.level.BlockGetter level) {
        if (serviceLayout(level)) return origin.offset(2, 1, 6);
        return oldCraneOrigin();
    }

    private BlockPos oldCraneOrigin() {
        return origin.offset(this == STORE ? 12 : 3, 1, 13);
    }

    private void furnishCrane(ServerLevel level) {
        var root = oldCraneOrigin();
        var block = ModBlocks.CINEMA_CRANE.get();
        // Both numbering schemes can be present after an interrupted upgrade.
        // Check the playable footprint before converting anything in an existing lobby.
        for (int cell = 0; cell < CinemaCraneBlock.COMPACT_CELLS; cell++) {
            var offset = CinemaCraneBlock.offset(cell, Direction.NORTH);
            var found = level.getBlockState(root.offset(offset));
            if (found.is(block)) found = found.setValue(CinemaCraneBlock.JOJA,false);
            int legacy = CinemaCraneBlock.COMPACT_CELLS + offset.getX() + 3 * offset.getZ() + 6 * offset.getY();
            if (!found.isAir() && found != block.defaultBlockState().setValue(CinemaCraneBlock.CELL, cell)
                    && found != block.defaultBlockState().setValue(CinemaCraneBlock.CELL, legacy)) return;
        }
        for (int cell = 0; cell < CinemaCraneBlock.COMPACT_CELLS; cell++) {
            var pos = root.offset(CinemaCraneBlock.offset(cell, Direction.NORTH));
            var state = block.defaultBlockState().setValue(CinemaCraneBlock.CELL, cell).setValue(CinemaCraneBlock.JOJA,this == CENTER);
            if (level.getBlockState(pos) != state) level.setBlockAndUpdate(pos, state);
        }
        var stockBase = this == STORE ? Blocks.POLISHED_BLACKSTONE : Blocks.DARK_OAK_PLANKS;
        var panel = ModBlocks.CINEMA_FOYER_WAINSCOT.get().defaultBlockState().setValue(CinemaWainscotBlock.JOJA,this == CENTER);
        for (int x=-1;x<=2;x++) {
            var backing=root.offset(x,0,2);
            if (level.getBlockState(backing).is(stockBase)) level.setBlock(backing,panel,2);
        }
        for (int index = 2; index < CinemaCraneBlock.WIDE_CELLS; index += 3) {
            int legacy = CinemaCraneBlock.COMPACT_CELLS + index;
            var pos = root.offset(CinemaCraneBlock.offset(legacy, Direction.NORTH));
            if (level.getBlockState(pos) == block.defaultBlockState().setValue(CinemaCraneBlock.CELL, legacy)) {
                level.removeBlock(pos, false);
            }
        }
    }

    private void installFoyerFloor(ServerLevel level, boolean originalLayout) {
        boolean store = this == STORE;
        var finish = ModBlocks.FLOORING_BLOCK.get().defaultBlockState()
                .setValue(FlooringBlock.STYLE, store ? FlooringBlock.CINEMA_COMMUNITY : FlooringBlock.CINEMA_JOJA);
        var previous = (store ? ModBlocks.CINEMA_FOYER_TERRAZZO : ModBlocks.CINEMA_FOYER_GLAZED_TILE).get();
        var field = store ? Blocks.POLISHED_ANDESITE : Blocks.SPRUCE_PLANKS;
        var trim = store ? Blocks.POLISHED_BLACKSTONE : Blocks.DARK_OAK_PLANKS;
        for (int z = 1; z <= 14; z++) {
            for (int x = 1; x <= 16; x++) {
                var pos = origin.offset(x, 0, z);
                var expected = (x == 1 || x == 16 || z == 1 || z == 14) ? trim : field;
                var current = level.getBlockState(pos);
                if (current.is(previous) || (originalLayout && current.is(expected))) level.setBlock(pos, finish, 2);
            }
        }
        level.setBlock(origin, Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState(), 2);
    }

    private void installDoorWainscot(ServerLevel level) {
        boolean store = this == STORE;
        var finish = ModBlocks.CINEMA_FOYER_WAINSCOT.get().defaultBlockState().setValue(CinemaWainscotBlock.JOJA, !store);
        var base = store ? Blocks.POLISHED_BLACKSTONE : Blocks.DARK_OAK_PLANKS;
        var inner = store ? Blocks.BLUE_WOOL : Blocks.RED_WOOL;
        var outer = store ? Blocks.CYAN_WOOL : Blocks.RED_TERRACOTTA;
        var front = store ? Blocks.CYAN_WOOL : Blocks.RED_WOOL;
        for (int jambX : new int[]{7, 10}) {
            int returnX = jambX == 7 ? 6 : 11;
            var jamb = origin.offset(jambX, 1, 0);
            var corner = origin.offset(returnX, 1, 1);
            if (level.getBlockState(jamb).is(base)) level.setBlock(jamb, finish, 2);
            if (level.getBlockState(jamb.south()).is(inner)) level.setBlock(jamb.south(), finish, 2);
            if (level.getBlockState(corner).is(outer)) level.setBlock(corner, finish, 2);
            if (level.getBlockState(corner.south()).is(front)) level.setBlock(corner.south(), finish, 2);
        }
        level.setBlock(origin, Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState(), 2);
    }

    private boolean installFoyerRunner(ServerLevel level) {
        var room = level.getStructureManager().get(template).orElse(null);
        if (room == null) return false;
        var floor = ModBlocks.FLOORING_BLOCK.get();
        var previous = floor.defaultBlockState().setValue(FlooringBlock.STYLE,
                this == STORE ? FlooringBlock.CINEMA_COMMUNITY : FlooringBlock.CINEMA_JOJA);
        var stripe = this == STORE ? Blocks.CYAN_CARPET : Blocks.RED_CARPET;
        var border = this == STORE ? Blocks.LIGHT_GRAY_CARPET : Blocks.BROWN_CARPET;
        for (var cell : room.filterBlocks(origin, new StructurePlaceSettings(), floor)) {
            var pos = cell.pos();
            int x = pos.getX() - origin.getX();
            int z = pos.getZ() - origin.getZ();
            boolean middle = x == 8 || x == 9;
            if (pos.getY() != origin.getY() || x < 7 || x > 10 || z < 1 || z > 14 || (!middle && z < 3)) continue;
            var current = level.getBlockState(pos);
            if (current != previous && current != cell.state()) continue;
            var cover = level.getBlockState(pos.above());
            if (z < 3 ? !cover.isAir() : !cover.is(middle ? stripe : border)) continue;
            if (current != cell.state()) level.setBlock(pos, cell.state(), 2);
            if (z >= 3) level.removeBlock(pos.above(), false);
        }
        level.setBlock(origin, Blocks.TERRACOTTA.defaultBlockState(), 2);
        return true;
    }

    private void installWaitingRug(ServerLevel level) {
        boolean store = this == STORE;
        var previous = ModBlocks.FLOORING_BLOCK.get().defaultBlockState().setValue(FlooringBlock.STYLE,
                store ? FlooringBlock.CINEMA_COMMUNITY : FlooringBlock.CINEMA_JOJA);
        int style = store ? FlooringBlock.COMMUNITY_RUG : FlooringBlock.JOJA_RUG;
        for (int column = 0; column < 7; column++) {
            for (int row = 0; row < 4; row++) {
                var pos = origin.offset(1 + column, 0, 9 + row);
                if (level.getBlockState(pos) == previous) {
                    level.setBlock(pos, previous.setValue(FlooringBlock.STYLE, style + column)
                            .setValue(FlooringBlock.PART, row), 2);
                }
            }
        }
        // The old planter stood on the southwest corner. Move only the stock pair.
        var stand = origin.offset(2, 1, 12);
        var pedestal = level.getBlockState(stand);
        boolean stockPedestal = store ? pedestal.is(Blocks.CHISELED_STONE_BRICKS)
                : pedestal.is(Blocks.COMPOSTER) && pedestal.getValue(ComposterBlock.LEVEL) >= 7;
        var plant = ModBlocks.POTTED_PLANT_2.get().defaultBlockState()
                .setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.MAIN)
                .setValue(MapDecorStaticBlock.FACING, Direction.SOUTH);
        var dest = stand.south();
        if (stockPedestal && level.getBlockState(stand.above()) == plant
                && level.isEmptyBlock(dest) && level.isEmptyBlock(dest.above()) && level.isEmptyBlock(dest.above(2))
                && level.isEmptyBlock(stand.above(2))) {
            level.setBlock(dest, pedestal, 2);
            MapDecorStaticBlock.replaceStructureCell(level, dest.above(), plant, 2);
            MapDecorStaticBlock.replaceStructureCell(level, stand.above(), Blocks.AIR.defaultBlockState(), 2);
            level.removeBlock(stand, false);
        }
        var counterEnd = origin.offset(4, 1, 9);
        if (store && level.getBlockState(counterEnd).is(Blocks.CYAN_TERRACOTTA)
                && level.getBlockState(counterEnd.above()) == Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState()
                && level.isEmptyBlock(counterEnd.above(2))) {
            level.removeBlock(counterEnd.above(), false);
            level.removeBlock(counterEnd, false);
        }
        level.setBlock(origin, Blocks.ORANGE_TERRACOTTA.defaultBlockState(), 2);
    }

    private void installMenuBoard(ServerLevel level) {
        boolean store = this == STORE;
        Direction facing = store ? Direction.EAST : Direction.WEST;
        var root = origin.offset(store ? 1 : 16, 5, store ? 5 : 6);
        var end = root.relative(facing.getClockWise());
        var wall = store ? Blocks.SMOOTH_SANDSTONE : Blocks.WHITE_TERRACOTTA;
        if (level.isEmptyBlock(root) && level.isEmptyBlock(end)
                && level.getBlockState(root.relative(facing.getOpposite())).is(wall)
                && level.getBlockState(end.relative(facing.getOpposite())).is(wall)) {
            var board = ModBlocks.CINEMA_MENU_BOARD.get().defaultBlockState().setValue(MapDecorStaticBlock.FACING, facing);
            level.setBlock(root, board, 2);
            level.setBlock(end, board.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION), 2);
        }
        level.setBlock(origin, Blocks.YELLOW_TERRACOTTA.defaultBlockState(), 2);
    }

    private void installSodaFountain(ServerLevel level) {
        boolean store = this == STORE;
        Direction facing = store ? Direction.EAST : Direction.WEST;
        var root = origin.offset(store ? 1 : 16, 2, store ? 5 : 6);
        var end = root.relative(facing.getClockWise());
        if (level.isEmptyBlock(root) && level.isEmptyBlock(end)
                && level.isEmptyBlock(root.below()) && level.isEmptyBlock(end.below())
                && level.getBlockState(root.below(2)).is(ModBlocks.FLOORING_BLOCK.get())
                && level.getBlockState(end.below(2)).is(ModBlocks.FLOORING_BLOCK.get())) {
            for (var pos : new BlockPos[]{root, end}) {
                var counter = store ? ModBlocks.SPRUCE_COUNTER.get().defaultBlockState().setValue(MapDecorStaticBlock.FACING, facing)
                        : ModBlocks.JOJA_COUNTER.get().defaultBlockState().setValue(JojaCounterBlock.CONNECTIONS,
                                JojaCounterBlock.connectionBit(pos.equals(root) ? facing.getClockWise() : facing.getCounterClockWise()));
                level.setBlock(pos.below(), counter, 3);
            }
            var machine = ModBlocks.CINEMA_SODA_FOUNTAIN.get().defaultBlockState().setValue(MapDecorStaticBlock.FACING, facing)
                    .setValue(CinemaCounterMachineBlock.JOJA, !store);
            level.setBlock(root, machine, 2);
            level.setBlock(end, machine.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION), 2);
        }
        level.setBlock(origin, Blocks.BROWN_TERRACOTTA.defaultBlockState(), 2);
    }

    private void installCountertopAppliance(ServerLevel level, int z, BlockState appliance) {
        boolean store = this == STORE;
        Direction facing = store ? Direction.EAST : Direction.WEST;
        var root = origin.offset(store ? 1 : 16, 2, z);
        var stand = root.below();
        if (level.getBlockState(stand.below()).is(ModBlocks.FLOORING_BLOCK.get())
                && level.isEmptyBlock(stand) && level.isEmptyBlock(root) && level.isEmptyBlock(root.above())) {
            var counter = store ? ModBlocks.SPRUCE_COUNTER.get().defaultBlockState().setValue(MapDecorStaticBlock.FACING, facing)
                    : Block.updateFromNeighbourShapes(ModBlocks.JOJA_COUNTER.get().defaultBlockState(), level, stand);
            level.setBlock(stand, counter, 3);
            var machine = appliance.setValue(MapDecorStaticBlock.FACING, facing);
            level.setBlock(root, machine, 2);
            level.setBlock(root.above(), machine.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION), 2);
        }
    }

    private void installWallSign(ServerLevel level, int x, int z, Direction facing, Block backing, Design design) {
        var pos = origin.offset(x, 4, z);
        if (level.isEmptyBlock(pos) && level.getBlockState(pos.relative(facing.getOpposite())).is(backing)) {
            level.setBlock(pos, ModBlocks.CINEMA_FOYER_SIGN.get().defaultBlockState()
                    .setValue(CinemaFoyerSignBlock.FACING, facing).setValue(CinemaFoyerSignBlock.DESIGN, design), 2);
        }
    }

    private boolean stockStand(ServerLevel level, BlockPos pos) {
        boolean store = this == STORE;

        BlockState stand = store ? Blocks.CYAN_TERRACOTTA.defaultBlockState()
                : Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, Direction.UP);
        return level.getBlockState(pos.below()) == stand;
    }

    private boolean checkoutMount(ServerLevel level, BlockPos pos) {
        return stockStand(level, pos) && level.isEmptyBlock(pos.above());
    }

    private void installCheckout(ServerLevel level) {
        boolean store = this == STORE;
        Direction staff = store ? Direction.WEST : Direction.EAST;
        var slab = (store ? Blocks.SMOOTH_QUARTZ_SLAB : Blocks.SPRUCE_SLAB).defaultBlockState();
        var supplies = checkout(store ? 8 : 4);
        if (checkoutMount(level, supplies) && level.getBlockState(supplies) == slab) {
            level.setBlock(supplies, ModBlocks.CINEMA_CHECKOUT_SUPPLIES.get().defaultBlockState()
                    .setValue(CinemaCheckoutBlock.FACING, staff), 2);
        }
        var right = checkout(store ? 5 : 7);
        var middle = checkout(6);
        var oldSample = ModBlocks.CINEMA_CONCESSION.get().defaultBlockState()
                .setValue(com.stardew.craft.communitycenter.block.CinemaConcessionBlock.PIZZA, store)
                .setValue(CinemaCheckoutBlock.FACING, staff.getOpposite());
        var rightState = level.getBlockState(right);
        if (checkoutMount(level, right) && checkoutMount(level, middle)
                && (rightState == slab || rightState == oldSample) && level.getBlockState(middle) == slab) {
            level.setBlock(middle, oldSample, 2);
            level.setBlock(right, ModBlocks.CINEMA_CHECKOUT_REGISTER.get().defaultBlockState()
                    .setValue(CinemaCheckoutBlock.FACING, staff), 2);
        }
    }

    private void installSnackRack(ServerLevel level) {
        boolean store = this == STORE;
        var end = checkout(store ? 4 : 3);
        var inner = store ? end.west() : end.east();
        var slab = (store ? Blocks.SMOOTH_QUARTZ_SLAB : Blocks.SPRUCE_SLAB).defaultBlockState();
        if (!stockStand(level, end) || !level.getBlockState(inner.below()).is(store ? Blocks.CYAN_TERRACOTTA : Blocks.TERRACOTTA)
                || level.getBlockState(inner) != slab || level.getBlockState(end) != slab
                || !level.isEmptyBlock(inner.above()) || !level.isEmptyBlock(end.above())) return;
        var rack = ModBlocks.CINEMA_SNACK_RACK.get().defaultBlockState().setValue(CinemaCounterMachineBlock.JOJA, !store)
                .setValue(MapDecorStaticBlock.FACING, Direction.NORTH);
        level.setBlock(store ? inner : end, rack, 2);
        level.setBlock(store ? end : inner, rack.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION), 2);
    }

    private void furnishWaitingChairs(ServerLevel level) {
        boolean store = this == STORE;
        var old = store ? Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(
                net.minecraft.world.level.block.StairBlock.FACING, Direction.EAST)
                : ModBlocks.WALNUT_CHAIR.get().defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.WEST);
        var oldTop = store ? Blocks.AIR.defaultBlockState() : old.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
        var chair = ModBlocks.SOFA.get().defaultBlockState().setValue(SofaBlock.COLOR, 15);
        var upperSeat = origin.offset(store ? 14 : 13, 1, 10);
        for (int index = 0; index < 2; index++) {
            var source = upperSeat.south(index);
            var target = upperSeat.south(index * 2);
            if (level.getBlockState(source) != old || level.getBlockState(source.above()) != oldTop) continue;
            if (index == 1) {
                var stock = store ? Blocks.POLISHED_ANDESITE_SLAB.defaultBlockState() : Blocks.AIR.defaultBlockState();
                if (level.getBlockState(target) != stock || !level.isEmptyBlock(target.above())) continue;
                MapDecorStaticBlock.replaceStructureCell(level, source.above(), Blocks.AIR.defaultBlockState(), 2);
                MapDecorStaticBlock.replaceStructureCell(level, source, Blocks.AIR.defaultBlockState(), 2);
            }
            var seat = chair.setValue(SofaBlock.FACING, index == 0 ? Direction.WEST : Direction.NORTH);
            MapDecorStaticBlock.replaceStructureCell(level, target, seat, 2);
            if (index == 0 && !store) MapDecorStaticBlock.replaceStructureCell(level, target.above(), Blocks.AIR.defaultBlockState(), 2);
        }
    }

    private void furnishLoungeTable(ServerLevel level) {
        boolean community = this == STORE;
        var pos = community ? origin.offset(14, 1, 9) : origin.offset(12, 1, 12);
        var oldBase = community ? Blocks.POLISHED_ANDESITE_SLAB : Blocks.DARK_OAK_FENCE;
        var oldTop = community ? Blocks.AIR : Blocks.DARK_OAK_PRESSURE_PLATE;
        if (level.getBlockState(pos) != oldBase.defaultBlockState()
                || level.getBlockState(pos.above()) != oldTop.defaultBlockState()) return;

        if (!community) level.removeBlock(pos.above(), false);
        level.setBlock(pos, ModBlocks.CINEMA_LOUNGE_TABLE.get().defaultBlockState()
                .setValue(CinemaLoungeTableBlock.FACING, community ? Direction.EAST : Direction.NORTH)
                .setValue(CinemaLoungeTableBlock.JOJA, !community), 3);
    }

    private void installCabinets(ServerLevel level) {
        boolean community = this == STORE;
        var cabinet = ModBlocks.CINEMA_CONCESSION_CABINET.get().defaultBlockState()
                .setValue(CinemaConcessionCabinetBlock.COMMUNITY, community)
                .setValue(CinemaConcessionCabinetBlock.FACING, community ? Direction.EAST : Direction.WEST);
        var oldBarrel = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
        var empty = new BarrelBlockEntity(BlockPos.ZERO, oldBarrel).saveWithoutMetadata();
        var previous = community ? Blocks.CYAN_TERRACOTTA.defaultBlockState() : oldBarrel;
        int first = community ? 4 : 3;
        Section[] sections = {Section.BEND, Section.RUN, Section.DISPLAY, Section.RUN, Section.END};
        for (int i = 0; i < sections.length; i++) {
            var pos = checkout(first + i).below();
            if (level.getBlockState(pos) != previous) continue;
            if (!community && !(level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel
                    && barrel.saveWithoutMetadata().equals(empty))) continue;
            level.setBlock(pos, cabinet.setValue(CinemaConcessionCabinetBlock.SECTION, sections[i]), Block.UPDATE_CLIENTS);
        }
        var across = cabinet.setValue(CinemaConcessionCabinetBlock.FACING, Direction.SOUTH);
        int endX = community ? 2 : 15;
        int cornerX = community ? 4 : 14;
        var oldReturn = community ? Blocks.CYAN_TERRACOTTA : Blocks.TERRACOTTA;
        for (int x = endX; x != cornerX; x += Integer.signum(cornerX - endX)) {
            var pos = origin.offset(x, 1, first);
            if (level.getBlockState(pos) == oldReturn.defaultBlockState()) {
                level.setBlock(pos, across.setValue(CinemaConcessionCabinetBlock.SECTION, x == endX ? Section.END : Section.RUN),
                        Block.UPDATE_CLIENTS);
            }
        }
        level.setBlock(origin, Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.DOUBLE), Block.UPDATE_CLIENTS);
    }

    private boolean prepare(ServerLevel level) {
        var last = origin.offset(17,6,15);
        if (!level.hasChunksAt(origin, last)) return false;
        if (serviceLayout(level)) return true;
        var marker = level.getBlockState(origin);
        if (marker.is(Blocks.WAXED_CUT_COPPER) || marker.is(Blocks.WAXED_EXPOSED_CUT_COPPER)) {
            installFoyerFloor(level, marker.is(Blocks.WAXED_CUT_COPPER));
        }
        if (level.getBlockState(origin).is(Blocks.WAXED_WEATHERED_CUT_COPPER)) {
            installDoorWainscot(level);
        }
        if (level.getBlockState(origin).is(Blocks.WAXED_OXIDIZED_CUT_COPPER) && !installFoyerRunner(level)) return false;
        if (level.getBlockState(origin).is(Blocks.TERRACOTTA)) installWaitingRug(level);
        if (level.getBlockState(origin).is(Blocks.ORANGE_TERRACOTTA)) installMenuBoard(level);
        if (level.getBlockState(origin).is(Blocks.YELLOW_TERRACOTTA)) installSodaFountain(level);
        if (level.getBlockState(origin).is(Blocks.BROWN_TERRACOTTA)) {
            installCountertopAppliance(level, this == STORE ? 7 : 4, ModBlocks.CINEMA_POPCORN_MACHINE.get().defaultBlockState()
                    .setValue(CinemaCounterMachineBlock.JOJA, this != STORE));
            level.setBlock(origin, Blocks.WAXED_COPPER_BLOCK.defaultBlockState(), 2);
        }
        if (level.getBlockState(origin).is(Blocks.WAXED_COPPER_BLOCK)) {
            installCountertopAppliance(level, this == STORE ? 4 : 7, ModBlocks.CINEMA_DISPLAY_COOLER.get().defaultBlockState());
            level.setBlock(origin, Blocks.WAXED_EXPOSED_COPPER.defaultBlockState(), 2);
        }
        if (level.getBlockState(origin).is(Blocks.WAXED_EXPOSED_COPPER)) {
            if (this == STORE) {
                installWallSign(level, 2, 3, Direction.EAST, Blocks.POLISHED_ANDESITE, Design.REEL_ARROW);
            } else {
                installWallSign(level, 16, 7, Direction.WEST, Blocks.WHITE_TERRACOTTA, Design.BRAND_PLAQUE);
                installWallSign(level, 15, 8, Direction.WEST, Blocks.STRIPPED_SPRUCE_WOOD, Design.SODA_LIGHT);
            }
            level.setBlock(origin, Blocks.WAXED_WEATHERED_COPPER.defaultBlockState(), 2);
        }
        if (level.getBlockState(origin).is(Blocks.WAXED_WEATHERED_COPPER)) {
            furnishOldCounter(level);
            installCheckout(level);
            level.setBlock(origin, Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState(), 2);
        }
        if (level.getBlockState(origin).is(Blocks.WAXED_OXIDIZED_COPPER)) {
            installSnackRack(level);
            level.setBlock(origin, Blocks.WAXED_CUT_COPPER_STAIRS.defaultBlockState(), 2);
        }
        if (this == STORE && level.getBlockState(origin).is(Blocks.WAXED_CUT_COPPER_STAIRS)) {
            var end = origin.offset(2, 2, 4);
            if (level.getBlockState(end.below()).is(Blocks.CYAN_TERRACOTTA)
                    && level.getBlockState(end) == Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState()
                    && level.isEmptyBlock(end.above())) {
                level.setBlock(end, ModBlocks.CINEMA_PLANTED_COUNTER.get().defaultBlockState()
                        .setValue(CinemaCheckoutBlock.FACING, Direction.EAST), 2);
            }
            level.setBlock(origin, Blocks.WAXED_EXPOSED_CUT_COPPER_STAIRS.defaultBlockState(), 2);
        }
        if (level.getBlockState(origin).is(this == STORE ? Blocks.WAXED_EXPOSED_CUT_COPPER_STAIRS : Blocks.WAXED_CUT_COPPER_STAIRS)) {
            furnishWaitingChairs(level);
            level.setBlock(origin, Blocks.WAXED_WEATHERED_CUT_COPPER_STAIRS.defaultBlockState(), 2);
        }
        if (level.getBlockState(origin).is(Blocks.WAXED_WEATHERED_CUT_COPPER_STAIRS)) {
            furnishLoungeTable(level);
            level.setBlock(origin, Blocks.WAXED_OXIDIZED_CUT_COPPER_STAIRS.defaultBlockState(), 2);
        }
        if (level.getBlockState(origin).is(Blocks.WAXED_OXIDIZED_CUT_COPPER_STAIRS)) {
            furnishCrane(level);
            CinemaAuditorium.installDoors(level,this);
            if (level.players().stream().noneMatch(this::inside)) {
                CinemaFoyerShell.upgrade(level, origin, template.getPath().substring("cinema/".length()));
                level.setBlock(origin, Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.DOUBLE), 2);
            }
            marker = level.getBlockState(origin);
            if (marker.is(Blocks.WAXED_OXIDIZED_CUT_COPPER_STAIRS)) return true;
        }
        if ((marker.is(Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB)
                || marker.is(Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB))
                && marker.getValue(net.minecraft.world.level.block.SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE) {
            if (marker.is(Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB)
                    && level.players().stream().noneMatch(this::inside)) installCabinets(level);
            furnishCrane(level);
            if (level.getBlockState(origin).is(Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB)
                    && level.players().stream().noneMatch(this::inside)
                    && CinemaFoyerShell.relocate(level, origin, template.getPath().substring("cinema/".length()))) {
                level.setBlock(origin, Blocks.WAXED_OXIDIZED_CUT_COPPER_SLAB.defaultBlockState()
                        .setValue(SlabBlock.TYPE, SlabType.DOUBLE), Block.UPDATE_CLIENTS);
            }
            CinemaAuditorium.installDoors(level, this);
            return true;
        }
        var room = level.getStructureManager().get(template).orElse(null);
        if (room == null) return false;
        var fill = ModBlocks.DIRT.get().defaultBlockState();
        for (var p : BlockPos.betweenClosed(origin,last)) {
            var found = level.getBlockState(p);
            if (found != fill && found != TerrainWorldUpgrade.varied(fill, level.getSeed(), p)) return false;
        }
        return room.placeInWorld(level, origin, origin, new StructurePlaceSettings().setKnownShape(true), level.random, 2);
    }

    public boolean open(ServerPlayer player) {
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY
                || player.position().distanceToSqr(door.outside()) > 36 || CinemaBoxOfficeView.openSite(player) != site) return false;
        if (ServerCutsceneTracker.isActive(player.getUUID()) || player.isSpectator()) return true;
        if (CinemaScreenings.busyAtEntrance(player, this)) {
            var notice = new com.stardew.craft.network.payload.CinemaReadingPayload(UUID.randomUUID(), "MovieTheater_CurrentlyShowing", -1);
            com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, notice);
            return true;
        }
        String message = refusal(player);
        if (message != null) { ObjectDialogueService.show(player, message); return true; }
        if (!prepare(player.serverLevel())) { ObjectDialogueService.show(player,"stardewcraft.cinema.unavailable"); return true; }
        finishLobby(player.serverLevel());
        int film = com.stardew.craft.communitycenter.block.CinemaPosterBlock.movie(player, false);
        if (CinemaReel.load(player.server, film).isEmpty()) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("stardewcraft.cinema.show.unavailable"), true);
            return true;
        }
        opened.put(player, new Open(this, CommunityCenterOwnership.progressKey(player.getUUID()), player.level().getGameTime()+400));
        return true;
    }

    public void crossed(ServerPlayer player, boolean entering) {
        opened.remove(player);
        openReturn(player, 12);
        if (entering) {
            var inventory = player.getInventory();
            for (int slot=0; slot<inventory.getContainerSize(); slot++) {
                if (inventory.getItem(slot).is(ModItems.MOVIE_TICKET.get())) {
                    inventory.removeItem(slot, 1);
                    inventory.setChanged();
                    player.inventoryMenu.broadcastChanges();
                    break;
                }
            }
            CinemaAuditorium.recordEntry(player, this);
            CinemaInvitations.entered(player, this);
            InteriorPortalInteractionEvents.markInteriorEnter(player);
        } else {
            CinemaInvitations.departed(player, this);
            CinemaAuditorium.leave(player);
            InteriorPortalInteractionEvents.clearInteriorState(player);
        }
        player.getPersistentData().putLong("stardewcraft_last_portal_tick", player.level().getGameTime());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().dimension() != ModDimensions.STARDEW_VALLEY) return;
        var b = event.getPos();
        if (!(event.getEntity() instanceof ServerPlayer p)) {
            if (event.getLevel().getBlockState(b).is(ModBlocks.SHOP_GLASS_DOOR.get())
                    && (STORE.lobbyDoorCell(b) || CENTER.lobbyDoorCell(b))) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
            return;
        }
        for (var venue : values()) {
            if (venue.inside(p) && venue.lobbyDoorCell(b) && PortEntities.canInteractWithBlock(p, b, 0)
                    && p.level().getBlockState(b).is(ModBlocks.SHOP_GLASS_DOOR.get())) {
                boolean open = !venue.returnDoorOpen(p);
                if (open) venue.openReturn(p, 100);
                else returnDoors.remove(p);
                p.playNotifySound(open ? net.minecraft.sounds.SoundEvents.WOODEN_DOOR_OPEN : net.minecraft.sounds.SoundEvents.WOODEN_DOOR_CLOSE,
                        net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.CONSUME);
                return;
            }
            if (!venue.inside(p) || b.getY() != venue.origin.getY()+1) continue;
            var front = venue.serviceLayout(event.getLevel()) ? Direction.SOUTH : venue == STORE ? Direction.EAST : Direction.WEST;
            if (event.getFace() != front && event.getFace() != Direction.UP) continue;
            var stand = event.getLevel().getBlockState(b);
            boolean counter = stand.is(ModBlocks.CINEMA_CONCESSION_CABINET.get())
                    || stand.is(venue == STORE ? Blocks.CYAN_TERRACOTTA : Blocks.BARREL);
            if (counter && venue.serves(p, b.above())) {
                CinemaConcessions.open(p, b.above());
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.CONSUME);
                return;
            }
        }

    }
}
