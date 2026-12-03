package com.stardew.craft.client.farm;

import static org.junit.jupiter.api.Assertions.*;

import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import java.lang.reflect.Field;
import java.util.Queue;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Real popup queue and screen transitions; no Minecraft constructor, GLFW or extra client. */
class FarmJoinInviteClientTest {
    private Field instance;
    private Object previous;
    private Client client;

    @BeforeAll static void bootstrap() { SharedConstants.tryDetectVersion(); Bootstrap.bootStrap(); }

    @BeforeEach void setup() throws Exception {
        instance = Minecraft.class.getDeclaredField("instance"); instance.setAccessible(true);
        previous = instance.get(null); client = allocate(Client.class); instance.set(null, client);
        client.player = allocate(LocalPlayer.class);
        FarmJoinInviteClient.onLogout(null);
    }

    @AfterEach void close() throws Exception {
        FarmJoinInviteClient.onLogout(null); instance.set(null, previous);
    }

    @Test void anInviteReceivedBeforeThePlayerExistsIsShownOnTheNextClientTick() throws Exception {
        client.player = null;
        FarmJoinInviteClient.enqueue(UUID.randomUUID(), "Applicant", "Farm");
        assertNull(client.screen);
        client.player = allocate(LocalPlayer.class);
        FarmJoinInviteClient.tick(null);
        assertInstanceOf(StardewConfirmDialogScreen.class, client.screen);
        assertEquals("Applicant", requester());
    }

    @Test void anotherMenuIsPreservedAndTheInviteWaitsUntilItCloses() {
        var menu = new Menu(); client.screen = menu;
        FarmJoinInviteClient.enqueue(UUID.randomUUID(), "Applicant", "Farm");
        assertSame(menu, client.screen);
        client.screen = null; FarmJoinInviteClient.tick(null);
        assertInstanceOf(StardewConfirmDialogScreen.class, client.screen);
        assertEquals("Applicant", requester());
    }

    @Test void interruptedInvitesAreNotLostAndRepeatedDeliveryDoesNotDuplicateThem() throws Exception {
        var first = UUID.randomUUID(); var second = UUID.randomUUID();
        FarmJoinInviteClient.enqueue(first, "First", "Farm");
        var popup = client.screen;
        client.screen = new Menu();
        FarmJoinInviteClient.enqueue(second, "Second", "Farm");
        FarmJoinInviteClient.enqueue(first, "First", "Farm");
        assertEquals(2, invites().size());
        client.screen = null; FarmJoinInviteClient.tick(null);
        assertNotNull(client.screen); assertNotSame(popup, client.screen);
        assertEquals("First", requester());
        assertEquals(2, invites().size(), "Displaying a request must not consume it before an answer");
    }

    @Test void disconnectClearsIncomingAndOutgoingStateBeforeJoiningAnotherWorld() throws Exception {
        FarmJoinInviteClient.enqueue(UUID.randomUUID(), "OldWorld", "OldFarm");
        FarmJoinClientState.setPendingJoinRequest(true);
        FarmJoinInviteClient.onLogout(null);
        assertTrue(invites().isEmpty()); assertFalse(FarmJoinClientState.hasPendingJoinRequest());
        client.screen = null; FarmJoinInviteClient.tick(null); assertNull(client.screen);
        FarmJoinInviteClient.enqueue(UUID.randomUUID(), "NewWorld", "NewFarm");
        assertEquals("NewWorld", requester());
    }

    private String requester() {
        return (String) ((TranslatableContents) client.screen.getTitle().getContents()).getArgs()[0];
    }

    private static Queue<?> invites() throws Exception {
        var field = FarmJoinInviteClient.class.getDeclaredField("INVITES"); field.setAccessible(true); return (Queue<?>) field.get(null);
    }

    private static <T> T allocate(Class<T> type) throws Exception {
        var allocator = Class.forName("sun.misc.Unsafe"); var field = allocator.getDeclaredField("theUnsafe"); field.setAccessible(true);
        return type.cast(allocator.getMethod("allocateInstance", Class.class).invoke(field.get(null), type));
    }

    private static final class Client extends Minecraft {
        private Client() { super(null); }
        @Override public void setScreen(Screen screen) { this.screen = screen; }
    }

    private static final class Menu extends Screen {
        Menu() { super(Component.literal("Existing menu")); }
    }
}
