package com.stardew.craft.festival;

import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.shop.ShopCounterFront;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public enum IceFestivalMerchant {
    MERCHANT("ice_festival_merchant", "merchant_idle", .5, -.32, 1.65, 0),
    PIG("ice_festival_pig", "pig_idle", 3.6, 0, 2.1, -90);

    private final String model, animation;
    private final double dx, dy, dz;
    private final float facing;
    private final UUID id;

    IceFestivalMerchant(String model, String animation, double dx, double dy, double dz, float facing) {
        this.model = model;
        this.animation = animation;
        this.dx = dx;
        this.dy = dy;
        this.dz = dz;
        this.facing = facing;
        id = UUID.nameUUIDFromBytes(("stardewcraft:" + model).getBytes(StandardCharsets.UTF_8));
    }

    public static boolean ownsModel(String model) {
        return MERCHANT.model.equals(model) || PIG.model.equals(model);
    }

    static boolean atCounter(ServerPlayer player) {
        return ShopCounterFront.southOf(IceFestivalForest.current().merchant.south(), 1, 4).contains(player);
    }

    static void refresh(ServerLevel level) {
        BlockPos at = IceFestivalForest.current().merchant;
        if (!level.isPositionEntityTicking(at)) return;
        for (var part : values()) {
            if (level.getEntity(part.id) != null) continue;
            var actor = ModEntities.EVENT_ACTOR.get().create(level);
            if (actor == null) continue;
            actor.setUUID(part.id);
            actor.setNpcId(part.model);
            actor.moveTo(at.getX() + part.dx, at.getY() + part.dy, at.getZ() + part.dz, part.facing, 0);
            actor.setYBodyRot(part.facing);
            actor.setYHeadRot(part.facing);
            actor.setCustomAnimation(part.animation, true);
            level.addFreshEntity(actor);
        }
    }

    static void clear(ServerLevel level) {
        for (var part : values())
            if (level.getEntity(part.id) instanceof EventActorEntity actor) actor.discard();
    }

    public static boolean interact(ServerPlayer player, EventActorEntity actor) {
        if (!FestivalOfIceService.isParticipant(player) || FestivalOfIceService.isMainEventActive()) return false;
        if (PIG.id.equals(actor.getUUID())) {
            actor.playSound(SoundEvents.PIG_AMBIENT);
            return true;
        }
        if (!MERCHANT.id.equals(actor.getUUID())) return false;
        if (!ActiveFestivalShop.ICE.open(player)) actor.setCustomAnimation("merchant_idle", true);
        return true;
    }
}
