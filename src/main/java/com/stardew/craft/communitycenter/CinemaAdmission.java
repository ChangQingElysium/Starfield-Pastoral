package com.stardew.craft.communitycenter;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.block.CinemaCraneBlock;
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
import net.minecraft.world.level.block.Blocks;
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
    STORE(340018, Site.FORMER_STORE, "arcade_foyer", new BlockPos(100,-24,-30), new Vec3(109,66,-15.58)),
    CENTER(340019, Site.FORMER_COMMUNITY_CENTER, "timber_foyer", new BlockPos(45,-24,-63), new Vec3(54,68,-48.55));

    public final int portal;
    public final DoorConnection door;
    private final Site site;
    private final BlockPos origin;
    private final ResourceLocation template;
    private record Open(CinemaAdmission venue, UUID farm, long until) {}
    private static final Map<ServerPlayer, Open> opened = new WeakHashMap<>();

    CinemaAdmission(int portal, Site site, String template, BlockPos origin, Vec3 street) {
        this.portal = portal;
        this.site = site;
        this.origin = origin;
        this.template = new ResourceLocation("stardewcraft","cinema/" + template);
        this.door = new DoorConnection(street, Vec3.atLowerCornerOf(origin).add(9,2,14.45),1.85,-1,1,2);
    }

    public BlockPos origin() { return origin; }
    Site site() { return site; }

    public static CinemaAdmission forPortal(int portal) {
        return portal == STORE.portal ? STORE : portal == CENTER.portal ? CENTER : null;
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
                && CinemaBoxOfficeView.openSite(player) == site && refusal(player) == null;
    }

    public boolean replacesStore(ServerPlayer player) {
        return this == STORE && player.level().dimension() == ModDimensions.STARDEW_VALLEY
                && CinemaBoxOfficeView.openSite(player) == site;
    }

    private BlockPos display(boolean pizza) {
        return origin.offset(this == STORE ? 4 : 14, 2, pizza ? 5 : 7);
    }

    boolean serves(ServerPlayer buyer, BlockPos pos) {
        return inside(buyer) && CinemaBoxOfficeView.openSite(buyer) == site && !buyer.isSpectator()
                && (pos.equals(display(true)) || pos.equals(display(false)))
                && PortEntities.canInteractWithBlock(buyer, pos, 0);
    }

    private void furnishOldCounter(ServerLevel level) {
        var slab = this == STORE ? Blocks.SMOOTH_QUARTZ_SLAB : Blocks.SPRUCE_SLAB;
        for (boolean pizza : new boolean[]{false, true}) {
            var pos = display(pizza);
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

    public BlockPos craneOrigin() {
        return origin.offset(this == STORE ? 12 : 3, 1, 13);
    }

    private void furnishCrane(ServerLevel level) {
        var root = craneOrigin();
        var block = ModBlocks.CINEMA_CRANE.get();
        // A partially populated room can be an old save, or a player's own build.
        // Preflight the entire footprint before filling any missing native cells.
        for (int i=0; i<12; i++) {
            var here = level.getBlockState(root.offset(CinemaCraneBlock.offset(i,Direction.NORTH)));
            if (!here.isAir() && here != block.defaultBlockState().setValue(CinemaCraneBlock.CELL,i)) return;
        }
        for (int i=0; i<12; i++) {
            var pos=root.offset(CinemaCraneBlock.offset(i,Direction.NORTH));
            if (level.isEmptyBlock(pos)) level.setBlockAndUpdate(pos,block.defaultBlockState().setValue(CinemaCraneBlock.CELL,i));
        }
    }

    private boolean prepare(ServerLevel level) {
        var last = origin.offset(17,6,15);
        if (!level.hasChunksAt(origin, last)) return false;
        if (level.getBlockState(origin).is(Blocks.WAXED_CUT_COPPER)) {
            furnishOldCounter(level);
            furnishCrane(level);
            CinemaAuditorium.installDoors(level,this);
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
        String message = refusal(player);
        if (message != null) { ObjectDialogueService.show(player, message); return true; }
        if (!prepare(player.serverLevel())) { ObjectDialogueService.show(player,"stardewcraft.cinema.unavailable"); return true; }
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
            CinemaAuditorium.leave(player);
            InteriorPortalInteractionEvents.clearInteriorState(player);
        }
        player.getPersistentData().putLong("stardewcraft_last_portal_tick", player.level().getGameTime());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getLevel().dimension() != ModDimensions.STARDEW_VALLEY) return;
        var b = event.getPos();
        boolean east = (b.getX()==108 || b.getX()==109) && b.getZ()==-17 && (b.getY()==65 || b.getY()==66);
        boolean west = (b.getX()==54 || b.getX()==53) && (b.getZ()==-49 || b.getZ()==-50) && (b.getY()==67 || b.getY()==68);
        if ((east || west) && (east ? STORE : CENTER).open(p)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
        }
    }
}
