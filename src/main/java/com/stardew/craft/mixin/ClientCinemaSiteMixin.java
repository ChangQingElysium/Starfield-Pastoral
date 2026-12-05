package com.stardew.craft.mixin;

import com.stardew.craft.block.decor.FramedMoviePosterBlock;
import com.stardew.craft.client.CinemaSiteView;
import com.stardew.craft.communitycenter.TownExterior;
import com.stardew.craft.communitycenter.block.CinemaWallPosterBlock;
import com.stardew.craft.client.TownExteriorClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Map;

@Mixin(ClientLevel.class)
abstract class ClientCinemaSiteMixin implements CinemaSiteView {
    @Unique private TownExterior.View stardewcraft$exterior;

    @Override public boolean stardewcraft$ownsExterior(BlockPos pos) {
        return stardewcraft$exterior != null && TownExterior.contains(pos);
    }

    @Override public void stardewcraft$cinemaSite(TownExterior.View view, long chunk) {
        var previous = stardewcraft$exterior;
        stardewcraft$exterior = view;
        TownExteriorClient.apply((ClientLevel)(Object)this,view,previous,chunk);
    }

    @Unique private final Map<BlockPos, Integer> stardewcraft$wallPrints = new HashMap<>();

    @Override public void stardewcraft$wallPrint(BlockPos root, int film) {
        if (stardewcraft$ownsExterior(root)) return;
        var world = (ClientLevel) (Object) this;
        stardewcraft$wallPrints.put(root, film);
        for (var cell : new BlockPos[]{root, root.above()}) {
            var state = world.getBlockState(cell);
            if (state.getBlock() instanceof CinemaWallPosterBlock && stardewcraft$posterRoot(cell, state).equals(root))
                world.setBlock(cell, state.setValue(FramedMoviePosterBlock.FILM, film), Block.UPDATE_CLIENTS);
        }
    }

    @Unique private static BlockPos stardewcraft$posterRoot(BlockPos pos, BlockState state) {
        return state.getValue(CinemaWallPosterBlock.PART) == CinemaWallPosterBlock.Part.MAIN ? pos : pos.below();
    }

    @Inject(method = "unload", at = @At("HEAD"))
    private void stardewcraft$forgetPrints(LevelChunk chunk, CallbackInfo callback) {
        var position = chunk.getPos();
        stardewcraft$wallPrints.keySet().removeIf(pos -> (pos.getX() >> 4) == position.x && (pos.getZ() >> 4) == position.z);
    }

    // Keep ordinary chunk deltas and the server's post-click block correction in the same personal view.
    @ModifyVariable(method = "setServerVerifiedBlockState", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private BlockState stardewcraft$visibleCinemaCell(BlockState actual, BlockPos pos, BlockState incoming, int flags) {
        if (stardewcraft$exterior != null && TownExterior.contains(pos)) return stardewcraft$exterior.state(pos);
        if (actual.getBlock() instanceof CinemaWallPosterBlock) {
            var film = stardewcraft$wallPrints.get(stardewcraft$posterRoot(pos, actual));
            if (film != null) return actual.setValue(FramedMoviePosterBlock.FILM, film);
        } else if (!stardewcraft$wallPrints.isEmpty()) {
            stardewcraft$wallPrints.remove(pos);
        }
        return com.stardew.craft.client.interior.TownDoorClient.cinemaDoorCorrection((ClientLevel)(Object)this, pos, actual);
    }
}
