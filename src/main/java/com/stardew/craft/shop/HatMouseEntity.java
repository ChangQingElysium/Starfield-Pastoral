package com.stardew.craft.shop;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.player.PlayerDataManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.UUID;

/** The seller stands on the shop floor behind the middle of the two-block window. */
@EventBusSubscriber(modid = "stardewcraft")
public final class HatMouseEntity extends Entity {
    public static final float MODEL_SCALE = 1.5F;
    private static final Vec3 POSITION = new Vec3(-145.0, 64.0, 129.25);
    private static final BlockPos COUNTER = new BlockPos(-145, 64, 130);
    private static final UUID SELLER = UUID.fromString("21b3035d-afad-4859-92e7-c3c91580ea5e");

    public HatMouseEntity(EntityType<? extends HatMouseEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        setInvulnerable(true);
    }

    @SubscribeEvent public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == ModDimensions.STARDEW_VALLEY
                && level.getGameTime() % 20 == 0 && level.hasChunkAt(COUNTER) && level.getEntity(SELLER) == null) {
            for (var player : level.players()) {
                if (player.distanceToSqr(POSITION) < 64 * 64 && unlocked(player)) {
                    spawnSeller(level);
                    break;
                }
            }
        }
    }

    private static void spawnSeller(ServerLevel level) {
        if (level.getEntity(SELLER) != null) return;
        var mouse = ModEntities.HAT_MOUSE.get().create(level);
        if (mouse != null) {
            mouse.setUUID(SELLER);
            mouse.setPos(POSITION);
            level.addFreshEntity(mouse);
        }
    }

    public static boolean unlocked(ServerPlayer player) {
        return PlayerDataManager.getPlayerData(player).getStat("hatShopUnlocked") > 0;
    }

    @Override public boolean isPickable() {
        return !level().isClientSide || com.stardew.craft.client.renderer.entity.HatMouseRenderer.visible();
    }
    @Override public boolean isAttackable() { return false; }
    @Override public boolean isPushable() { return false; }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer buyer) {
            if (!unlocked(buyer) || !HatMouseShop.interact(buyer, COUNTER)) return InteractionResult.PASS;
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
