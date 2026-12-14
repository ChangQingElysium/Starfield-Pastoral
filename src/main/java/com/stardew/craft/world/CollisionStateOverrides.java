package com.stardew.craft.world;

import com.stardew.craft.gingerisland.WillyDockView;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;

/**
 * Per-mover block states seen by block collision queries (BlockCollisions#computeNext): personal views of doors,
 * bridges and docks, and temporary barriers. Shared by the collision mixin and the NPC path evaluator's per-search
 * collision memo so both read the same state for a cell.
 */
public final class CollisionStateOverrides {
    private CollisionStateOverrides() {}

    public static BlockState apply(BlockState state, BlockPos pos, CollisionContext context) {
        Entity collider = context instanceof EntityCollisionContext moving ? moving.getEntity() : null;
        if (!(collider instanceof Player)) {
            // Movers that are not players, ridden or not: every rule after the shore and quarry checks needs a
            // ServerPlayer collider, so this is the full chain in the same order. The shore and quarry checks
            // test the cell before asking for a controlling passenger, so movers away from those edges never
            // read their passengers or entity data per collision cell.
            if (com.stardew.craft.shop.GuildBackRoom.doorCell(pos))
                return com.stardew.craft.shop.GuildBackRoom.personalCollision(state, context);
            if (collider == null) return state;
            if (pos.getX() >= 83 && pos.getX() <= 84
                    && com.stardew.craft.mining.MountainLandslide.occupies(collider.level(), pos))
                return net.minecraft.world.level.block.Blocks.BARRIER.defaultBlockState();
            if (com.stardew.craft.npc.runtime.TidepoolShore.blocksMovement(collider, pos)
                    || com.stardew.craft.communitycenter.quarry.QuarryAccessManager.blocksMovement(collider, pos))
                return net.minecraft.world.level.block.Blocks.BARRIER.defaultBlockState();
            return state;
        }
        if (context instanceof EntityCollisionContext actor && actor.getEntity() instanceof ServerPlayer player) {
            if (state.is(com.stardew.craft.block.ModBlocks.SHOP_GLASS_DOOR.get()) && pos.getY() < 0)
                return com.stardew.craft.communitycenter.CinemaAdmission.lobbyCollision(player, pos, state);
            if (com.stardew.craft.forest.RaccoonStumpView.within(pos))
                return com.stardew.craft.forest.RaccoonStumpView.collision(player, pos, state);
            if (com.stardew.craft.communitycenter.TownExterior.contains(pos))
                return com.stardew.craft.communitycenter.CinemaBoxOfficeView.collision(player, pos, state);
        }
        if (com.stardew.craft.shop.GuildBackRoom.doorCell(pos))
            return com.stardew.craft.shop.GuildBackRoom.personalCollision(state, context);
        if (pos.getX() >= 83 && pos.getX() <= 84 && context instanceof EntityCollisionContext mover
                && mover.getEntity() != null && com.stardew.craft.mining.MountainLandslide.occupies(mover.getEntity().level(), pos))
            return net.minecraft.world.level.block.Blocks.BARRIER.defaultBlockState();
        if (context instanceof EntityCollisionContext subject
                && (com.stardew.craft.npc.runtime.TidepoolShore.blocksMovement(subject.getEntity(), pos)
                || com.stardew.craft.communitycenter.quarry.QuarryAccessManager.blocksMovement(subject.getEntity(), pos)))
            return net.minecraft.world.level.block.Blocks.BARRIER.defaultBlockState();
        if (com.stardew.craft.npc.runtime.EastBeachBridge.gap(pos) && context instanceof EntityCollisionContext beach
                && beach.getEntity() instanceof ServerPlayer player) return com.stardew.craft.npc.runtime.EastBeachBridge.view(player,pos,state);
        if (com.stardew.craft.communitycenter.quarry.QuarryBridgeView.inBreak(pos)
                && context instanceof EntityCollisionContext bridge && bridge.getEntity() instanceof ServerPlayer player)
            return com.stardew.craft.communitycenter.quarry.QuarryBridgeView.collision(player, pos, state);
        if (com.stardew.craft.mining.MountainStreamView.within(pos) && context instanceof EntityCollisionContext stream
                && stream.getEntity() instanceof ServerPlayer player)
            return com.stardew.craft.mining.MountainStreamView.view(player, pos, state);
        if (pos.getX() >= 51 && pos.getX() <= 74 && pos.getZ() >= 121 && pos.getZ() <= 137
                && pos.getY() >= 24 && pos.getY() <= 34
                && context instanceof EntityCollisionContext c && c.getEntity() instanceof ServerPlayer player)
            return WillyDockView.collision(player, pos, state);
        return state;
    }
}
