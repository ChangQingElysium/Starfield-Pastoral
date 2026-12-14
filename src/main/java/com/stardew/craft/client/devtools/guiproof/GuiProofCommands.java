package com.stardew.craft.client.devtools.guiproof;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.stardew.craft.StardewCraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;

import java.util.List;

/**
 * {@code /sdvgui list | open <id> | shoot <id|all> | snap <id|all> | stop}. Registered only when
 * {@link GuiProof#enabled()} (development environment); production clients never see the command.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class GuiProofCommands {
    private GuiProofCommands() { }

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        if (!GuiProof.enabled()) return;
        event.getDispatcher().register(Commands.literal("sdvgui")
                .then(Commands.literal("list").executes(GuiProofCommands::list))
                .then(Commands.literal("stop").executes(ctx -> {
                    GuiProofRunner.stop();
                    return reply(ctx, "[guiproof] stopping; restoring settings");
                }))
                .then(Commands.literal("open").then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                GuiProofRegistry.get().entries().stream().map(GuiProofEntry::id), b))
                        .executes(ctx -> {
                            GuiProofEntry entry = GuiProofRegistry.get().entry(StringArgumentType.getString(ctx, "id"));
                            if (entry == null) return reply(ctx, "[guiproof] unknown id");
                            GuiProofRunner.open(entry);
                            return 1;
                        })))
                .then(Commands.literal("shoot").then(target(true)))
                .then(Commands.literal("snap").then(target(false))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> target(boolean matrix) {
        return Commands.argument("target", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(java.util.stream.Stream.concat(
                        java.util.stream.Stream.of("all", "opening", "overnight"), GuiProofRegistry.get().entries().stream().map(GuiProofEntry::id)), b))
                .executes(ctx -> {
                    if (GuiProofRunner.running()) return reply(ctx, "[guiproof] already running (/sdvgui stop)");
                    String target = StringArgumentType.getString(ctx, "target");
                    List<GuiProofEntry> entries;
                    if ("all".equals(target)) {
                        entries = GuiProofRegistry.get().entries();
                    } else if ("overnight".equals(target)) {
                        entries = java.util.stream.Stream.of("overnight_levelup", "overnight_levelup_profession", "overnight_shipping")
                                .map(GuiProofRegistry.get()::entry).filter(java.util.Objects::nonNull).toList();
                    } else if ("opening".equals(target)) {
                        entries = java.util.stream.Stream.of("farm_setup", "profile_setup", "wizard_profile", "farm_join_select")
                                .map(GuiProofRegistry.get()::entry).filter(java.util.Objects::nonNull).toList();
                    } else {
                        GuiProofEntry entry = GuiProofRegistry.get().entry(target);
                        if (entry == null) return reply(ctx, "[guiproof] unknown id");
                        entries = List.of(entry);
                    }
                    GuiProofRunner.shoot(entries, matrix);
                    return reply(ctx, "[guiproof] shooting " + entries.size() + " screen(s)"
                            + (matrix ? " x 2 locales x 2 sizes x 3 scales" : " at current settings")
                            + "; keep the mouse still");
                });
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        GuiProofRegistry registry = GuiProofRegistry.get();
        reply(ctx, "[guiproof] " + registry.entries().size() + " screens:");
        for (GuiProofEntry e : registry.entries()) reply(ctx, "  " + e.id() + "  (" + e.screenClass() + ")");
        reply(ctx, "[guiproof] needs manual capture:");
        for (GuiProofRegistry.Manual m : registry.manualEntries()) reply(ctx, "  " + m.id() + ": " + m.reason());
        return 1;
    }

    private static int reply(CommandContext<CommandSourceStack> ctx, String text) {
        ctx.getSource().sendSystemMessage(Component.literal(text));
        return 1;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (GuiProof.enabled()) GuiProofRunner.tick();
    }
}
