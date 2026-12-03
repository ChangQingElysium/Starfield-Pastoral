package com.stardew.craft.npc.runtime;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmhouseUpgrades;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.List;
import java.util.UUID;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "stardewcraft")
public final class MarriageHomeCommand {
    enum Source { LOGIN, COMMAND, PICKER }

    private MarriageHomeCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("stardew")
                .then(Commands.literal("home")
                        .executes(ctx -> show(ctx.getSource().getPlayerOrException(), Source.COMMAND))
                        .then(Commands.argument("partner", StringArgumentType.string())
                                .then(Commands.argument("farm", UuidArgument.uuid())
                                        .executes(ctx -> choose(ctx.getSource().getPlayerOrException(),
                                                StringArgumentType.getString(ctx, "partner"),
                                                UuidArgument.getUuid(ctx, "farm"), Source.COMMAND))))));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            show(player, Source.LOGIN);
            FamilyNight.checkFullHouse(player);
        }
    }

    private static int show(ServerPlayer player, Source source) {
        var data = NpcFriendshipDataManager.get(player.serverLevel());
        var id = player.getUUID();
        var partner = data.committedPartner(id);
        if (partner != null) {
            var home = data.marriageFarm(player.serverLevel(), id, partner);
            if (home != null) {
                if (source != Source.LOGIN) showHome(player, home);
                return 1;
            }
            var houses = FarmhouseUpgrades.get(player.server);
            var candidates = NpcFriendshipDataManager.eligibleHomes(id, FarmInstanceRegistry.get(player.server),
                    farm -> houses.residentTier(player.server,id,FarmInstanceRegistry.get(player.server).getFarmByInstanceId(farm)) >= 1);
            if (!candidates.isEmpty()) {
                var question = Component.translatable("stardewcraft.marriage.home.choose");
                if (source != Source.COMMAND) {
                    var choices = candidates.stream().map(farm ->
                            new MarriageHomePicker.Home(farm.getInstanceId(), homeLabel(id, farm))).toList();
                    PacketDistributor.sendToPlayer(player,new MarriageHomePicker.Prompt(partner,question,choices));
                    return 1;
                }
                player.sendSystemMessage(question);
                for (var farm : candidates) {
                    String command = "/stardew home " + StringArgumentType.escapeIfRequired(partner) + " " + farm.getInstanceId();
                    player.sendSystemMessage(homeLabel(id, farm).withStyle(style -> style.withColor(ChatFormatting.GREEN)
                            .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))));
                }
                return 1;
            }
        }
        if (source != Source.LOGIN || partner != null)
            tell(player,Component.translatable("stardewcraft.marriage.home.none"));
        return 0;
    }

    static int choose(ServerPlayer player, String partner, UUID requested, Source source) {
        var data = NpcFriendshipDataManager.get(player.serverLevel());
        var home = data.marriageFarm(player.serverLevel(), player.getUUID(), partner, requested);
        if (home != null && requested.equals(home.getInstanceId())) {
            showHome(player, home);
            return 1;
        }
        // A stale choice may outlive a divorce, a deleted farm, or a successful earlier choice.
        show(player, source);
        return 0;
    }

    private static net.minecraft.network.chat.MutableComponent homeLabel(UUID resident, FarmInstance farm) {
        String key = farm.getOwnerUUID().equals(resident) ? "stardewcraft.marriage.home.farmhouse" : "stardewcraft.marriage.home.cabin";
        return Component.translatable(key, farm.getFarmName() + " (#" + (farm.getSlotIndex() + 1) + ")");
    }

    private static void showHome(ServerPlayer player, FarmInstance home) {
        tell(player, Component.translatable("stardewcraft.marriage.home.bound", homeLabel(player.getUUID(), home)));
    }

    private static void tell(ServerPlayer player, Component message) {
        if (player.getChatVisibility() == net.minecraft.world.entity.player.ChatVisiblity.HIDDEN)
            PacketDistributor.sendToPlayer(player,new MarriageHomePicker.Prompt("",message,List.of()));
        else player.sendSystemMessage(message);
    }
}
