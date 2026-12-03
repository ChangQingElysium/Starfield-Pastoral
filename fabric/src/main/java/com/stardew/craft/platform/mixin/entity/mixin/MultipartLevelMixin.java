package com.stardew.craft.platform.mixin.entity.mixin;

import com.stardew.craft.platform.fabric.entity.MultipartIndex;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class MultipartLevelMixin implements MultipartIndex {
    @Unique private final Int2ObjectMap<Entity> stardewcraft$partIndex = new Int2ObjectOpenHashMap<>();

    @Override public Int2ObjectMap<Entity> stardewcraft$parts() {
        return stardewcraft$partIndex;
    }

    @Inject(method = "getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;", at = @At("RETURN"))
    private void stardewcraft$queryParts(Entity except, AABB bounds, Predicate<? super Entity> filter,
                                         CallbackInfoReturnable<List<Entity>> result) {
        for (var part : stardewcraft$partIndex.values()) {
            if (part != except && part.getBoundingBox().intersects(bounds) && filter.test(part)) {
                result.getReturnValue().add(part);
            }
        }
    }

    @Inject(method = "getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;Ljava/util/List;I)V", at = @At("RETURN"))
    private <T extends Entity> void stardewcraft$queryTypedParts(EntityTypeTest<Entity,T> type, AABB bounds,
            Predicate<? super T> filter, List<? super T> result, int limit, CallbackInfo ci) {
        for (var part : stardewcraft$partIndex.values()) {
            if (result.size() >= limit) break;
            T match = type.tryCast(part);
            if (match != null && part.getBoundingBox().intersects(bounds) && filter.test(match)) result.add(match);
        }
    }
}
