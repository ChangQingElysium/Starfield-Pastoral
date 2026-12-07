package com.stardew.craft.integration.jei.archive;

import com.mojang.blaze3d.platform.InputConstants;
import com.stardew.craft.client.gui.archive.ArchiveKit;
import com.stardew.craft.client.gui.archive.ArchiveTheme;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.inputs.IJeiInputHandler;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import mezz.jei.api.gui.widgets.IRecipeWidget;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The whole archive page as one widget, drawn in design pixels at {@link ItemArchiveCategory#scale()} so it keeps
 * the mockup's size on every GUI scale and screen. The wood rim stays put and is only as tall as the content needs
 * (capped by the screen); everything inside scrolls with the wheel or the slider. Items are drawn by the page
 * itself, with tooltips and the usual R/U (or left/right click) lookups.
 */
final class ArchiveScrollBody implements IRecipeWidget, IJeiInputHandler {
    /** Inner area kept clear of the rim (top and bottom), design pixels. */
    static final int INSET = 5;
    private static final int STEP = 20;

    private final ItemArchiveCategory category;
    private final ArchivePage page;
    private final Supplier<IJeiRuntime> runtime;
    private final Map<Integer, Integer> cardHeights = new HashMap<>();
    private List<ArchiveKit.Hot> hots = List.of();
    private List<ArchiveKit.Button> buttons = List.of();
    private int contentHeight = -1;
    private float scroll;
    private boolean dragging;

    ArchiveScrollBody(ItemArchiveCategory category, ArchivePage page, Supplier<IJeiRuntime> runtime) {
        this.category = category;
        this.page = page;
        this.runtime = runtime;
    }

    private static float k() {
        return ItemArchiveCategory.scale();
    }

    private int viewHeight() {
        return ItemArchiveCategory.designHeight();
    }

    private int pageHeight() {
        return contentHeight < 0 ? viewHeight() : Math.min(viewHeight(), contentHeight);
    }

    private int maxScroll() {
        return contentHeight < 0 ? 0 : Math.max(0, contentHeight - viewHeight());
    }

    private void clamp() {
        scroll = Math.max(0, Math.min(maxScroll(), scroll));
    }

    @Override
    public ScreenPosition getPosition() {
        return new ScreenPosition(0, 0);
    }

    @Override
    public ScreenRectangle getArea() {
        return new ScreenRectangle(0, 0, (int) Math.ceil(ItemArchiveCategory.W * k()), (int) Math.ceil(viewHeight() * k()));
    }

    /** The body drawn last and where it sat on screen (GUI px), so in-client checks can aim real clicks at it. */
    static volatile ArchiveScrollBody lastDrawn;
    volatile int originX, originY;

    @Override
    public void drawWidget(GuiGraphics g, double mouseX, double mouseY) {
        clamp();
        float k = k();
        double mx = mouseX / k, my = mouseY / k;
        Matrix4f m = g.pose().last().pose();
        int ox = Math.round(m.m30()), oy = Math.round(m.m31());
        originX = ox;
        originY = oy;
        lastDrawn = this;
        g.pose().pushPose();
        g.pose().scale(k, k, 1f);
        ArchiveKit kit = new ArchiveKit(g, ArchiveTheme.current(), cardHeights);
        int pageH = pageHeight();
        kit.page(ItemArchiveCategory.W, pageH);
        g.enableScissor(ox, oy + Math.round(INSET * k), ox + Math.round(ItemArchiveCategory.W * k), oy + Math.round((pageH - INSET) * k));
        int offset = Math.round(scroll);
        g.pose().pushPose();
        g.pose().translate(0, -offset, 0);
        int bottom = category.drawContent(kit, page);
        ArchiveKit.Hot hover = hotAt(kit.hots, mx, my, offset, pageH);
        if (hover != null) {
            g.fill(hover.x(), hover.y(), hover.x() + hover.size(), hover.y() + hover.size(), 200, 0x80FFFFFF);
        }
        ArchiveKit.Button pressed = buttonAt(kit.buttons, mx, my, offset, pageH);
        if (pressed != null) {
            g.fill(pressed.x() + 1, pressed.y() + 1, pressed.x() + pressed.w() - 1, pressed.y() + pressed.h() - 1, 200, 0x40FFFFFF);
        }
        g.pose().popPose();
        g.disableScissor();
        hots = List.copyOf(kit.hots);
        buttons = List.copyOf(kit.buttons);
        cardHeights.putAll(kit.measured);
        int measured = bottom + 8;
        if (measured != contentHeight) {
            contentHeight = measured;
            clamp();
        }
        if (maxScroll() > 0) drawBar(kit, pageH);
        g.pose().popPose();
    }

    private ArchiveKit.Hot hotAt(List<ArchiveKit.Hot> list, double mx, double my, int offset, int pageH) {
        if (my < INSET || my > pageH - INSET || mx < 0 || mx > ItemArchiveCategory.W) return null;
        double cy = my + offset;
        for (ArchiveKit.Hot hot : list) {
            if (mx >= hot.x() && mx < hot.x() + hot.size() && cy >= hot.y() && cy < hot.y() + hot.size()) return hot;
        }
        return null;
    }

    private ArchiveKit.Button buttonAt(List<ArchiveKit.Button> list, double mx, double my, int offset, int pageH) {
        if (my < INSET || my > pageH - INSET) return null;
        double cy = my + offset;
        for (ArchiveKit.Button b : list) {
            if (mx >= b.x() && mx < b.x() + b.w() && cy >= b.y() && cy < b.y() + b.h()) return b;
        }
        return null;
    }

    private ArchiveKit.Button button(double mouseX, double mouseY) {
        return buttonAt(buttons, mouseX / k(), mouseY / k(), Math.round(scroll), pageHeight());
    }

    private ItemStack hovered(double mouseX, double mouseY) {
        ArchiveKit.Hot hot = hotAt(hots, mouseX / k(), mouseY / k(), Math.round(scroll), pageHeight());
        return hot == null ? ItemStack.EMPTY : hot.stack();
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, double mouseX, double mouseY) {
        ArchiveKit.Button b = button(mouseX, mouseY);
        if (b != null && "spoilers".equals(b.id())) {
            boolean on = ItemArchiveCategory.spoilers();
            tooltip.add(ItemArchiveCategory.tr(on ? "spoilers_on" : "spoilers_off"));
            tooltip.add(ItemArchiveCategory.tr(on ? "spoilers_on_hint" : "spoilers_off_hint").withStyle(net.minecraft.ChatFormatting.GRAY));
            return;
        }
        ItemStack stack = hovered(mouseX, mouseY);
        if (stack.isEmpty()) return;
        IJeiRuntime rt = runtime.get();
        if (rt != null) rt.getIngredientManager().createTypedIngredient(VanillaTypes.ITEM_STACK, stack).ifPresent(tooltip::setIngredient);
        tooltip.addAll(Screen.getTooltipFromItem(Minecraft.getInstance(), stack));
        stack.getTooltipImage().ifPresent(tooltip::add);
    }

    private int[] bar(int pageH) {
        int top = INSET + 4, track = pageH - 2 * INSET - 8;
        int thumb = Math.max(14, track * viewHeight() / Math.max(1, contentHeight));
        int y = top + Math.round((track - thumb) * (scroll / Math.max(1, maxScroll())));
        return new int[]{top, track, thumb, y};
    }

    /** Wooden slider carved into the right rim, plus a soft shade where content runs under the rim. */
    private void drawBar(ArchiveKit kit, int pageH) {
        int[] b = bar(pageH);
        int x = ItemArchiveCategory.W - 6;
        kit.sprite("scroll_track", x, b[0], 5, b[1]);
        kit.sprite("scroll_thumb", x, b[3], 5, b[2]);
        kit.sprite("scroll_grip", x + 1, b[3] + b[2] / 2 - 2, 3, 5);
        int shade = kit.theme.colour("o") & 0x00FFFFFF;
        if (scroll > 0) {
            for (int i = 0; i < 3; i++) kit.g.fill(6, INSET + i, ItemArchiveCategory.W - 7, INSET + i + 1, shade | ((0x50 - i * 0x18) << 24));
        }
        if (scroll < maxScroll()) {
            for (int i = 0; i < 3; i++) kit.g.fill(6, pageH - INSET - 1 - i, ItemArchiveCategory.W - 7, pageH - INSET - i, shade | ((0x50 - i * 0x18) << 24));
        }
    }

    private boolean onBar(double mouseX, double mouseY) {
        double x = mouseX / k(), y = mouseY / k();
        return maxScroll() > 0 && x >= ItemArchiveCategory.W - 9 && x <= ItemArchiveCategory.W && y >= INSET && y <= pageHeight() - INSET;
    }

    private void scrollTo(double mouseY) {
        int[] b = bar(pageHeight());
        float t = (float) ((mouseY / k() - b[0] - b[2] / 2.0) / Math.max(1, b[1] - b[2]));
        scroll = t * maxScroll();
        clamp();
    }

    @Override
    public boolean handleMouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (maxScroll() <= 0 || mouseY / k() > pageHeight()) return false;
        scroll -= (float) (scrollY * STEP);
        clamp();
        return true;
    }

    @Override
    public boolean handleInput(double mouseX, double mouseY, IJeiUserInput input) {
        InputConstants.Key key = input.getKey();
        boolean mouse = key.getType() == InputConstants.Type.MOUSE;
        if (mouse && key.getValue() == 0 && onBar(mouseX, mouseY)) {
            if (!input.isSimulate()) {
                dragging = true;
                scrollTo(mouseY);
            }
            return true;
        }
        ArchiveKit.Button b = mouse && key.getValue() == 0 ? button(mouseX, mouseY) : null;
        if (b != null) {
            if (!input.isSimulate() && "spoilers".equals(b.id())) {
                ItemArchiveCategory.toggleSpoilers();
                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
            }
            return true;
        }
        ItemStack stack = hovered(mouseX, mouseY);
        IJeiRuntime rt = runtime.get();
        if (stack.isEmpty() || rt == null) return false;
        RecipeIngredientRole role = null;
        if (input.is(rt.getKeyMappings().getShowRecipe()) || (mouse && key.getValue() == 0)) role = RecipeIngredientRole.OUTPUT;
        else if (input.is(rt.getKeyMappings().getShowUses()) || (mouse && key.getValue() == 1)) role = RecipeIngredientRole.INPUT;
        if (role == null) return false;
        if (!input.isSimulate()) {
            var focuses = rt.getJeiHelpers().getFocusFactory();
            // Uses also list the tabs this item is a catalyst for (fishing rod → 钓鱼, geode crusher → 开出).
            rt.getRecipesGui().show(role == RecipeIngredientRole.INPUT
                    ? List.of(focuses.createFocus(role, VanillaTypes.ITEM_STACK, stack),
                            focuses.createFocus(RecipeIngredientRole.CATALYST, VanillaTypes.ITEM_STACK, stack))
                    : List.of(focuses.createFocus(role, VanillaTypes.ITEM_STACK, stack)));
        }
        return true;
    }

    @Override
    public boolean handleMouseDragged(double mouseX, double mouseY, InputConstants.Key key, double dragX, double dragY) {
        if (!dragging && !onBar(mouseX, mouseY)) return false;
        dragging = true;
        scrollTo(mouseY);
        return true;
    }

    @Override
    public void handleMouseMoved(double mouseX, double mouseY) {
        if (!onBar(mouseX, mouseY)) dragging = false;
    }
}
