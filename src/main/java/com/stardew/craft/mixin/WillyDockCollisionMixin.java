package com.stardew.craft.mixin;

import com.stardew.craft.gingerisland.WillyDockView;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockCollisions.class)
abstract class WillyDockCollisionMixin {
    @Shadow @Final private CollisionContext context;
    @WrapOperation(method = "computeNext", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/BlockGetter;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState stardewcraft$boatShape(BlockGetter getter, BlockPos pos, Operation<BlockState> original) {
        var state = original.call(getter, pos);
        if (context instanceof EntityCollisionContext actor && actor.getEntity() instanceof ServerPlayer player) {
            if (state.is(com.stardew.craft.block.ModBlocks.SHOP_GLASS_DOOR.get()) && pos.getY() < 0)
                return com.stardew.craft.communitycenter.CinemaAdmission.lobbyCollision(player, pos, state);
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
