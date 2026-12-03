package com.stardew.craft.client.sound;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.gingerisland.VolcanoPassages;
import net.minecraft.core.BlockPos;
import com.stardew.craft.interior.SunroomService;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;

/** The Sunroom and volcano supply well share the original positional babblingBrook loop. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class SunroomAmbientSound {
    private static BrookLoop active;

    private SunroomAmbientSound() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockPos source = null;
        if (minecraft.level != null && minecraft.player != null) {
            var feet = minecraft.player.blockPosition();
            source = SunroomService.isInside(minecraft.level, feet) ? SunroomService.BROOK_SOUND_CENTER
                    : VolcanoPassages.supplyBrook(minecraft.level, feet);
        }
        if (source == null) {
            stop();
            return;
        }
        if (active == null || !source.equals(active.center) || active.isStopped()
                || !minecraft.getSoundManager().isActive(active)) {
            stop();
            active = new BrookLoop(source);
            minecraft.getSoundManager().play(active);
        }
    }

    private static void stop() {
        if (active != null) {
            active.stopNow();
            active = null;
        }
    }

    private static final class BrookLoop extends AbstractSoundInstance implements TickableSoundInstance {
        private boolean stopped;

        private final BlockPos center;

        private BrookLoop(BlockPos center) {
            super(ModSounds.BABBLING_BROOK.get(), SoundSource.AMBIENT,
                    SoundInstance.createUnseededRandom());
            this.center = center;
            looping = true;
            delay = 0;
            volume = 1.0F;
            pitch = 1.0F;
            relative = false;
            x = center.getX() + 0.5D;
            y = center.getY() + 0.5D;
            z = center.getZ() + 0.5D;
            attenuation = Attenuation.LINEAR;
        }

        private void stopNow() {
            stopped = true;
        }

        @Override
        public boolean isStopped() {
            return stopped;
        }

        @Override
        public void tick() {
        }
    }
}
