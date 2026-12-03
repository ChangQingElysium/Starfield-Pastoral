package com.stardew.craft.communitycenter;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.block.CinemaCarpetBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock.Part;
import com.stardew.craft.block.terrain.TerrainWorldUpgrade;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.entity.seat.SofaSeatEntity;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = "stardewcraft")
public final class CinemaAuditorium {
    private static final String VISIT = "stardewcraft:cinema_admission";
    private CinemaAuditorium() {}

    public static BlockPos origin(CinemaAdmission venue) {
        return venue.origin().north(18);
    }

    public static BlockPos projector(CinemaAdmission venue) {
        return origin(venue).offset(7, 2, 15);
    }

    static boolean contains(CinemaAdmission venue, ServerPlayer player) {
        return player.level().dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                && contains(venue, player.blockPosition());
    }

    private static boolean contains(CinemaAdmission venue, BlockPos pos) {
        var local = pos.subtract(origin(venue));
        return local.getX() > 0 && local.getX() < 17 && local.getZ() > 0 && local.getZ() < 18
                && local.getY() >= 0 && local.getY() < 7;
    }

    static void recordEntry(ServerPlayer p, CinemaAdmission venue) {
        var tag = new CompoundTag();
        tag.putInt("Venue", venue.portal);
        tag.putUUID("Farm", CommunityCenterOwnership.progressKey(p.getUUID()));
        tag.putInt("Day", StardewTimeManager.get().getAbsoluteDay());
        p.getPersistentData().put(VISIT, tag);
        CinemaCranePatron.entered(p);
    }

    static boolean afterShow(ServerPlayer p) {
        return p.getPersistentData().getCompound(VISIT).getBoolean("AfterShow");
    }

    static void dismiss(ServerPlayer p, CinemaAdmission venue, boolean feature) {
        p.getPersistentData().getCompound(VISIT).putBoolean("AfterShow",true);
        CinemaCranePatron.dismissed(p,venue);
        if (seat(p,venue)!=null) p.stopRiding();
        var base=venue.origin().offset(8,1,0);
        for (int x=0; x<2; x++) {
            var pos=base.east(x);
            var state=p.level().getBlockState(pos);
            if (state.getBlock() instanceof DoorBlock door) door.setOpen(p,p.level(),state,pos,true);
        }
        p.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                feature ? "stardewcraft.cinema.show.ended" : "stardewcraft.cinema.show.leader_end"),true);
    }

    static void leave(ServerPlayer p) {
        p.getPersistentData().remove(VISIT);
    }

    static boolean admitted(ServerPlayer p, CinemaAdmission venue) {
        var tag = p.getPersistentData().getCompound(VISIT);
        return !p.isSpectator() && CinemaBoxOfficeView.openSite(p) == venue.site()
                && tag.getInt("Venue") == venue.portal && tag.hasUUID("Farm")
                && tag.getUUID("Farm").equals(CommunityCenterOwnership.progressKey(p.getUUID()))
                && tag.getInt("Day") == StardewTimeManager.get().getAbsoluteDay();
    }

    static boolean prepare(ServerLevel level, CinemaAdmission venue) {
        var from = origin(venue);
        if (level.isLoaded(from) && level.getBlockState(from).is(Blocks.WAXED_CUT_COPPER)) return true;
        var last = from.offset(17,7,17);
        if (!level.hasChunksAt(from,last)) return false;
        var marker = level.getBlockState(from);
        if (marker.is(Blocks.WAXED_OXIDIZED_CUT_COPPER)) {
            installCarpet(level, venue);
            return true;
        }
        if (marker.is(Blocks.WAXED_CUT_COPPER)) {
            var table = projector(venue).below();
            if (level.isEmptyBlock(table) && level.isEmptyBlock(table.above())) {
                level.setBlock(table, ModBlocks.WALNUT_END_TABLE.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), 2);
                level.setBlock(table.above(), ModBlocks.CINEMA_PROJECTOR.get().defaultBlockState(), 2);
            }
        }
        if (marker.is(Blocks.WAXED_CUT_COPPER) || marker.is(Blocks.WAXED_EXPOSED_CUT_COPPER)) {
            var reel = projector(venue).below().west();
            if (level.isEmptyBlock(reel) && level.getBlockState(reel.east()).is(ModBlocks.WALNUT_END_TABLE.get())) {
                level.setBlock(reel, ModBlocks.CINEMA_FLOOR_REEL.get().defaultBlockState(), 2);
            }
        }
        if (marker.is(Blocks.WAXED_CUT_COPPER) || marker.is(Blocks.WAXED_EXPOSED_CUT_COPPER)
                || marker.is(Blocks.WAXED_WEATHERED_CUT_COPPER)) {
            installSeating(level, venue);
            installCarpet(level, venue);
            return true;
        }
        var name = venue == CinemaAdmission.STORE ? "arcade_auditorium" : "timber_auditorium";
        var room = level.getStructureManager().get(new ResourceLocation("stardewcraft","cinema/"+name)).orElse(null);
        if (room == null) return false;
        var fill = ModBlocks.DIRT.get().defaultBlockState();
        for (var pos : BlockPos.betweenClosed(from,last)) {
            var state = level.getBlockState(pos);
            if (state != fill && state != TerrainWorldUpgrade.varied(fill,level.getSeed(),pos)) return false;
        }
        return room.placeInWorld(level, from, from, new StructurePlaceSettings().setKnownShape(true), level.random, 2);
    }

    private static void installCarpet(ServerLevel level, CinemaAdmission venue) {
        var from = origin(venue);
        var oldFloor = venue == CinemaAdmission.STORE ? Blocks.POLISHED_ANDESITE : Blocks.DARK_OAK_PLANKS;
        var oldRunner = venue == CinemaAdmission.STORE ? Blocks.CYAN_CARPET : Blocks.RED_CARPET;
        var field = ModBlocks.CINEMA_CARPET.get().defaultBlockState();
        for (int z = 4; z <= 16; z++) {
            for (int x = 1; x <= 16; x++) {
                var pos = from.offset(x, 0, z);
                if (!level.getBlockState(pos).is(oldFloor)) continue;
                boolean edge = x == 8 || x == 9;
                var tile = edge ? field.setValue(CinemaCarpetBlock.BORDER, true)
                        .setValue(CinemaCarpetBlock.FACING, x == 8 ? Direction.WEST : Direction.EAST) : field;
                level.setBlock(pos, tile, 2);
                if (edge && level.getBlockState(pos.above()).is(oldRunner))
                    level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        level.setBlock(from, Blocks.WAXED_CUT_COPPER.defaultBlockState(), 2);
    }

    private static void installSeating(ServerLevel level, CinemaAdmission venue) {
        var from = origin(venue);
        var old = ModBlocks.WALNUT_CHAIR.get().defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.NORTH);
        var seat = ModBlocks.CINEMA_SEAT.get().defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.NORTH);
        var air = Blocks.AIR.defaultBlockState();
        for (int z : new int[]{7, 10, 13}) {
            for (int x = 2; x <= 15; x++) {
                var pos = from.offset(x, 1, z);
                boolean wasChair = x == 2 || x == 3 || x == 5 || x == 6 || x == 11 || x == 12 || x == 14 || x == 15;
                boolean wanted = chair(venue, pos);
                var bottom = level.getBlockState(pos);
                var top = level.getBlockState(pos.above());
                boolean original = wasChair && bottom == old && top == old.setValue(MapDecorStaticBlock.PART, Part.EXTENSION);
                if (!original && !(wanted && bottom.isAir() && top.isAir())) continue;
                int flags = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
                MapDecorStaticBlock.replaceStructureCell(level, pos, wanted ? seat : air, flags);
                MapDecorStaticBlock.replaceStructureCell(level, pos.above(), wanted ? seat.setValue(MapDecorStaticBlock.PART, Part.EXTENSION) : air, flags);
            }
        }
    }

    static void installDoors(ServerLevel level, CinemaAdmission venue) {
        var base = venue.origin().offset(8,1,0);
        var wool = venue == CinemaAdmission.STORE ? Blocks.BLUE_WOOL : Blocks.RED_WOOL;
        for (var pos : BlockPos.betweenClosed(base,base.offset(1,1,0))) {
            if (!level.getBlockState(pos).is(wool)) return;
        }
        var door = venue == CinemaAdmission.STORE ? Blocks.BIRCH_DOOR : Blocks.DARK_OAK_DOOR;
        for (int x=0; x<2; x++) {
            var state = door.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH)
                    .setValue(DoorBlock.HINGE,x==0 ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT);
            var pos = base.east(x);
            level.setBlock(pos,state,2);
            level.setBlock(pos.above(),state.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER),2);
        }
    }

    private static void doorway(ServerPlayer p, CinemaAdmission venue, BlockPos clicked) {
        var level = p.serverLevel();
        var base = venue.origin().offset(8,1,0);
        var door = (DoorBlock)(venue == CinemaAdmission.STORE ? Blocks.BIRCH_DOOR : Blocks.DARK_OAK_DOOR);
        installDoors(level,venue);
        // A player saved inside a furnished foyer before admissions were persisted already paid at its exterior door.
        if (!p.getPersistentData().contains(VISIT) && venue.inside(p) && CinemaBoxOfficeView.openSite(p)==venue.site()
                && com.stardew.craft.event.InteriorPortalInteractionEvents.isPlayerInInteriorSpace(p)) recordEntry(p,venue);
        if (!contains(venue,p) && !admitted(p,venue)) {
            ObjectDialogueService.show(p, "stardewcraft.cinema.ticket_needed");
            return;
        }
        for (var pos : BlockPos.betweenClosed(base, base.offset(1,1,0))) {
            var state = level.getBlockState(pos);
            if (!state.is(door)) return;
        }
        if (!prepare(level,venue)) {
            ObjectDialogueService.show(p,"stardewcraft.cinema.unavailable");
            return;
        }
        var before = level.getBlockState(clicked);
        boolean open = !before.is(door) || !before.getValue(DoorBlock.OPEN);
        for (int x=0; x<2; x++) {
            var pos = base.east(x);
            door.setOpen(p,level,level.getBlockState(pos),pos,open);
        }
    }

    static BlockPos seat(ServerPlayer p, CinemaAdmission venue) {
        if (!(p.getVehicle() instanceof SofaSeatEntity mount)) return null;
        var pos = mount.getSofaPos();
        return isSeat(p.serverLevel(), venue, pos) ? pos : null;
    }

    private static boolean chair(CinemaAdmission venue, BlockPos pos) {
        var r = pos.subtract(origin(venue));
        int count = switch (r.getZ()) { case 7 -> 2; case 10 -> 3; case 13 -> 4; default -> 0; };
        int x = r.getX();
        return r.getY() == 1 && ((x >= 8-count && x < 8) || (x >= 10 && x < 10+count));
    }

    public static boolean isSeat(ServerLevel level, CinemaAdmission venue, BlockPos pos) {
        if (level.dimension() != com.stardew.craft.core.ModDimensions.STARDEW_VALLEY || !chair(venue, pos)) return false;
        var root = level.getBlockState(pos);
        return root.is(ModBlocks.CINEMA_SEAT.get()) && root.getValue(MapDecorStaticBlock.PART) == Part.MAIN
                && level.getBlockState(pos.above()) == root.setValue(MapDecorStaticBlock.PART, Part.EXTENSION);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getHand()!=InteractionHand.MAIN_HAND
                || p.level().dimension()!=com.stardew.craft.core.ModDimensions.STARDEW_VALLEY) return;
        var pos=event.getPos();
        for (var venue : CinemaAdmission.values()) {
            var r=pos.subtract(venue.origin());
            if ((r.getX()==8 || r.getX()==9) && r.getZ()==0 && (r.getY()==1 || r.getY()==2)
                    && (venue.inside(p) || contains(venue,p)) && PortEntities.canInteractWithBlock(p, pos,0)) {
                doorway(p,venue,pos);
            } else if (contains(venue,p) && (p.level().getBlockState(pos).is(ModBlocks.CINEMA_SEAT.get())
                    || p.level().getBlockState(pos).is(ModBlocks.WALNUT_CHAIR.get()))) {
                if (p.level().getBlockState(pos).is(ModBlocks.WALNUT_CHAIR.get())) prepare(p.serverLevel(), venue);
                var main = r.getY()==2 ? pos.below() : pos;
                if (!isSeat(p.serverLevel(),venue,main)) continue;
                if (!admitted(p,venue)) ObjectDialogueService.show(p,"stardewcraft.cinema.ticket_needed");
                else if (afterShow(p)) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("stardewcraft.cinema.show.ended"),true);
                else if (CinemaInvitations.needsBothSeats(p,venue,main))
                    ObjectDialogueService.show(p,"stardewcraft.cinema.seat_occupied");
                else return; // Normal chair mounting handles the rider, facing and dismount.
            } else continue;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
            return;
        }
    }
}
