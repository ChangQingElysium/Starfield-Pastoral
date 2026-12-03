package com.stardew.craft.client.cutscene;

import com.google.gson.JsonObject;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.gui.common.StardewGuiViewport;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.command.EventCommandFactory;
import com.stardew.craft.cutscene.command.SceneSequenceCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.ArrayList;
import java.util.List;

/** The illustrated scenario is shown behind normal dialogue and the normal choice screen. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public record SolarionBoardGame(int slide) implements EventCommand {
    private static final ResourceLocation ART = ResourceLocation.parse("stardewcraft:textures/gui/events/solarion_scenes.png");
    private static final ResourceLocation BORDER = ResourceLocation.parse("stardewcraft:textures/gui/events/solarion_border.png");
    private static final int CLOSED = -3, RESULT = -2, SHAKE = -1;
    private static int showing = CLOSED;
    private static int effectStart;
    private static String grade;

    @Override public void start(EventPlayer story) {
        if (slide == SHAKE) {
            effectStart = story.presentationTick();
            return;
        }
        showing = slide;
        effectStart = slide == RESULT ? story.presentationTick() : -100;
        if (slide == RESULT) {
            int points = 0;
            for (String flag : List.of("killedSkeleton", "destroyedPods", "savedFriends"))
                if (ClientPlayerDataCache.hasMailFlag(flag)) points++;
            grade = "DCBA".substring(points, points + 1);
        }
    }

    public static void clear() { showing = CLOSED; }
    @Override public void tick(EventPlayer story) {}
    @Override public boolean isComplete() { return true; }

    @SubscribeEvent public static void draw(RenderGuiEvent.Pre event) {
        if (showing == CLOSED) return;
        var story = EventPlayer.get();
        if (!story.isRunning()) return;
        var gui = event.getGuiGraphics();
        int width = gui.guiWidth(), height = gui.guiHeight();
        gui.fill(0, 0, width, height, 0xff000000);
        float age = story.presentationTick() - effectStart
                + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (showing == RESULT) {
            var text = Component.translatable("event.sebastian.27.grade").getString().replace("{0}", grade);
            gui.drawCenteredString(Minecraft.getInstance().font, text, width / 2,
                    height / 2 + Math.round((float) Math.sin((110 - age) / 20) * 2), 0xffecceff);
            return;
        }
        float scale = Math.min(4f / StardewGuiViewport.renderScale(),
                Math.min(width / 146f, height / 146f));
        int tick = story.presentationTick();
        int dx = age < 20 ? Math.floorMod(tick * 7, 4) - 2 : 0;
        int dy = age < 20 ? Math.floorMod(tick / 2 * 5, 4) - 2 : 0;
        gui.pose().pushPose();
        gui.pose().translate(width / 2f + dx * scale / 4, height / 2f + dy * scale / 4, 0);
        gui.pose().scale(scale, scale, 1);
        gui.blit(BORDER, -69, -69, 0, 0, 138, 74, 138, 74);
        gui.blit(ART, -64, -64, showing % 2 * 128, showing / 2 * 64, 128, 64, 256, 320);
        gui.pose().popPose();
    }

    /** Use the class chosen at the table when Xarth starts casting. */
    public static final class Finale implements EventCommand {
        private final List<SceneSequenceCommand> encounters = new ArrayList<>();
        private SceneSequenceCommand current;

        public Finale(JsonObject definition) {
            for (var choice : definition.getAsJsonArray("choices")) {
                List<EventCommand> steps = new ArrayList<>();
                for (var row : choice.getAsJsonObject().getAsJsonArray("commands"))
                    steps.add(EventCommandFactory.create(row.getAsJsonObject()));
                encounters.add(new SceneSequenceCommand(steps));
            }
            if (encounters.size() != 3) throw new IllegalArgumentException("Expected three Solarion classes");
        }

        @Override public void start(EventPlayer story) {
            int index = ClientPlayerDataCache.hasMailFlag("choseWizard") ? 0
                    : ClientPlayerDataCache.hasMailFlag("choseWarrior") ? 1 : 2;
            current = encounters.get(index);
            current.start(story);
        }
        @Override public void tick(EventPlayer story) { current.tick(story); }
        @Override public boolean isComplete() { return current != null && current.isComplete(); }
    }
}
