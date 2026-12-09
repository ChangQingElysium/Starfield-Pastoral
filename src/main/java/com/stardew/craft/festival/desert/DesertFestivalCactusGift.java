package com.stardew.craft.festival.desert;

import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.network.chat.Component;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import java.util.List;

@com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber(modid = "stardewcraft")
final class DesertFestivalCactusGift {
    private static final String TEXT = "stardewcraft.desert_festival.cactus.";
    private static final String DISPLAY = "sdv_desert_cactus_reveal";
    private static final List<com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.sounds.SoundEvent, net.minecraft.sounds.SoundEvent>> VOICES =
            List.of(ModSounds.PIG, ModSounds.DUCK, ModSounds.DOG_BARK, ModSounds.PET_CAT, ModSounds.CAMEL);
    private static final Map<UUID, Reveal> REVEALS = ServerScopedState.track("DesertFestivalCactusGift.REVEALS", new HashMap<>());
    private static int nextToken;

    private static final class Reveal {
        final int token = ++nextToken;
        final int day = StardewTimeManager.get().getAbsoluteDay();
        final int design, voice, remark;
        long started = -1;
        UUID display;
        boolean awaitingCollection;

        Reveal(ServerPlayer player) {
            long farmer = player.getUUID().getMostSignificantBits() ^ player.getUUID().getLeastSignificantBits();
            int seed = StardewDeterministicRandom.createSeedFromDoubles(farmer, StardewTimeManager.get().getCurrentYear(), 0, 0, 0);
            var random = StardewDeterministicRandom.create(seed, 0, 0);
            int top = random.nextInt(24), middle = random.nextInt(24);
            var soundRandom = random.copy();
            voice = soundRandom.nextInt(VOICES.size());
            design = (top * 24 + middle) * 16 + random.nextInt(16);
            remark = 1 + random.nextInt(5);
        }

        void dismiss(ServerLevel level) {
            if (display != null && level.getEntity(display) instanceof Display entity) entity.discard();
            display = null;
        }
    }

    private static boolean reachable(ServerPlayer p) {
        return DesertFestivalService.canReachInteraction(p,DesertFestivalMap.tile(28,66),DesertFestivalMap.tile(29,66).above());
    }
    private static String mail() {return "Y"+StardewTimeManager.get().getCurrentYear()+"_Cactus";}
    private static boolean ready(ServerPlayer p) {
        if (!reachable(p)) return false;
        String reason = !DesertFestivalService.isFestivalOpen() ? "closed"
                : p.getInventory().getFreeSlot()<0 ? "yes_full"
                : PlayerDataManager.getPlayerData(p).hasMailFlag(mail()) ? "collected" : null;
        if (reason == null) return true;
        ObjectDialogueService.show(p,TEXT+reason);
        return false;
    }
    static void visit(ServerPlayer p) {
        if (!ready(p) || REVEALS.containsKey(p.getUUID())) return;
        DesertFestivalSpecialInteractionService.sendQuestion(p,"cactus",-1,TEXT+"intro_"+(1+p.getRandom().nextInt(3)),
                Component.translatable(TEXT+"question"),java.util.List.of(
                DesertFestivalSpecialInteractionService.response("yes",Component.translatable("stardewcraft.ui.yes"),p),
                DesertFestivalSpecialInteractionService.response("no",Component.translatable("stardewcraft.ui.no"),p)));
    }
    static void answer(ServerPlayer player, String context, int token, String choice) {
        UUID id = player.getUUID();
        var level = player.serverLevel();
        if ("cactus".equals(context)) {
            if (!ready(player) || REVEALS.containsKey(id)) return;
            if ("no".equals(choice)) { ObjectDialogueService.show(player, TEXT + "no"); return; }
            if (!"yes".equals(choice)) return;
            var reveal = new Reveal(player);
            REVEALS.put(id, reveal);
            dialogue(player, reveal, "cactus_intro", "yes_intro");
            return;
        }
        var reveal = REVEALS.get(id);
        if (reveal == null || reveal.token != token || !"ready".equals(choice)) return;
        if (!ready(player)) {
            reveal.dismiss(level);
            REVEALS.remove(id);
            return;
        }
        if ("cactus_intro".equals(context) && reveal.started < 0) {
            reveal.started = level.getGameTime();
        } else if ("cactus_collect".equals(context) && reveal.awaitingCollection) {
            reveal.dismiss(level);
            REVEALS.remove(id);
            if (player.getInventory().add(DesertCactusBlock.stack(reveal.design))) {
                PlayerDataManager.getPlayerData(player).addMailFlag(mail());
                player.inventoryMenu.broadcastChanges();
                player.playNotifySound(ModSounds.COIN.get(), SoundSource.PLAYERS, 1, 1);
            }
        }
    }

    private static void dialogue(ServerPlayer player, Reveal reveal, String stage, String key) {
        DesertFestivalSpecialInteractionService.sendQuestion(player, stage, reveal.token, "",
                Component.translatable(TEXT + key), List.of());
    }

    private static void show(ServerLevel level, Reveal reveal) {
        var tag = new CompoundTag();
        tag.putString("id", "minecraft:item_display");
        tag.put("item", com.stardew.craft.port.PortItemStacks.save(DesertCactusBlock.stack(reveal.design), level.registryAccess()));
        tag.putString("item_display", "fixed");
        tag.putInt("teleport_duration", 1);
        var display = EntityType.loadEntityRecursive(tag, level, e -> e);
        if (display == null) return;
        // The most recent reveal owns the shared pedestal. Each visitor keeps their own pending gift.
        for (var other : REVEALS.values()) other.dismiss(level);
        var pos = DesertFestivalMap.tile(29, 66);
        display.addTag(DISPLAY);
        display.moveTo(pos.getX() + .5, pos.getY() + 1.25, pos.getZ() + .5, 180, 0);
        if (level.addFreshEntity(display)) reveal.display = display.getUUID();
        level.playSound(null, pos, ModSounds.THROW_DOWN_ITEM.get(), SoundSource.BLOCKS, 1, 1);
    }

    private static void animate(ServerLevel level, Reveal reveal, int age) {
        if (age == 0) show(level, reveal);
        if (reveal.display == null || !(level.getEntity(reveal.display) instanceof Display entity)) return;
        var pos = DesertFestivalMap.tile(29, 66);
        double t = Math.min(1.0, age / 15.0);
        double height = t < .6 ? Math.sin(Math.PI * t / .6) : .5 * Math.sin(Math.PI * (t - .6) / .4);
        double shake = age >= 20 && age < 25 ? .028 * Math.sin((age - 20) * Math.PI * .75) : 0;
        entity.setPos(pos.getX() + .5 - t * 1.5 + shake, pos.getY() + 1.25 + height, pos.getZ() + .5);
        if (age == 10 || age == 15) level.playSound(null, pos, ModSounds.THUD_STEP.get(), SoundSource.BLOCKS, 1, 1);
        if (age == 20) level.playSound(null, pos, VOICES.get(reveal.voice).get(), SoundSource.BLOCKS, 1, 1);
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void tick(com.stardew.craft.port.net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (REVEALS.isEmpty()) return;
        var level = event.getServer().getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        if (level == null) return;
        for (var it = REVEALS.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            var reveal = entry.getValue();
            var player = level.getServer().getPlayerList().getPlayer(entry.getKey());
            if (player == null || player.serverLevel() != level || !reachable(player)
                    || reveal.day != StardewTimeManager.get().getAbsoluteDay() || !DesertFestivalService.isFestivalOpen()) {
                reveal.dismiss(level);
                it.remove();
                continue;
            }
            if (reveal.started < 0 || reveal.awaitingCollection) continue;
            int elapsed = (int)(level.getGameTime() - reveal.started);
            if (elapsed >= 20 && elapsed <= 45) animate(level, reveal, elapsed - 20);
            if (elapsed >= 60) {
                reveal.awaitingCollection = true;
                dialogue(player, reveal, "cactus_collect", "yes_" + reveal.remark);
            }
        }
    }
    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void onServerStopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
        REVEALS.clear();
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void onEntityLoad(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity() instanceof net.minecraft.world.entity.Display display
                && display.getTags().contains(DISPLAY)) event.setCanceled(true);
    }

    static void cleanup(ServerLevel level) {
        var zone=new net.minecraft.world.phys.AABB(DesertFestivalMap.tile(29,66)).inflate(4);
        level.getEntitiesOfClass(net.minecraft.world.entity.Display.class,zone,d->d.getTags().contains(DISPLAY)).forEach(e->e.discard());
        REVEALS.clear();
    }
}
