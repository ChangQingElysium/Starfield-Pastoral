package com.stardew.craft.festival.fair;

import com.stardew.craft.blockentity.FairStrengthTesterBlockEntity;
import com.stardew.craft.festival.FairFestivalService;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

@com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber(modid = "stardewcraft")
public final class FairStrengthGameService {
    private record Invitation(FairStrengthTesterBlockEntity machine, long expires) {}
    private static final java.util.Map<ServerPlayer, Invitation> invitations = new java.util.WeakHashMap<>();

    private FairStrengthGameService() {}

    public static boolean canPlay(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && FairFestivalService.canUseFairInteraction(player);
    }

    public static void addressShowman(ServerPlayer player) {
        BlockPos pos = new BlockPos(3, 64, -7);
        if (!canPlay(player) || !pos.closerToCenterThan(player.position(), 6)
                || !(player.serverLevel().getBlockEntity(pos) instanceof FairStrengthTesterBlockEntity machine)) return;
        if (machine.operator() == null && !machine.onTread(player)) {
            invitations.put(player, new Invitation(machine, player.serverLevel().getGameTime() + 600));
            com.stardew.craft.network.ObjectDialogueService.show(player, "stardewcraft.fair.strength.arrow");
            return;
        }
        invitations.remove(player);
        open(player, pos);
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void stepOnTread(com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var invitation = invitations.get(player);
        if (invitation == null) return;
        var machine = invitation.machine();
        if (machine.isRemoved() || machine.getLevel() != player.level() || !canPlay(player)
                || invitation.expires() < player.level().getGameTime()
                || !machine.getBlockPos().closerToCenterThan(player.position(), 7)) {
            invitations.remove(player);
        } else if (machine.onTread(player)) {
            invitations.remove(player);
            open(player, machine.getBlockPos());
        }
    }

    private static void open(ServerPlayer player, BlockPos pos) {
        if (!canPlay(player)) {
            player.displayClientMessage(Component.translatable("message.stardewcraft.fair.game.closed"), true);
            return;
        }
        if (!(player.serverLevel().getBlockEntity(pos) instanceof FairStrengthTesterBlockEntity machine)) return;
        if (!machine.onTread(player)) {
            player.displayClientMessage(Component.translatable("stardewcraft.fair.strength.arrow"), true);
            return;
        }
        if (machine.operator() != null && !player.getUUID().equals(machine.operator())) {
            player.displayClientMessage(Component.translatable("stardewcraft.fair.strength.busy"), true);
            return;
        }
        if (machine.operator() == null) {
            machine.start(player);
            player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, machine.worldPoint(-15, 20, 0));
            player.serverLevel().playSound(null, pos, ModSounds.COWBOY_MONSTERHIT.get(), SoundSource.BLOCKS, .65F, 1F);
        }
        if (machine.aiming()) player.displayClientMessage(Component.translatable("stardewcraft.fair.strength.strike",
            Component.keybind("key.attack")), true);
    }

    public static void strike(ServerPlayer player, BlockPos pos, long attempt) {
        ServerLevel level = player.serverLevel();
        if (!canPlay(player) || !pos.closerToCenterThan(player.position(), 4) || !level.hasChunkAt(pos)) return;
        if (level.getBlockEntity(pos) instanceof FairStrengthTesterBlockEntity machine) {
            machine.swing(player, attempt);
        }
    }

    public static void impact(ServerLevel level, FairStrengthTesterBlockEntity machine) {
        var anvil = machine.worldPoint(-2.5, 10, -1);
        level.playSound(null, anvil.x, anvil.y, anvil.z, ModSounds.HAMMER.get(), SoundSource.BLOCKS, 1, 1);
        level.sendParticles(ParticleTypes.CRIT, anvil.x, anvil.y, anvil.z, 6, .09, .04, .08, .04);
    }

    public static void award(ServerPlayer player, int power) {
        boolean token = power < 2 || power >= 99;
        Component result;
        if (token) {
            PlayerStardewDataAPI.addFairStarTokens(player, 1);
            result = Component.translatable(power < 2 ? "stardewcraft.fair.strength.result.zero" :
                    "stardewcraft.fair.strength.result.perfect");
        } else {
            result = Component.translatable("stardewcraft.fair.strength.result.level", Component.translatable(strengthLevelKey(power)));
        }
        com.stardew.craft.network.ObjectDialogueService.show(player, result);
        player.playNotifySound(token ? ModSounds.PURCHASE.get() : ModSounds.DWOP.get(), SoundSource.PLAYERS, 1, 1);
    }

    private static String strengthLevelKey(int power) {
        return switch (power) {
            case 97, 98 -> "stardewcraft.fair.strength.level.mammoth";
            case 93, 94, 95, 96 -> "stardewcraft.fair.strength.level.gorilla";
            case 91, 92 -> "stardewcraft.fair.strength.level.bulldozer";
            case 88, 90 -> "stardewcraft.fair.strength.level.ox";
            case 87, 89 -> "stardewcraft.fair.strength.level.horse";
            case 84, 85, 86 -> "stardewcraft.fair.strength.level.lumberjack";
            case 82, 83 -> "stardewcraft.fair.strength.level.mountain_troll";
            case 80, 81 -> "stardewcraft.fair.strength.level.bodybuilder";
            case 77, 78, 79 -> "stardewcraft.fair.strength.level.iron";
            case 73, 74, 75, 76 -> "stardewcraft.fair.strength.level.tree_trunk";
            case 69, 70, 71, 72 -> "stardewcraft.fair.strength.level.orc";
            case 64, 65, 66, 67, 68 -> "stardewcraft.fair.strength.level.gym_teacher";
            case 60, 61, 62, 63 -> "stardewcraft.fair.strength.level.boulder";
            case 56, 57, 58, 59 -> "stardewcraft.fair.strength.level.angry_hog";
            case 54, 55 -> "stardewcraft.fair.strength.level.small_donkey";
            case 52, 53 -> "stardewcraft.fair.strength.level.sheep_dog";
            case 50, 51 -> "stardewcraft.fair.strength.level.sandstone";
            case 48, 49 -> "stardewcraft.fair.strength.level.scrap_metal";
            case 46, 47 -> "stardewcraft.fair.strength.level.hot_mustard";
            case 44, 45 -> "stardewcraft.fair.strength.level.leather_boot";
            case 42, 43 -> "stardewcraft.fair.strength.level.prairie_dog";
            case 40, 41 -> "stardewcraft.fair.strength.level.hardened_clay";
            case 38, 39 -> "stardewcraft.fair.strength.level.balsa_wood";
            case 36, 37 -> "stardewcraft.fair.strength.level.cardboard";
            case 34, 35 -> "stardewcraft.fair.strength.level.pancake";
            case 32, 33 -> "stardewcraft.fair.strength.level.buttermilk";
            case 30, 31 -> "stardewcraft.fair.strength.level.paper_mache";
            case 28, 29 -> "stardewcraft.fair.strength.level.trout";
            case 26, 27 -> "stardewcraft.fair.strength.level.twig";
            case 24, 25 -> "stardewcraft.fair.strength.level.carrot_stick";
            case 22, 23 -> "stardewcraft.fair.strength.level.mouse";
            case 20, 21 -> "stardewcraft.fair.strength.level.george_knee";
            case 18, 19 -> "stardewcraft.fair.strength.level.baby_duck";
            case 16, 17 -> "stardewcraft.fair.strength.level.soggy_spaghetti";
            case 14, 15 -> "stardewcraft.fair.strength.level.goldfish";
            case 12, 13 -> "stardewcraft.fair.strength.level.shrimp";
            case 10, 11 -> "stardewcraft.fair.strength.level.toothpick";
            case 8, 9 -> "stardewcraft.fair.strength.level.alfredo_sauce";
            case 6, 7 -> "stardewcraft.fair.strength.level.wet_tissue";
            case 4, 5 -> "stardewcraft.fair.strength.level.skim_milk";
            case 2, 3 -> "stardewcraft.fair.strength.level.plankton";
            default -> "stardewcraft.fair.strength.level.plankton";
        };
    }
}
