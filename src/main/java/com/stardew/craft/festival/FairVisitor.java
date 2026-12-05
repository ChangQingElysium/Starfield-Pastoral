package com.stardew.craft.festival;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.network.ObjectDialogueService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Town-Fair map figures, separate from both the villagers and the booth attendants. */
public enum FairVisitor {
    CHEESE("fair_cheese_admirer", "cheese", feet(24, -3), feet(22, -2)),
    PARENT("fair_simon_parent", "family", feet(1, 8), feet(6, 3)),
    SIMON("fair_simon", "family", feet(2, 8), feet(7, 3)),
    TOWN("fair_town_visitor", "town", feet(10, 10), feet(-9, 2)),
    DINER("fair_barbecue_guest", "sandwich", new Vec3(2.94, 66, -33.44), null, 180);

    private final String model;
    private final String dialogue;
    private final Vec3 odd, even;
    private final float yaw;
    private final UUID id;

    FairVisitor(String model, String dialogue, Vec3 odd, Vec3 even) {
        this(model, dialogue, odd, even, 0);
    }

    FairVisitor(String model, String dialogue, Vec3 odd, Vec3 even, float yaw) {
        this.model = model;
        this.dialogue = "stardewcraft.fair.visitor." + dialogue;
        this.odd = odd;
        this.even = even;
        this.yaw = yaw;
        this.id = UUID.nameUUIDFromBytes(("stardewcraft:fall16/" + model).getBytes(StandardCharsets.UTF_8));
    }

    private static Vec3 feet(int x, int z) {
        return new Vec3(x + .5, 64, z + .5);
    }

    public static boolean owns(EventActorEntity actor) {
        for (var visitor : values()) if (visitor.matches(actor)) return true;
        return false;
    }

    private boolean matches(EventActorEntity actor) {
        return id.equals(actor.getUUID()) && model.equals(actor.getNpcId());
    }

    public static boolean interact(ServerPlayer player, EventActorEntity actor) {
        for (var visitor : values()) {
            if (visitor.matches(actor) && FairFestivalService.canUseFairInteraction(player)) {
                ObjectDialogueService.show(player, visitor.dialogue);
                return true;
            }
        }
        return false;
    }

    static void refresh(ServerLevel level, boolean evenYear) {
        if (level == null || level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        for (var visitor : values()) {
            Vec3 feet = evenYear ? visitor.even : visitor.odd;
            var previous = level.getEntity(visitor.id);
            if (previous instanceof EventActorEntity existing && visitor.matches(existing)) {
                if (feet != null && existing.position().distanceToSqr(feet) < .0001) {
                    visitor.face(existing);
                    continue;
                }
                existing.discard();
            } else if (previous != null) continue;
            if (feet == null || !level.isPositionEntityTicking(BlockPos.containing(feet))) continue;
            var actor = ModEntities.EVENT_ACTOR.get().create(level);
            if (actor == null) continue;
            actor.setUUID(visitor.id);
            actor.setNpcId(visitor.model);
            actor.moveTo(feet.x, feet.y, feet.z, visitor.yaw, 0);
            visitor.face(actor);
            level.addFreshEntity(actor);
        }
    }

    private void face(EventActorEntity actor) {
        actor.setYRot(yaw);
        actor.setYHeadRot(yaw);
        actor.setYBodyRot(yaw);
    }

    static void clear(ServerLevel level) {
        for (var visitor : values()) {
            if (level.getEntity(visitor.id) instanceof EventActorEntity actor && visitor.matches(actor)) actor.discard();
        }
    }
}
