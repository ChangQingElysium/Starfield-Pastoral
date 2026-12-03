package com.stardew.craft.client.combat;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.MovementInputUpdateEvent;

@EventBusSubscriber(modid="stardewcraft", value=Dist.CLIENT)
public final class FarmerKissPose {
    private record Pose(int start, float yaw) {}
    private static final Map<AbstractClientPlayer, Pose> active = new WeakHashMap<>();
    private static final Map<com.stardew.craft.entity.npc.StardewNpcEntity,Pose> spouses = new WeakHashMap<>();
    private FarmerKissPose() {}

    public static float spouseAge(com.stardew.craft.entity.npc.StardewNpcEntity npc,float partial) {
        var pose = spouses.get(npc);
        if (pose == null) return -1;
        float age = npc.tickCount - pose.start + partial;
        if (age >= 20) { spouses.remove(npc); return -1; }
        return age;
    }

    public static float spouseYaw(com.stardew.craft.entity.npc.StardewNpcEntity npc) {
        return spouses.get(npc).yaw;
    }


    public static void begin(int id, float yaw) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (level.getEntity(id) instanceof com.stardew.craft.entity.npc.StardewNpcEntity npc) {
            spouses.put(npc,new Pose(npc.tickCount,yaw));
            return;
        }
        if (level.getEntity(id) instanceof AbstractClientPlayer player) {
            active.put(player, new Pose(player.tickCount, yaw));
            player.setYRot(yaw);
            player.setYHeadRot(yaw);
            player.setYBodyRot(yaw);
        }
    }

    static CombatCollapsePose.Frame frame(AbstractClientPlayer actor, float partial) {
        var pose = active.get(actor);
        if (pose == null) return null;
        float t = actor.tickCount - pose.start + partial;
        if (t >= 20) { active.remove(actor); return null; }
        return MaruDevicePose.kiss(com.stardew.craft.port.PortJava.clamp(Math.min(t / 4, (20 - t) / 4), 0, 1));
    }

    @SubscribeEvent public static void movement(MovementInputUpdateEvent e) {
        var actor = e.getEntity();
        var pose = active.get(actor);
        if (pose == null || actor.tickCount >= pose.start + 20) return;
        var input = e.getInput();
        input.forwardImpulse = input.leftImpulse = 0;
        input.jumping = false;
        actor.setYRot(pose.yaw);
        actor.setYHeadRot(pose.yaw);
        actor.setYBodyRot(pose.yaw);
    }
}
