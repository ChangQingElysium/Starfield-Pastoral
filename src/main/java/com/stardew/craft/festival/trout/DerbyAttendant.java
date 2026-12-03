package com.stardew.craft.festival.trout;

import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.festival.FishingFestivalBooths;
import com.stardew.craft.network.ObjectDialogueService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public enum DerbyAttendant {
    TROUT("derby_attendant", FishingFestivalBooths.TROUT, "stardewcraft.trout_derby.booth.explanation"),
    SQUID("squid_fest_attendant", FishingFestivalBooths.SQUID, "stardewcraft.squid_fest.booth.explanation");

    public static final String MODEL = "derby_attendant";
    private final UUID id;
    private final FishingFestivalBooths booth;
    private final String explanation;

    DerbyAttendant(String name, FishingFestivalBooths booth, String explanation) {
        this.id = UUID.nameUUIDFromBytes(("stardewcraft:" + name).getBytes(StandardCharsets.UTF_8));
        this.booth = booth;
        this.explanation = explanation;
    }

    public void refresh(ServerLevel level) {
        BlockPos west = booth.westEnd();
        if (!level.isPositionEntityTicking(west.offset(2, 0, -1)) || level.getEntity(id) != null) return;
        var actor = ModEntities.EVENT_ACTOR.get().create(level);
        if (actor == null) return;
        actor.setUUID(id);
        actor.setNpcId(MODEL);
        actor.moveTo(west.getX() + 2.0, west.getY(), west.getZ() - 0.44, 0, 0);
        actor.setYBodyRot(0);
        actor.setYHeadRot(0);
        level.addFreshEntity(actor);
    }

    public void clear(ServerLevel level) {
        if (level.getEntity(id) instanceof EventActorEntity actor) actor.discard();
    }

    public void tick(ServerLevel level) {
        if (level.getGameTime() % 20 == 0) refresh(level);
        if (level.getEntity(id) instanceof EventActorEntity actor && actor.hasCustomAnimation()
                && level.getGameTime() - actor.getCustomAnimationStartTick() >= 40) actor.clearCustomAnimation();
    }

    public boolean owns(EventActorEntity actor) {
        return id.equals(actor.getUUID());
    }

    public static boolean interact(ServerPlayer player, EventActorEntity actor) {
        for (var attendant : values()) {
            if (!attendant.owns(actor)) continue;
            if (attendant.booth.atFront(player) && attendant.booth.canUse(player)) {
                attendant.booth.open(player);
            } else {
                ObjectDialogueService.show(player, Component.translatable(attendant.explanation));
            }
            return true;
        }
        return false;
    }

    public void handOver(ServerLevel level) {
        if (level.getEntity(id) instanceof EventActorEntity actor) actor.setCustomAnimation("hand_over", false);
    }
}
