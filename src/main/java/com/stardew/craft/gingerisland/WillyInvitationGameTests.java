package com.stardew.craft.gingerisland;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.reward.AreaCompletionService;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.joja.JojaCDService;
import com.stardew.craft.joja.JojaConstants;
import com.stardew.craft.mail.MailRegistry;
import com.stardew.craft.mail.MailService;
import com.stardew.craft.network.payload.OpenMailPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@GameTestHolder("stardewcraft_willy_dock")
@PrefixGameTestTemplate(false)
public final class WillyInvitationGameTests {
    @GameTest(templateNamespace = "stardewcraft_willy_dock", template = "empty")
    public static void communityCenterInvitation(GameTestHelper h) throws Exception { route(h, false); }

    @GameTest(templateNamespace = "stardewcraft_willy_dock", template = "empty")
    public static void jojaInvitation(GameTestHelper h) throws Exception { route(h, true); }

    @GameTest(template = "empty")
    public static void progressCommandUnlocksOnlyTheSelectedFarm(GameTestHelper h) throws Exception {
        var level = h.getLevel();
        var owner = new Reader(level, "ProgressOwner");
        var other = new Reader(level, "ProgressOther");
        var farms = FarmInstanceRegistry.get(level.getServer());
        farms.createFarm(owner.getUUID(), "Progress", "Progress", FarmType.STANDARD);
        farms.createFarm(other.getUUID(), "Other", "Other", FarmType.STANDARD);
        var dispatcher = new com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>();
        com.stardew.craft.command.ProgressCommand.register(dispatcher);
        var source = owner.createCommandSourceStack().withSuppressedOutput();
        try {
            try {
                dispatcher.execute("stardew progress unlock ginger_island", source.withPermission(0));
                h.fail("Non-operator could unlock progress");
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException denied) {
                h.assertTrue(!WillyDockService.fixed(owner), "Denied command changed dock progress");
            }
            var operator = source.withPermission(2);
            h.assertTrue(dispatcher.execute("stardew progress unlock ginger_island", operator) == 1
                    && WillyDockService.fixed(owner) && WillyInvitation.canEnter(owner)
                    && !WillyDockService.fixed(other) && !WillyInvitation.canEnter(other),
                    "Ginger Island command must unlock the invitation and boat for one farm");
            h.assertTrue(!CCStoryFlags.farmHasFlag(owner, CCStoryFlags.CC_IS_COMPLETE),
                    "Island access completed the Community Center story");
            h.assertTrue(dispatcher.execute("stardew progress unlock quarry", operator) == 1
                    && com.stardew.craft.communitycenter.quarry.QuarryBridge.open(owner)
                    && !com.stardew.craft.communitycenter.quarry.QuarryBridge.open(other),
                    "Quarry unlock did not use farm progress");
        } finally {
            farms.deleteFarm(owner.getUUID());
            farms.deleteFarm(other.getUUID());
        }
        h.succeed();
    }

    private static final class Reader extends FakePlayer {
        OpenMailPayload opened;
        ServerLevel entered;
        com.stardew.craft.cutscene.network.CutsceneAnchorPayload anchor;
        int starts;
        boolean anchoredBeforeStart;
        Reader(ServerLevel level, String name) {
            super(level, new GameProfile(UUID.randomUUID(), name));
            var server = level.getServer();
            connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), this) {
                @Override public void send(Packet<?> packet) {
                    if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof OpenMailPayload letter)
                        opened = letter;
                    if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket custom) {
                        if (custom.payload() instanceof com.stardew.craft.cutscene.network.CutsceneAnchorPayload point)
                            anchor = point;
                        if (custom.payload() instanceof com.stardew.craft.cutscene.network.TriggerEventPayload start
                                && start.eventId().equals(WillyDockRooms.FIRST_VISIT)) {
                            starts++;
                            anchoredBeforeStart = anchor != null && anchor.name().equals("willy_dock");
                        }
                    }
                }
            };
        }
        @Override public void teleportTo(ServerLevel target, double x, double y, double z, float yaw, float pitch) {
            entered = target;
            setServerLevel(target);
            setPos(x, y, z); setYRot(yaw);
        }
        void clickDoor(BlockPos pos) {
            setPos(Vec3.atBottomCenterOf(WillyDockRooms.OUTSIDE));
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false);
            WillyDockService.interact(new PlayerInteractEvent.RightClickBlock(this, InteractionHand.MAIN_HAND, pos, hit));
        }
        long letters() {
            return PlayerDataManager.getPlayerData(this).getMailbox().stream().filter(WillyInvitation.LETTER::equals).count();
        }
    }

    @SuppressWarnings("unchecked")
    private static void route(GameTestHelper h, boolean joja) throws Exception {
        var server = h.getLevel().getServer();
        var level = server.overworld();
        var registry = FarmInstanceRegistry.get(server);
        Reader owner = new Reader(level, "InviteOwner"), mate = new Reader(level, "InviteMate"), other = new Reader(level, "OtherFarm");
        var farm = registry.createFarm(owner.getUUID(), "A", "Willy", FarmType.STANDARD);
        registry.createFarm(other.getUUID(), "B", "Other", FarmType.STANDARD);
        var people = List.of(owner, mate, other);
        var time = StardewTimeManager.get();
        int originalDay = time.getCurrentDay();
        Field players = PlayerList.class.getDeclaredField("players");
        players.setAccessible(true);
        var online = (List<ServerPlayer>)players.get(server.getPlayerList());
        Map<BlockPos,BlockState> replaced = new LinkedHashMap<>();
        try {
            for (BlockPos pos : List.of(WillyDockRooms.INSIDE.below(), WillyDockRooms.INSIDE, WillyDockRooms.INSIDE.above(),
                    WillyDockRooms.DOOR, WillyDockRooms.DOOR.above(), WillyDockService.MACHINE, WillyDockService.ANCHOR, WillyDockService.HULL, new BlockPos(64,27,134),
                    new BlockPos(64,28,134), new BlockPos(64,29,134)))
                replaced.put(pos, level.getBlockState(pos));
            int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
            // The overworld test fixture can contain terrain at the authored dock landing.
            level.setBlock(WillyDockRooms.INSIDE.below(), Blocks.SPRUCE_PLANKS.defaultBlockState(), flags);
            level.setBlock(WillyDockRooms.INSIDE, Blocks.AIR.defaultBlockState(), flags);
            level.setBlock(WillyDockRooms.INSIDE.above(), Blocks.AIR.defaultBlockState(), flags);
            level.setBlock(WillyDockService.HULL, Blocks.AIR.defaultBlockState(), flags);
            level.setBlock(new BlockPos(64,28,134), Blocks.AIR.defaultBlockState(), flags);
            level.setBlock(new BlockPos(64,29,134), Blocks.AIR.defaultBlockState(), flags);
            level.setBlock(new BlockPos(64,27,134), Blocks.SPRUCE_PLANKS.defaultBlockState(), flags);
            level.setBlock(WillyDockRooms.DOOR, Blocks.IRON_DOOR.defaultBlockState(), flags);
            level.setBlock(WillyDockRooms.DOOR.above(), Blocks.IRON_DOOR.defaultBlockState().setValue(
                    net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), flags);
            level.setBlock(WillyDockService.MACHINE, ModBlocks.TICKET_MACHINE.get().defaultBlockState(), flags);
            level.setBlock(WillyDockService.ANCHOR, ModBlocks.IRIDIUM_WALL_ANCHOR.get().defaultBlockState(), flags);
            h.assertTrue(registry.addMember(farm.getOwnerUUID(), mate.getUUID()), "Missing farm membership");
            time.setCurrentDay(9);
            var cc = CommunityCenterSavedData.get();
            if (joja) {
                CCStoryFlags.addFlag(owner, CCStoryFlags.JOJA_MEMBER);
                for (int i=0; i<4; i++) CCStoryFlags.addFlag(owner, CCStoryFlags.jojaButtonToCcFlag(i));
            } else {
                for (int i=0; i<5; i++) cc.markAreaComplete(owner.getUUID(), i);
                AreaCompletionService.finishCommunityCenterIfReady(owner);
            }
            online.add(owner);
            online.add(other);
            time.setCurrentDay(10);
            MailService.deliverAllTomorrowMail(server);
            h.assertTrue(owner.letters() == 0 && !WillyInvitation.canEnter(owner), "Incomplete route sent an invitation");
            if (joja) {
                PlayerStardewDataAPI.setMoney(owner, JojaConstants.priceForButton(4));
                JojaCDService.openMenu(owner);
                JojaCDService.handlePurchase(owner, 4);
                h.assertTrue(PlayerStardewDataAPI.getMoney(owner) == 0, "Last Joja project was not purchased");
            } else {
                cc.markAreaComplete(owner.getUUID(), 5);
                AreaCompletionService.finishCommunityCenterIfReady(owner);
            }
            for (Reader player : List.of(owner, mate)) {
                MailService.flushOnLogin(player);
                player.clickDoor(WillyDockRooms.DOOR);
                h.assertTrue(player.letters() == 0 && player.entered == null, "Reconnecting opened the door before morning");
            }
            // The last project buyer can be offline during the overnight settlement.
            if (joja) { online.remove(owner); online.add(mate); }
            time.setCurrentDay(11);
            MailService.deliverAllTomorrowMail(server);
            Reader atDawn = joja ? mate : owner, late = joja ? owner : mate;
            h.assertTrue(atDawn.letters() == 1 && late.letters() == 0 && other.letters() == 0, "Wrong dawn recipients");
            atDawn.clickDoor(WillyDockRooms.DOOR.above());
            h.assertTrue(atDawn.entered == null, "Unread letter opened the door");
            MailService.openNextMail(atDawn);
            h.assertTrue(atDawn.opened != null && atDawn.opened.mailId().equals(WillyInvitation.LETTER)
                    && atDawn.opened.text().equals(MailRegistry.get(WillyInvitation.LETTER).getText()), "Wrong readable letter");
            atDawn.clickDoor(WillyDockRooms.DOOR.above());
            h.assertTrue(atDawn.entered == level && WillyDockRooms.inBounds(atDawn.blockPosition(),
                    WillyDockRooms.MIN), "Upper door half did not enter the farm dock");
            var hullHint = com.stardew.craft.world.interaction.InteractionHintService.resolveBlock(atDawn, WillyDockService.HULL);
            h.assertTrue(hullHint.isPresent() && hullHint.get().identity().getPath().equals("willy_dock_hardwood"),
                    "Missing the hull crosshair hint in the real dock");
            MailService.flushOnLogin(late);
            MailService.flushOnLogin(late);
            late.clickDoor(WillyDockRooms.DOOR);
            h.assertTrue(late.letters() == 1 && late.entered == null, "Borrowed a teammate's read state or duplicated mail");
            MailService.openNextMail(late);
            late.clickDoor(WillyDockRooms.DOOR);
            h.assertTrue(late.entered == level && late.blockPosition().equals(atDawn.blockPosition()), "Crew entered different rooms");
            h.assertTrue(atDawn.starts == 1 && late.starts == 1 && late.anchoredBeforeStart && atDawn.anchoredBeforeStart
                    && late.anchor.x() == late.getX() - 12.5 && late.anchor.y() == 24 && late.anchor.z() == 121,
                    "First visit must use the current farm room before starting each personal scene");
            com.stardew.craft.cutscene.server.ServerCutsceneTracker.clear(late);
            WillyDockRooms.finishFirstVisit(late, WillyDockRooms.FIRST_VISIT);
            h.assertTrue(late.blockPosition().equals(new BlockPos(64,28,134)),
                    "Conversation did not finish at the authored position");
            com.stardew.craft.cutscene.server.EventSeenData.get(level).markSeen(late.getUUID(), "9348571");
            WillyDockRooms.leave(late);
            late.clickDoor(WillyDockRooms.DOOR);
            h.assertTrue(late.entered == level && late.starts == 1, "Legacy seen flag replayed the boat scene");
            time.setCurrentDay(12);
            MailService.deliverAllTomorrowMail(server);
            MailService.flushOnLogin(late);
            h.assertTrue(late.letters() == 0 && atDawn.letters() == 0 && !WillyInvitation.canEnter(other), "Invitation repeated or leaked");
        } finally {
            for (var player : people) com.stardew.craft.cutscene.server.ServerCutsceneTracker.clear(player);
            for (var player : people) WillyDockView.logout(player.getUUID());
            online.removeAll(people);
            replaced.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
            time.setCurrentDay(originalDay);
            registry.deleteFarm(owner.getUUID()); registry.deleteFarm(other.getUUID());
            for (var player : people) PlayerDataManager.get().removePlayerData(player.getUUID());
        }
        h.succeed();
    }
}
