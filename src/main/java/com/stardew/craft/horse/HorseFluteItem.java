package com.stardew.craft.horse;

import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.item.SimpleStardewItem;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid="stardewcraft")
public final class HorseFluteItem extends SimpleStardewItem {
    private static final int PLAY_TICKS = 30;
    private record Call(UUID horse, int due) {}
    private static final Map<UUID,Call> CALLS = new HashMap<>();

    public HorseFluteItem(Properties properties) { super("stardewcraft.type.utility", 3000, properties); }

    @Override public UseAnim getUseAnimation(ItemStack item) { return UseAnim.TOOT_HORN; }
    @Override public int getUseDuration(ItemStack item) { return PLAY_TICKS; }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        var stack = user.getItemInHand(hand);
        if (!(user instanceof ServerPlayer player)) return InteractionResultHolder.success(stack);
        if (CALLS.containsKey(player.getUUID()) || player.isSpectator()) return InteractionResultHolder.pass(stack);
        var stables = StableHorses.get(player.server);
        var id = stables.ownedBy(player.getUUID());
        Horse horse = id == null ? null : stables.find(player.server, id);
        String error = restriction(player, id, horse);
        if (error != null) {
            fail(player,error);
            return InteractionResultHolder.fail(stack);
        }
        var at = player.blockPosition();
        if (horse != null && horse.level() == level && Math.abs(horse.getBlockX()-at.getX())<=1
                && Math.abs(horse.getBlockZ()-at.getZ())<=1 && Math.abs(horse.getY()-player.getY())<2)
            return InteractionResultHolder.consume(stack);
        stables.requestSource(player.server,id);
        CALLS.put(player.getUUID(), new Call(id, player.server.getTickCount()+PLAY_TICKS));
        level.playSound(null, at, ModSounds.HORSE_FLUTE.get(), SoundSource.PLAYERS, 1f, 1f);
        player.startUsingItem(hand);
        player.getCooldowns().addCooldown(this,PLAY_TICKS);
        return InteractionResultHolder.consume(stack);
    }

    private static String restriction(ServerPlayer player, UUID id, Horse horse) {
        if (id == null) return "NoHorse";
        var level = player.serverLevel();
        var pos = player.blockPosition();
        if (!level.dimensionType().hasSkyLight()
                || StardewLocations.find(level,pos).map(loc -> loc.indoor()).orElse(false)
                || level.dimension().equals(com.stardew.craft.core.ModMiningDimensions.STARDEW_MINING)
                || com.stardew.craft.gingerisland.IslandClimate.indoorRoom(level, pos))
            return "InvalidLocation";
        // Two adjacent source-map tiles from the caller's feet, with enough height for the mount.
        var dest = destination(player);
        var body = horse == null ? net.minecraft.world.entity.EntityType.HORSE.getDimensions() : horse.getDimensions(horse.getPose());
        var box = body.makeBoundingBox(dest);
        if (!level.getWorldBorder().isWithinBounds(box) || level.getBlockCollisions(null, box).iterator().hasNext()
                || !floorAt(level,pos,dest.y) || !floorAt(level,pos.east(),dest.y)) return "NoClearance";
        if (horse != null && horse.isVehicle()) return "InUse";
        if (!level.getEntitiesOfClass(LivingEntity.class, box,
                other -> other != player && other != horse && other.isAlive() && !other.isSpectator()).isEmpty()) return "NoClearance";
        return null;
    }

    private static boolean floorAt(ServerLevel level, BlockPos pos, double feetY) {
        var probe = new AABB(pos.getX()+.3,feetY-.0625,pos.getZ()+.3,pos.getX()+.7,feetY,pos.getZ()+.7);
        return level.getBlockCollisions(null,probe).iterator().hasNext();
    }
    private static Vec3 destination(ServerPlayer p) {
        return new Vec3(p.getBlockX()+1.0,p.getY(),p.getBlockZ()+.5);
    }
    private static void fail(ServerPlayer p,String key) {
        p.displayClientMessage(Component.translatable("stardewcraft.horse."+key).withStyle(net.minecraft.ChatFormatting.RED),true);
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var call=CALLS.get(player.getUUID());
        if (call == null || player.server.getTickCount()<call.due()) return;
        if (!player.isAlive() || player.isSpectator()) { CALLS.remove(player.getUUID()); return; }
        var data=StableHorses.get(player.server);
        var horse=data.find(player.server,call.horse());
        String error=restriction(player,call.horse().equals(data.ownedBy(player.getUUID()))?call.horse():null,horse);
        if (horse==null && error==null && player.server.getTickCount()-call.due()<40) {
            data.requestSource(player.server,call.horse()); return;
        }
        CALLS.remove(player.getUUID());
        if (horse==null && error==null) error="NoHorse";
        if (error!=null) {fail(player,error);return;}
        var source=(ServerLevel)horse.level();
        var from=horse.position();
        var to=destination(player);
        if (StableHorses.warp(horse,player.serverLevel(),to)==null) { fail(player,"NoHorse"); return; }
        warpEffects(source,from);
        warpEffects(player.serverLevel(),to);
        for (int x=3;x>=-3;x--) player.serverLevel().sendParticles(ParticleTypes.POOF,to.x+x,to.y+.18,to.z,1,.1,.05,.1,.01);
    }
    private static void warpEffects(ServerLevel level,Vec3 pos) {
        level.playSound(null,BlockPos.containing(pos),ModSounds.WAND.get(),SoundSource.PLAYERS,1,1);
        level.sendParticles(ParticleTypes.CLOUD,pos.x,pos.y+.65,pos.z,8,.52,.35,.48,.035);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {CALLS.remove(event.getEntity().getUUID());}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {CALLS.clear();}
}
