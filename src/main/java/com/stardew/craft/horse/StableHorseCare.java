package com.stardew.craft.horse;

import com.stardew.craft.item.ModItems;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.horse.Horse;

/** Horse.checkAction uses one carrot per horse per day, shared by all riders. */
public final class StableHorseCare {
    private static final String DAY = "stardewcraft:horse_carrot_day";
    private static final String CHEW = "stardewcraft:horse_chew_ticks";

    private StableHorseCare() {}

    public static boolean fedToday(Horse horse) {
        var tag = horse.getPersistentData();
        return tag.contains(DAY) && tag.getInt(DAY) == StardewTimeManager.get().getAbsoluteDay();
    }

    static void sync(Horse horse) {
        ((StableHorseVisual)horse).stardewcraft$horsePose(com.stardew.craft.port.PortJava.clamp(horse.getPersistentData().getInt(CHEW), 0, 30));
    }

    static boolean interact(ServerPlayer player, Horse horse, InteractionHand hand) {
        var tag = horse.getPersistentData();
        if (tag.getInt(CHEW) > 0) return true;
        var stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || !stack.is(ModItems.CARROT.get()) || fedToday(horse)
                || !horse.isAlive() || horse.isVehicle() || player.isPassenger() || player.isSpectator()
                || player.distanceToSqr(horse) > 36) return false;
        com.stardew.craft.port.PortItemStacks.consume(stack, 1, player);
        tag.putInt(DAY, StardewTimeManager.get().getAbsoluteDay());
        tag.putInt(CHEW, 30);
        sync(horse);
        horse.getNavigation().stop();
        float facing = (float)Math.toDegrees(Math.atan2(horse.getX() - player.getX(), player.getZ() - horse.getZ()));
        horse.setYRot(facing);
        horse.setYBodyRot(facing);
        horse.setYHeadRot(facing);
        horse.setEating(true);
        horse.playSound(SoundEvents.HORSE_EAT, 1, 1);
        player.serverLevel().sendParticles(ParticleTypes.HEART, horse.getX(), horse.getY(1.1), horse.getZ(), 1, 0, 0, 0, 0);
        return true;
    }

    static void tick(Horse horse) {
        var tag = horse.getPersistentData();
        int left = tag.getInt(CHEW);
        if (left <= 0) return;
        if (--left == 0) {
            tag.remove(CHEW);
            sync(horse);
            horse.setEating(false);
        } else {
            tag.putInt(CHEW, left);
            if (left == 18 || left == 6) horse.playSound(SoundEvents.HORSE_EAT, 1, 1);
        }
    }
}
