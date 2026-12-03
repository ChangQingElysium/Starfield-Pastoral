package com.stardew.craft.client.devtools.guiproof;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Helpers for building screens with sample data. Nothing here sends packets or touches server state: container menus
 * are client-only instances with {@link #CONTAINER_ID} (never the player's open container, so vanilla ignores any slot
 * click on them), and their containers are plain client SimpleContainers.
 */
@OnlyIn(Dist.CLIENT)
public final class GuiProofKit {
    /** Never equal to the player's inventory menu (0); MultiPlayerGameMode ignores clicks in a mismatching container. */
    public static final int CONTAINER_ID = 117;
    public static final UUID SAMPLE_UUID = UUID.fromString("5d0c2a8e-7f61-4f0e-9a52-3c1f8b0e6a11");
    public static final UUID SAMPLE_UUID_2 = UUID.fromString("a4b7f3c2-1d9e-4c58-8f21-6e0a9d3b7c42");

    /** Gallery-like assortment: crops, animal products, artisan goods, minerals, fish, tools of the trade. */
    private static final String[] SAMPLE_ITEMS = {
            "parsnip", "cauliflower", "potato", "blueberry", "melon", "pumpkin", "strawberry", "milk",
            "cheese", "mayonnaise", "wine", "pale_ale", "coffee", "truffle", "stone", "copper_ore",
            "iron_bar", "gold_bar", "amethyst", "diamond", "prismatic_shard", "sardine", "largemouth_bass",
            "catfish", "salmon", "speed_gro", "basic_fertilizer", "quality_sprinkler", "bait"
    };

    private GuiProofKit() { }

    public static Minecraft mc() { return Minecraft.getInstance(); }
    public static LocalPlayer player() { return Minecraft.getInstance().player; }
    public static Inventory inventory() { return Minecraft.getInstance().player.getInventory(); }

    // ---- items ---------------------------------------------------------------------------------------------------

    /** {@code "parsnip"} means {@code stardewcraft:parsnip}; a missing id yields EMPTY. */
    public static ItemStack stack(String id, int count) {
        ResourceLocation key = id.indexOf(':') >= 0 ? ResourceLocation.parse(id) : ResourceLocation.fromNamespaceAndPath("stardewcraft", id);
        Item item = BuiltInRegistries.ITEM.get(key);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, Math.max(1, Math.min(count, item.getDefaultMaxStackSize())));
    }

    /** {@code n} non-empty sample stacks starting at {@code offset} in the assortment, with varied counts. */
    public static List<ItemStack> sampleItems(int n, int offset) {
        List<ItemStack> out = new ArrayList<>(n);
        for (int i = 0; out.size() < n && i < SAMPLE_ITEMS.length * 2; i++) {
            ItemStack s = stack(SAMPLE_ITEMS[(offset + i) % SAMPLE_ITEMS.length], 1 + (i * 7) % 23);
            if (!s.isEmpty()) out.add(s);
        }
        while (out.size() < n) out.add(ItemStack.EMPTY);
        return out;
    }

    public static List<ItemStack> sampleItems(int n) { return sampleItems(n, 0); }

    /**
     * Writes stacks straight into the containers behind menu slots {@code first .. first+stacks.size()-1}
     * (client-only containers; Slot#set listeners are bypassed on purpose).
     */
    public static <M extends AbstractContainerMenu> M fill(M menu, int first, List<ItemStack> stacks) {
        for (int i = 0; i < stacks.size() && first + i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(first + i);
            slot.container.setItem(slot.getContainerSlot(), stacks.get(i).copy());
        }
        return menu;
    }

    /** Same as a server DataSlot sync (ClientboundContainerSetDataPacket). */
    public static <M extends AbstractContainerMenu> M data(M menu, int index, int value) {
        menu.setData(index, value);
        return menu;
    }

    // ---- driving a screen -----------------------------------------------------------------------------------------

    /** Sets the value of the screen's first EditBox (naming / number boxes), like typing into it. */
    public static void type(Screen screen, String text) {
        for (GuiEventListener child : screen.children()) {
            if (child instanceof EditBox box) {
                box.setValue(text);
                return;
            }
        }
        GuiProof.LOG.warn("[guiproof] {} has no EditBox to type into", screen.getClass().getSimpleName());
    }

    public static void scroll(Screen screen, double x, double y, double amount, int times) {
        for (int i = 0; i < times; i++) screen.mouseScrolled(x, y, 0, amount);
    }

    /** Scrolls down {@code times} notches at the screen centre. */
    public static void scrollDown(Screen screen, int times) {
        scroll(screen, screen.width / 2.0, screen.height / 2.0, -1, times);
    }

    public static void click(Screen screen, double x, double y) {
        screen.mouseClicked(x, y, 0);
        screen.mouseReleased(x, y, 0);
    }

    /**
     * Moves the mouse used for hover rendering to GUI coordinates (x, y). Also warps the OS cursor so the next real
     * movement does not jump. Used by the runner to park the cursor in a corner before each shot.
     */
    public static void hover(double guiX, double guiY) {
        Minecraft mc = mc();
        var window = mc.getWindow();
        double sx = guiX * window.getScreenWidth() / (double) window.getGuiScaledWidth();
        double sy = guiY * window.getScreenHeight() / (double) window.getGuiScaledHeight();
        GLFW.glfwSetCursorPos(window.getWindow(), sx, sy);
        set(mc.mouseHandler, "xpos", sx);
        set(mc.mouseHandler, "ypos", sy);
        Screen screen = mc.screen;
        if (screen != null) screen.mouseMoved(guiX, guiY);
    }

    // ---- reflection (dev only, for private navigation state of screens we must not edit) ---------------------------

    public static Object get(Object target, String field) {
        try {
            Field f = findField(target.getClass(), field);
            return f.get(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("guiproof: cannot read " + field + " on " + target.getClass().getName(), e);
        }
    }

    public static void set(Object target, String field, Object value) {
        try {
            Field f = findField(target.getClass(), field);
            f.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("guiproof: cannot write " + field + " on " + target.getClass().getName(), e);
        }
    }

    /** Invokes a (possibly private) method by name and argument count. Boxed primitives are matched loosely. */
    public static Object call(Object target, String method, Object... args) {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(method) || m.getParameterCount() != args.length) continue;
                try {
                    m.setAccessible(true);
                    return m.invoke(target, args);
                } catch (IllegalArgumentException ignored) {
                    // overload with the same arity but other types; keep looking
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException("guiproof: " + method + " failed on " + target.getClass().getName(), e);
                }
            }
        }
        throw new IllegalStateException("guiproof: no method " + method + "/" + args.length + " on " + target.getClass().getName());
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
                // try the superclass
            }
        }
        throw new NoSuchFieldException(name);
    }
}
