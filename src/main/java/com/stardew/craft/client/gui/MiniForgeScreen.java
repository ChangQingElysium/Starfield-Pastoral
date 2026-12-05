package com.stardew.craft.client.gui;

import com.stardew.craft.client.gui.common.BackpackSlotArt;

import com.stardew.craft.client.font.StardewFonts;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.StardewGuiViewport;
import com.stardew.craft.client.gui.common.TrashCanWidget;
import com.stardew.craft.client.gui.overnight.StardewGuiUtil;
import com.stardew.craft.forge.ForgeRuleService;
import com.stardew.craft.item.equipment.CombinedRingData;
import com.stardew.craft.menu.MiniForgeMenu;
import com.stardew.craft.network.payload.EquipmentActionPayload;
import com.stardew.craft.sound.ModSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import javax.annotation.Nonnull;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.Util;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@SuppressWarnings("null")
public class MiniForgeScreen extends AbstractContainerScreen<MiniForgeMenu> implements com.stardew.craft.port.PortContainerScreen {
    private static final ResourceLocation FORGE_MENU = forge("forge_menu");
    private static final ResourceLocation FORGE_BACKGROUND = forge("background");
    private static final ResourceLocation INGREDIENT_SLOT = forge("ingredient_slot");
    private static final ResourceLocation UNFORGE_BUTTON = forge("unforge");
    private static final ResourceLocation ARROW = forge("arrow");
    private static final ResourceLocation[] COSTS = { forge("cost_10"), forge("cost_15"), forge("cost_20") };
    private static final ResourceLocation RING_FILLED = forge("ring_filled");
    private static final ResourceLocation RING_EMPTY = forge("ring_empty");
    private static final ResourceLocation CURSORS2 = new ResourceLocation(
            StardewCraft.MODID, "textures/gui/cursors2.png");
    private static final ResourceLocation ANIMATIONS = new ResourceLocation(
            StardewCraft.MODID, "textures/gui/overnight/animations.png");
    private static final ResourceLocation OK_BUTTON = new ResourceLocation(
            StardewCraft.MODID, "textures/gui/geode/geode_ok_button.png");

    private static final int BORDER = 40;
    private static final int SP_TOP = 96;
    private static final int SP_SIDE = 16;
    private static final int SDV_W = 880;
    private static final int SDV_H = 756;

    private static final int FORGE_BACKGROUND_X = SP_SIDE + BORDER / 2 - 4;
    private static final int FORGE_BACKGROUND_Y = SP_TOP;
    private static final int DESC_X = 576 + 42;
    private static final int DESC_Y = BORDER + SP_TOP - 32;
    private static final int DESC_WIDTH = 224;
    private static final int DESC_HEIGHT = 288;
    private static final float DESC_FONT_SCALE = 0.75f;
    private static final float MIN_DESC_FONT_SCALE = 0.55f;
    private static final int HPART_Y = BORDER + SP_TOP + 256;
    private static final int VPART_X = 576;
    private static final int VPART_H = 328;
    private static final int OK_X = SDV_W + 4;
    private static final int OK_Y = SDV_H - 192 - BORDER;
    private static final int EQUIP_RING_X = -55;
    private static final int EQUIP_RING_Y = 192;
    private static final int EQUIP_RING_GAP = 64;

    private static final int INV_COLS = 9;
    private static final int INV_ROWS = 4;
    private static final int SDV_SLOT = 64;
    private static final int SDV_SLOT_GAP = 4;
    private static final int INV_X = (SDV_W - (INV_COLS * SDV_SLOT + (INV_COLS - 1) * SDV_SLOT_GAP)) / 2;
    private static final int INV_Y = 444;

    private static final int TEXT_COLOR = 0xFF5B2B16;
    private static final int DIM_TEXT_COLOR = 0xFF735039;
    private static final int CRAFT_ANIMATION_MS = ForgeRuleService.CRAFT_TIME_MS;
    private static final int FORGE_CRYSTAL_SPREAD_MS = 1400;
    private static final int UNFORGE_CRYSTAL_SPREAD_MS = 1100;
    private static final int SPARKLING_MS = 900;
    private static final int FIRST_CLANK_MS = 300;
    private static final int CLANK_INTERVAL_MS = 450;
    private static final int CRYSTAL_FLIGHT_MS = 260;
    private static final float SDV_PIXEL_SCALE = (float) StardewGuiViewport.REFERENCE_SCALE;

    private long craftStartMillis;
    private boolean revealStarted;
    private final List<PrismaticSpark> prismaticSparks = new ArrayList<>();
    private int lastClankElapsed;
    private int lastCrystalSoundIndex;
    private int pendingCrystalCount;
    private boolean pendingForge;
    private boolean pendingUnforge;
    private boolean pendingPrismaticForge;
    private boolean playedOpenSound;
    private boolean showUnforgeNoRoom;
    private final TrashCanWidget.Controller trashCan = new TrashCanWidget.Controller();
    private final List<ForgeSprite> tempSprites = new ArrayList<>();

    public MiniForgeScreen(MiniForgeMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.inventoryLabelY = 0;
    }

    @Override
    protected void init() {
        this.imageWidth = ui(SDV_W);
        this.imageHeight = ui(SDV_H);
        super.init();

        this.imageWidth = ui(SDV_W);
        this.imageHeight = ui(SDV_H);
        this.leftPos = width / 2 - imageWidth / 2;
        this.topPos = height / 2 - imageHeight / 2;
        if (leftPos < 0) {
            leftPos = 0;
        }
        if (topPos < ui(8)) {
            topPos = ui(8);
        }

        positionSlotsForCustomLayout();
        if (!playedOpenSound) {
            playedOpenSound = true;
            playSound(ModSounds.BIG_SELECT.get());
        }
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        updateForgeAnimation();
        guiGraphics.fill(0, 0, width, height, 0x99000000);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        renderCustomTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int frameTopOff = ui(64);
        StardewGuiUtil.drawDialogueBoxFrame(guiGraphics, leftPos, topPos + frameTopOff, imageWidth, imageHeight - frameTopOff);
        drawPartitions(guiGraphics);
        drawInventory(guiGraphics, mouseX, mouseY);
        drawEquipmentRingSlots(guiGraphics, mouseX, mouseY);
        ForgeRuleService.Preview preview = currentPreview();
        drawForgePanel(guiGraphics, mouseX, mouseY, preview);
        renderDescription(guiGraphics, preview);
        drawOkButton(guiGraphics);
        drawTrashCan(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
    }

    // PORT(1.20.1): 1.21 AbstractContainerScreen#renderSlot override, dispatched by PortContainerScreenMixin.
    @Override
    public void port$renderSlot(@Nonnull GuiGraphics guiGraphics, @Nonnull Slot slot) {
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (isBusy()) {
            return true;
        }
        showUnforgeNoRoom = false;
        if (button == 0 && isInsideSdv(mouseX, mouseY, OK_X, OK_Y, 64, 64)) {
            onClose();
            return true;
        }
        if (button == 0 && trashCanContains(mouseX, mouseY)) {
            trashCarried();
            return true;
        }

        int ringSlot = ringSlotAt(mouseX, mouseY);
        if (button == 0 && ringSlot >= 0) {
            ItemStack equipped = equippedRingStack(ringSlot == EquipmentActionPayload.SLOT_LEFT_RING);
            PacketDistributor.sendToServer(new EquipmentActionPayload(ringSlot));
            playSound(menu.getCarried().isEmpty() && !equipped.isEmpty() ? ModSounds.DWOP.get() : ModSounds.CRIT.get());
            return true;
        }

        if (button == 0 && (isInsideSdv(mouseX, mouseY, MiniForgeMenu.LEFT_SLOT_X, MiniForgeMenu.LEFT_SLOT_Y, 64, 64)
                || isInsideSdv(mouseX, mouseY, MiniForgeMenu.RIGHT_SLOT_X, MiniForgeMenu.RIGHT_SLOT_Y, 64, 64))) {
            playSound(ModSounds.STONE_STEP.get());
        }

        if (button == 0 && isInsideSdv(mouseX, mouseY,
                MiniForgeMenu.START_BUTTON_X, MiniForgeMenu.START_BUTTON_Y,
                MiniForgeMenu.START_BUTTON_WIDTH, MiniForgeMenu.START_BUTTON_HEIGHT)) {
            if (currentCraftState() == ForgeRuleService.CraftState.VALID && menu.getCarried().isEmpty()) {
                startForgeAnimation();
            } else {
                playSound(ModSounds.SELL.get());
                logClientForgeFailure();
            }
            return true;
        }

        if (button == 0 && isInsideSdv(mouseX, mouseY,
                MiniForgeMenu.UNFORGE_BUTTON_X, MiniForgeMenu.UNFORGE_BUTTON_Y, 44, 40)) {
            ItemStack left = menu.slots.get(MiniForgeMenu.LEFT_SLOT).getItem();
            ItemStack right = menu.slots.get(MiniForgeMenu.RIGHT_SLOT).getItem();
            if (ForgeRuleService.isValidUnforge(left, right)) {
                if (!menu.getCarried().isEmpty()) {
                    playSound(ModSounds.CANCEL.get());
                } else if (!menu.hasRoomForUnforge()) {
                    showUnforgeNoRoom = true;
                    playSound(ModSounds.CANCEL.get());
                } else {
                    startUnforgeAnimation();
                }
            } else {
                StardewCraft.LOGGER.warn("[MiniForgeClient] Unforge button blocked locally: left={}, right={}, validTarget={}",
                        stackSummary(left), stackSummary(right), ForgeRuleService.isValidUnforgeTarget(left));
                playSound(ModSounds.CANCEL.get());
            }
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (isBusy()) return true;
        showUnforgeNoRoom = false;
        if (keyCode == InputConstants.KEY_DELETE && !menu.getCarried().isEmpty()) {
            trashCarried();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void trashCarried() {
        if (minecraft == null || minecraft.gameMode == null || menu.getCarried().isEmpty()) {
            return;
        }
        if (com.stardew.craft.inventory.InventoryTrashPolicy.canTrash(menu.getCarried())) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, MiniForgeMenu.ACTION_TRASH);
            playSound(ModSounds.THROW_DOWN_ITEM.get());
        } else {
            playSound(ModSounds.CANCEL.get());
        }
    }

    private int trashCanX() {
        return leftPos + imageWidth + ui(4);
    }

    private int trashCanY() {
        return topPos + imageHeight - ui(192 + 32 + BORDER + 104);
    }

    private boolean trashCanContains(double mouseX, double mouseY) {
        return trashCan.contains(trashCanLayout(), mouseX, mouseY);
    }

    private TrashCanWidget.Layout trashCanLayout() {
        return TrashCanWidget.Layout.original(
                trashCanX(), trashCanY(), s4(), ui(64), ui(104));
    }

    private void drawTrashCan(GuiGraphics graphics, int mouseX, int mouseY) {
        trashCan.render(graphics, trashCanLayout(), mouseX, mouseY);
    }

    private void drawPartitions(GuiGraphics guiGraphics) {
        int tile = ui(64);
        int hpY = topPos + ui(HPART_Y);
        CommonGuiTextures.drawMenuTile(guiGraphics, leftPos, hpY, tile, tile, 4);
        CommonGuiTextures.drawMenuTile(guiGraphics, leftPos + tile, hpY, Math.max(0, imageWidth - tile * 2), tile, 6);
        CommonGuiTextures.drawMenuTile(guiGraphics, leftPos + imageWidth - tile, hpY, tile, tile, 7);

        int vpX = leftPos + ui(VPART_X);
        CommonGuiTextures.drawMenuTile(guiGraphics, vpX, topPos + ui(64), tile, tile, 44);
        CommonGuiTextures.drawMenuTile(guiGraphics, vpX, topPos + ui(128), tile, ui(VPART_H - 32), 63);
        CommonGuiTextures.drawMenuTile(guiGraphics, vpX, topPos + ui(VPART_H + 64), tile, tile, 39);
    }

    private void drawForgePanel(GuiGraphics guiGraphics, int mouseX, int mouseY, ForgeRuleService.Preview preview) {
        drawTexture(guiGraphics, FORGE_BACKGROUND, 142, 80,
                leftPos + ui(FORGE_BACKGROUND_X), topPos + ui(FORGE_BACKGROUND_Y), s4(), 1.0f);

        drawForgeSlot(guiGraphics, mouseX, mouseY, MiniForgeMenu.LEFT_SLOT, MiniForgeMenu.LEFT_SLOT_X, MiniForgeMenu.LEFT_SLOT_Y);
        drawForgeSlot(guiGraphics, mouseX, mouseY, MiniForgeMenu.RIGHT_SLOT, MiniForgeMenu.RIGHT_SLOT_X, MiniForgeMenu.RIGHT_SLOT_Y);

        ForgeRuleService.CraftState craftState = preview.state();
        float arrowAlpha = craftState == ForgeRuleService.CraftState.MISSING_SHARDS ? 0.5f : 1.0f;
        drawTexture(guiGraphics, ARROW, 17, 17, leftPos + ui(276), topPos + ui(300), s4(), arrowAlpha);

        if (shouldShowForgeCost(preview)) {
            int costIndex = Math.max(0, Math.min(2, (preview.cost() - 10) / 5));
            float costAlpha = craftState == ForgeRuleService.CraftState.MISSING_SHARDS ? 0.5f : 1.0f;
                drawTexture(guiGraphics, COSTS[costIndex], 17, 10,
                    leftPos + ui(344), topPos + ui(320), s4(), costAlpha);
        }

        if (craftState == ForgeRuleService.CraftState.VALID && !isBusy()) {
            // ForgeMenu: startTailoringButton frameOffset = ms / 200 % 12 over ForgeMenu (0,80,13,14), a smooth glow pulse.
            int frame = (int) ((Util.getMillis() / 200L) % 12L);
            drawTextureRegion(guiGraphics, FORGE_MENU, 159, 112, frame * 13, 80, 13, 14,
                    leftPos + ui(MiniForgeMenu.START_BUTTON_X), topPos + ui(MiniForgeMenu.START_BUTTON_Y), s4(), 1.0f);
        }

        boolean canUnforge = ForgeRuleService.isValidUnforge(
            menu.slots.get(MiniForgeMenu.LEFT_SLOT).getItem(),
            menu.slots.get(MiniForgeMenu.RIGHT_SLOT).getItem());
        drawTexture(guiGraphics, UNFORGE_BUTTON, 11, 10,
            leftPos + ui(MiniForgeMenu.UNFORGE_BUTTON_X), topPos + ui(MiniForgeMenu.UNFORGE_BUTTON_Y),
            s4(), canUnforge && !isBusy() ? 1.0f : 0.45f);

        ItemStack previewResult = preview.result();
        if (craftState == ForgeRuleService.CraftState.VALID && !previewResult.isEmpty() && !isBusy()) {
            drawResult(guiGraphics, previewResult);
        }

        drawForgeAnimation(guiGraphics);
    }

    private void drawForgeSlot(GuiGraphics guiGraphics, int mouseX, int mouseY, int slotIndex, int sdvX, int sdvY) {
        int x = leftPos + ui(sdvX);
        int y = topPos + ui(sdvY);
        int size = ui(SDV_SLOT);
        drawTexture(guiGraphics, INGREDIENT_SLOT, 16, 16, x, y, s4(), 1.0f);
        if (isInside(mouseX, mouseY, x, y, size, size)) {
            guiGraphics.fill(x, y, x + size, y + size, 0x40FFFFFF);
        }
        Slot slot = menu.slots.get(slotIndex);
        if (slot.hasItem()) {
            int shakeX = 0;
            int shakeY = 0;
            if (slotIndex == MiniForgeMenu.LEFT_SLOT && shouldShakeLeftSlot()) {
                int seed = Math.max(0, elapsedCraftMillis() / 45);
                shakeX = ui(4 * ((seed * 17) % 3 - 1));
                shakeY = ui(4 * ((seed * 31) % 3 - 1));
            }
            CommonGuiTextures.drawItemWithDecorationsCenteredInBox(guiGraphics, font, slot.getItem(), x + shakeX, y + shakeY, size, size, s4());
        }
    }

    private void drawEquipmentRingSlots(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        drawEquipmentRingSlot(guiGraphics, mouseX, mouseY, EquipmentActionPayload.SLOT_LEFT_RING);
        drawEquipmentRingSlot(guiGraphics, mouseX, mouseY, EquipmentActionPayload.SLOT_RIGHT_RING);
    }

    private void drawEquipmentRingSlot(GuiGraphics guiGraphics, int mouseX, int mouseY, int slot) {
        int x = leftPos + ui(EQUIP_RING_X);
        int y = topPos + ui(EQUIP_RING_Y + slot * EQUIP_RING_GAP);
        int size = ui(SDV_SLOT);
        ItemStack stack = equippedRingStack(slot == EquipmentActionPayload.SLOT_LEFT_RING);
        drawTexture(guiGraphics, stack.isEmpty() ? RING_EMPTY : RING_FILLED, 16, 16, x, y, s4(), 1.0f);
        if (!stack.isEmpty()) {
            CommonGuiTextures.drawItemWithDecorationsCenteredInBox(guiGraphics, font, stack, x, y, size, size, s4());
        }
        if (isInside(mouseX, mouseY, x, y, size, size)) {
            guiGraphics.fill(x, y, x + size, y + size, 0x35FFFFFF);
        }
    }

    private void startForgeAnimation() {
        pendingForge = true;
        pendingPrismaticForge = menu.slots.get(MiniForgeMenu.RIGHT_SLOT).getItem().is(com.stardew.craft.item.ModItems.PRISMATIC_SHARD.get());
        pendingCrystalCount = Math.max(1, currentForgeCost());
        craftStartMillis = Util.getMillis();
        revealStarted = false;
        lastClankElapsed = 0;
        lastCrystalSoundIndex = -1;
        tempSprites.clear();
        playSound(ModSounds.BIG_SELECT.get());
        queueCinderShardSprites(pendingCrystalCount);
        if (pendingPrismaticForge) {
            queuePrismaticSparks();
        }
    }

    private void updateForgeAnimation() {
        if (!isBusy()) {
            return;
        }
        int elapsed = elapsedCraftMillis();
        playCrystalSounds(elapsed, pendingUnforge ? UNFORGE_CRYSTAL_SPREAD_MS : FORGE_CRYSTAL_SPREAD_MS);
        if (pendingUnforge) {
            if (elapsed >= CRAFT_ANIMATION_MS) {
                finishUnforgeAnimation();
            }
            return;
        }
        if (!pendingPrismaticForge && elapsed >= FIRST_CLANK_MS
                && elapsed - lastClankElapsed >= (lastClankElapsed == 0 ? FIRST_CLANK_MS : CLANK_INTERVAL_MS)
                && elapsed < CRAFT_ANIMATION_MS) {
            lastClankElapsed = elapsed;
            playSound(ModSounds.CRAFTING.get());
            playSound(ModSounds.CLANK.get());
            queueClankSparkSprites(elapsed);
        }
        if (pendingPrismaticForge && elapsed >= CRAFT_ANIMATION_MS && !revealStarted) {
            revealStarted = true;
            playSound(ModSounds.DISCOVER_MINERAL.get());
        }
        if (elapsed >= CRAFT_ANIMATION_MS + (pendingPrismaticForge ? SPARKLING_MS : 0)) {
            finishForgeAnimation();
        }
    }

    private void playCrystalSounds(int elapsed, int spreadMillis) {
        if (pendingCrystalCount == 0) return;
        int interval = Math.max(1, spreadMillis / pendingCrystalCount);
        int index = Math.min(elapsed / interval, pendingCrystalCount - 1);
        while (lastCrystalSoundIndex < index) {
            lastCrystalSoundIndex++;
            playSound(ModSounds.BOULDER_CRACK.get(), 0.7f, 1.0f);
        }
    }

    private void finishForgeAnimation() {
        if (minecraft != null && minecraft.gameMode != null) {
            requestServerForge();
            playSound(ModSounds.COIN.get());
        }
        resetAnimation();
    }

    private void startUnforgeAnimation() {
        pendingUnforge = true;
        pendingForge = false;
        pendingPrismaticForge = false;
        pendingCrystalCount = ForgeRuleService.getForgeCost(
            menu.slots.get(MiniForgeMenu.LEFT_SLOT).getItem(),
            menu.slots.get(MiniForgeMenu.RIGHT_SLOT).getItem()) / 2;
        craftStartMillis = Util.getMillis();
        lastClankElapsed = 0;
        lastCrystalSoundIndex = -1;
        tempSprites.clear();
        queueUnforgeShardSprites(pendingCrystalCount);
        playSound(ModSounds.DEBUFF_HIT.get());
    }

    private void finishUnforgeAnimation() {
        executeUnforge();
        resetAnimation();
    }

    private void requestServerForge() {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, MiniForgeMenu.ACTION_FORGE);
        }
    }

    private void logClientForgeFailure() {
        ItemStack left = menu.slots.get(MiniForgeMenu.LEFT_SLOT).getItem();
        ItemStack right = menu.slots.get(MiniForgeMenu.RIGHT_SLOT).getItem();
        StardewCraft.LOGGER.warn("[MiniForgeClient] Forge button blocked locally: state={}, cost={}, shards={}, carried={}, left={}, right={}",
                currentCraftState(), currentForgeCost(), currentCinderShardCount(), stackSummary(menu.getCarried()), stackSummary(left), stackSummary(right));
    }

    private void executeUnforge() {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, MiniForgeMenu.ACTION_UNFORGE);
            playSound(ModSounds.COIN.get());
        }
    }

    private void resetAnimation() {
        pendingForge = false;
        pendingUnforge = false;
        pendingPrismaticForge = false;
        craftStartMillis = 0L;
        revealStarted = false;
        prismaticSparks.clear();
        lastClankElapsed = 0;
        lastCrystalSoundIndex = -1;
        pendingCrystalCount = 0;
        tempSprites.clear();
    }

    private boolean isBusy() {
        return pendingForge || pendingUnforge;
    }

    private int elapsedCraftMillis() {
        if (craftStartMillis == 0L) {
            return 0;
        }
        return (int) Math.max(0L, Util.getMillis() - craftStartMillis);
    }

    private boolean shouldShakeLeftSlot() {
        int elapsed = elapsedCraftMillis();
        if (!isBusy()) {
            return false;
        }
        return elapsed < CRAFT_ANIMATION_MS && (pendingUnforge || elapsed >= FIRST_CLANK_MS
                && (elapsed - FIRST_CLANK_MS) % CLANK_INTERVAL_MS < 150);
    }

    private void drawForgeAnimation(GuiGraphics guiGraphics) {
        if (!isBusy()) {
            return;
        }
        int elapsed = elapsedCraftMillis();
        drawTempSprites(guiGraphics, elapsed);
        if (pendingPrismaticForge) {
            drawPrismaticSparkles(guiGraphics, elapsed);
        }
    }

    private void queueCinderShardSprites(int crystals) {
        for (int i = 0; i < crystals; i++) {
            tempSprites.add(new ForgeSprite(FORGE_MENU, 159, 112, 143, 17, 14, 15,
                    276.0f, 300.0f, -4.0f, -4.0f, 0.0f, 0.0f, 4.0f,
                    FORGE_CRYSTAL_SPREAD_MS / crystals * i, CRYSTAL_FLIGHT_MS, 0, 1.0f, -0.1f));
        }
    }

    private void queueUnforgeShardSprites(int crystals) {
        var random = java.util.concurrent.ThreadLocalRandom.current();
        for (int i = 0; i < crystals; i++) {
            float motionX = random.nextInt(-4, 5);
            float motionY = random.nextInt(-4, 5);
            if (motionX == 0.0f && motionY == 0.0f) {
                motionX = -4.0f;
                motionY = -4.0f;
            }
            tempSprites.add(new ForgeSprite(FORGE_MENU, 159, 112, 143, 17, 14, 15,
                    MiniForgeMenu.LEFT_SLOT_X, MiniForgeMenu.LEFT_SLOT_Y,
                    motionX, motionY, 0.0f, 0.0f, 4.0f,
                    UNFORGE_CRYSTAL_SPREAD_MS / crystals * i, 500, 0, 0.01f, 0.1f));
        }
    }

    private void queueClankSparkSprites(int elapsed) {
        int baseX = MiniForgeMenu.LEFT_SLOT_X + 16 + Math.floorMod(elapsed / 37, 22);
        int baseY = MiniForgeMenu.LEFT_SLOT_Y + 16 + Math.floorMod(elapsed / 53, 22);
        tempSprites.add(new ForgeSprite(CURSORS2, 256, 320, 114, 46, 2, 2, baseX, baseY, -1.0f, -10.0f, 0.0f, 0.6f, 4.0f, elapsed, 360, 30, 1.0f, -0.015f));
        tempSprites.add(new ForgeSprite(CURSORS2, 256, 320, 114, 46, 2, 2, baseX, baseY, 0.0f, -8.0f, 0.0f, 0.48f, 4.0f, elapsed, 360, 30, 1.0f, -0.015f));
        tempSprites.add(new ForgeSprite(CURSORS2, 256, 320, 114, 46, 2, 2, baseX, baseY, 1.0f, -10.0f, 0.0f, 0.6f, 4.0f, elapsed, 360, 30, 1.0f, -0.015f));
        tempSprites.add(new ForgeSprite(CURSORS2, 256, 320, 114, 46, 2, 2, baseX, baseY, -2.0f, -8.0f, 0.0f, 0.6f, 2.0f, elapsed, 360, 30, 1.0f, -0.015f));
        tempSprites.add(new ForgeSprite(CURSORS2, 256, 320, 114, 46, 2, 2, baseX, baseY, 2.0f, -8.0f, 0.0f, 0.6f, 2.0f, elapsed, 360, 30, 1.0f, -0.015f));
    }

    private record PrismaticSpark(int x, int y, int start, int frameMillis, int starRow) {}

    private void queuePrismaticSparks() {
        var random = ThreadLocalRandom.current();
        prismaticSparks.clear();
        // ForgeMenu emits one stream on click and another at each hammer beat.
        for (int wave = 0; wave < CRAFT_ANIMATION_MS;
                wave = wave == 0 ? FIRST_CLANK_MS : wave + CLANK_INTERVAL_MS) {
            int spacing = (wave == 0 ? FIRST_CLANK_MS : CLANK_INTERVAL_MS) / 30;
            for (int i = 0; i < 30; i++) {
                prismaticSparks.add(new PrismaticSpark(MiniForgeMenu.RIGHT_SLOT_X + 16 + random.nextInt(32),
                        MiniForgeMenu.RIGHT_SLOT_Y + 16 + random.nextInt(32), wave + spacing * i,
                        random.nextInt(20, 40), -1));
            }
        }
        // Utility.sparkleWithinArea offsets the whole left slot by (-32,-32).
        // Each original 64px frame has its glint near the centre.
        for (int i = 0; i < 6; i++) {
            prismaticSparks.add(new PrismaticSpark(MiniForgeMenu.LEFT_SLOT_X - 32 + random.nextInt(64),
                    MiniForgeMenu.LEFT_SLOT_Y - 32 + random.nextInt(64), CRAFT_ANIMATION_MS + i * 80,
                    100, random.nextInt(10, 12)));
        }
    }

    private void drawTempSprites(GuiGraphics guiGraphics, int elapsed) {
        for (ForgeSprite sprite : tempSprites) {
            sprite.draw(guiGraphics, elapsed);
        }
    }

    private void drawPrismaticSparkles(GuiGraphics guiGraphics, int elapsed) {
        for (PrismaticSpark spark : prismaticSparks) {
            int age = elapsed - spark.start();
            if (age < 0) continue;
            int frame = age / spark.frameMillis();
            if (spark.starRow() >= 0) {
                if (frame < 8) drawTextureRegion(guiGraphics, ANIMATIONS, 640, 3328, 64 * frame,
                        64 * spark.starRow(), 64, 64, leftPos + ui(spark.x()), topPos + ui(spark.y()), s1(), 1);
            } else if (frame < 12) {
                int x = spark.x() - Math.round(4 * age * 60f / 1000f);
                int y = spark.y() - Math.round(16 * Mth.sin(Mth.TWO_PI * age / 1200f));
                drawTextureRegion(guiGraphics, CURSORS2, 256, 320, 114 + 2 * frame, 48, 2, 2,
                        leftPos + ui(x), topPos + ui(y), s4(), 1);
            }
        }
    }

    private void drawResult(GuiGraphics guiGraphics, ItemStack stack) {
        int x = leftPos + ui(MiniForgeMenu.RESULT_SLOT_X);
        int y = topPos + ui(MiniForgeMenu.RESULT_SLOT_Y);
        String text = Component.translatable("stardewcraft.forge.make_result").getString();
        int centerX = x + ui(32);
        // ForgeMenu.cs:1161: Game1.smallFont, textColor * 0.75 with a Black * 0.2 shadow, native size.
        var smallFont = StardewFonts.small();
        int textX = centerX - smallFont.width(text) / 2;
        int textY = y - StardewFonts.lineHeight(smallFont);
        guiGraphics.drawString(smallFont, text, textX - 1, textY + 1, 0x33000000, false);
        guiGraphics.drawString(smallFont, text, textX, textY + 1, 0x33000000, false);
        guiGraphics.drawString(smallFont, text, textX, textY, (0xBF << 24) | (TEXT_COLOR & 0xFFFFFF), false);
        CommonGuiTextures.drawItemWithDecorationsCenteredInBox(guiGraphics, font, stack, x, y, ui(SDV_SLOT), ui(SDV_SLOT), s4());
    }

    private void drawInventory(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        for (int row = 0; row < INV_ROWS; row++) {
            for (int col = 0; col < INV_COLS; col++) {
                int slotIndex = inventorySlotIndex(row, col);
                Slot slot = menu.slots.get(slotIndex);
                int x = leftPos + ui(INV_X + col * (SDV_SLOT + SDV_SLOT_GAP));
                int y = topPos + ui(INV_Y + row * (SDV_SLOT + SDV_SLOT_GAP));
                int size = ui(SDV_SLOT);
                CommonGuiTextures.drawItemSlot18(guiGraphics, x, y, size / 18.0f);
                if (BackpackSlotArt.draw(guiGraphics, slot.getContainerSlot(), x, y, size)) continue;
                if (isInside(mouseX, mouseY, x, y, size, size)) {
                    guiGraphics.fill(x, y, x + size, y + size, 0x40FFFFFF);
                }
                if (slot.hasItem()) {
                    CommonGuiTextures.drawItemWithDecorationsCenteredInBox(guiGraphics, font, slot.getItem(), x, y, size, size, s4());
                }
            }
        }
    }

    private void renderDescription(GuiGraphics guiGraphics, ForgeRuleService.Preview preview) {
        Component description = isBusy()
            ? Component.translatable(pendingPrismaticForge ? "stardewcraft.forge.enchanting" : "stardewcraft.forge.forging")
            : Component.translatable(showUnforgeNoRoom ? "stardewcraft.forge.unforge_no_room" : preview.state().translationKey());
        int bottom = DESC_Y + DESC_HEIGHT;
        int costTop = MiniForgeMenu.RESULT_SLOT_Y + SDV_SLOT + 12;
        boolean showCost = shouldShowForgeCost(preview);
        int descriptionBottom = showCost ? costTop - 8 : bottom;
        if (!isBusy() && preview.state() == ForgeRuleService.CraftState.VALID) {
            // Leave the result caption and its item slot together in the centre.
            descriptionBottom = MiniForgeMenu.RESULT_SLOT_Y - 44;
        }
        drawPanelText(guiGraphics, description, DESC_Y, descriptionBottom, DESC_FONT_SCALE, TEXT_COLOR);
        if (showCost) {
            Component shards = Component.translatable("stardewcraft.forge.shards_count",
                    currentCinderShardCount(), preview.cost());
            drawPanelText(guiGraphics, shards, costTop, bottom, DESC_FONT_SCALE, DIM_TEXT_COLOR);
        }
    }

    private void drawPanelText(GuiGraphics graphics, Component text, int top, int bottom, float preferredScale, int color) {
        // Native-size Stardew text (no fractional scaling): smallFont, or tinyFont when smallFont's wrapped
        // lines would not fit the panel; anything still beyond the panel is cut with an ellipsis.
        int width = ui(DESC_WIDTH);
        int height = ui(bottom) - ui(top);
        var panelFont = StardewFonts.small();
        if (panelFont.split(text, width).size() * StardewFonts.lineHeight(panelFont) > height) {
            panelFont = StardewFonts.tiny();
        }
        int x = leftPos + ui(DESC_X);
        int y = topPos + ui(top);
        int step = StardewFonts.lineHeight(panelFont);
        var lines = panelFont.split(text, Math.max(1, width));
        int maxLines = Math.max(1, height / step);
        for (int i = 0; i < Math.min(maxLines, lines.size()); i++) {
            FormattedCharSequence line = lines.get(i);
            if (i == maxLines - 1 && lines.size() > maxLines) {
                StringBuilder plain = new StringBuilder();
                line.accept((index, style, codePoint) -> {
                    plain.appendCodePoint(codePoint);
                    return true;
                });
                String clipped = panelFont.plainSubstrByWidth(plain.toString(),
                        Math.max(0, width - panelFont.width("…")));
                line = FormattedCharSequence.forward(clipped + "…", net.minecraft.network.chat.Style.EMPTY);
            }
            graphics.drawString(panelFont, line, x, y, color, false);
            y += step;
        }
    }

    private void positionSlotsForCustomLayout() {
        positionSlot(MiniForgeMenu.LEFT_SLOT, MiniForgeMenu.LEFT_SLOT_X, MiniForgeMenu.LEFT_SLOT_Y, SDV_SLOT);
        positionSlot(MiniForgeMenu.RIGHT_SLOT, MiniForgeMenu.RIGHT_SLOT_X, MiniForgeMenu.RIGHT_SLOT_Y, SDV_SLOT);
        positionSlot(MiniForgeMenu.RESULT_SLOT, MiniForgeMenu.RESULT_SLOT_X, MiniForgeMenu.RESULT_SLOT_Y, SDV_SLOT);
        for (int row = 0; row < INV_ROWS; row++) {
            for (int col = 0; col < INV_COLS; col++) {
                positionSlot(inventorySlotIndex(row, col), INV_X + col * (SDV_SLOT + SDV_SLOT_GAP),
                        INV_Y + row * (SDV_SLOT + SDV_SLOT_GAP), SDV_SLOT);
            }
        }
    }

    private void positionSlot(int slotIndex, int sdvX, int sdvY, int sdvSize) {
        Slot slot = menu.slots.get(slotIndex);
        int offset = Math.max(0, (ui(sdvSize) - 16) / 2);
        slot.x = ui(sdvX) + offset;
        slot.y = ui(sdvY) + offset;
    }

    private static boolean shouldShowForgeCost(ForgeRuleService.Preview preview) {
        ForgeRuleService.CraftState state = preview.state();
        return preview.cost() > 0
                && state != ForgeRuleService.CraftState.MISSING_INGREDIENTS
                && state != ForgeRuleService.CraftState.INVALID_RECIPE;
    }

    private ForgeRuleService.Preview currentPreview() {
        if (minecraft == null || minecraft.player == null) {
            return new ForgeRuleService.Preview(menu.getCraftState(), menu.getForgeCost(), ItemStack.EMPTY);
        }
        return ForgeRuleService.preview(
                menu.slots.get(MiniForgeMenu.LEFT_SLOT).getItem(),
                menu.slots.get(MiniForgeMenu.RIGHT_SLOT).getItem(),
                minecraft.player);
    }

    private ForgeRuleService.CraftState currentCraftState() {
        return currentPreview().state();
    }

    private int currentForgeCost() {
        return currentPreview().cost();
    }

    private int currentCinderShardCount() {
        if (minecraft == null || minecraft.player == null) {
            return menu.getCinderShardCount();
        }
        return ForgeRuleService.countCinderShards(minecraft.player.getInventory());
    }

    private void drawOkButton(GuiGraphics guiGraphics) {
        drawTexture(guiGraphics, OK_BUTTON, 64, 64, leftPos + ui(OK_X), topPos + ui(OK_Y), s1(), 1.0f);
    }

    public List<Rect2i> jeiGuiExtraAreas() {
        return List.of(
                new Rect2i(leftPos + ui(EQUIP_RING_X), topPos + ui(EQUIP_RING_Y), ui(SDV_SLOT), ui(SDV_SLOT)),
                new Rect2i(leftPos + ui(EQUIP_RING_X), topPos + ui(EQUIP_RING_Y + EQUIP_RING_GAP), ui(SDV_SLOT), ui(SDV_SLOT)),
                new Rect2i(leftPos + ui(OK_X), topPos + ui(OK_Y), ui(64), ui(64)),
                new Rect2i(trashCanX(), trashCanY(), ui(64), ui(104)));
    }

    private void renderCustomTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (trashCanContains(mouseX, mouseY)) {
            guiGraphics.renderTooltip(font, TrashCanWidget.tooltip(menu.getCarried()),
                    java.util.Optional.empty(), mouseX, mouseY);
            return;
        }
        int ringSlot = ringSlotAt(mouseX, mouseY);
        if (ringSlot >= 0) {
            ItemStack ringStack = equippedRingStack(ringSlot == EquipmentActionPayload.SLOT_LEFT_RING);
            if (!ringStack.isEmpty()) {
                guiGraphics.renderTooltip(font, ringStack, mouseX, mouseY);
            } else {
                guiGraphics.renderTooltip(font, Component.translatable(ringSlot == EquipmentActionPayload.SLOT_LEFT_RING
                        ? "stardewcraft.equipment.slot.left_ring"
                        : "stardewcraft.equipment.slot.right_ring"), mouseX, mouseY);
            }
            return;
        }
        int slotIndex = slotAt(mouseX, mouseY);
        if (slotIndex >= 0) {
            ItemStack stack = menu.slots.get(slotIndex).getItem();
            if (!stack.isEmpty()) {
                guiGraphics.renderTooltip(font, stack, mouseX, mouseY);
            }
        }
    }

    private int slotAt(double mouseX, double mouseY) {
        if (isInsideSdv(mouseX, mouseY, MiniForgeMenu.LEFT_SLOT_X, MiniForgeMenu.LEFT_SLOT_Y, 64, 64)) {
            return MiniForgeMenu.LEFT_SLOT;
        }
        if (isInsideSdv(mouseX, mouseY, MiniForgeMenu.RIGHT_SLOT_X, MiniForgeMenu.RIGHT_SLOT_Y, 64, 64)) {
            return MiniForgeMenu.RIGHT_SLOT;
        }
        if (isInsideSdv(mouseX, mouseY, MiniForgeMenu.RESULT_SLOT_X, MiniForgeMenu.RESULT_SLOT_Y, 64, 64)) {
            return MiniForgeMenu.RESULT_SLOT;
        }
        return inventorySlotAt(mouseX, mouseY);
    }

    private int inventorySlotAt(double mouseX, double mouseY) {
        for (int row = 0; row < INV_ROWS; row++) {
            for (int col = 0; col < INV_COLS; col++) {
                int x = leftPos + ui(INV_X + col * (SDV_SLOT + SDV_SLOT_GAP));
                int y = topPos + ui(INV_Y + row * (SDV_SLOT + SDV_SLOT_GAP));
                if (isInside(mouseX, mouseY, x, y, ui(SDV_SLOT), ui(SDV_SLOT))) {
                    return inventorySlotIndex(row, col);
                }
            }
        }
        return -1;
    }

    private int ringSlotAt(double mouseX, double mouseY) {
        if (isInsideSdv(mouseX, mouseY, EQUIP_RING_X, EQUIP_RING_Y, 64, 64)) {
            return EquipmentActionPayload.SLOT_LEFT_RING;
        }
        if (isInsideSdv(mouseX, mouseY, EQUIP_RING_X, EQUIP_RING_Y + EQUIP_RING_GAP, 64, 64)) {
            return EquipmentActionPayload.SLOT_RIGHT_RING;
        }
        return -1;
    }

    private ItemStack equippedRingStack(boolean left) {
        return left ? ClientPlayerDataCache.getEquippedLeftRingStack() : ClientPlayerDataCache.getEquippedRightRingStack();
    }

    private static int inventorySlotIndex(int row, int col) {
        return MiniForgeMenu.PLAYER_INV_START + row * INV_COLS + col;
    }

    private boolean isInsideSdv(double mouseX, double mouseY, int sdvX, int sdvY, int sdvWidth, int sdvHeight) {
        return isInside(mouseX, mouseY, leftPos + ui(sdvX), topPos + ui(sdvY), ui(sdvWidth), ui(sdvHeight));
    }

    private static boolean isInside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private void drawTexture(GuiGraphics guiGraphics, ResourceLocation texture, int textureWidth, int textureHeight,
            int x, int y, float scale, float alpha) {
        drawTextureRegion(guiGraphics, texture, textureWidth, textureHeight, 0, 0, textureWidth, textureHeight, x, y, scale, alpha);
    }

    private void drawTextureRegion(GuiGraphics guiGraphics, ResourceLocation texture, int textureWidth, int textureHeight,
            int sourceX, int sourceY, int sourceWidth, int sourceHeight, int x, int y, float scale, float alpha) {
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, alpha);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x, y, 0);
        guiGraphics.pose().scale(scale, scale, 1.0f);
        guiGraphics.blit(texture, 0, 0, sourceX, sourceY, sourceWidth, sourceHeight, textureWidth, textureHeight);
        guiGraphics.pose().popPose();
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private void playSound(SoundEvent sound) {
        playSound(sound, 1.0f, 1.0f);
    }

    private void playSound(SoundEvent sound, float volume, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    private int ui(int value) {
        return Math.round(value / SDV_PIXEL_SCALE);
    }

    private float s4() {
        return 1.0f;
    }

    private float s1() {
        return 1.0f / SDV_PIXEL_SCALE;
    }

    private final class ForgeSprite {
        private final ResourceLocation texture;
        private final int textureWidth;
        private final int textureHeight;
        private final int sourceX;
        private final int sourceY;
        private final int sourceWidth;
        private final int sourceHeight;
        private final float startX;
        private final float startY;
        private final float motionX;
        private final float motionY;
        private final float accelerationX;
        private final float accelerationY;
        private final float sdvScale;
        private final int delay;
        private final int duration;
        private final int frameMillis;
        private final float startAlpha;
        private final float alphaFadePerFrame;

        private ForgeSprite(ResourceLocation texture, int textureWidth, int textureHeight, int sourceX, int sourceY,
                int sourceWidth, int sourceHeight, float startX, float startY, float motionX, float motionY,
                float accelerationX, float accelerationY, float sdvScale, int delay, int duration, int frameMillis,
                float startAlpha, float alphaFadePerFrame) {
            this.texture = texture;
            this.textureWidth = textureWidth;
            this.textureHeight = textureHeight;
            this.sourceX = sourceX;
            this.sourceY = sourceY;
            this.sourceWidth = sourceWidth;
            this.sourceHeight = sourceHeight;
            this.startX = startX;
            this.startY = startY;
            this.motionX = motionX;
            this.motionY = motionY;
            this.accelerationX = accelerationX;
            this.accelerationY = accelerationY;
            this.sdvScale = sdvScale;
            this.delay = delay;
            this.duration = duration;
            this.frameMillis = frameMillis;
            this.startAlpha = startAlpha;
            this.alphaFadePerFrame = alphaFadePerFrame;
        }

        private void draw(GuiGraphics guiGraphics, int elapsed) {
            int age = elapsed - delay;
            if (age < 0 || age >= duration) {
                return;
            }
            float frames = age / (1000.0f / 60.0f);
            float sdvX = startX + motionX * frames + 0.5f * accelerationX * frames * frames;
            float sdvY = startY + motionY * frames + 0.5f * accelerationY * frames * frames;
            float alpha = Mth.clamp(startAlpha + alphaFadePerFrame * frames, 0.0f, 1.0f);
            if (alpha <= 0.0f) {
                return;
            }
            drawTextureRegion(guiGraphics, texture, textureWidth, textureHeight,
                    sourceX + (frameMillis > 0 ? age / frameMillis * sourceWidth : 0), sourceY, sourceWidth, sourceHeight,
                    leftPos + ui(Math.round(sdvX)), topPos + ui(Math.round(sdvY)), sdvScale / SDV_PIXEL_SCALE, alpha);
        }
    }

    private static String stackSummary(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "empty";
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()) + "x" + stack.getCount();
    }

    private static ResourceLocation forge(String name) {
        return new ResourceLocation(StardewCraft.MODID, "textures/gui/forge/" + name + ".png");
    }
}
