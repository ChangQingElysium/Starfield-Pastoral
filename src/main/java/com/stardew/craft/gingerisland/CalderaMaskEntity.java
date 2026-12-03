package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.network.payload.HudHintPayload;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Per-visitor appearance over the lava beside the west path, at Caldera tile (14,28). */
public final class CalderaMaskEntity extends Entity {
    private static final Vec3 FACE = new Vec3(7.60625, 94.25, 34.36);
    private static final Vec3 LEGACY_FACE = new Vec3(14.60625, 94.25, 28.36);
    private static final String CLAIM = "gotCAMask";
    private UUID recipient;

    public CalderaMaskEntity(EntityType<? extends CalderaMaskEntity> type, Level level) {
        super(type,level);
        setNoGravity(true);
        noPhysics = true;
    }

    private static boolean eligible(ServerPlayer player, ServerLevel host) {
        if (host == null || player.isSpectator() || !player.isAlive()
                || PlayerDataManager.getPlayerData(player).hasMailFlag(CLAIM)) return false;
        var farms = FarmInstanceRegistry.get(host.getServer());
        return VolcanoPassages.owner(host, player.blockPosition()).map(farms::getFarmByInstanceId)
                .map(farm -> PlayerDataManager.getPlayerData(farm.getOwnerUUID()).hasMailFlag("Farm_Eternal")).orElse(false);
    }

    static void showFor(ServerPlayer player, ServerLevel host) {
        var position = player.level().dimension().equals(com.stardew.craft.core.ModDimensions.LEGACY_CALDERA) ? LEGACY_FACE : FACE;
        if (player.level().dimension() == IslandInstanceSlots.DIMENSION)
            position = position.add(Vec3.atLowerCornerOf(IslandInstanceSlots.summitOffset(player.blockPosition())));
        if (player.distanceToSqr(position) > 32 * 32 || !eligible(player,host)) return;
        var level = player.serverLevel();
        if (!level.getEntitiesOfClass(CalderaMaskEntity.class,AABB.ofSize(position,2,3,2),face -> player.getUUID().equals(face.recipient)).isEmpty()) return;
        var face = ModEntities.CALDERA_MASK.get().create(level);
        if (face == null) return;
        face.recipient = player.getUUID();
        face.setPos(position);
        level.addFreshEntity(face);
    }

    @Override public boolean broadcastToPlayer(ServerPlayer player) { return player.getUUID().equals(recipient); }
    @Override public boolean isPickable() { return isAlive(); }
    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || tickCount % 20 != 0) return;
        var visitor = level.getPlayerByUUID(recipient);
        if (!(visitor instanceof ServerPlayer player) || player.distanceToSqr(this) > 32 * 32
                || !eligible(player,VolcanoSummit.returnLevel(player))) discard();
    }

    @Override public InteractionResult interact(Player visitor, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (!(visitor instanceof ServerPlayer player) || !isAlive() || !player.getUUID().equals(recipient)
                || !PortEntities.canInteractWithEntity(player, this,0) || !eligible(player,VolcanoSummit.returnLevel(player))) return InteractionResult.PASS;
        var hat = new ItemStack(ModItems.CALDERA_MASK.get());
        if (!player.getInventory().add(hat)) {
            HudHintPayload.send(player, "stardewcraft.animal.produce.inventory_full");
            return InteractionResult.CONSUME;
        }
        var data = PlayerDataManager.getPlayerData(player);
        data.addMailFlag(CLAIM);
        PlayerDataEventHandler.syncPlayerData(player,data);
        player.inventoryMenu.broadcastChanges();
        player.playNotifySound(ModSounds.CALDERA_MONKEY.get(),SoundSource.AMBIENT,1,1);
        discard();
        return InteractionResult.CONSUME;
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
