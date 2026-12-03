package com.stardew.craft.platform.mixin.client.render.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.stardew.craft.platform.fabric.event.FabricEvents;
import com.stardew.craft.platform.fabric.client.event.RenderNameTagEvent;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

@Mixin(EntityRenderer.class)
public abstract class EntityNameTagMixin {
    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;shouldShowName(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean stardewcraft$name(boolean vanilla, Entity entity) {
        var decision = FabricEvents.GAME.post(new RenderNameTagEvent(entity)).canRender();
        return decision.isDefault() ? vanilla : decision.isTrue();
    }
}
