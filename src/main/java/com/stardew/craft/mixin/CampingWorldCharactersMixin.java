package com.stardew.craft.mixin;

import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
abstract class CampingWorldCharactersMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$renderCampingCast(Entity entity, Frustum frustum, double x, double y, double z,
                                               CallbackInfoReturnable<Boolean> result) {
        var story = EventPlayer.get();
        if (story.isRunning() && "emily_ten_hearts_camping".equals(story.currentEvent().id())
                && (entity instanceof Mob || entity instanceof Player)
                && !(entity instanceof EventActorEntity) && !(entity instanceof EventPlayerActorEntity)) {
            result.setReturnValue(false);
        }
    }
}
