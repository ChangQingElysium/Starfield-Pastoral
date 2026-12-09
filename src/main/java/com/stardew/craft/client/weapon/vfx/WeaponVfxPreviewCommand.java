package com.stardew.craft.client.weapon.vfx;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.stardew.craft.StardewCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;

import java.util.Arrays;
import java.util.Locale;

/**
 * {@code /sdvvfx <element> [component]} spawns the shared effects in front of the player so the
 * two tiers can be compared with and without a shader pack. Development clients only, or with
 * {@code -Dstardewcraft.vfxPreview=true}.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class WeaponVfxPreviewCommand {
    private WeaponVfxPreviewCommand() {}

    static boolean enabled() {
        return !FMLLoader.isProduction() || Boolean.getBoolean("stardewcraft.vfxPreview");
    }

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        if (!enabled()) return;
        event.getDispatcher().register(Commands.literal("sdvvfx")
                .then(Commands.argument("element", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                Arrays.stream(WeaponVfxElement.values()).map(WeaponVfxElement::id), b))
                        .executes(ctx -> run(ctx, "all"))
                        .then(Commands.argument("component", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(java.util.stream.Stream.concat(
                                        java.util.stream.Stream.of("all"),
                                        Arrays.stream(WeaponVfxComponent.values()).map(WeaponVfxComponent::id)), b))
                                .executes(ctx -> run(ctx, StringArgumentType.getString(ctx, "component"))))));
    }

    private static int run(CommandContext<CommandSourceStack> ctx, String component) {
        Player player = Minecraft.getInstance().player;
        if (player == null) return 0;
        WeaponVfxElement element = Arrays.stream(WeaponVfxElement.values())
                .filter(e -> e.id().equals(StringArgumentType.getString(ctx, "element").toLowerCase(Locale.ROOT)))
                .findFirst().orElse(null);
        if (element == null) {
            ctx.getSource().sendFailure(Component.literal("[sdvvfx] unknown element"));
            return 0;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
        Vec3 side = new Vec3(-flat.z, 0, flat.x);
        Vec3 ahead = eye.add(flat.scale(2.5));
        Vec3 feet = player.position().add(flat.scale(0.6));
        boolean all = "all".equals(component);
        if (all || "arc".equals(component)) {
            // Right-to-left horizontal swing at chest height, as seen from the player.
            WeaponVfx.arc(element, eye.add(0, -0.35, 0), side, flat, (float) Math.toRadians(-60), (float) Math.toRadians(-120), 1.6F, 0.6F);
        }
        if (all || "thrust".equals(component)) {
            WeaponVfx.thrust(element, eye.add(flat.scale(0.6)).add(0, -0.3, 0), eye.add(flat.scale(2.4)).add(0, -0.3, 0), 0.5F);
        }
        if (all || "fan".equals(component)) {
            WeaponVfx.fan(element, feet, flat, (float) Math.toRadians(60), 3.0F);
        }
        if (all || "ring".equals(component)) {
            WeaponVfx.ring(element, ahead.add(side.scale(1.6)), look.scale(-1), 0.2F, 1.0F, 0.5F);
        }
        if (all || "star".equals(component)) {
            WeaponVfx.star(element, ahead.add(side.scale(-1.2)), 1.0F);
        }
        if (all || "crack".equals(component)) {
            WeaponVfx.crack(element, player.position().add(flat.scale(2.5)), 2.0F, player.getYRot());
        }
        if (all || "spark".equals(component) || "mote".equals(component)) {
            var random = player.getRandom();
            for (int i = 0; i < 10; i++) {
                Vec3 velocity = new Vec3(random.nextGaussian(), 1.5 + random.nextDouble() * 2, random.nextGaussian());
                if (all || "spark".equals(component)) WeaponVfx.spark(element, ahead, velocity.scale(2.0), 9.8F);
                WeaponVfxComponent.Mote kind = WeaponVfxComponent.Mote.values()[i % 4];
                if (all || "mote".equals(component)) WeaponVfx.mote(element, kind, ahead, velocity, 6.0F, 0.15F);
            }
        }
        ctx.getSource().sendSuccess(() -> Component.literal("[sdvvfx] " + element.id() + " " + component
                + (WeaponVfxTier.enhanced() ? " (enhanced)" : " (base)")), false);
        return 1;
    }
}
