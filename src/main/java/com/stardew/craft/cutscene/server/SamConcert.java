package com.stardew.craft.cutscene.server;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

/** The SamShow temporary map. Only its scenery is shared. Each performance owns its actors. */
public final class SamConcert {
    public static final ResourceKey<Level> VENUE = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "sam_show"));
    private static final ResourceLocation TEMPLATE =
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "events/sam_concert_yard");
    private static final BlockPos ORIGIN = new BlockPos(-48, 62, -58);
    public static final BlockPos LANDING = new BlockPos(18, 64, 21);

    private static final String RETURN = "stardewcraft_sam_concert_return";

    private SamConcert() {}

    static void rememberVisit(ServerPlayer player, String eventId) {
        if (!eventId.equals("sam_concert") && !eventId.equals("sam_concert_invitation")) return;
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("dimension", player.level().dimension().location().toString());
        tag.putDouble("x", player.getX());
        tag.putDouble("y", player.getY());
        tag.putDouble("z", player.getZ());
        tag.putFloat("yaw", player.getYRot());
        tag.putFloat("pitch", player.getXRot());
        tag.putInt("mode", player.gameMode.getGameModeForPlayer().getId());
        player.getPersistentData().put(RETURN, tag);
    }

    static void clearVisit(ServerPlayer player) {
        player.getPersistentData().remove(RETURN);
    }

    /** A shutdown may persist the player while they are a spectator in the temporary map. */
    public static void recoverOnLogin(ServerPlayer player) {
        if (!player.getPersistentData().contains(RETURN) || ServerCutsceneTracker.isActive(player.getUUID())) return;
        var tag = player.getPersistentData().getCompound(RETURN);
        var id = ResourceLocation.tryParse(tag.getString("dimension"));
        var home = id == null ? null : player.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        if (home == null) return;
        ModTeleport.to(player,home,tag.getDouble("x"),tag.getDouble("y"),tag.getDouble("z"),
                tag.getFloat("yaw"),tag.getFloat("pitch"));
        player.setGameMode(net.minecraft.world.level.GameType.byId(tag.getInt("mode")));
        clearVisit(player);
    }

    public static void enter(ServerPlayer player) {
        var level = player.server.getLevel(VENUE);
        if (level == null) {
            ServerCutsceneTracker.failActiveEvent(player, "Missing concert dimension");
            return;
        }
        // The original venue used bedrock at this same position below its north-west corner.
        var marker = level.getBlockState(ORIGIN);
        if (!marker.is(Blocks.REINFORCED_DEEPSLATE)) {
            var template = level.getStructureManager().get(TEMPLATE);
            if (template.isEmpty()) {
                ServerCutsceneTracker.failActiveEvent(player, "Missing SamShow venue template");
                return;
            }
            var settings = new StructurePlaceSettings().setIgnoreEntities(true).setKnownShape(true);
            if (marker.is(Blocks.BEDROCK)) {
                // Old venues lost the unsupported gravel after the first few world ticks.
                // Lay the missing roadbed before restoring the surface.
                for (var material : java.util.List.of(Blocks.COBBLED_DEEPSLATE, Blocks.GRAVEL)) {
                    int y = ORIGIN.getY() + (material == Blocks.GRAVEL ? 1 : 0);
                    for (var cell : template.get().filterBlocks(ORIGIN, settings, material)) {
                        if (cell.pos().getY() == y && level.isEmptyBlock(cell.pos()))
                            level.setBlock(cell.pos(), cell.state(), Block.UPDATE_ALL);
                    }
                }
            } else if (!template.get().placeInWorld(level, ORIGIN, ORIGIN, settings, level.random, Block.UPDATE_CLIENTS)) {
                ServerCutsceneTracker.failActiveEvent(player, "Could not place the SamShow venue");
                return;
            }
            level.setBlock(ORIGIN, Blocks.REINFORCED_DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        ModTeleport.to(player, level, LANDING.getX() + .5, LANDING.getY(), LANDING.getZ() + .5, 180, 0);
    }
}
