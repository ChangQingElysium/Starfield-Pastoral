package com.stardew.craft.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stardew.craft.api.v1.farm.StardewFarmLayoutConfigField;
import com.stardew.craft.api.v1.farm.StardewFarmLayoutPreview;
import com.stardew.craft.api.v1.farm.StardewFarmLayouts;
import com.stardew.craft.api.v1.farm.StardewFarmSelectionOptions;
import com.stardew.craft.api.v1.internal.farm.StardewFarmSelectionOptionRegistry;
import com.stardew.craft.client.farm.FarmJoinClientState;
import com.stardew.craft.client.farm.FarmLayoutClientCatalog;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.GuiText;
import com.stardew.craft.client.gui.common.sdv.SdvMenuParts;
import com.stardew.craft.client.gui.common.sdv.SdvTextBox;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.client.gui.overnight.StardewGuiUtil;
import com.stardew.craft.item.cosmetic.StardewCosmeticSlot;
import com.stardew.craft.item.cosmetic.StartingClothing;
import com.stardew.craft.network.payload.FarmJoinListRequestPayload;
import com.stardew.craft.network.payload.PlayerProfileSubmitPayload;
import com.stardew.craft.pet.PetVariant;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

/**
 * New-farm form as a compact port of CharacterCustomization (Source.NewGame): daybg portrait, gender buttons
 * and shirt / pants selectors on the left; Name, Farm (with the dice), Favorite Thing and the pet selector as
 * labelled text-box rows on the right; farm types as the icon column outside the box's right edge; the rarely
 * changed settings behind an "advanced options" button (AdvancedGameOptions); tile-46 OK in the lower right.
 * Our logic is unchanged: farm catalogue and locks, addon configuration fields and options, join requests,
 * the pending-join confirmation, starter clothing, pets, and the submitted payloads.
 */
@SuppressWarnings("null")
public class FarmSelectionScreen extends Screen implements com.stardew.craft.port.PortScreen {
    private static final ResourceLocation DAYBG =
            new ResourceLocation("stardewcraft", "textures/gui/daybg.png");
    private static final int SIDE = 14, ROW = 20, LEFT_W = 60, TEXT_BOX_W = 124, ICON_W = 22, ICON_H = 20;

    protected final FarmSetupDraft draft;
    private final boolean profileOnly;
    private final List<StardewFarmSelectionOptions.Option> options;
    private final Map<String, SdvTextBox> fields = new HashMap<>();
    private final List<FarmIcon> farmIcons = new ArrayList<>();
    private final Random random = new Random();
    private int bx, by, bw, bh, labelW, rightX, rowsY, portraitX, portraitY, columnX, columnY, perPage, farmPage;
    private boolean defaultsSet, submitted, pendingJoin;
    private int facing, activeChannel = -1, pickerX, pickerY, pickerW;
    private final int[] pantsHsv = new int[3];
    private net.minecraft.client.player.RemotePlayer portrait;
    private static final int BAR_ROW = 7;
    private Component error = Component.empty();

    public FarmSelectionScreen() { this(false); }

    protected FarmSelectionScreen(boolean profileOnly) {
        this(profileOnly, profileOnly ? List.of() : clientLayouts(), StardewFarmSelectionOptionRegistry.options());
    }

    FarmSelectionScreen(boolean profileOnly, List<StardewFarmLayoutPreview> layouts,
                        List<StardewFarmSelectionOptions.Option> options) {
        super(profileOnly ? Component.translatable("gui.stardewcraft.player_profile.legacy_title") : tr("title"));
        this.profileOnly = profileOnly;
        this.options = List.copyOf(options);
        draft = new FarmSetupDraft(layouts, options);
    }

    private static List<StardewFarmLayoutPreview> clientLayouts() {
        return FarmLayoutClientCatalog.layouts().isEmpty()
                ? StardewFarmLayouts.allRegistrations().stream().map(StardewFarmLayoutPreview::from).toList()
                : FarmLayoutClientCatalog.layouts();
    }

    static Component tr(String key, Object... arguments) {
        return Component.translatable("gui.stardewcraft.farm_setup." + key, arguments);
    }

    private Font small() { return SdvUi.small(); }

    com.stardew.craft.network.payload.FarmJoinRequestPayload joinRequest(java.util.UUID owner) {
        return new com.stardew.craft.network.payload.FarmJoinRequestPayload(owner, draft.shirtId,
                StartingClothing.pantsChoice(draft.pantsId, draft.pantsRgb));
    }

    // ---- layout -------------------------------------------------------------------------------------------------

    private Component farmLabel() { return Component.translatable("gui.stardewcraft.farm_selection.farm_name"); }
    private Component petLabel() { return com.stardew.craft.client.pet.PetScreen.tr("choose_pet"); }

    @Override
    protected void init() {
        if (!defaultsSet) {
            if (draft.preferredName.isEmpty() && minecraft.player != null) draft.preferredName = minecraft.player.getName().getString();
            defaultsSet = true;
        }
        pendingJoin = !profileOnly && FarmJoinClientState.hasPendingJoinRequest();
        build();
    }

    private void build() {
        clearWidgets();
        fields.clear();
        farmIcons.clear();
        Font font = small();
        labelW = 0;
        List<Component> labels = new ArrayList<>(List.of(tr("name"), tr("favorite")));
        if (!profileOnly) { labels.add(farmLabel()); labels.add(petLabel());
            labels.add(Component.translatable("gui.stardewcraft.tailoring.Character_PantsColor")); }
        else labels.add(tr("gender"));
        for (var label : labels) labelW = Math.min(72, Math.max(labelW, font.width(label)));
        labelW += 6;
        int leftW = profileOnly ? 0 : LEFT_W;
        int contentW = leftW + labelW + TEXT_BOX_W;
        int titleW = minecraft.font.width(com.stardew.craft.client.font.StardewFonts.bannerTitle(title)) + 24;
        contentW = Math.max(contentW, titleW + 16 - SIDE * 2);
        int boxW = contentW - leftW - labelW;
        int rows = profileOnly ? 3 : 4;
        int rightH = rows * ROW + (profileOnly ? 0 : 18 + 26);
        int leftH = profileOnly ? 0 : 48 + 4 + 18 + 2 * 20;
        int footerH = 18 + (pendingJoin ? 2 * (SdvUi.line(font) + 4) : 0);
        bw = contentW + SIDE * 2;
        bh = 16 + SIDE + Math.max(rightH, leftH) + footerH + SIDE - 4;
        int columnW = profileOnly || draft.layouts.isEmpty() ? 0 : ICON_W + 10;
        bx = (width - bw - columnW) / 2;
        by = (height - bh) / 2;
        int top = by + 16 + SIDE;
        portraitX = bx + SIDE + (LEFT_W - 8 - 32) / 2;
        portraitY = top;
        rightX = bx + SIDE + leftW;
        rowsY = top;

        // Right column: labelled rows.
        textBox("name", rowsY, tr("name"), boxW, 48, draft.preferredName, v -> draft.preferredName = v);
        if (!profileOnly) {
            // CharacterCustomization leaves the farm name empty for the player to type.
            textBox("farm_name", rowsY + ROW, farmLabel(), boxW, 48, draft.farmName, v -> draft.farmName = v);
        }
        textBox("favorite", rowsY + (profileOnly ? 1 : 2) * ROW, tr("favorite"), boxW, 64, draft.favoriteThing, v -> draft.favoriteThing = v);
        if (profileOnly) {
            genderButtons(rightX + labelW, rowsY + 2 * ROW - 2);
        } else {
            petRow(rowsY + 3 * ROW, boxW);
            Component advanced = tr("options");
            int aw = Math.min(contentW - leftW, font.width(advanced) + 16);
            addRenderableWidget(new IconButton(rightX, rowsY + 4 * ROW, aw, 14, advanced,
                    () -> minecraft.setScreen(new AdvancedScreen()), (g, b) -> {
                        SdvMenuParts.button(g, b.getX(), b.getY(), b.getWidth(), b.getHeight(), true, b.isHoveredOrFocused());
                        Component shown = GuiText.ellipsize(font, advanced, b.getWidth() - 10);
                        g.drawString(font, shown, b.getX() + (b.getWidth() - font.width(shown)) / 2,
                                b.getY() + (b.getHeight() - SdvUi.line(font)) / 2 + 1, SdvMenuParts.TEXT, false);
                    }));
        }

        if (!profileOnly) {
            pickerX = rightX + labelW;
            pickerY = rowsY + 4 * ROW + 22;
            pickerW = boxW - 16;
            if (pantsHsv[0] + pantsHsv[1] + pantsHsv[2] == 0) {
                int rgb = draft.pantsRgb;
                float[] hsv = java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
                for (int i = 0; i < 3; i++) pantsHsv[i] = (int) (100 * hsv[i]);
            }
        }

        // Left column: portrait, gender, starter clothing.
        if (!profileOnly) {
            var player = minecraft.player;
            // Clicking the portrait turns the farmer, as the original Direction arrows do.
            addRenderableWidget(new IconButton(portraitX, portraitY, 32, 48, Component.empty(), () -> {
                facing = (facing + 1) % 4;
                SdvUi.play(ModSounds.SMALL_SELECT.get());
            }, (g, b) -> { }));
            genderButtons(portraitX - 2, portraitY + 52);
            // randomButton (Cursors 381,361,10,10) beside the portrait: rerolls the look, never the names.
            addRenderableWidget(new IconButton(bx + SIDE - 4, portraitY + 2, 12, 12, tr("random"), this::randomizeLook,
                    (g, b) -> SdvUi.cursors(g, b.getX() + 1, b.getY() + 1, 381, 361, 10, 10, b.isHoveredOrFocused() ? 1F : 0.85F)));
            clothingRow(StardewCosmeticSlot.SHIRT, portraitY + 72);
            clothingRow(StardewCosmeticSlot.PANTS, portraitY + 92);
        }

        // Farm types: icon column outside the box, paged when the catalogue is long.
        if (columnW > 0) {
            columnX = bx + bw + 4;
            columnY = by + 16 + 6;
            perPage = Math.max(1, (bh - 16 - 12 - 2 * 14) / (ICON_H + 2));
            int pages = (draft.layouts.size() + perPage - 1) / perPage;
            farmPage = Math.max(0, Math.min(farmPage, pages - 1));
            if (pages > 1) {
                addRenderableWidget(new IconButton(columnX + 3, columnY, 16, 12, tr("previous"), () -> { farmPage--; build(); },
                        (g, b) -> CommonGuiTextures.drawScrollArrowUp(g, b.getX(), b.getY(), 1F)))
                        .visible = farmPage > 0;
            }
            int iy = columnY + (pages > 1 ? 14 : 0);
            for (int i = farmPage * perPage; i < Math.min(draft.layouts.size(), (farmPage + 1) * perPage); i++) {
                farmIcons.add(addRenderableWidget(new FarmIcon(columnX, iy, i)));
                iy += ICON_H + 2;
            }
            if (pages > 1) {
                addRenderableWidget(new IconButton(columnX + 3, iy, 16, 12, tr("next"), () -> { farmPage++; build(); },
                        (g, b) -> CommonGuiTextures.drawScrollArrowDown(g, b.getX(), b.getY(), 1F)))
                        .visible = farmPage + 1 < pages;
            }
        }

        // Footer: join link, pending-join confirmation, OK.
        int footY = by + bh - SIDE - 16 + 4;
        if (pendingJoin) {
            int cy = footY - 2 * (SdvUi.line(font) + 4);
            addRenderableWidget(new CheckRow(bx + SIDE, cy + SdvUi.line(font) + 4, contentW,
                    Component.translatable("gui.stardewcraft.farm_selection.pending_create.confirm"),
                    () -> draft.forceCancelPending, () -> draft.forceCancelPending = !draft.forceCancelPending));
        }
        if (!profileOnly) {
            Component join = Component.translatable("gui.stardewcraft.farm_selection.join_farm");
            int jw = Math.min(contentW - 24, font.width(join) + 26);
            addRenderableWidget(new IconButton(bx + SIDE, footY - 2, jw, 16, join, () -> {
                if (submitted) return;
                // Joining skips the farm fields only; the farmer's own name and favorite thing are still required.
                String missing = draft.missingField(true);
                if (!missing.isEmpty()) {
                    error = tr("required", fields.containsKey(missing) ? fields.get(missing).getMessage() : Component.literal(missing));
                    if (fields.containsKey(missing)) setFocused(fields.get(missing));
                    return;
                }
                PacketDistributor.sendToServer(new PlayerProfileSubmitPayload(draft.preferredName.trim(), draft.favoriteThing.trim(), draft.male));
                PacketDistributor.sendToServer(new FarmJoinListRequestPayload());
            }, (g, b) -> {
                FarmSetupArt.sprite(g, "envelope", b.getX(), b.getY(), 20, 16);
                Component shown = GuiText.ellipsize(font, join, b.getWidth() - 26);
                g.drawString(font, shown, b.getX() + 24, b.getY() + (16 - SdvUi.line(font)) / 2 + 1,
                        b.isHoveredOrFocused() ? SdvMenuParts.GREEN : SdvMenuParts.TEXT, false);
            }));
        }
        addRenderableWidget(new IconButton(bx + bw - SIDE - 16, by + bh - SIDE - 16, 16, 16,
                profileOnly ? Component.translatable("gui.stardewcraft.player_profile.confirm") : tr("create"), this::submit, (g, b) -> {
                    g.pose().pushPose();
                    if (b.isHoveredOrFocused() && b.active) {
                        g.pose().translate(b.getX() + 8, b.getY() + 8, 0);
                        g.pose().scale(1.1F, 1.1F, 1F);
                        g.pose().translate(-b.getX() - 8, -b.getY() - 8, 0);
                    }
                    SdvUi.tile(g, b.getX(), b.getY(), SdvUi.TILE_OK, b.active ? 1F : 0.5F);
                    g.pose().popPose();
                })).active = !submitted && (profileOnly || draft.layout() != null);
        setInitialFocus(fields.get("name"));
    }

    private int timesRandom;

    /** Original randomize sounds: drumkit6 first, then one of fifteen. */
    private void randomizeLook() {
        var shirts = StartingClothing.choices(StardewCosmeticSlot.SHIRT);
        var pants = StartingClothing.choices(StardewCosmeticSlot.PANTS);
        if (!shirts.isEmpty()) draft.shirtId = shirts.get(random.nextInt(shirts.size())).qualifiedId();
        if (!pants.isEmpty()) draft.pantsId = pants.get(random.nextInt(pants.size())).qualifiedId();
        for (int i = 0; i < 3; i++) pantsHsv[i] = random.nextInt(101);
        draft.pantsRgb = originalRgb(pantsHsv[0] / 100.0, pantsHsv[1] / 100.0, pantsHsv[2] / 100.0);
        var sounds = List.of(ModSounds.DRUMKIT1, ModSounds.DIRTY_HIT, ModSounds.AXCHOP, ModSounds.HOE_HIT, ModSounds.FISH_SLAP,
                ModSounds.DRUMKIT6, ModSounds.DRUMKIT5, ModSounds.DRUMKIT6, ModSounds.JUNIMO_MEEP1, ModSounds.COIN,
                ModSounds.AXE, ModSounds.HAMMER, ModSounds.DRUMKIT2, ModSounds.DRUMKIT4, ModSounds.DRUMKIT3);
        SdvUi.play((timesRandom++ == 0 ? ModSounds.DRUMKIT6 : sounds.get(random.nextInt(sounds.size()))).get());
        build();
    }

    private void textBox(String key, int y, Component label, int w, int max, String value, Consumer<String> changed) {
        var box = new SdvTextBox(SdvTextBox.Style.TEXTURED, rightX + labelW, y - 1, w, 14, label);
        box.color(SdvMenuParts.TEXT);
        box.setMaxLength(max);
        box.setValue(value);
        box.setResponder(s -> { changed.accept(s); error = Component.empty(); });
        fields.put(key, addRenderableWidget(box));
    }

    private void genderButtons(int x, int y) {
        for (boolean male : new boolean[]{true, false}) {
            Component name = Component.translatable("gui.stardewcraft.player_profile.gender." + (male ? "male" : "female"));
            addRenderableWidget(new IconButton(x + (male ? 0 : 20), y, 16, 16, name, () -> {
                if (draft.male == male) return;
                draft.male = male;
                SdvUi.play(ModSounds.SMALL_SELECT.get());
            }, (g, b) -> {
                SdvUi.cursors(g, b.getX(), b.getY(), male ? 128 : 144, 192, 16, 16,
                        b.isHoveredOrFocused() || draft.male == male ? 1F : 0.85F);
                if (draft.male == male) SdvUi.tile(g, b.getX(), b.getY(), 34, 1F);
            }));
        }
    }

    /** CharacterCustomization's Shirt / Pants Style selector: arrows either side of the garment. */
    private void clothingRow(StardewCosmeticSlot slot, int y) {
        var choices = StartingClothing.choices(slot);
        if (choices.isEmpty()) return;
        boolean shirt = slot == StardewCosmeticSlot.SHIRT;
        String selected = shirt ? draft.shirtId : draft.pantsId;
        int found = 0;
        for (int i = 0; i < choices.size(); i++) if (choices.get(i).qualifiedId().equals(selected)) { found = i; break; }
        final int index = found;
        ItemStack stack = StartingClothing.createStarterStack(choices.get(index), draft.pantsRgb);
        int x = bx + SIDE;
        for (int step : new int[]{-1, 1}) {
            String next = choices.get(Math.floorMod(index + step, choices.size())).qualifiedId();
            var arrow = addRenderableWidget(new IconButton(step < 0 ? x : x + LEFT_W - 8 - 16, y, 16, 16,
                    Component.translatable(slot.typeKey()).copy().append(" ").append(tr(step < 0 ? "previous" : "next")), () -> {
                        if (shirt) draft.shirtId = next; else draft.pantsId = next;
                        SdvUi.play(ModSounds.SMALL_SELECT.get());
                        build();
                    }, (g, b) -> SdvUi.tile(g, b.getX() + (b.isHoveredOrFocused() ? step : 0), b.getY(), step < 0 ? 44 : 33, 1F)));
            arrow.active = choices.size() > 1;
        }
        addRenderableWidget(new IconButton(x + (LEFT_W - 8 - 16) / 2, y, 16, 16, choices.get(index).getDescription(), () -> { },
                (g, b) -> g.renderItem(stack, b.getX(), b.getY())));
    }

    /** Pet portrait between arrows (no pet is one of the stops), with the name box once a pet is chosen. */
    private void petRow(int y, int boxW) {
        List<String> stops = new ArrayList<>();
        stops.add("");
        PetVariant.initialChoices().forEach(v -> stops.add(v.id()));
        int index = Math.max(0, stops.indexOf(draft.petVariant));
        int x = rightX + labelW;
        for (int step : new int[]{-1, 1}) {
            String next = stops.get(Math.floorMod(index + step, stops.size()));
            addRenderableWidget(new IconButton(step < 0 ? x : x + 34, y - 2, 16, 16, tr(step < 0 ? "previous" : "next"), () -> {
                draft.petVariant = next;
                SdvUi.play(ModSounds.SMALL_SELECT.get());
                build();
            }, (g, b) -> SdvUi.tile(g, b.getX() + (b.isHoveredOrFocused() ? step : 0), b.getY(), step < 0 ? 44 : 33, 1F)));
        }
        PetVariant variant = PetVariant.initialChoices().stream().filter(v -> v.id().equals(draft.petVariant)).findFirst().orElse(null);
        Component petName = variant == null ? com.stardew.craft.client.pet.PetScreen.tr("no_pet") : variant.label();
        addRenderableWidget(new IconButton(x + 17, y - 2, 16, 16, petName, () -> { }, (g, b) -> {
            if (variant != null) {
                SdvMenuParts.blend();
                g.blit(com.stardew.craft.client.pet.PetScreen.icon(variant), b.getX(), b.getY(), 16, 16, 0, 0, 16, 16, 16, 16);
            } else SdvUi.cursors(g, b.getX() + 4, b.getY() + 4, 227, 425, 9, 9, 0.6F);
        }));
        if (variant != null) textBox("pet_name", y, com.stardew.craft.client.pet.PetScreen.tr("name"), boxW - 54, 24,
                draft.petName, v -> draft.petName = v);
        if (fields.containsKey("pet_name")) fields.get("pet_name").setX(x + 54);
    }

    // ---- submit -------------------------------------------------------------------------------------------------

    private void submit() {
        if (submitted) return;
        String missing = draft.missingField(profileOnly);
        if (!missing.isEmpty()) {
            error = missing.equals("farm") ? tr("choose") : tr("required", fields.containsKey(missing)
                    ? fields.get(missing).getMessage() : Component.literal(missing));
            if (fields.containsKey(missing)) setFocused(fields.get(missing));
            return;
        }
        if (!profileOnly && FarmJoinClientState.hasPendingJoinRequest() && !draft.forceCancelPending) {
            error = Component.translatable("gui.stardewcraft.farm_selection.pending_create.message");
            pendingJoin = true;
            build();
            return;
        }
        submitted = true;
        SdvUi.play(ModSounds.YOBA.get());
        if (profileOnly) {
            PacketDistributor.sendToServer(new PlayerProfileSubmitPayload(draft.preferredName.trim(), draft.favoriteThing.trim(), draft.male));
        } else {
            var payload = draft.payload();
            for (var option : options) StardewFarmSelectionOptionRegistry.dispatch(option,
                    Boolean.TRUE.equals(draft.options.get(option.id())), payload.farmTypeId(), payload.farmName(), payload.forceCancelPending());
            PacketDistributor.sendToServer(payload);
        }
        minecraft.setScreen(null);
    }

    @Override
    public void tick() {
        boolean current = !profileOnly && FarmJoinClientState.hasPendingJoinRequest();
        if (current != pendingJoin) { pendingJoin = current; draft.forceCancelPending = false; build(); }
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == InputConstants.KEY_ESCAPE) return true;
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) { submit(); return true; }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { }

    // ---- render -------------------------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        Font font = small();
        SdvUi.fade(g, width, height, 0.75F);
        SdvUi.dialogueBox(g, bx, by, bw, bh);
        SdvUi.scrollTitle(g, title, bx + bw / 2, by + 10, bw - 16);
        if (!profileOnly) {
            SdvMenuParts.blend();
            g.blit(DAYBG, portraitX, portraitY, 32, 48, 0, 0, 128, 192, 128, 192);
            renderPortrait(g);
            renderPantsPicker(g);
            label(g, tr("name"), rowsY);
            label(g, farmLabel(), rowsY + ROW);
            label(g, tr("favorite"), rowsY + 2 * ROW);
            label(g, petLabel(), rowsY + 3 * ROW);
            var farm = draft.layout();
            if (farm != null) {
                Font f = small();
                Component settings = tr("options");
                int sx = rightX + Math.min(bw - SIDE * 2 - (profileOnly ? 0 : LEFT_W), f.width(settings) + 16) + 8;
                Component shown = GuiText.ellipsize(f, farm.displayName(), bx + bw - SIDE - sx);
                g.drawString(f, shown, sx, rowsY + 4 * ROW + (14 - SdvUi.line(f)) / 2 + 1, SdvMenuParts.MUTED, false);
            }
        } else {
            label(g, tr("name"), rowsY);
            label(g, tr("favorite"), rowsY + ROW);
            label(g, tr("gender"), rowsY + 2 * ROW);
        }
        if (pendingJoin) {
            int cy = by + bh - SIDE - 16 + 4 - 2 * (SdvUi.line(font) + 4);
            Component msg = GuiText.ellipsize(font, Component.translatable("gui.stardewcraft.farm_selection.pending_create.message"), bw - SIDE * 2);
            g.drawString(font, msg, bx + SIDE, cy, SdvMenuParts.RED, false);
        }
        super.render(g, mx, my, pt);
        if (!error.getString().isEmpty()) {
            Component shown = GuiText.ellipsize(font, error, bw - SIDE * 2 - 20);
            g.drawString(font, shown, bx + bw - SIDE - 20 - font.width(shown), by + bh - SIDE - 12 - SdvUi.line(font) - 2, SdvMenuParts.RED, false);
        }
        for (var icon : farmIcons) if (icon.isHovered()) {
            var farm = draft.layouts.get(icon.index);
            Component text = farm.displayName().copy().append("\n").append(farm.description());
            if (!farm.selectable()) text = text.copy().append("\n").append(tr("unavailable", 1));
            SdvMenuParts.hoverText(g, font, text, mx, my, width, height);
        }
        for (var child : children()) if (child instanceof IconButton b && b.isHovered() && b.tooltip && !b.getMessage().getString().isEmpty())
            SdvMenuParts.hoverText(g, font, b.getMessage(), mx, my, width, height);
    }

    /** The local farmer wearing the chosen starter shirt and pants (the dye screen's scoped try-on). */
    private void renderPortrait(GuiGraphics g) {
        var player = minecraft.player;
        if (player == null) return;
        if (portrait == null) {
            portrait = new net.minecraft.client.player.RemotePlayer(minecraft.level, player.getGameProfile()) {
                @Override public boolean isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart part) {
                    return player.isModelPartShown(part);
                }
            };
            portrait.yBodyRot = portrait.yBodyRotO = portrait.yHeadRot = portrait.yHeadRotO = 180;
        }
        ItemStack shirt = garment(StardewCosmeticSlot.SHIRT), pants = garment(StardewCosmeticSlot.PANTS);
        g.enableScissor(portraitX, portraitY, portraitX + 32, portraitY + 48);
        try {
            com.stardew.craft.client.ClientPlayerDataCache.renderPortraitEquipment(player.getUUID(), ItemStack.EMPTY, shirt, pants, () -> {
                var rotation = new org.joml.Quaternionf().rotationZ((float) Math.PI).rotateY((float) Math.toRadians(facing * 90));
                // PORT(1.20.1): no translate argument; drop the feet by the half-height the 1.21 vector lifted.
                net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventory(g, portraitX + 16,
                        portraitY + 24 + Math.round(22 * portrait.getBbHeight() / 2), 22, rotation, new org.joml.Quaternionf(), portrait);
            });
        } finally {
            g.disableScissor();
        }
    }

    private ItemStack garment(StardewCosmeticSlot slot) {
        String id = slot == StardewCosmeticSlot.SHIRT ? draft.shirtId : draft.pantsId;
        for (var item : StartingClothing.choices(slot))
            if (item.qualifiedId().equals(id)) return StartingClothing.createStarterStack(item, draft.pantsRgb);
        return ItemStack.EMPTY;
    }

    /** CharacterCustomization pantsColorPicker: hue, saturation and value bars with the Cursors (64,256) knob. */
    private void renderPantsPicker(GuiGraphics g) {
        Font font = small();
        label(g, Component.translatable("gui.stardewcraft.tailoring.Character_PantsColor"), pickerY + 2);
        for (int row = 0; row < 3; row++) {
            int lineY = pickerY + row * BAR_ROW;
            for (int segment = 0; segment < 24; segment++) {
                double t = segment / 24.0;
                int color = 0xFF000000 | originalRgb(row == 0 ? t : pantsHsv[0] / 100.0,
                        row == 0 ? .9 : row == 1 ? t : pantsHsv[1] / 100.0,
                        row == 0 ? .9 : row == 2 ? t : pantsHsv[2] / 100.0);
                g.fill(pickerX + segment * pickerW / 24, lineY, pickerX + (segment + 1) * pickerW / 24, lineY + 2, color);
            }
            int knob = pickerX + pantsHsv[row] * pickerW / 100;
            SdvMenuParts.blend();
            g.blit(SdvUi.CURSORS, knob - 4, lineY - 2, 8, 8, 64, 256, 32, 32, SdvUi.CURSORS_W, SdvUi.CURSORS_H);
        }
        g.fill(pickerX + pickerW + 6, pickerY - 1, pickerX + pickerW + 14, pickerY + 2 * BAR_ROW + 3, 0xFF000000 | draft.pantsRgb);
    }

    // ColorPicker.HsvToRgb truncates each double channel to a byte.
    private static int originalRgb(double hue, double saturation, double value) {
        double sector = (hue * 360 % 360) / 60;
        int index = (int) sector;
        double fraction = sector - index;
        double p = value * (1 - saturation);
        double q = value * (1 - saturation * fraction);
        double t = value * (1 - saturation * (1 - fraction));
        double r = switch (index) { case 0, 5 -> value; case 1 -> q; case 4 -> t; default -> p; };
        double gr = switch (index) { case 0 -> t; case 1, 2 -> value; case 3 -> q; default -> p; };
        double b = switch (index) { case 2 -> t; case 3, 4 -> value; case 5 -> q; default -> p; };
        return (int) (r * 255) << 16 | (int) (gr * 255) << 8 | (int) (b * 255);
    }

    private void dragPicker(double mx) {
        int value = com.stardew.craft.port.PortJava.clamp((int) ((mx - pickerX) * 100 / pickerW), 0, 100);
        if (value == pantsHsv[activeChannel]) return;
        pantsHsv[activeChannel] = value;
        draft.pantsRgb = originalRgb(pantsHsv[0] / 100.0, pantsHsv[1] / 100.0, pantsHsv[2] / 100.0);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!profileOnly && button == 0 && mx >= pickerX - 3 && mx <= pickerX + pickerW + 3
                && my >= pickerY - 2 && my < pickerY - 2 + 3 * BAR_ROW) {
            activeChannel = (int) ((my - pickerY + 2) / BAR_ROW);
            dragPicker(mx);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (activeChannel >= 0) { dragPicker(mx); return true; }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (activeChannel >= 0) {
            activeChannel = -1;
            SdvUi.play(ModSounds.SMALL_SELECT.get());
            build();   // refresh the pants icon in the left column
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    private void label(GuiGraphics g, Component text, int rowY) {
        Font font = small();
        Component shown = GuiText.ellipsize(font, text, labelW - 4);
        g.drawString(font, shown, rightX, rowY + (12 - SdvUi.line(font)) / 2 + 1, SdvMenuParts.TEXT, false);
    }

    // ---- widgets ------------------------------------------------------------------------------------------------

    private interface Painter { void paint(GuiGraphics g, IconButton b); }

    private final class IconButton extends AbstractButton {
        private final Runnable action;
        private final Painter painter;
        private final boolean tooltip;
        IconButton(int x, int y, int w, int h, Component message, Runnable action, Painter painter) {
            super(x, y, w, h, message);
            this.action = action;
            this.painter = painter;
            this.tooltip = w <= 16;    // icon-only controls explain themselves on hover
        }
        @Override public void onPress() { action.run(); }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            g.setColor(1, 1, 1, active ? 1F : 0.35F);
            painter.paint(g, this);
            g.setColor(1, 1, 1, 1);
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { }
    }

    /** One farm-type button: the layout's 22x20 icon; the chosen one framed, locked ones greyed. */
    private final class FarmIcon extends AbstractButton {
        private final int index;
        FarmIcon(int x, int y, int index) {
            super(x, y, ICON_W, ICON_H, draft.layouts.get(index).displayName());
            this.index = index;
            this.active = draft.layouts.get(index).selectable();
        }
        @Override public void onPress() {
            if (draft.selected == index) return;
            draft.selected = index;
            error = Component.empty();
            SdvUi.play(ModSounds.SMALL_SELECT.get());
            build();
        }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            var farm = draft.layouts.get(index);
            SdvMenuParts.blend();
            g.setColor(1, 1, 1, active ? 1F : 0.35F);
            g.blit(farm.iconTexture(), getX(), getY(), 0, 0, ICON_W, ICON_H, ICON_W, ICON_H);
            g.setColor(1, 1, 1, 1);
            boolean chosen = draft.selected == index;
            if (chosen || (isHoveredOrFocused() && active)) {
                StardewGuiUtil.drawTextureBoxTint(g, StardewGuiUtil.CURSORS, StardewGuiUtil.CURSORS_WIDTH,
                        StardewGuiUtil.CURSORS_HEIGHT, 375, 357, 3, 3, getX() - 1, getY() - 1, ICON_W + 2, ICON_H + 2,
                        1, false, 1, 1, 1, chosen ? 1F : 0.6F, 0);
            }
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { }
    }

    /** OptionsCheckbox row: Cursors (227|236, 425, 9, 9) and the label beside it. */
    private final class CheckRow extends AbstractButton {
        private final java.util.function.BooleanSupplier on;
        private final Runnable toggle;
        CheckRow(int x, int y, int w, Component label, java.util.function.BooleanSupplier on, Runnable toggle) {
            super(x, y, w, 11, label);
            this.on = on;
            this.toggle = toggle;
        }
        @Override public void onPress() { toggle.run(); SdvUi.play(ModSounds.DRUMKIT6.get()); }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            Font font = small();
            SdvUi.cursors(g, getX(), getY() + 1, on.getAsBoolean() ? 236 : 227, 425, 9, 9);
            Component shown = GuiText.ellipsize(font, getMessage(), getWidth() - 14);
            g.drawString(font, shown, getX() + 13, getY() + 2, isHoveredOrFocused() ? SdvMenuParts.GREEN : SdvMenuParts.TEXT, false);
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { }
    }

    /** AdvancedGameOptions: bundles, the chosen layout's configuration fields and addon options. */
    private final class AdvancedScreen extends Screen implements com.stardew.craft.client.gui.common.StardewGuiContentSize, com.stardew.craft.port.PortScreen {
        private int ax, ay, aw, ah;
        private final List<Runnable> hovers = new ArrayList<>();

        AdvancedScreen() { super(tr("options")); }

        @Override public int minimumCanvasWidth() { return 480; }
        @Override public int minimumCanvasHeight() { return 270; }

        @Override
        protected void init() {
            Font font = small();
            var selected = draft.layout();
            List<StardewFarmLayoutConfigField> configFields = selected == null ? List.of() : selected.configurationFields();
            int rows = 1 + configFields.size() + options.size();
            aw = 260;
            ah = 16 + SIDE + rows * 16 + 24 + SIDE;
            ax = (width - aw) / 2;
            ay = (height - ah) / 2;
            int y = ay + 16 + SIDE;
            int x = ax + SIDE, w = aw - SIDE * 2;
            Component bundles = tr("bundles").copy().append(" ").append(tr(draft.remixedBundles ? "bundles.remixed" : "bundles.normal"));
            addRenderableWidget(new CheckRow(x, y, w, bundles, () -> draft.remixedBundles,
                    () -> { draft.remixedBundles = !draft.remixedBundles; rebuildWidgets(); }))
                    .setTooltip(net.minecraft.client.gui.components.Tooltip.create(tr("bundles.tooltip")));
            y += 16;
            if (selected != null) {
                var values = draft.configurations.get(selected.id());
                for (var field : configFields) {
                    final int rowY = y;
                    Component value = field.type() == StardewFarmLayoutConfigField.Type.BOOLEAN
                            ? Component.translatable(Boolean.parseBoolean(values.get(field.id())) ? "options.on" : "options.off")
                            : Component.literal(values.get(field.id()));
                    Component row = field.label().copy().append(": ").append(value);
                    addRenderableWidget(new CheckRow(x, rowY, w, row,
                            () -> field.type() == StardewFarmLayoutConfigField.Type.BOOLEAN && Boolean.parseBoolean(values.get(field.id())), () -> {
                                String current = values.get(field.id());
                                String next = switch (field.type()) {
                                    case BOOLEAN -> Boolean.toString(!Boolean.parseBoolean(current));
                                    case INTEGER -> Integer.toString(Integer.parseInt(current) >= field.maximum() ? field.minimum() : Integer.parseInt(current) + 1);
                                    case CHOICE -> field.choices().get((field.choices().indexOf(current) + 1) % field.choices().size());
                                };
                                values.put(field.id(), next);
                                rebuildWidgets();
                            })).setTooltip(net.minecraft.client.gui.components.Tooltip.create(field.description()));
                    y += 16;
                }
            }
            for (var option : options) {
                addRenderableWidget(new CheckRow(x, y, w, option.label(), () -> Boolean.TRUE.equals(draft.options.get(option.id())),
                        () -> draft.options.compute(option.id(), (id, value) -> !Boolean.TRUE.equals(value))))
                        .setTooltip(net.minecraft.client.gui.components.Tooltip.create(option.tooltip()));
                y += 16;
            }
            addRenderableWidget(new IconButton(ax + aw - SIDE - 16, ay + ah - SIDE - 16, 16, 16, Component.translatable("gui.done"),
                    this::onClose, (g, b) -> SdvUi.tile(g, b.getX(), b.getY(), SdvUi.TILE_OK, 1F)));
        }

        @Override public void onClose() { minecraft.setScreen(FarmSelectionScreen.this); }
        @Override public boolean isPauseScreen() { return false; }
        @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { }

        @Override
        public void render(GuiGraphics g, int mx, int my, float pt) {
            SdvUi.fade(g, width, height, 0.75F);
            SdvUi.dialogueBox(g, ax, ay, aw, ah);
            SdvUi.scrollTitle(g, title, ax + aw / 2, ay + 10, aw - 16);
            super.render(g, mx, my, pt);
        }
    }
}
