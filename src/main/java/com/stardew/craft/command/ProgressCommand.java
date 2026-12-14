package com.stardew.craft.command;

import com.mojang.brigadier.CommandDispatcher;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.gingerisland.WillyDockService;
import com.stardew.craft.player.PlayerDisplayName;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class ProgressCommand {
    private enum Unlock {
        GINGER_ISLAND("ginger_island", "stardewcraft.jei.location.ginger_island", null),
        QUARRY("quarry", "stardewcraft.location.quarry", CCStoryFlags.CC_CRAFTS_ROOM),
        MINECARTS("minecarts", "entity.stardewcraft.minecart_station", CCStoryFlags.CC_BOILER_ROOM),
        DESERT_BUS("desert_bus", "block.stardewcraft.desert_bus_stop", CCStoryFlags.CC_VAULT);

        final String name;
        final String label;
        final String flag;

        Unlock(String name, String label, String flag) {
            this.name = name;
            this.label = label;
            this.flag = flag;
        }
    }

    private ProgressCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var unlock = Commands.literal("unlock");
        for (var milestone : Unlock.values()) {
            unlock.then(Commands.literal(milestone.name)
                    .executes(ctx -> unlock(ctx.getSource(), ctx.getSource().getPlayerOrException(), milestone))
                    .then(Commands.argument("player", EntityArgument.player())
                            .executes(ctx -> unlock(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), milestone))));
        }
        dispatcher.register(Commands.literal("stardew")
                .then(Commands.literal("progress").requires(source -> source.hasPermission(2)).then(unlock)));
    }

    private static int unlock(CommandSourceStack source, ServerPlayer player, Unlock milestone) {
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        if (farm == null || !farm.isFarmer(player.getUUID())
                || milestone == Unlock.GINGER_ISLAND && !WillyDockService.unlockForCommand(player)) {
            source.sendFailure(Component.translatable("stardewcraft.command.farm_cave.target_no_farm", PlayerDisplayName.get(player)));
            return 0;
        }
        if (milestone.flag != null) CCStoryFlags.addFarmFlag(player, milestone.flag);
        source.sendSuccess(() -> Component.translatable("stardewcraft.command.progress.unlocked",
                Component.translatable(milestone.label), PlayerDisplayName.get(player)), true);
        return 1;
    }
}
