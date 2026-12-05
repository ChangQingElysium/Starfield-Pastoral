package com.stardew.craft.client.gui;

import com.stardew.craft.inventory.FarmBackpack;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.api.v1.production.StardewCookingIngredient;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.CookingIngredientAvailabilityCache;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.GuiText;
import com.stardew.craft.client.gui.common.SdvItemGrabArt;
import com.stardew.craft.client.gui.common.StardewGuiContentSize;
import com.stardew.craft.client.gui.common.TrashCanWidget;
import com.stardew.craft.client.gui.common.sdv.SdvTextBox;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.client.gui.overnight.StardewGuiUtil;
import com.stardew.craft.cooking.service.VanillaCookingRecipeData;
import com.stardew.craft.item.cooking.CookingDishItem;
import com.stardew.craft.menu.CookingPotMenu;
import com.stardew.craft.network.payload.CookingPotCookSubmitPayload;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Cooking mode of the original CraftingPage as a standalone menu (800 + 2 * borderWidth by 600 + 2 * borderWidth
 * px = 220 x 170 units) on the design canvas: dialogue box, 10 x 4 recipe grid of 16-unit icons on the 18-unit
 * (72 px) pitch from craftingPageX/Y, horizontal partition, 12 x 3 InventoryMenu and trash can at their source
 * offsets, page arrows at x + 200. Unknown recipes are drawn black (Color.Black * 0.35), recipes missing
 * ingredients dim gray. The original shows a recipe tooltip and cooks on click; we keep our flow instead:
 * a search box and "ready only" checkbox above the frame, a selected recipe (red ChooseFromIconsMenu frame), and
 * a recipe card drawn as the original recipe tooltip box (ingredients with have / need, buffs) with 1 / 5 / All
 * quantity buttons and a Cook button in OptionsButton boxes.
 */
@SuppressWarnings("null")
public class CookingPotScreen extends AbstractContainerScreen<CookingPotMenu> implements StardewGuiContentSize, com.stardew.craft.port.PortContainerScreen {
    private record Recipe(ResourceLocation id, ItemStack output) { }
    private record Detail(Component text, ItemStack icon, int color, Component count) { }

    private static final int MENU_W = 220, MENU_H = 170;
    private static final int GRID_X = 10, GRID_Y = 30, PITCH = 18, ICON = 16, COLS = 10, ROWS = 4;
    private static final int PARTITION_Y = 98;
    private static final int INV_X = 14, INV_Y = 110;
    private static final int ARROW_X = 200, ARROW_W = 11, ARROW_H = 12;
    private static final int TRASH_GAP = 1, TRASH_Y = 78;
    private static final int CARD_GAP = 22, CARD_W = 136;
    private static final int BUTTON_H = 14;
    private static final int[] AMOUNTS = {1, 5, -1};

    private final List<Recipe> recipes = new ArrayList<>();
    private final List<Recipe> filtered = new ArrayList<>();
    private final List<Detail> details = new ArrayList<>();
    private final List<Detail> ingredients = new ArrayList<>();
    private Recipe selected;
    private SdvTextBox search;
    private String query = "";
    private boolean readyOnly, opened, filterDirty;
    private int line, page, detailScroll, detailHeight, amount = 1, cooldown, ticks;
    private ItemStack hoverItem = ItemStack.EMPTY;
    private Component hoverText;
    private final TrashCanWidget.Controller trashCan = new TrashCanWidget.Controller();

    public CookingPotScreen(CookingPotMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    private Component tr(String key, Object... args) { return Component.translatable("stardewcraft.cooking.ui." + key, args); }
    private Component name(Recipe recipe) { return unlocked(recipe) ? recipe.output.getHoverName() : Component.literal("???"); }
    private boolean unlocked(Recipe recipe) { return recipe != null && ClientPlayerDataCache.hasRecipe(VanillaCookingRecipeData.storageId(recipe.id)); }
    private List<StardewCookingIngredient> requirements(Recipe recipe) { return VanillaCookingRecipeData.getRequirements(recipe.id); }

    private int countMatching(StardewCookingIngredient ingredient) {
        int count = CookingIngredientAvailabilityCache.getFridgeTokenCount(ingredient.matcherKey());
        // Match the server's consumable inventory, which excludes armour and off-hand slots.
        for (ItemStack stack : FarmBackpack.availableItems(minecraft.player.getInventory()))
            if (!stack.isEmpty() && VanillaCookingRecipeData.matches(stack, ingredient)) count += stack.getCount();
        return count;
    }

    private int available(Recipe recipe) {
        if (!unlocked(recipe)) return 0;
        List<StardewCookingIngredient> reqs = requirements(recipe);
        if (reqs.isEmpty()) return 1;
        int max = Integer.MAX_VALUE;
        for (var req : reqs) if (req.count() > 0) max = Math.min(max, countMatching(req) / req.count());
        return max == Integer.MAX_VALUE ? 0 : max;
    }

    private int requested() { return amount == -1 ? Math.max(1, available(selected)) : amount; }
    private boolean canCook() { return selected != null && unlocked(selected) && available(selected) >= requested() && cooldown == 0; }

    // ---- geometry (units) ---------------------------------------------------------------------

    private int totalWidth() { return MENU_W + CARD_GAP + CARD_W; }
    @Override public int minimumCanvasWidth() { return totalWidth() + 16; }
    @Override public int minimumCanvasHeight() { return MENU_H + 16; }
    private int cardX() { return leftPos + MENU_W + CARD_GAP; }
    private int cardY() { return topPos + 16; }
    private int cardH() { return MENU_H - 16; }
    private int cookY() { return cardY() + cardH() - 10 - BUTTON_H; }
    private int amountY() { return cookY() - 3 - BUTTON_H; }
    private int cardBodyTop() { return cardY() + 10; }
    private int cardBodyBottom() { return amountY() - 6; }
    private int trashX() { return leftPos + MENU_W + TRASH_GAP; }
    private int trashY() { return topPos + TRASH_Y; }
    private TrashCanWidget.Layout trashLayout() { return TrashCanWidget.Layout.original(trashX(), trashY(), 1.0F, 18, 26); }
    private int pages() { return Math.max(1, (filtered.size() + COLS * ROWS - 1) / (COLS * ROWS)); }
    private int cellX(int local) { return leftPos + GRID_X + local % COLS * PITCH; }
    private int cellY(int local) { return topPos + GRID_Y + local / COLS * PITCH; }
    private int amountWidth() { return (CARD_W - 16 - 6) / 3; }

    @Override protected void init() {
        // The image spans the menu, trash and recipe card, so clicks on the card never drop a carried stack.
        imageWidth = totalWidth();
        imageHeight = MENU_H;
        super.init();
        leftPos = (width - totalWidth()) / 2;
        topPos = (height - MENU_H) / 2;
        font = StardewFonts.small();
        line = StardewFonts.lineHeight(font);
        recipes.clear();
        for (ResourceLocation id : VanillaCookingRecipeData.getRecipeIds()) {
            ItemStack stack = VanillaCookingRecipeData.getOutputStack(id, 1);
            if (!stack.isEmpty()) recipes.add(new Recipe(id, stack));
        }
        if (selected != null) selected = recipes.stream().filter(r -> r.id.equals(selected.id)).findFirst().orElse(null);
        filter();
        if (selected == null && !filtered.isEmpty()) selected = com.stardew.craft.port.PortJava.getFirst(filtered);
        boolean editing = search != null && search.isFocused();
        search = new SdvTextBox(SdvTextBox.Style.TEXTURED, leftPos + GRID_X, topPos + 2, 112, tr("search"));
        search.setMaxLength(80);
        search.setValue(query);
        search.setResponder(value -> { query = value; page = 0; filterDirty = true; });
        addRenderableWidget(search);
        if (editing) setInitialFocus(search);
        positionSlots();
        rebuildDetails();
        if (!opened) {
            opened = true;
            SdvUi.play(ModSounds.BOOK_READ.get());
        }
    }

    private void filter() {
        recipes.sort(Comparator.<Recipe>comparingInt(r -> available(r) > 0 ? 0 : unlocked(r) ? 1 : 2).thenComparing(r -> r.id.toString()));
        filtered.clear();
        String term = query.strip().toLowerCase(Locale.ROOT);
        for (Recipe recipe : recipes)
            if ((!readyOnly || available(recipe) > 0) && (term.isEmpty() || name(recipe).getString().toLowerCase(Locale.ROOT).contains(term))) filtered.add(recipe);
        page = Math.min(page, pages() - 1);
    }

    /** InventoryMenu (12 x 3, toolbar row first): rows at -1 / 16 / 33 units, columns on a 16-unit pitch. */
    private void positionSlots() {
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            int p = i < 27 ? i + 9 : i - 27; // player inventory index: toolbar 0..8 first, as in Farmer.items
            int row = p / 12;
            slot.x = INV_X + p % 12 * 16;
            slot.y = INV_Y + (row == 0 ? -1 : row * 17 - 1);
        }
    }

    private void submit() {
        if (!canCook()) return;
        PacketDistributor.sendToServer(new CookingPotCookSubmitPayload(selected.id.toString(), amount));
        cooldown = 8;
    }

    private void addDetail(Component text, int color) { details.add(new Detail(text, ItemStack.EMPTY, color, null)); }

    private void rebuildDetails() {
        details.clear(); ingredients.clear();
        if (selected == null) { addDetail(tr("select"), SdvUi.TEXT); return; }
        if (!unlocked(selected)) { addDetail(tr("learn"), SdvUi.TEXT); return; }
        for (var req : requirements(selected)) {
            ItemStack icon = VanillaCookingRecipeData.getDisplayStack(req);
            int count = countMatching(req); long needed = (long) req.count() * requested();
            ingredients.add(new Detail(VanillaCookingRecipeData.describe(req), icon.isEmpty() ? new ItemStack(Items.BARRIER) : icon,
                    count >= needed ? SdvUi.TEXT : SdvUi.RED, Component.literal(count + "/" + needed)));
        }
        if (available(selected) < requested()) addDetail(tr("missing"), SdvUi.RED);
        String desc = selected.output.getDescriptionId() + ".desc";
        if (I18n.exists(desc)) addDetail(Component.translatable(desc), SdvUi.TEXT);
        if (selected.output.getItem() instanceof CookingDishItem dish) {
            addDetail(Component.translatable("stardewcraft.cooking.energy", dish.getEnergy(selected.output)).copy().append("  ")
                    .append(Component.translatable("stardewcraft.cooking.health", dish.getHealth(selected.output))), SdvUi.TEXT);
            for (var buff : dish.getBuffs()) {
                String suffix = switch (buff.type()) {
                    case MAX_ENERGY -> "max_energy"; case FISHING -> "fishing_level"; case FARMING -> "farming_level";
                    case FORAGING -> "foraging_level"; case MINING -> "mining_level"; case MAGNETIC_RADIUS -> "magnetic_radius";
                    default -> buff.type().name().toLowerCase(Locale.ROOT);
                };
                int seconds = buff.durationTicks() / 20;
                addDetail(Component.translatable("stardewcraft.tooltip.buff." + suffix, CookingDishItem.displayAmountFor(buff)).copy()
                        .append("  " + seconds / 60 + ":" + String.format(Locale.ROOT, "%02d", seconds % 60)), SdvUi.TEXT);
            }
        }
        addDetail(tr("source"), SdvUi.alpha(SdvUi.TEXT, .6F));
    }

    @Override protected void containerTick() {
        super.containerTick();
        if (cooldown > 0) cooldown--;
        if (filterDirty) { filterDirty = false; filter(); }
        if (++ticks % 5 == 0) { filter(); rebuildDetails(); }
    }

    // ---- drawing ------------------------------------------------------------------------------

    @Override protected void renderLabels(GuiGraphics g, int x, int y) { }

    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float tick) {
        SdvUi.fade(g, width, height, 0.75F); // Game1.fadeToBlackRect behind standalone menus
        renderBg(g, tick, mouseX, mouseY);
    }

    @Override protected void renderBg(GuiGraphics g, float tick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        SdvUi.dialogueBox(g, x, y, MENU_W, MENU_H);
        StardewGuiUtil.drawHorizontalPartition(g, x, y + PARTITION_Y, MENU_W, 16);
        for (Slot slot : menu.slots) SdvItemGrabArt.drawTile(g, x + slot.x, y + slot.y);
        drawReadyToggle(g, mouseX, mouseY);
        drawGrid(g, mouseX, mouseY);
        if (page > 0) CommonGuiTextures.drawScrollArrowUp(g, x + ARROW_X, y + GRID_Y, 1.0F);
        if (page < pages() - 1) CommonGuiTextures.drawScrollArrowDown(g, x + ARROW_X, y + GRID_Y + 56, 1.0F);
        drawCard(g, mouseX, mouseY);
    }

    private int readyX() { return leftPos + GRID_X + 112 + 6; }

    private void drawReadyToggle(GuiGraphics g, int mouseX, int mouseY) {
        int cx = readyX(), cy = topPos + 3;
        SdvUi.cursors(g, cx, cy + 1, readyOnly ? 236 : 227, 425, 9, 9); // OptionsCheckbox
        int labelW = leftPos + MENU_W - (cx + 12);
        Component label = GuiText.ellipsize(font, tr("ready_only"), labelW);
        g.drawString(font, label, cx + 12, cy + 1 + (9 - line) / 2 + 1, 0xFFFFFFFF, false);
        if (!label.getString().equals(tr("ready_only").getString()) && SdvUi.inside(mouseX, mouseY, cx, cy, 12 + labelW, 11))
            hoverText = tr("ready_only");
    }

    private void drawGrid(GuiGraphics g, int mouseX, int mouseY) {
        int start = page * COLS * ROWS;
        for (int i = start; i < Math.min(filtered.size(), start + COLS * ROWS); i++) {
            Recipe recipe = filtered.get(i);
            int cx = cellX(i - start), cy = cellY(i - start);
            if (selected != null && selected.id.equals(recipe.id)) g.fill(cx - 1, cy - 1, cx + ICON + 1, cy + ICON + 1, 0xFFFF0000);
            boolean known = unlocked(recipe);
            // CraftingPage: ghosted = Color.Black * 0.35, missing ingredients = Color.DimGray * 0.4.
            dish(g, recipe.output, cx, cy, !known ? 0F : available(recipe) > 0 ? 1F : 0.41F);
            if (SdvUi.inside(mouseX, mouseY, cx, cy, ICON, ICON)) {
                if (known) hoverItem = recipe.output; else hoverText = Component.literal("???");
            }
        }
        if (filtered.isEmpty()) {
            List<FormattedCharSequence> lines = font.split(tr("empty"), COLS * PITCH - 8);
            int ty = topPos + GRID_Y + 4;
            for (FormattedCharSequence part : lines) { g.drawString(font, part, leftPos + GRID_X + 4, ty, SdvUi.TEXT, false); ty += line + 2; }
        }
    }

    private static void dish(GuiGraphics g, ItemStack stack, int x, int y, float shade) {
        g.flush();
        RenderSystem.setShaderColor(shade, shade, shade, 1F);
        try {
            CommonGuiTextures.drawItem(g, stack, x, y, 1);
            g.flush();
        } finally { RenderSystem.setShaderColor(1F, 1F, 1F, 1F); }
    }

    /** IClickableMenu.drawToolTip for a CraftingRecipe: menu texture box, bold title, separator, ingredients. */
    private void drawCard(GuiGraphics g, int mouseX, int mouseY) {
        int x = cardX(), y = cardY(), w = CARD_W, h = cardH();
        CommonGuiTextures.drawMenuTextureBox(g, x, y, w, h, 0.25F, true);
        int innerX = x + 8, innerW = w - 16;
        int top = cardBodyTop(), bottom = cardBodyBottom();
        int countWidth = ingredients.stream().mapToInt(d -> font.width(d.count)).max().orElse(0);
        int columns = Math.max(1, Math.min(3, innerW / Math.max(34, countWidth + 6))), cellW = innerW / columns;
        int nameLines = selected == null ? 0 : Math.max(2, font.split(name(selected), innerW - 20).size());
        int headH = selected == null ? 0 : nameLines * (line + 2) + 6;
        int ingredientH = ingredients.isEmpty() ? 0 : line + 4 + ((ingredients.size() + columns - 1) / columns) * (18 + line + 2);
        int detailsH = 0;
        for (Detail d : details) detailsH += font.split(d.text, innerW).size() * (line + 2) + 4;
        detailHeight = headH + ingredientH + detailsH;
        int viewH = Math.max(1, bottom - top);
        detailScroll = Math.max(0, Math.min(detailScroll, detailHeight - viewH));

        g.enableScissor(innerX, top, innerX + innerW, bottom);
        int cy = top - detailScroll;
        if (selected != null) {
            dish(g, selected.output, innerX, cy, unlocked(selected) ? 1F : 0F);
            if (unlocked(selected) && SdvUi.inside(mouseX, mouseY, innerX, Math.max(cy, top), ICON, Math.min(cy + ICON, bottom) - Math.max(cy, top)))
                hoverItem = selected.output;
            int ty = cy + 1;
            for (FormattedCharSequence part : font.split(name(selected), innerW - 20)) {
                g.drawString(font, part, innerX + 20, ty, SdvUi.TEXT, false); ty += line + 2;
            }
            cy += headH;
            // drawHoverText separator: menuTexture (44,300,4,4) stretched to one unit.
            g.blit(StardewGuiUtil.MENU_TILES, innerX - 2, cy - 4, innerW + 4, 1, 44, 300, 4, 4,
                    StardewGuiUtil.MENU_TILES_WIDTH, StardewGuiUtil.MENU_TILES_HEIGHT);
        }
        if (!ingredients.isEmpty()) {
            g.drawString(font, tr("ingredients", requested()), innerX, cy, SdvUi.TEXT, false);
            cy += line + 4;
            for (int i = 0; i < ingredients.size(); i++) {
                Detail d = ingredients.get(i);
                int ix = innerX + i % columns * cellW, iy = cy + i / columns * (18 + line + 2);
                CommonGuiTextures.drawItem(g, d.icon, ix + (cellW - ICON) / 2, iy, 1);
                Component count = GuiText.ellipsize(font, d.count, cellW - 2);
                g.drawString(font, count, ix + (cellW - font.width(count)) / 2, iy + 18, d.color, false);
                if (SdvUi.inside(mouseX, mouseY, ix, Math.max(iy, top), cellW, Math.min(iy + 18 + line, bottom) - Math.max(iy, top)))
                    hoverText = d.text.copy().append("  ").append(d.count);
            }
            cy += ((ingredients.size() + columns - 1) / columns) * (18 + line + 2);
        }
        for (Detail d : details) {
            for (FormattedCharSequence part : font.split(d.text, innerW)) { g.drawString(font, part, innerX, cy, d.color, false); cy += line + 2; }
            cy += 4;
        }
        g.disableScissor();
        if (detailHeight > viewH) {
            if (detailScroll > 0) CommonGuiTextures.drawScrollArrowUp(g, x + w - 6, top - 6, 1.0F);
            if (detailScroll < detailHeight - viewH) CommonGuiTextures.drawScrollArrowDown(g, x + w - 6, bottom - 6, 1.0F);
        }

        boolean known = unlocked(selected);
        int aw = amountWidth();
        for (int i = 0; i < AMOUNTS.length; i++) {
            Component label = AMOUNTS[i] == -1 ? tr("all") : Component.literal(Integer.toString(AMOUNTS[i]));
            int bx = innerX + i * (aw + 3), bw = i == 2 ? innerW - 2 * (aw + 3) : aw;
            boolean hover = known && SdvUi.inside(mouseX, mouseY, bx, amountY(), bw, BUTTON_H);
            button(g, bx, amountY(), bw, label, known, amount == AMOUNTS[i] || hover);
            if (hover) hoverText = AMOUNTS[i] == -1 ? tr("all_hint") : tr("quantity", AMOUNTS[i]);
        }
        button(g, innerX, cookY(), innerW, tr("cook"), canCook(), canCook());
    }

    /** OptionsButton: drawTextureBox(Cursors (432,439,9,9)); lit when chosen, greyed when unavailable. */
    private void button(GuiGraphics g, int x, int y, int w, Component label, boolean enabled, boolean lit) {
        SdvUi.textureBox(g, 432, 439, 9, x, y, w, BUTTON_H, false, !enabled ? SdvUi.GREYED : lit ? 1.0F : 0.6F);
        Component shown = GuiText.ellipsize(font, label, w - 6);
        g.drawString(font, shown, x + (w - font.width(shown)) / 2, y + (BUTTON_H - line) / 2 + 1,
                enabled ? SdvUi.TEXT : SdvUi.alpha(SdvUi.TEXT, SdvUi.GREYED), false);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float tick) {
        hoverItem = ItemStack.EMPTY; hoverText = null;
        super.render(g, mouseX, mouseY, tick);
        if (search != null && search.getValue().isEmpty() && !search.isFocused()) {
            g.drawString(font, GuiText.ellipsize(font, tr("search"), search.getWidth() - 8), search.textX(), search.textY(),
                    SdvUi.alpha(SdvUi.TEXT, .5F), false);
        }
        trashCan.render(g, trashLayout(), mouseX, mouseY);
        if (trashCan.renderTooltip(g, font, menu, trashLayout(), mouseX, mouseY)) return;
        if (!menu.getCarried().isEmpty()) return;
        if (!hoverItem.isEmpty()) g.renderTooltip(minecraft.font, hoverItem, mouseX, mouseY);
        else if (hoverText != null) g.renderTooltip(font, font.split(hoverText, 200), mouseX, mouseY);
        else renderTooltip(g, mouseX, mouseY);
    }

    // ---- input --------------------------------------------------------------------------------

    @Override public boolean mouseScrolled(double x, double y, double vertical) {
        double horizontal = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        if (vertical == 0) return super.mouseScrolled(x, y, vertical);
        if (SdvUi.inside(x, y, cardX(), cardBodyTop(), CARD_W, cardBodyBottom() - cardBodyTop())) {
            detailScroll = Math.max(0, Math.min(detailScroll + (vertical < 0 ? 12 : -12), detailHeight - (cardBodyBottom() - cardBodyTop())));
            return true;
        }
        if (SdvUi.inside(x, y, leftPos, topPos + GRID_Y, MENU_W, ROWS * PITCH)) {
            turnPage(vertical < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(x, y, vertical);
    }

    private void turnPage(int delta) {
        int target = Math.max(0, Math.min(pages() - 1, page + delta));
        if (target == page) return;
        page = target;
        SdvUi.play(ModSounds.SHWIP.get());
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (trashCan.click(menu, trashLayout(), x, y, button)) return true;
        if (button == 0) {
            if (search != null && !search.isMouseOver(x, y)) search.setFocused(false);
            if (SdvUi.inside(x, y, readyX(), topPos + 3, leftPos + MENU_W - readyX(), 11)) {
                readyOnly = !readyOnly; page = 0; filter();
                SdvUi.play(ModSounds.DRUMKIT6.get());
                return true;
            }
            if (page > 0 && SdvUi.inside(x, y, leftPos + ARROW_X, topPos + GRID_Y, ARROW_W, ARROW_H)) { turnPage(-1); return true; }
            if (page < pages() - 1 && SdvUi.inside(x, y, leftPos + ARROW_X, topPos + GRID_Y + 56, ARROW_W, ARROW_H)) { turnPage(1); return true; }
            int start = page * COLS * ROWS;
            for (int i = start; i < Math.min(filtered.size(), start + COLS * ROWS); i++) {
                if (!SdvUi.inside(x, y, cellX(i - start), cellY(i - start), ICON, ICON)) continue;
                selected = filtered.get(i);
                detailScroll = 0;
                rebuildDetails();
                SdvUi.play(ModSounds.SMALL_SELECT.get());
                return true;
            }
            if (unlocked(selected)) {
                int aw = amountWidth(), innerX = cardX() + 8, innerW = CARD_W - 16;
                for (int i = 0; i < AMOUNTS.length; i++) {
                    int bx = innerX + i * (aw + 3), bw = i == 2 ? innerW - 2 * (aw + 3) : aw;
                    if (!SdvUi.inside(x, y, bx, amountY(), bw, BUTTON_H)) continue;
                    amount = AMOUNTS[i]; detailScroll = 0; rebuildDetails();
                    SdvUi.play(ModSounds.SMALL_SELECT.get());
                    return true;
                }
            }
            if (SdvUi.inside(x, y, cardX() + 8, cookY(), CARD_W - 16, BUTTON_H)) {
                if (canCook()) submit();
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if ((search == null || !search.isFocused()) && trashCan.deleteKey(menu, key)) return true;
        if (search != null && search.isFocused() && key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_TAB) return search.keyPressed(key, scan, mods);
        if (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_PAGE_DOWN) { turnPage(key == GLFW.GLFW_KEY_PAGE_DOWN ? 1 : -1); return true; }
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && canCook()) { submit(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    public List<Rect2i> jeiGuiExtraAreas() {
        return List.of(new Rect2i(trashX(), trashY(), 18, 26), new Rect2i(cardX(), cardY(), CARD_W, cardH()));
    }
}
