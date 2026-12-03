package com.stardew.craft.client.pet;

import com.stardew.craft.client.gui.FarmRenameScreen;
import com.stardew.craft.client.gui.SdvAnimalPageList;
import com.stardew.craft.client.gui.SdvAnimalQueryPanel;
import com.stardew.craft.client.gui.SdvFarmArt;
import com.stardew.craft.client.gui.SdvFarmMenuScreen;
import com.stardew.craft.client.gui.SdvQuestionPanel;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.pet.PetActionPayload;
import com.stardew.craft.pet.PetVariant;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/**
 * Pet flow in original pieces: adoption and bowl purchase are ShopMenu rows (entry box
 * (384,396,15,15), icon, name, coin price); pet care is an AnimalPage list with an
 * AnimalQueryMenu detail page; the pet bowl and bowl assignment are question dialogues; sending
 * a pet away is a ConfirmationDialog. Nonces, pending state and all actions are unchanged.
 */
@OnlyIn(Dist.CLIENT)
@com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber(modid = com.stardew.craft.StardewCraft.MODID, value = Dist.CLIENT)
public final class PetScreen extends SdvFarmMenuScreen {
    private static final int SHOP_W = 264, SHOP_ROW = 28, SHOP_ROWS = 4, LIST_TOP = 22;
    private static CompoundTag deferredInitial;
    private final CompoundTag offer;
    private final List<CompoundTag> pets, bowls;
    private UUID selected;
    private int page, bowlPage, scroll;
    private boolean choosingBowl, pending, confirmingBowlRemoval, detail;
    private String draftName = "";

    public PetScreen(CompoundTag offer) {
        super(title(offer), null);
        this.offer = offer;
        pets = offer.getList("Pets", 10).stream().map(t -> (CompoundTag) t).toList();
        bowls = offer.getList("Bowls", 10).stream().map(t -> (CompoundTag) t).toList();
        selected = offer.hasUUID("Selected") ? offer.getUUID("Selected") : pets.isEmpty() ? null : com.stardew.craft.port.PortJava.getFirst(pets).getUUID("Id");
        detail = offer.hasUUID("Selected");
        var pet = pet();
        if (pet != null) draftName = pet.getString("Name");
    }

    private static Component title(CompoundTag offer) {
        String kind = offer.getString("Kind");
        if (kind.equals("bowl")) return Component.translatable("block.stardewcraft.pet_bowl_" + offer.getString("BowlStyle"));
        return tr(kind.equals("initial") ? "initial_title" : kind.equals("adopt") ? "adopt" : kind.equals("bowls") ? "buy_bowl" : "manage");
    }

    public static Component tr(String key, Object... args) {
        return Component.translatable("pet.stardewcraft." + key, args);
    }

    public static ResourceLocation icon(PetVariant variant) {
        return variant.available() ? variant.breed().icon() : new ResourceLocation("stardewcraft:textures/gui/pet/pet_license.png");
    }

    public static void receive(CompoundTag offer) {
        var mc = Minecraft.getInstance();
        if (offer.hasUUID("Reply") && (!(mc.screen instanceof PetScreen previous) || !previous.pending
                || !previous.offer.getUUID("Nonce").equals(offer.getUUID("Reply")))) return;
        if (offer.getString("Kind").equals("bowl_done") || offer.getString("Kind").equals("adopt_done")) {
            mc.setScreen(null);
            return;
        }
        if (offer.getString("Kind").equals("initial_done")) {
            deferredInitial = null;
            mc.setScreen(null);
            return;
        }
        if (offer.getString("Kind").equals("initial") && !offer.hasUUID("Reply") && mc.screen != null) {
            deferredInitial = offer;
            return;
        }
        if (offer.getString("Kind").equals("initial")) deferredInitial = null;
        var next = new PetScreen(offer);
        if (mc.screen instanceof PetScreen previous) {
            next.page = previous.page;
            next.scroll = previous.scroll;
            if (previous.selected != null && next.pets.stream().anyMatch(p -> p.getUUID("Id").equals(previous.selected))) {
                next.selected = previous.selected;
                next.draftName = next.pet().getString("Name");
            }
            next.detail = previous.detail && next.pet() != null;
        }
        mc.setScreen(next);
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void tick(com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (deferredInitial != null && mc.player != null && mc.level != null && mc.screen == null) {
            var offer = deferredInitial;
            deferredInitial = null;
            receive(offer);
        }
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void logout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        deferredInitial = null;
    }

    private String kind() {
        return offer.getString("Kind");
    }

    private boolean initial() {
        return kind().equals("initial");
    }

    private boolean shop() {
        return initial() || kind().equals("adopt") || kind().equals("bowls");
    }

    private CompoundTag pet() {
        return pets.stream().filter(p -> p.getUUID("Id").equals(selected)).findFirst().orElse(null);
    }

    private void send(String action, String value, BlockPos bowl) {
        if (pending) return;
        pending = true;
        PacketDistributor.sendToServer(new PetActionPayload(offer.getUUID("Nonce"), selected == null ? new UUID(0, 0) : selected,
                action, value, bowl));
        if (action.equals("remove")) onClose();
        else relayout();
    }

    private static CompoundTag spriteRow(ResourceLocation texture) {
        var row = new CompoundTag();
        row.putString("Texture", texture.toString());
        row.putInt("TextureWidth", 16);
        row.putInt("TextureHeight", 16);
        return row;
    }

    private static CompoundTag petRow(CompoundTag pet) {
        return spriteRow(icon(PetVariant.fromSaved(pet.getString("Variant"))));
    }

    private ItemStack bowlItem(String style) {
        return new ItemStack(switch (style) {
            case "stone" -> com.stardew.craft.item.ModItems.PET_BOWL_STONE.get();
            case "hay" -> com.stardew.craft.item.ModItems.PET_BOWL_HAY.get();
            default -> com.stardew.craft.item.ModItems.PET_BOWL_WOOD.get();
        });
    }

    // ── Question dialogues (pet bowl, bowl assignment) ─────────────────────

    private record Answer(Component label, boolean enabled, Runnable action) {}

    private boolean question() {
        return kind().equals("bowl") || choosingBowl && pet() != null;
    }

    private List<Component> questionLines() {
        var lines = new ArrayList<Component>();
        if (choosingBowl) {
            lines.add(tr("choose_bowl"));
            return lines;
        }
        if (confirmingBowlRemoval) {
            lines.add(tr("bowl_demolish_confirm"));
            return lines;
        }
        var pos = BlockPos.of(offer.getLong("BowlPosition"));
        var bowl = bowls.stream().filter(row -> row.getLong("Position") == pos.asLong()).findFirst().orElse(new CompoundTag());
        lines.add(tr(bowl.getBoolean("Full") ? "bowl_watered" : "bowl_empty"));
        var occupant = bowl.hasUUID("Pet") ? pets.stream().filter(row -> row.getUUID("Id").equals(bowl.getUUID("Pet"))).findFirst().orElse(null) : null;
        lines.add(occupant != null ? Component.literal(occupant.getString("Name")) : tr("bowl_unassigned"));
        lines.add(tr("bowl_position", pos.getX(), pos.getY(), pos.getZ()));
        return lines;
    }

    private List<Integer> questionColors() {
        return choosingBowl || confirmingBowlRemoval ? null : java.util.Arrays.asList(null, null, SdvFarmArt.MUTED);
    }

    private List<Answer> answers() {
        var list = new ArrayList<Answer>();
        if (choosingBowl) {
            var available = bowls.stream().filter(b -> !b.hasUUID("Pet") || b.getUUID("Pet").equals(selected)).toList();
            int pages = Math.max(1, (available.size() + 3) / 4);
            bowlPage = Math.min(bowlPage, pages - 1);
            for (int i = bowlPage * 4; i < Math.min((bowlPage + 1) * 4, available.size()); i++) {
                var pos = BlockPos.of(available.get(i).getLong("Position"));
                list.add(new Answer(tr("bowl_position", pos.getX(), pos.getY(), pos.getZ()), !pending, () -> send("bind", "", pos)));
            }
            if (pages > 1) list.add(new Answer(ui("next"), !pending, () -> {
                bowlPage = (bowlPage + 1) % pages;
                relayout();
            }));
            list.add(new Answer(Component.translatable("gui.back"), true, () -> {
                choosingBowl = false;
                relayout();
            }));
            return list;
        }
        if (confirmingBowlRemoval) {
            list.add(new Answer(Component.translatable("building.stardewcraft.demolish"), !pending, () -> send("bowl_demolish", "", BlockPos.ZERO)));
            list.add(new Answer(Component.translatable("gui.back"), !pending, () -> {
                confirmingBowlRemoval = false;
                relayout();
            }));
            return list;
        }
        boolean initialChoice = offer.getBoolean("CanChooseInitial");
        list.add(new Answer(tr(initialChoice ? "initial_title" : "manage"), !pending && (initialChoice || !pets.isEmpty()),
                () -> send(initialChoice ? "bowl_initial" : "bowl_manage", "", BlockPos.ZERO)));
        list.add(new Answer(Component.translatable("building.stardewcraft.move_building"), !pending, () -> send("bowl_move", "", BlockPos.ZERO)));
        list.add(new Answer(Component.translatable("building.stardewcraft.demolish"), !pending, () -> {
            confirmingBowlRemoval = true;
            relayout();
        }));
        list.add(new Answer(Component.translatable("gui.done"), true, this::onClose));
        return list;
    }

    private boolean questionIcon() {
        return kind().equals("bowl") && !choosingBowl && !confirmingBowlRemoval;
    }

    // ── Sizes ───────────────────────────────────────────────────────────────

    private SdvAnimalQueryPanel.Content petContent(CompoundTag pet) {
        if (!pet.getBoolean("Available"))
            return new SdvAnimalQueryPanel.Content(petRow(pet), pet.getInt("Friendship"), Component.empty(), Component.empty(), tr("unavailable"));
        Component bowl = pet.contains("Bowl") ? tr("bowl_position", BlockPos.of(pet.getLong("Bowl")).getX(),
                BlockPos.of(pet.getLong("Bowl")).getY(), BlockPos.of(pet.getLong("Bowl")).getZ()) : tr("no_bowl");
        Component position = pet.contains("Position") ? tr("position", BlockPos.of(pet.getLong("Position")).getX(),
                BlockPos.of(pet.getLong("Position")).getY(), BlockPos.of(pet.getLong("Position")).getZ()) : null;
        return new SdvAnimalQueryPanel.Content(petRow(pet), pet.getInt("Friendship"), tr("friendship", pet.getInt("Friendship")),
                tr(pet.getBoolean("Petted") ? "petted" : "not_petted"), bowl, position);
    }

    private boolean petDetail() {
        return kind().equals("manage") && detail && pet() != null && !choosingBowl;
    }

    private List<Component> answerLabels() {
        return answers().stream().map(Answer::label).toList();
    }

    @Override
    protected boolean bottomAligned() {
        return question();
    }

    @Override
    protected int preferredWidth() {
        if (question()) return SdvQuestionPanel.WIDTH;
        if (kind().equals("remove")) return 224;
        if (petDetail()) return SdvAnimalQueryPanel.WIDTH;
        return kind().equals("manage") ? SdvAnimalPageList.WIDTH + 20 : SHOP_W + 16;
    }

    @Override
    protected int preferredHeight() {
        if (question()) return SdvQuestionPanel.height(questionLines(), answerLabels(), questionIcon());
        if (kind().equals("remove")) {
            var pet = pet();
            Component q = tr("remove_question", pet == null ? "" : pet.getString("Name"));
            return Math.max(64, wrappedHeight(q, 224 - 84)) + 12 + 16 + 20;
        }
        if (petDetail()) return SdvAnimalQueryPanel.height(petContent(pet())) + 22;
        if (kind().equals("manage")) return LIST_TOP + SdvAnimalPageList.HEIGHT;
        return 20 + SHOP_ROWS * SHOP_ROW + 14 + 14 + wrappedHeight(shopHint(), SHOP_W - 24) + 14 + 24;
    }

    @Override
    protected int marginX() {
        return 36;
    }

    @Override
    protected int marginY() {
        return 20;
    }

    // ── Layout ──────────────────────────────────────────────────────────────

    @Override
    protected void layout() {
        if (question()) {
            questionLayout();
            return;
        }
        if (kind().equals("remove")) {
            var ok = iconButton(tr("send_away"), x + w - 50, y + h - 28, SdvFarmArt.OK, () -> send("remove", "", BlockPos.ZERO));
            ok.active = pet() != null && !pending;
            setInitialFocus(iconButton(Component.translatable("gui.cancel"), x + w - 30, y + h - 28, SdvFarmArt.CANCEL, this::onClose));
            return;
        }
        if (shop()) {
            shopLayout();
            return;
        }
        if (petDetail()) detailLayout(pet());
        else listLayout();
    }

    private void questionLayout() {
        var answers = answers();
        var labels = answers.stream().map(Answer::label).toList();
        for (int i = 0; i < answers.size(); i++) {
            var answer = answers.get(i);
            int ay = SdvQuestionPanel.answerY(questionLines(), labels, questionIcon(), y, i);
            int aw = w - SdvQuestionPanel.ANSWER_INDENT * 2;
            tile(answer.label(), x + SdvQuestionPanel.ANSWER_INDENT, ay, aw, SdvQuestionPanel.answerHeight(answer.label()), answer.action(),
                    (g, b) -> SdvQuestionPanel.paintAnswer(g, b.getMessage(), b.getX(), b.getY(), b.getWidth(), b.getHeight(),
                            b.isHoveredOrFocused(), b.active)).active = answer.enabled();
        }
    }

    private Component shopHint() {
        if (initial()) return tr("initial_hint");
        if (kind().equals("bowls")) return tr("bowl_cost");
        return tr(!offer.getBoolean("Unlocked") ? "locked"
                : bowls.stream().noneMatch(b -> !b.hasUUID("Pet")) ? "adoption_no_bowl_hint" : "adoption_hint");
    }

    private record ShopEntry(Component name, CompoundTag sprite, ItemStack item, int price, boolean allowed, Component reason, Runnable buy) {}

    private List<ShopEntry> shopEntries() {
        var list = new ArrayList<ShopEntry>();
        if (kind().equals("bowls")) {
            for (String style : List.of("wood", "stone", "hay")) {
                var item = bowlItem(style);
                boolean money = offer.getInt("Money") >= 5000, wood = offer.getInt("Hardwood") >= 25;
                list.add(new ShopEntry(item.getHoverName(), null, item, 5000, !pending && money && wood,
                        tr(!money ? "money_required" : "hardwood_required"), () -> send("buy_bowl", style, BlockPos.ZERO)));
            }
            return list;
        }
        var window = com.stardew.craft.pet.PetChoicePage.of(initial(), page);
        page = window.page();
        for (var variant : window.entries()) {
            boolean allowed = !pending && (initial() || offer.getBoolean("Unlocked") && offer.getInt("Money") >= variant.price());
            list.add(new ShopEntry(variant.label(), spriteRow(icon(variant)), ItemStack.EMPTY, initial() ? -1 : variant.price(), allowed,
                    tr(!offer.getBoolean("Unlocked") ? "locked" : "money_required"),
                    () -> minecraft.setScreen(new FarmRenameScreen(this, tr("name"), "", 24, tr("name_required"),
                            name -> send(initial() ? "initial" : "adopt", PetActionPayload.selection(variant.id(), name), BlockPos.ZERO)))));
        }
        return list;
    }

    private int shopBoxX() {
        return x;
    }

    private int shopBoxY() {
        return y + 20;
    }

    private void shopLayout() {
        var entries = shopEntries();
        scroll = com.stardew.craft.port.PortJava.clamp(scroll, 0, Math.max(0, entries.size() - SHOP_ROWS));
        int bx = shopBoxX(), by = shopBoxY();
        for (int i = scroll; i < Math.min(entries.size(), scroll + SHOP_ROWS); i++) {
            var entry = entries.get(i);
            int ry = by + 8 + (i - scroll) * SHOP_ROW;
            var tile = tile(entry.name(), bx + 8, ry, SHOP_W - 16, SHOP_ROW - 2, entry.buy(), (g, b) -> paintShopRow(g, entry, b.getX(), b.getY(),
                    b.getWidth(), b.getHeight(), b.isHoveredOrFocused() && b.active));
            tile.active = entry.allowed();
            if (!entry.allowed() && !initial()) disabledReason(tile, entry.reason());
        }
        int ax = bx + SHOP_W + 4;
        scrollArrow(false, ax, by + 2, scroll > 0, () -> {
            scroll--;
            relayout();
        }).visible = entries.size() > SHOP_ROWS;
        scrollArrow(true, ax, by + SHOP_ROWS * SHOP_ROW + 2, scroll + SHOP_ROWS < entries.size(), () -> {
            scroll++;
            relayout();
        }).visible = entries.size() > SHOP_ROWS;
        if (!kind().equals("bowls")) {
            int pages = com.stardew.craft.pet.PetChoicePage.of(initial(), page).pages();
            if (pages > 1) {
                arrow(false, bx, y + h - 13, page > 0 && !pending, () -> {
                    page--;
                    scroll = 0;
                    relayout();
                });
                arrow(true, bx + 40, y + h - 13, page + 1 < pages && !pending, () -> {
                    page++;
                    scroll = 0;
                    relayout();
                });
            }
        }
        if (initial()) {
            Component later = tr("initial_later");
            int lw = Math.min(160, buttonWidth(later));
            textButton(later, x + w - lw - 16, y + h - 16, lw, 16, this::onClose).active = !pending;
        } else iconButton(Component.translatable("gui.done"), x + w - 12, y, SdvFarmArt.CLOSE, this::onClose);
    }

    private void paintShopRow(GuiGraphics g, ShopEntry entry, int rx, int ry, int rw, int rh, boolean hovered) {
        float tint = hovered ? 1F : entry.allowed() ? 1F : 0.7F;
        com.stardew.craft.client.gui.overnight.StardewGuiUtil.drawTextureBoxTint(g, com.stardew.craft.client.gui.overnight.StardewGuiUtil.CURSORS,
                704, 2256, 384, 396, 15, 15, rx, ry, rw, rh, 1, false,
                hovered ? 0.96F : tint, hovered ? 0.87F : tint, hovered ? 0.70F : tint, 1, 0);
        if (entry.sprite() != null) SdvFarmArt.portrait(g, entry.sprite(), rx + 5, ry + 1, 24, rh - 2, 1);
        else g.renderItem(entry.item(), rx + 9, ry + (rh - 16) / 2);
        int priceW = entry.price() >= 0 ? font.width(String.format(java.util.Locale.ROOT, "%,d", entry.price())) + 14 : 0;
        int ty = ry + (rh - lineHeight()) / 2 + 1;
        SdvFarmArt.text(g, SdvFarmArt.ellipsize(entry.name(), rw - 40 - priceW - 8), rx + 32, ty, entry.allowed() || initial() ? TEXT : MUTED);
        if (entry.price() >= 0) {
            Component price = Component.literal(String.format(java.util.Locale.ROOT, "%,d", entry.price()));
            int px = rx + rw - 8 - priceW;
            SdvFarmArt.text(g, price, px, ty, offer.getInt("Money") >= entry.price() ? TEXT : RED);
            CommonGuiTextures.drawShopCoin(g, px + font.width(price) + 3, ty - 1, 1);
        }
    }

    private void listLayout() {
        scroll = com.stardew.craft.port.PortJava.clamp(scroll, 0, Math.max(0, pets.size() - SdvAnimalPageList.VISIBLE));
        int by = y + LIST_TOP;
        for (int i = scroll; i < Math.min(pets.size(), scroll + SdvAnimalPageList.VISIBLE); i++) {
            var entry = pets.get(i);
            int ry = SdvAnimalPageList.rowY(by, i - scroll);
            tile(Component.literal(entry.getString("Name")), x + 8, ry - 2, SdvAnimalPageList.WIDTH - 16, SdvAnimalPageList.ROW_H, () -> {
                selected = entry.getUUID("Id");
                draftName = entry.getString("Name");
                detail = true;
                choosingBowl = false;
                relayout();
            }, (g, b) -> SdvAnimalPageList.paintRow(g, this, petListRow(entry), x, ry, b.isHoveredOrFocused())).active = !pending;
        }
        int ax = SdvAnimalPageList.arrowsX(x);
        scrollArrow(false, ax, SdvAnimalPageList.upY(by), scroll > 0, () -> {
            scroll--;
            relayout();
        });
        scrollArrow(true, ax, SdvAnimalPageList.downY(by), scroll + SdvAnimalPageList.VISIBLE < pets.size(), () -> {
            scroll++;
            relayout();
        });
        iconButton(Component.translatable("gui.done"), x + w - 12, y, SdvFarmArt.CLOSE, this::onClose);
    }

    private SdvAnimalPageList.Row petListRow(CompoundTag pet) {
        Component sub = pet.contains("Bowl") ? tr("bowl_position", BlockPos.of(pet.getLong("Bowl")).getX(),
                BlockPos.of(pet.getLong("Bowl")).getY(), BlockPos.of(pet.getLong("Bowl")).getZ()) : tr("no_bowl");
        return new SdvAnimalPageList.Row((g, box) -> SdvFarmArt.portrait(g, petRow(pet), box[0], box[1], box[2], box[3], 2),
                Component.literal(pet.getString("Name")), pet.getBoolean("Available") ? sub : tr("unavailable"),
                pet.getInt("Friendship"), pet.getBoolean("Petted"), null);
    }

    private void detailLayout(CompoundTag pet) {
        int bottom = y + h - 22, column = SdvAnimalQueryPanel.columnX(x);
        iconButton(Component.translatable("gui.back"), column, SdvAnimalQueryPanel.okY(bottom), SdvFarmArt.OK, this::back);
        if (!pet.getBoolean("Available")) return;
        EditBox input = field(tr("name"), draftName, SdvAnimalQueryPanel.nameFieldX(x), SdvAnimalQueryPanel.nameFieldY(y), 80, 24);
        input.setResponder(value -> draftName = value);
        input.setEditable(!pending);
        boolean hat = pet.getBoolean("HasHat");
        int bw = hat ? (w - 4) / 2 : w;
        textButton(tr("assign_bowl"), x, bottom + 4, bw, 16, () -> {
            choosingBowl = true;
            relayout();
        }).active = !pending;
        if (hat) textButton(tr("remove_hat"), x + bw + 4, bottom + 4, w - bw - 4, 16, () -> send("unhat", "", BlockPos.ZERO)).active = !pending;
    }

    private void back() {
        commitName();
        detail = false;
        relayout();
    }

    private void commitName() {
        var pet = pet();
        if (pet == null || pending || !pet.getBoolean("Available")) return;
        String value = draftName.strip();
        if (!value.equals(pet.getString("Name")) && FarmRenameScreen.valid(value) && value.length() <= 24) send("rename", value, BlockPos.ZERO);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == 256) {
            if (choosingBowl) {
                choosingBowl = false;
                relayout();
                return true;
            }
            if (confirmingBowlRemoval) {
                confirmingBowlRemoval = false;
                relayout();
                return true;
            }
            if (petDetail()) {
                back();
                return true;
            }
        }
        if ((key == 257 || key == 335) && getFocused() instanceof EditBox && petDetail()) {
            commitName();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dy) {
        double dx = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        int total = shop() ? shopEntries().size() : kind().equals("manage") && !petDetail() ? pets.size() : 0;
        int visible = shop() ? SHOP_ROWS : SdvAnimalPageList.VISIBLE;
        if (dy != 0 && total > visible) {
            scroll = com.stardew.craft.port.PortJava.clamp(scroll + (dy < 0 ? 1 : -1), 0, total - visible);
            relayout();
            return true;
        }
        return super.mouseScrolled(mx, my, dy);
    }

    // ── Paint ───────────────────────────────────────────────────────────────

    @Override
    protected void paint(GuiGraphics g) {
        if (question()) {
            SdvQuestionPanel.paint(g, questionLines(), questionColors(), questionIcon(), x, y, h);
            if (questionIcon()) {
                g.pose().pushPose();
                g.pose().translate(x + SdvQuestionPanel.PAD, y + SdvQuestionPanel.PAD, 0);
                g.pose().scale(2, 2, 1);
                g.renderItem(bowlItem(offer.getString("BowlStyle")), 0, 0);
                g.pose().popPose();
            }
            return;
        }
        if (kind().equals("remove")) {
            SdvFarmArt.dialogueBox(g, x, y, w, h);
            var pet = pet();
            SdvFarmArt.itemBox(g, x + 12, y + 12, 52, 52, false);
            if (pet != null) {
                SdvFarmArt.portrait(g, petRow(pet), x + 16, y + 16, 44, 44, 2);
                paragraph(g, tr("remove_question", pet.getString("Name")), x + 70, y + 14, w - 84, y + h - 30, TEXT);
            } else paragraph(g, tr("no_pets"), x + 70, y + 14, w - 84, y + h - 30, TEXT);
            return;
        }
        if (shop()) {
            SdvFarmArt.scrollTitle(g, title, x + 8, y, w - 24);
            if (!initial()) SdvFarmArt.moneyBox(g, width - 73, 8, offer.getInt("Money"));
            SdvFarmArt.textureBox(g, shopBoxX(), shopBoxY(), SHOP_W, SHOP_ROWS * SHOP_ROW + 14);
            int hy = shopBoxY() + SHOP_ROWS * SHOP_ROW + 20;
            SdvFarmArt.textureBox(g, x, hy - 6, SHOP_W, wrappedHeight(shopHint(), SHOP_W - 24) + 14);
            paragraph(g, shopHint(), x + 12, hy + 1, SHOP_W - 24, y + h, TEXT);
            return;
        }
        if (petDetail()) {
            var pet = pet();
            SdvAnimalQueryPanel.paint(g, petContent(pet), x, y, h - 22);
            if (!pet.getBoolean("Available")) SdvFarmArt.text(g, Component.literal(pet.getString("Name")), x + 24, y + 31, TEXT);
            return;
        }
        SdvFarmArt.scrollTitle(g, title, x + 8, y, SdvAnimalPageList.WIDTH - 24);
        int shown = Math.min(SdvAnimalPageList.VISIBLE, pets.size() - scroll);
        SdvAnimalPageList.paintFrame(g, x, y + LIST_TOP, shown);
        SdvAnimalPageList.paintRunner(g, x, y + LIST_TOP, scroll, pets.size());
        if (pets.isEmpty())
            paragraph(g, tr("no_pets"), x + 16, y + LIST_TOP + 20, SdvAnimalPageList.WIDTH - 32, y + h - 12, TEXT);
    }
}
