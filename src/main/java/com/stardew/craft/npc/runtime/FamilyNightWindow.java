package com.stardew.craft.npc.runtime;

import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.network.overnight.OvernightSettlementTracker;
import com.stardew.craft.network.overnight.OvernightSettlementPayload;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.chat.ComponentSerialization;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.ServerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = "stardewcraft")
public final class FamilyNightWindow {
    enum Kind { QUESTION, NAME, NOTICE, COUPLE_ARRIVAL, NAME_ENTRY, CLOSED, WAITING, PARTNER_QUESTION, QUESTION_END, BEFORE_SETTLEMENT, RESUME_SETTLEMENT }
    record Window(UUID id, Kind kind, Component message, Component title) implements CustomPacketPayload {
        static final Type<Window> ID = new Type<>(new ResourceLocation("stardewcraft","family_night"));
        public Type<Window> type() { return ID; }
    }
    private record Reply(UUID id, boolean yes, String name) implements CustomPacketPayload {
        static final Type<Reply> ID = new Type<>(new ResourceLocation("stardewcraft","family_night_reply"));
        public Type<Reply> type() { return ID; }
    }
    private record ReadArrival(UUID id) implements CustomPacketPayload {
        static final Type<ReadArrival> ID = new Type<>(new ResourceLocation("stardewcraft","family_arrival_read"));
        public Type<ReadArrival> type() { return ID; }
    }
    private record Seen(UUID id, HouseholdChildren.Stage stage) {}
    private static final Map<ServerPlayer,Seen> delivered = new WeakHashMap<>();
    private static final Map<ServerPlayer,java.util.Set<UUID>> sentNotices = new WeakHashMap<>();
    private static final Map<ServerPlayer,UUID> precedingSettlement = new WeakHashMap<>();
    private FamilyNightWindow() {}

    public static boolean precedesSettlement(ServerPlayer player) {
        return precedingSettlement.containsKey(player);
    }

    private static UUID personalEvent(HouseholdChildren family, UUID viewer) {
        var notices = family.noticesFor(viewer);
        if (!notices.isEmpty()) return com.stardew.craft.port.PortJava.getFirst(notices).id();
        for (var b : family.births.values()) {
            boolean participating = switch (b.stage()) {
                case ASK -> b.farmer().equals(viewer);
                case ASK_PARTNER -> b.parent(viewer);
                case NAMING, CHOOSING_NAME -> b.namingParent().equals(viewer);
                case EXPECTING -> false;
            };
            if (participating) return b.id();
        }
        return null;
    }

    /** Both a fresh night and a replay after login use the current saved family decision. */
    public static void sendSettlement(ServerPlayer player, OvernightSettlementPayload settlement) {
        if (!settlement.context().hasNightScene()) {
            var token = personalEvent(HouseholdChildren.get(player.server),player.getUUID());
            if (token != null && precedingSettlement.putIfAbsent(player,token) == null)
                PacketDistributor.sendToPlayer(player,new Window(token,Kind.BEFORE_SETTLEMENT,Component.empty(),Component.empty()));
        }
        PacketDistributor.sendToPlayer(player,settlement);
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (server.getTickCount() % 5 != 0) return;
        // Collective sleep freezes valley entity ticks. Network decisions still run on the server clock.
        for (var player : server.getPlayerList().getPlayers()) ready(player);
    }

    static void ready(ServerPlayer player) {
        var family = HouseholdChildren.get(player.server);
        var token = precedingSettlement.get(player);
        if (token != null && personalEvent(family,player.getUUID()) == null) {
            precedingSettlement.remove(player);
            PacketDistributor.sendToPlayer(player,new Window(token,Kind.RESUME_SETTLEMENT,Component.empty(),Component.empty()));
            return;
        }
        if (ServerCutsceneTracker.isActive(player.getUUID())
                || token == null && OvernightSettlementTracker.peekPendingSettlement(player) != null) return;
        var notices = family.noticesFor(player.getUUID());
        if (notices.isEmpty()) sentNotices.remove(player);
        else {
            var sent = sentNotices.computeIfAbsent(player,ignored -> new java.util.HashSet<>());
            sent.removeIf(id -> notices.stream().noneMatch(notice -> notice.id().equals(id)));
            for (var notice : notices) if (sent.add(notice.id())) FamilyNight.showNotice(player,notice);
        }
        for (var b : family.births.values()) {
            if (!b.parent(player.getUUID()) || b.stage() == HouseholdChildren.Stage.EXPECTING) continue;
            if (b.stage() == HouseholdChildren.Stage.ASK_PARTNER) {
                UUID partner = b.farmer().equals(player.getUUID()) ? b.otherFarmer() : b.farmer();
                if (player.server.getPlayerList().getPlayer(partner) == null) {
                    // A restarted server may have saved the invitation before a logout could clear it.
                    family.remove(b.id());
                    endQuestion(player,b.id(),Component.empty());
                    return;
                }
            }
            var seen = new Seen(b.id(),b.stage());
            if (!seen.equals(delivered.get(player))) {
                FamilyNight.show(player,b);
                delivered.put(player,seen);
            }
        }
    }

    static void question(ServerPlayer p, HouseholdChildren.Birth b, Component message) {
        PacketDistributor.sendToPlayer(p,new Window(b.id(),Kind.QUESTION,message,Component.empty()));
    }

    static void proposal(ServerPlayer player,HouseholdChildren.Birth b,boolean waiting,Component text) {
        PacketDistributor.sendToPlayer(player,new Window(b.id(),waiting ? Kind.WAITING : Kind.PARTNER_QUESTION,text,Component.empty()));
    }

    static void endQuestion(ServerPlayer player,UUID token,Component text) {
        if (player != null) PacketDistributor.sendToPlayer(player,new Window(token,Kind.QUESTION_END,text,Component.empty()));
    }

    static void birth(ServerPlayer p, UUID id, boolean boy, Component intro, UUID namer, boolean playerCouple) {
        boolean name = namer.equals(p.getUUID());
        var sex = boy ? "Male" : "Female";
        var title = name ? FamilyNight.label("BabyNamingTitle_"+sex)
                : FamilyNight.label("BirthMessage_SpouseNaming_"+sex,com.stardew.craft.player.PlayerDisplayName.get(p.server,namer));
        Kind kind = !name ? Kind.NOTICE : playerCouple ? Kind.COUPLE_ARRIVAL : Kind.NAME;
        PacketDistributor.sendToPlayer(p,new Window(id,kind,intro,title));
    }

    static void resumeNaming(ServerPlayer player, HouseholdChildren.Birth b) {
        var title = FamilyNight.label(b.boy() ? "BabyNamingTitle_Male" : "BabyNamingTitle_Female");
        delivered.put(player,new Seen(b.id(),b.stage()));
        PacketDistributor.sendToPlayer(player,new Window(b.id(),Kind.NAME_ENTRY,Component.empty(),title));
    }

    static void closeBirth(ServerPlayer player, UUID id) {
        var seen = delivered.get(player);
        if (seen != null && seen.id().equals(id)) delivered.remove(player);
        PacketDistributor.sendToPlayer(player,new Window(id,Kind.CLOSED,Component.empty(),Component.empty()));
    }

    public static void register(PayloadRegistrar r) {
        r.playToClient(Window.ID,StreamCodec.of((buf,p) -> {
            buf.writeUUID(p.id); buf.writeEnum(p.kind);
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf,p.message);
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf,p.title);
        },buf -> new Window(buf.readUUID(),buf.readEnum(Kind.class),ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf),
                ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf))), (p,ctx) -> ctx.enqueueWork(() -> Client.receive(p)));
        r.playToServer(ReadArrival.ID,StreamCodec.of((buf,p) -> buf.writeUUID(p.id),buf -> new ReadArrival(buf.readUUID())),
                (p,ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) FamilyNight.readArrival(player,p.id);
                }));
        r.playToServer(Reply.ID,StreamCodec.of((buf,p) -> {
            buf.writeUUID(p.id); buf.writeBoolean(p.yes); buf.writeUtf(p.name,32);
        },buf -> new Reply(buf.readUUID(),buf.readBoolean(),buf.readUtf(32))), (p,ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) FamilyNight.answer(player,p.id,p.yes,p.name);
        }));
    }

    @OnlyIn(Dist.CLIENT)
    @EventBusSubscriber(modid = "stardewcraft",value=Dist.CLIENT)
    public static final class Client {
        private static final java.util.Deque<Window> queued = new java.util.ArrayDeque<>();
        private static FamilyBirthPresentation birth;
        private static Window event;
        private static net.minecraft.client.gui.screens.Screen birthScreen;

        private static UUID questionId;
        private static net.minecraft.client.gui.screens.Screen questionScreen;

        private static UUID beforeSettlement;
        private static OvernightSettlementPayload settlement;
        private static BlackScreen waiting;

        public static boolean deferSettlement(OvernightSettlementPayload payload) {
            if (beforeSettlement == null) return false;
            settlement = payload;
            // The family backdrop now owns the night; release the fade started by the bed prompt.
            com.stardew.craft.cutscene.runtime.EventScreenFade.clear();
            return true;
        }

        static void receive(Window p) {
            if (p.kind == Kind.BEFORE_SETTLEMENT) {
                beforeSettlement = p.id;
                return;
            }
            if (p.kind == Kind.RESUME_SETTLEMENT) {
                if (p.id.equals(beforeSettlement)) beforeSettlement = null;
                return;
            }
            if (p.kind == Kind.QUESTION_END) {
                queued.removeIf(w -> w.id.equals(p.id) && (w.kind == Kind.QUESTION || w.kind == Kind.WAITING || w.kind == Kind.PARTNER_QUESTION));
                if (p.id.equals(questionId)) {
                    var mc = net.minecraft.client.Minecraft.getInstance();
                    if (mc.screen == questionScreen) mc.setScreen(null);
                    questionId = null;
                    questionScreen = null;
                }
                FarmerProposalWindow.Client.show(new FarmerProposalWindow.Window(p.id,false,false,Component.empty(),false));
                if (!p.message.equals(Component.empty())) queued.add(p);
                return;
            }
            if (birth != null && p.id.equals(birth.id) && (p.kind == Kind.NAME_ENTRY || p.kind == Kind.CLOSED)) {
                if (birth.reply(p.id,p.kind,net.minecraft.Util.getMillis())) displayPhase();
                return;
            }
            if (p.kind != Kind.CLOSED) queued.add(p);
        }

        @SubscribeEvent public static void logout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) {
            queued.clear();
            beforeSettlement = null;
            settlement = null;
            waiting = null;
            questionId = null;
            questionScreen = null;
            birth = null;
            event = null;
            birthScreen = null;
        }

        @SubscribeEvent public static void tick(com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent.Post e) {
            var mc = net.minecraft.client.Minecraft.getInstance();
            long now = net.minecraft.Util.getMillis();
            if (birth != null && birth.phase() == FamilyBirthPresentation.Phase.RETURN && birth.opacity(now) == 0) {
                birth = null;
                event = null;
            }
            if (mc.player == null || mc.player.isSleeping() || mc.getOverlay() != null
                    || com.stardew.craft.cutscene.runtime.EventCameraController.isActive()) return;
            // The settlement packet passes through the normal bed/collapse transition first.
            if (beforeSettlement != null && settlement == null) return;
            if (birth != null) {
                if (mc.screen == null && birthScreen != null) mc.setScreen(birthScreen);
                if (mc.screen == birthScreen && birth.revealDialogue(now)) displayPhase();
                return;
            }
            if (waiting != null && mc.screen == waiting && (!queued.isEmpty() || beforeSettlement == null)) {
                mc.setScreen(null);
                waiting = null;
            }
            if (mc.screen != null) return;
            if (queued.isEmpty()) {
                if (settlement != null && beforeSettlement == null) {
                    var next = settlement;
                    settlement = null;
                    com.stardew.craft.network.overnight.ClientOvernightHandler.startSequence(next);
                } else if (settlement != null) {
                    waiting = new BlackScreen();
                    mc.setScreen(waiting);
                }
                return;
            }
            var p = queued.removeFirst();
            if (p.kind == Kind.QUESTION) {
                var choices = List.of(FamilyNight.label("HaveBabyAnswer_Yes"),FamilyNight.label("HaveBabyAnswer_No"));
                var spec = com.stardew.craft.client.gui.common.StardewQuestionDialogSpec.of(p.message,choices,
                        i -> {
                            questionId = null;
                            questionScreen = null;
                            PacketDistributor.sendToServer(new Reply(p.id,i==0,""));
                        }, -1);
                questionId = p.id;
                questionScreen = com.stardew.craft.client.gui.common.StardewConfirmDialogScreen.createQuestionDialog(spec);
                mc.setScreen(questionScreen);
                return;
            }
            if (p.kind == Kind.PARTNER_QUESTION || p.kind == Kind.WAITING) {
                FarmerProposalWindow.Client.show(new FarmerProposalWindow.Window(p.id,true,p.kind == Kind.WAITING,p.message,false));
                return;
            }
            if (p.kind == Kind.QUESTION_END) {
                mc.setScreen(new com.stardew.craft.client.gui.common.StardewObjectDialogueScreen(List.of(p.message)));
                return;
            }
            event = p;
            birth = new FamilyBirthPresentation(p.id,p.kind,now);
            displayPhase();
        }

        @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
        public static void backdrop(net.minecraftforge.client.event.RenderGuiEvent.Post e) {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (settlement == null && (birth == null || mc.screen != birthScreen)) return;
            int alpha = settlement != null ? 255 : birth.opacity(net.minecraft.Util.getMillis());
            if (alpha == 0) return;
            // Draw after the HUD and before the current screen, in full-window coordinates.
            var g = e.getGuiGraphics();
            g.fill(net.minecraft.client.renderer.RenderType.guiOverlay(),0,0,g.guiWidth(),g.guiHeight(),alpha << 24);
        }

        private static void displayPhase() {
            var mc = net.minecraft.client.Minecraft.getInstance();
            var p = event;
            var previous = birthScreen;
            birthScreen = switch (birth.phase()) {
                case INTRO, WAIT_FOR_NAME, WAIT_FOR_SAVE -> new BlackScreen();
                case NAME -> new com.stardew.craft.client.gui.common.sdv.SdvNamingScreen(null,p.title,"",
                        com.stardew.craft.client.gui.FarmAnimalNames::next,false,32,null) {
                    @Override public boolean shouldCloseOnEsc() { return false; }
                    @Override protected boolean accepts(String text) {
                        return super.accepts(text) && text.codePoints().noneMatch(c -> Character.isISOControl(c) || c == 167);
                    }
                    @Override protected void done(String name) {
                        birth.submitted();
                        displayPhase();
                        PacketDistributor.sendToServer(new Reply(p.id,true,name));
                    }
                };
                case DIALOGUE, PARTNER_NOTICE -> new com.stardew.craft.client.gui.common.StardewObjectDialogueScreen(
                        List.of(birth.phase() == FamilyBirthPresentation.Phase.PARTNER_NOTICE ? p.title : p.message))
                        .withAfterClose(() -> {
                            birth.readDialogue(net.minecraft.Util.getMillis());
                            displayPhase();
                            if (p.kind == Kind.COUPLE_ARRIVAL) PacketDistributor.sendToServer(new ReadArrival(p.id));
                            if (p.kind == Kind.NOTICE && birth.phase() == FamilyBirthPresentation.Phase.RETURN)
                                PacketDistributor.sendToServer(new Reply(p.id,false,""));
                        });
                case RETURN -> null;
            };
            if ((mc.screen == previous || mc.screen == null) && mc.screen != birthScreen) mc.setScreen(birthScreen);
        }

        public static final class BlackScreen extends net.minecraft.client.gui.screens.Screen {
            private BlackScreen() { super(Component.empty()); }
            @Override public boolean shouldCloseOnEsc() { return false; }
            @Override public boolean isPauseScreen() { return false; }
            @Override public void render(net.minecraft.client.gui.GuiGraphics g,int x,int y,float partialTick) {}
        }
    }
}
