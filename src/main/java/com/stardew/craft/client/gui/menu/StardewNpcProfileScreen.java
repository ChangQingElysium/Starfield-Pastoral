package com.stardew.craft.client.gui.menu;

import com.stardew.craft.client.gui.common.StardewGuiViewport;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.NpcDisplayNames;
import com.stardew.craft.client.NpcFriendshipClientCache;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.StardewRenderMapping;
import com.stardew.craft.data.VanillaObjectCatalog;
import com.stardew.craft.npc.runtime.VanillaGiftTasteResolver;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.GuiText;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Source-backed implementation of SDV {@code ProfileMenu}'s gift-log page. */
@SuppressWarnings("null")
public final class StardewNpcProfileScreen extends Screen implements com.stardew.craft.port.PortScreen {
    private static final ResourceLocation LETTER_BG = new ResourceLocation(
            StardewCraft.MODID, "textures/gui/letter_bg.png");
    private static final ResourceLocation DAY_BG = new ResourceLocation(
            StardewCraft.MODID, "textures/gui/daybg.png");
    private static final int[][] CATEGORY_GROUPS = {
            {}, {-75, -79}, {-6, -5, -14, -18}, {-26}, {-7},
            {-80, -81, -23, -17}, {-4}, {-27, -25}, {-15, -12, -2}, {}
    };
    private static final String[] CATEGORY_KEYS = {
            "stardewcraft.profile.gift.category.favorites",
            "stardewcraft.profile.gift.category.fruit_vegetables",
            "stardewcraft.profile.gift.category.animal_produce",
            "stardewcraft.profile.gift.category.artisan",
            "stardewcraft.profile.gift.category.cooking",
            "stardewcraft.profile.gift.category.forage",
            "stardewcraft.profile.gift.category.fish",
            "stardewcraft.profile.gift.category.ingredients",
            "stardewcraft.profile.gift.category.minerals_gems",
            "stardewcraft.profile.gift.category.misc"
    };
    private static final Map<VanillaGiftTasteResolver.Taste, String> TASTE_KEYS = Map.of(
            VanillaGiftTasteResolver.Taste.LOVED, "stardewcraft.profile.gift.loved",
            VanillaGiftTasteResolver.Taste.LIKED, "stardewcraft.profile.gift.liked",
            VanillaGiftTasteResolver.Taste.NEUTRAL, "stardewcraft.profile.gift.neutral",
            VanillaGiftTasteResolver.Taste.DISLIKED, "stardewcraft.profile.gift.disliked",
            VanillaGiftTasteResolver.Taste.HATED, "stardewcraft.profile.gift.hated"
    );
    private static final List<VanillaGiftTasteResolver.Taste> TASTE_ORDER = List.of(
            VanillaGiftTasteResolver.Taste.LOVED,
            VanillaGiftTasteResolver.Taste.LIKED,
            VanillaGiftTasteResolver.Taste.NEUTRAL,
            VanillaGiftTasteResolver.Taste.DISLIKED,
            VanillaGiftTasteResolver.Taste.HATED
    );
    private static final Set<Integer> ALL_NAMED_CATEGORIES = Set.of(
            -75, -79, -6, -5, -14, -18, -26, -7, -80, -81, -23, -17,
            -4, -27, -25, -15, -12, -2);

    private final Screen parent;
    private final List<NpcFriendshipClientCache.Entry> socialEntries;
    private int currentEntry;
    private int category;
    private int scroll;
    private StardewRenderMapping mapping;
    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int closeX;
    private int closeY;
    private ItemStack hoveredItem = ItemStack.EMPTY;
    private com.stardew.craft.cutscene.runtime.EventActorEntity previewActor;

    public StardewNpcProfileScreen(Screen parent, NpcFriendshipClientCache.Entry subject,
                                   List<NpcFriendshipClientCache.Entry> allEntries) {
        super(Component.empty());
        this.parent = parent;
        this.socialEntries = allEntries.stream().filter(NpcFriendshipClientCache.Entry::met).toList();
        this.currentEntry = Math.max(0, this.socialEntries.indexOf(subject));
    }

    @Override
    protected void init() {
        mapping = new StardewRenderMapping(width, height, (float) StardewGuiViewport.REFERENCE_SCALE);
        panelW = mapping.ui(1280);
        panelH = mapping.ui(720);
        panelX = mapping.centerX(panelW);
        panelY = (height - panelH) / 2;
        closeX = panelX + panelW - mapping.ui(36);
        closeY = panelY - mapping.ui(8);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0x66000000);
        graphics.pose().pushPose();
        graphics.pose().translate(panelX, panelY, 0);
        graphics.pose().scale(mapping.s4(), mapping.s4(), 1.0F);
        graphics.blit(LETTER_BG, 0, 0, 0, 0, 320, 180, 1280, 512); // ProfileMenu: letterBG (0,0,320,180)
        graphics.pose().popPose();

        NpcFriendshipClientCache.Entry entry = current();
        drawCharacterPane(graphics, entry);
        drawGiftLog(graphics, entry, mouseX, mouseY);
        CommonGuiTextures.drawCloseButton(graphics, closeX, closeY, mapping.s4());

        if (!hoveredItem.isEmpty()) {
            graphics.renderTooltip(font, hoveredItem, mouseX, mouseY);
        }
    }

    private void drawCharacterPane(GuiGraphics graphics, NpcFriendshipClientCache.Entry entry) {
        int leftX = panelX + mapping.ui(52);
        int leftW = mapping.ui(400);
        int sceneW = mapping.ui(128);
        int sceneH = mapping.ui(192);
        int sceneX = leftX + (leftW - sceneW) / 2;
        int sceneY = panelY + mapping.ui(64);
        graphics.blit(DAY_BG, sceneX, sceneY, sceneW, sceneH, 0, 0, 128, 192, 128, 192);

        String npcId = normalize(entry.npcId());
        if (minecraft != null && minecraft.level != null) {
            if (previewActor == null || previewActor.level() != minecraft.level || !previewActor.getNpcId().equals(npcId)) {
                previewActor = new com.stardew.craft.cutscene.runtime.EventActorEntity(
                        com.stardew.craft.entity.ModEntities.EVENT_ACTOR.get(), minecraft.level);
                previewActor.setNpcId(npcId);
            }
            com.stardew.craft.port.PortInventoryScreen.renderEntityInInventoryFollowsMouse(
                    graphics, sceneX, sceneY, sceneX + sceneW, sceneY + sceneH,
                    mapping.ui(64), .0625F, sceneX + sceneW / 2F, sceneY + sceneH / 2F, previewActor);
        }

        String name = NpcDisplayNames.translated(entry.npcId());
        // ProfileMenu.cs:967: the name is SpriteText; keep its native-size line clear of the hearts row.
        int nameY = Math.min(panelY + mapping.ui(288),
                panelY + mapping.ui(344) - StardewFonts.lineHeight(StardewFonts.spriteText()));
        drawSprite(graphics, Component.literal(name), leftX + leftW / 2, nameY, leftW, 0xFF7B3F21);
        drawHearts(graphics, entry, leftX + leftW / 2, panelY + mapping.ui(344));
        drawBirthday(graphics, entry, leftX + leftW / 2, panelY + mapping.ui(408));

        if (socialEntries.size() > 1) {
            CommonGuiTextures.drawBackArrow(graphics, sceneX - mapping.ui(64), sceneY + sceneH / 2,
                    mapping.s4());
            CommonGuiTextures.drawForwardArrow(graphics, sceneX + sceneW + mapping.ui(16), sceneY + sceneH / 2,
                    mapping.s4());
        }
    }

    private void drawHearts(GuiGraphics graphics, NpcFriendshipClientCache.Entry entry, int centerX, int y) {
        int count = entry.married() ? 14 : 10;
        int step = mapping.ui(entry.married() ? 24 : 32);
        int x = centerX - count * step / 2;
        int full = Mth.clamp(entry.points() / 250, 0, count);
        // ProfileMenu.drawNPCSlotHeart: datable characters show hearts 9-10 locked (black tint).
        boolean datable = StardewGameMenuScreen.isDatableNpc(entry.npcId());
        for (int i = 0; i < count; i++) {
            boolean locked = datable && !entry.dating() && i >= 8;
            if (locked) {
                CommonGuiTextures.drawSocialHeartTint(
                        graphics, x + i * step, y, true, mapping.s4(), 0.0F, 0.0F, 0.0F, 0.35F);
            } else {
                CommonGuiTextures.drawSocialHeartTint(
                        graphics, x + i * step, y, i < full, mapping.s4(), 1, 1, 1, 1);
            }
        }
    }

    /** ProfileMenu: "Birthday" heading and "season day" line under the hearts. */
    private void drawBirthday(GuiGraphics graphics, NpcFriendshipClientCache.Entry entry, int centerX, int y) {
        String[] birthday = birthdayOf(entry.npcId());
        if (birthday == null) {
            return;
        }
        // ProfileMenu.cs:974-976: SpriteText heading, dialogueFont value.
        drawSprite(graphics, Component.translatable("stardewcraft.gui.profile.birthday"),
                centerX, y, mapping.ui(400), 0xFF7B3F21);
        int valueY = y + Math.max(mapping.ui(48), StardewFonts.lineHeight(StardewFonts.spriteText()));
        drawCentered(graphics, StardewFonts.dialogue(), Component.translatable("stardewcraft.gui.profile.birthday_order",
                        birthday[1], Component.translatable("stardewcraft.season." + birthday[0])),
                centerX, valueY, mapping.ui(400), 0xFF4A2A18);
    }

    /** @return {season, day} from the npc_birthdays data, or null when the NPC has none. */
    private static String[] birthdayOf(String npcId) {
        try {
            com.google.gson.JsonObject root =
                    com.stardew.craft.npc.data.NpcDataRegistry.clientEvents().get("npc_birthdays");
            if (root == null || !root.has("birthdays")) {
                return null;
            }
            com.google.gson.JsonObject all = root.getAsJsonObject("birthdays");
            com.google.gson.JsonElement element = all.get(normalize(npcId));
            if (element == null || !element.isJsonObject()) {
                return null;
            }
            com.google.gson.JsonObject data = element.getAsJsonObject();
            if (!data.has("season") || !data.has("day")) {
                return null;
            }
            String season = data.get("season").getAsString().toLowerCase(Locale.ROOT);
            int day = data.get("day").getAsInt();
            if (!Set.of("spring", "summer", "fall", "winter").contains(season) || day < 1 || day > 28) {
                return null;
            }
            return new String[]{season, String.valueOf(day)};
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private void drawGiftLog(GuiGraphics graphics, NpcFriendshipClientCache.Entry entry,
                             int mouseX, int mouseY) {
        hoveredItem = ItemStack.EMPTY;
        int contentX = panelX + mapping.ui(480);
        int contentRight = panelX + panelW - mapping.ui(76);
        int centerX = (contentX + contentRight) / 2;
        // ProfileMenu.cs:984-985: gift-log heading and category line are SpriteText.
        drawSprite(graphics, Component.translatable("stardewcraft.profile.gift_log"),
                centerX, panelY + mapping.ui(64), contentRight - contentX, 0xFF7B3F21);

        int categoryY = panelY + mapping.ui(136);
        CommonGuiTextures.drawBackArrow(graphics, contentX + mapping.ui(32), categoryY, mapping.s4());
        CommonGuiTextures.drawForwardArrow(graphics, contentRight - mapping.ui(80), categoryY, mapping.s4());
        drawSprite(graphics,
                Component.translatable(CATEGORY_KEYS[category], NpcDisplayNames.translated(entry.npcId())),
                centerX, categoryY + mapping.ui(8), contentRight - contentX - mapping.ui(176), 0xFF7B3F21);

        int listTop = panelY + mapping.ui(224);
        int listBottom = panelY + panelH - mapping.ui(52);
        int listLeft = contentX + mapping.ui(28);
        int listRight = contentRight - mapping.ui(28);
        Map<VanillaGiftTasteResolver.Taste, List<GiftEntry>> groups = groupedItems(entry.npcId());
        int contentHeight = measureContentHeight(groups, listRight - listLeft);
        scroll = Mth.clamp(scroll, 0, Math.max(0, contentHeight - (listBottom - listTop)));

        graphics.enableScissor(listLeft, listTop, listRight, listBottom);
        int y = listTop - scroll;
        for (VanillaGiftTasteResolver.Taste taste : TASTE_ORDER) {
            List<GiftEntry> items = groups.getOrDefault(taste, List.of());
            if (items.isEmpty()) continue;
            graphics.drawString(StardewFonts.small(), Component.translatable(TASTE_KEYS.get(taste)),
                    listLeft, y, 0xFF5C3520, false);
            y += tasteHeaderAdvance();
            int columns = Math.max(1, (listRight - listLeft) / mapping.ui(68));
            for (int index = 0; index < items.size(); index++) {
                int x = listLeft + index % columns * mapping.ui(68);
                int itemY = y + index / columns * mapping.ui(68);
                GiftEntry item = items.get(index);
                CommonGuiTextures.drawItem(graphics, item.stack(), x, itemY, mapping.s4());
                if (mouseX >= x && mouseX < x + mapping.ui(64)
                        && mouseY >= itemY && mouseY < itemY + mapping.ui(64)) {
                    hoveredItem = item.stack();
                }
            }
            y += ((items.size() + columns - 1) / columns) * mapping.ui(68) + mapping.ui(20);
        }
        graphics.disableScissor();

        if (groups.values().stream().allMatch(List::isEmpty)) {
            // ProfileMenu.cs:1014: empty / error message in Game1.smallFont.
            drawCentered(graphics, StardewFonts.small(), Component.translatable("stardewcraft.profile.gift_log.empty"),
                    centerX, (listTop + listBottom) / 2, listRight - listLeft, 0xFF5C3520);
        }
    }

    private Map<VanillaGiftTasteResolver.Taste, List<GiftEntry>> groupedItems(String npcId) {
        Map<VanillaGiftTasteResolver.Taste, List<GiftEntry>> result = new EnumMap<>(VanillaGiftTasteResolver.Taste.class);
        String prefix = normalize(npcId) + ":";
        for (String reveal : ClientPlayerDataCache.getRevealedGiftTastes()) {
            if (!reveal.startsWith(prefix)) continue;
            VanillaObjectCatalog.Entry source = VanillaObjectCatalog.entryByKey(reveal.substring(prefix.length()));
            // ProfileMenu groups the five ordinary tastes. Stardrop Tea has its own taste (7).
            if (source == null || "StardropTea".equals(source.key())) continue;
            ItemStack stack = VanillaObjectCatalog.stackFor(source);
            if (stack.isEmpty() || !matchesCategory(source, stack, npcId)) continue;
            VanillaGiftTasteResolver.Result taste = VanillaGiftTasteResolver.resolve(stack, npcId);
            if (taste == null) continue;
            result.computeIfAbsent(taste.taste(), ignored -> new ArrayList<>())
                    .add(new GiftEntry(source, stack));
        }
        result.values().forEach(items -> items.sort(
                Comparator.comparing(GiftEntry::source, VanillaObjectCatalog.sourceOrder())));
        return result;
    }

    private boolean matchesCategory(VanillaObjectCatalog.Entry source, ItemStack stack, String npcId) {
        if (category == 0) {
            VanillaGiftTasteResolver.Result result = VanillaGiftTasteResolver.resolve(stack, npcId);
            return result != null && (result.taste() == VanillaGiftTasteResolver.Taste.LOVED
                    || result.taste() == VanillaGiftTasteResolver.Taste.LIKED);
        }
        if (category == CATEGORY_GROUPS.length - 1) {
            return !ALL_NAMED_CATEGORIES.contains(source.category());
        }
        for (int valid : CATEGORY_GROUPS[category]) {
            if (source.category() == valid) return true;
        }
        return false;
    }

    private int measureContentHeight(Map<VanillaGiftTasteResolver.Taste, List<GiftEntry>> groups, int width) {
        int columns = Math.max(1, width / mapping.ui(68));
        int height = 0;
        for (VanillaGiftTasteResolver.Taste taste : TASTE_ORDER) {
            List<GiftEntry> items = groups.getOrDefault(taste, List.of());
            if (!items.isEmpty()) {
                height += tasteHeaderAdvance() + mapping.ui(20)
                        + ((items.size() + columns - 1) / columns) * mapping.ui(68);
            }
        }
        return height;
    }

    private void drawCentered(GuiGraphics graphics, Font drawFont, Component text, int centerX, int y,
                              int maxWidth, int color) {
        Component shown = GuiText.ellipsize(drawFont, text, Math.max(1, maxWidth));
        graphics.drawString(drawFont, shown, centerX - drawFont.width(shown) / 2, y, color, false);
    }

    /** Native-size SpriteText (default sheet colour); dialogueFont when the heading would not fit. */
    private void drawSprite(GuiGraphics graphics, Component text, int centerX, int y, int maxWidth, int fallbackColor) {
        Font sprite = StardewFonts.spriteText();
        if (sprite.width(text) <= maxWidth) {
            graphics.drawString(sprite, text, centerX - sprite.width(text) / 2, y,
                    0xFF000000 | StardewFonts.spriteTextDefaultRgb(), false);
            return;
        }
        Font fallback = SdvUi.fitting(text, maxWidth, StardewFonts.dialogue(), StardewFonts.small());
        int dy = (StardewFonts.lineHeight(sprite) - StardewFonts.lineHeight(fallback)) / 2;
        drawCentered(graphics, fallback, text, centerX, y + dy, maxWidth, fallbackColor);
    }

    /** Taste heading advance: SDV's 32 px, or one native smallFont line if that is taller. */
    private int tasteHeaderAdvance() {
        return Math.max(mapping.ui(32), StardewFonts.lineHeight(StardewFonts.small()) + 1);
    }

    private NpcFriendshipClientCache.Entry current() {
        if (socialEntries.isEmpty()) {
            return new NpcFriendshipClientCache.Entry("lewis", false, false, 0, 0, 0, false, false, 0, false, 0, false, com.stardew.craft.npc.runtime.SocialRelationship.SINGLE);
        }
        return socialEntries.get(Mth.clamp(currentEntry, 0, socialEntries.size() - 1));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        if (contains(mouseX, mouseY, closeX, closeY, mapping.ui(48), mapping.ui(48))) {
            onClose();
            return true;
        }

        int sceneX = panelX + mapping.ui(52) + (mapping.ui(400) - mapping.ui(128)) / 2;
        int sceneY = panelY + mapping.ui(64);
        if (socialEntries.size() > 1
                && contains(mouseX, mouseY, sceneX - mapping.ui(64), sceneY + mapping.ui(72),
                        mapping.ui(48), mapping.ui(48))) {
            currentEntry = Math.floorMod(currentEntry - 1, socialEntries.size());
            scroll = 0;
            playSelect();
            return true;
        }
        if (socialEntries.size() > 1
                && contains(mouseX, mouseY, sceneX + mapping.ui(144), sceneY + mapping.ui(72),
                        mapping.ui(48), mapping.ui(48))) {
            currentEntry = (currentEntry + 1) % socialEntries.size();
            scroll = 0;
            playSelect();
            return true;
        }

        int contentX = panelX + mapping.ui(480);
        int contentRight = panelX + panelW - mapping.ui(76);
        int categoryY = panelY + mapping.ui(136);
        if (contains(mouseX, mouseY, contentX + mapping.ui(32), categoryY, mapping.ui(48), mapping.ui(48))) {
            category = Math.floorMod(category - 1, CATEGORY_KEYS.length);
            scroll = 0;
            playSelect();
            return true;
        }
        if (contains(mouseX, mouseY, contentRight - mapping.ui(80), categoryY, mapping.ui(48), mapping.ui(48))) {
            category = (category + 1) % CATEGORY_KEYS.length;
            scroll = 0;
            playSelect();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        double scrollX = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        if (scrollY != 0) {
            scroll = Math.max(0, scroll - (int) Math.signum(scrollY) * mapping.ui(68));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollY);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    private void playSelect() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.SMALL_SELECT.get(), 1.0F));
    }

    private static boolean contains(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private static String normalize(String npcId) {
        return npcId == null ? "" : npcId.trim().toLowerCase(Locale.ROOT);
    }

    private record GiftEntry(VanillaObjectCatalog.Entry source, ItemStack stack) {
    }
}
