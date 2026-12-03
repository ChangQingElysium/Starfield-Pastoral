package com.stardew.craft.client.mining;

import com.stardew.craft.client.sound.LoopingVariablePitchSoundInstance;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.mining.MineAtmosphere;
import com.stardew.craft.mining.MineFloorAddress;
import com.stardew.craft.sound.ModSounds;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.ViewportEvent;

/** Keeps ongoing ambient haze and the temporary swarm cue local to a physical room. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class ClientMineFog {
    private static MineFloorAddress room;
    private static MineAtmosphere atmosphere;
    private static int remaining;
    private static float swarmAlpha;
    private static LoopingVariablePitchSoundInstance buzz;

    private ClientMineFog() {}

    public static void receive(MineFloorAddress address, MineAtmosphere profile, int ticks) {
        if (!address.equals(room)) stopSwarm(Minecraft.getInstance());
        room = address;
        atmosphere = profile;
        remaining = ticks;
    }

    @Nullable
    public static MineAtmosphere current(Minecraft client) {
        if (room == null || client.player == null || client.level == null
                || client.level.dimension() != ModMiningDimensions.STARDEW_MINING
                || !room.equals(MineFloorAddress.at(client.player.blockPosition()))) return null;
        return atmosphere;
    }

    public static boolean swarmActive(Minecraft client) {
        return remaining > 0 && current(client) != null;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        stopSwarm(Minecraft.getInstance());
        room = null;
        atmosphere = null;
        remaining = 0;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        if (current(client) == null) {
            stopSwarm(client);
            return;
        }
        if (client.isPaused()) return;
        float target = remaining > 0 ? 1 : 0;
        swarmAlpha += com.stardew.craft.port.PortJava.clamp(target - swarmAlpha, -.03f, .03f);
        if (remaining > 0) remaining--;
        if (swarmAlpha <= 0) {
            stopSwarm(client);
            return;
        }
        float pitch = 1 + .08f * swarmAlpha + .023f * (float)Math.max(0, Math.sin(remaining / 200f));
        if (buzz == null) {
            buzz = new LoopingVariablePitchSoundInstance(ModSounds.MUSIC_BUG_LEVEL_LOOP.get(),
                    SoundSource.AMBIENT, swarmAlpha, pitch);
            client.getSoundManager().play(buzz);
        } else {
            buzz.setVolume(swarmAlpha);
            buzz.setPitch(pitch);
        }
    }

    private static void stopSwarm(Minecraft client) {
        swarmAlpha = 0;
        if (buzz != null) {
            buzz.stopNow();
            client.getSoundManager().stop(buzz);
            buzz = null;
        }
    }

    @Nullable
    private static MineAtmosphere forCamera(Camera camera) {
        var profile = current(Minecraft.getInstance());
        if (profile == null || !room.equals(MineFloorAddress.at(camera.getBlockPosition()))
                || camera.getFluidInCamera() != FogType.NONE) return null;
        if (camera.getEntity() instanceof LivingEntity entity
                && (entity.hasEffect(MobEffects.BLINDNESS) || entity.hasEffect(MobEffects.DARKNESS))) return null;
        return profile;
    }

    @SubscribeEvent public static void color(ViewportEvent.ComputeFogColor event) {
        var profile = forCamera(event.getCamera());
        if (profile == null) return;
        var ambient = profile.ambientFog();
        var swarm = profile.swarmFog();
        float haze = ambient == MineAtmosphere.Fog.NONE ? 0 : .75f;
        float weight = swarmAlpha * .72f;
        event.setRed(tint(event.getRed(), ambient.rgb >> 16, swarm.rgb >> 16, haze, weight));
        event.setGreen(tint(event.getGreen(), ambient.rgb >> 8, swarm.rgb >> 8, haze, weight));
        event.setBlue(tint(event.getBlue(), ambient.rgb, swarm.rgb, haze, weight));
    }

    private static float tint(float base, int ambient, int swarm, float haze, float weight) {
        float background = base + ((ambient & 255) / 255f - base) * haze;
        return background + ((swarm & 255) / 255f - background) * weight;
    }

    @SubscribeEvent public static void fog(ViewportEvent.RenderFog event) {
        if (event.getMode() != FogRenderer.FogMode.FOG_TERRAIN) return;
        var profile = forCamera(event.getCamera());
        if (profile == null) return;
        var ambient = profile.ambientFog();
        if (ambient == MineAtmosphere.Fog.NONE && swarmAlpha <= 0) return;
        float currentFar = event.getFarPlaneDistance();
        float ambientFar = switch (ambient) {
            case BLACK -> Math.min(currentFar, 32);
            case FOREST -> Math.min(currentFar, 46);
            default -> currentFar;
        };
        float far = ambientFar + (Math.min(22, ambientFar) - ambientFar) * swarmAlpha;
        float near = Math.min(event.getNearPlaneDistance(), far * (.38f - .26f * swarmAlpha));
        event.setNearPlaneDistance(near);
        event.setFarPlaneDistance(far);
        event.setCanceled(true);
    }
}
