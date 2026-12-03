package com.stardew.craft.client.hud;

import com.mojang.math.Axis;
import com.stardew.craft.Config;
import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewObjectDialogueScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.WalnutFeedback;
import com.stardew.craft.sound.ModSounds;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class WalnutHud {
    private static final ResourceLocation CURSORS = new ResourceLocation("stardewcraft", "textures/gui/mouse_cursors2.png");
    private static final MoneyDial DIAL = new MoneyDial(3, false);
    private static final Map<Integer, Pickup> pickups = new HashMap<>();
    private record Pickup(int start, boolean first, ClientLevel level) {}
    private static int clock, target, opened, changed;
    private static boolean visible;

    private WalnutHud() {}

    public static void show(WalnutFeedback notice) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (!visible || clock - changed >= 100 || target != notice.before()) {
            opened = clock;
            DIAL.reset(notice.before());
        }
        target = notice.after();
        changed = clock;
        visible = true;
        if (notice.before() == notice.after()) {
            opened = clock - 10;
            return;
        }
        if (notice.actor() >= 0) pickups.put(notice.actor(), new Pickup(clock, notice.first(), mc.level));
        mc.player.playSound(ModSounds.GOLDEN_WALNUT.get(), .85F, 1F);
    }

    private static boolean canPresent(Minecraft mc) {
        return mc.player != null && mc.level != null && (mc.screen == null || mc.screen instanceof StardewConfirmDialogScreen
                || mc.screen instanceof StardewObjectDialogueScreen) && !EventPlayer.get().isRunning();
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        visible = false;
        pickups.clear();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        pickups.values().removeIf(p -> p.level != mc.level);
        if (!canPresent(mc) || mc.isPaused()) return;
        clock++;
        if (clock - changed >= 110) visible = false;
        pickups.values().removeIf(p -> clock - p.start >= (p.first ? 30 : 24));
    }

    @SubscribeEvent public static void draw(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (!visible || !canPresent(mc) || mc.options.hideGui) return;
        float now = clock + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false);
        float slide = Mth.clamp(Math.min((now - opened) / 10F, (changed + 110 - now) / 10F), 0, 1);
        float scale = StardewHudLayout.visualScaleFactor(Config.HudElement.MAIN);
        drawCounter(event.getGuiGraphics(), 4, slide, scale, ModItems.GOLDEN_WALNUT.get().getDefaultInstance(),
                DIAL, slide < .5F && now - opened < 5 ? DIAL.getCurrentValue() : target);
    }

    static boolean occupiesCorner() {
        return visible && canPresent(Minecraft.getInstance());
    }

    static void drawCounter(net.minecraft.client.gui.GuiGraphics g, int left, float slide, float scale,
                            net.minecraft.world.item.ItemStack icon, MoneyDial dial, int value) {
        var pose = g.pose();
        pose.pushPose();
        pose.scale(scale, scale, 1);
        pose.translate(left, (slide - 1) * 26, 0);
        g.blit(CURSORS, 0, 0, 48, 176, 52, 26, 256, 320);
        g.renderItem(icon, 4, 6);
        dial.draw(g, 27, 10, value);
        pose.popPose();
    }

    public static float holdUpAmount(Player player, float partialTick) {
        var pickup = pickups.get(player.getId());
        if (pickup == null || !pickup.first || pickup.level != player.level() || player.isUsingItem()
                || !canPresent(Minecraft.getInstance())) return 0;
        float age = clock - pickup.start + partialTick;
        float t = Mth.clamp(Math.min(age / 7F, (30 - age) / 6F), 0, 1);
        return t * t * (3 - 2 * t);
    }

    @SubscribeEvent public static void drawPickup(RenderLevelStageEvent event) {
        var mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || pickups.isEmpty() || !canPresent(mc)) return;
        var camera = event.getCamera();
        var ps = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        float partial = event.getPartialTick();
        for (var entry : pickups.entrySet()) {
            var actor = mc.level.getEntity(entry.getKey());
            if (!(actor instanceof Player) || actor.isInvisible() || entry.getValue().level != mc.level) continue;
            var pickup = entry.getValue();
            float age = clock - pickup.start + partial;
            if (actor == camera.getEntity() && !camera.isDetached()) continue;
            float travel = Mth.clamp(age / 12F, 0, 1);
            float rise = 1 - (1 - travel) * (1 - travel);
            Vec3 offset = actor.getPosition(partial).subtract(camera.getPosition()).add(0, actor.getBbHeight() + (pickup.first ? -.03 + .32 * rise : .08 + .42 * rise), 0);
            ps.pushPose();
            ps.translate(offset.x, offset.y, offset.z);
            ps.mulPose(camera.rotation());
            float leave = Mth.clamp(((pickup.first ? 30 : 24) - age) / 5F, 0, 1);
            int light = LevelRenderer.getLightColor(mc.level, actor.blockPosition().above());
            if (pickup.first) {
                float size = .44F * Math.min(1, (age + 1) / 4F) * leave;
                ps.scale(size, size, size);
                ps.mulPose(Axis.YP.rotationDegrees(-12 + 16 * rise));
                mc.getItemRenderer().renderStatic(ModItems.GOLDEN_WALNUT.get().getDefaultInstance(), ItemDisplayContext.FIXED,
                        light, OverlayTexture.NO_OVERLAY, ps, buffers, mc.level, actor.getId());
            } else {
                float u = ((int)(age / 2) % 4) / 16F;
                var v = buffers.getBuffer(RenderType.entityCutoutNoCull(CURSORS));
                float size = .21F * leave;
                var mat = ps.last();
                for (int i = 0; i < 4; i++) {
                    boolean right = i == 1 || i == 2, top = i >= 2;
                    PortVertex.of(v).addVertex(mat, right ? size : -size, top ? size : -size, 0).setColor(-1)
                            .setUv(u + (right ? 1F/16 : 0), (top ? 240F : 256F) / 320F)
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(mat, 0, 0, 1).endVertex();
                }
            }
            ps.popPose();
        }
        buffers.endBatch();
    }
}
