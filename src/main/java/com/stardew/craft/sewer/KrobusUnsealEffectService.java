package com.stardew.craft.sewer;

import com.stardew.craft.server.PlayerScopedState;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewSimulationTaskScheduler;
import com.stardew.craft.weather.ModParticles;
import com.stardew.craft.world.MutantBugLairService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class KrobusUnsealEffectService {
    private static final Map<UUID, Vec3> PENDING = PlayerScopedState.track("KrobusUnsealEffectService.PENDING", new HashMap<>());

    private KrobusUnsealEffectService() {}

    public static void armAfterDialogue(ServerPlayer player, Entity krobus) {
        PENDING.put(player.getUUID(), krobus.position().add(0, krobus.getBbHeight() * .75, 0));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PENDING.remove(event.getEntity().getUUID());
    }

    public static void onDialogueClosed(ServerPlayer player, String npcId) {
        if (!"krobus".equals(npcId)) return;
        Vec3 start = PENDING.remove(player.getUUID());
        if (start == null || !isInSewer(player)) return;
        ServerLevel level = player.serverLevel();
        Vec3 seal = Vec3.atCenterOf(MutantBugLairService.ENTRANCE_PORTAL_BASE.above());
        Vec3 velocity = seal.subtract(start).scale(1.0 / 60);
        // NPC.checkAction waits for menus to close, then fires at 200 and 700 ms.
        for (int delay : new int[]{4, 14}) {
            StardewSimulationTaskScheduler.schedule(level, delay, () -> {
                level.playSound(null, start.x, start.y, start.z, ModSounds.DEBUFF_SPELL.get(), SoundSource.PLAYERS, 1, 1);
                level.sendParticles(ModParticles.KROBUS_UNSEAL.get(), start.x, start.y, start.z,
                        0, velocity.x, velocity.y, velocity.z, 1);
            });
        }
    }

    public static boolean isInSewer(Entity entity) {
        return entity.level().dimension() == ModDimensions.STARDEW_VALLEY && isInSewer(entity.blockPosition());
    }

    public static boolean isInSewer(BlockPos pos) {
        if (pos.getX() >= -1 && pos.getX() <= 1 && pos.getY() >= 51 && pos.getY() <= 54
                && pos.getZ() >= 68 && pos.getZ() <= 78) return true;
        return pos.getX() >= -1 && pos.getX() <= 39 && pos.getY() >= 49 && pos.getY() <= 58
                && pos.getZ() >= 36 && pos.getZ() <= 67;
    }
}
