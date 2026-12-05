package com.stardew.craft.client.pet;

import com.stardew.craft.client.gui.FarmRenameScreen;
import com.stardew.craft.client.gui.SdvFarmArt;
import com.stardew.craft.client.gui.SdvFarmMenuScreen;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.pet.PetActionPayload;
import com.stardew.craft.pet.PetVariant;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Original adoption, purchase and farewell dialogs. Farm management has its own navigation. */
@OnlyIn(Dist.CLIENT)
@com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber(modid = com.stardew.craft.StardewCraft.MODID, value = Dist.CLIENT)
public final class PetScreen extends SdvFarmMenuScreen {
    private static final int SHOP_W = 264, SHOP_ROW = 28, SHOP_ROWS = 4;
    private static CompoundTag deferredInitial;
    private final CompoundTag offer;
    private final List<CompoundTag> pets, bowls;
    private final UUID selected;
    private int page, scroll;
    private boolean pending;

    public PetScreen(CompoundTag offer) {
        super(title(offer), null);
        this.offer = offer;
        pets = offer.getList("Pets", 10).stream().map(t -> (CompoundTag) t).toList();
        bowls = offer.getList("Bowls", 10).stream().map(t -> (CompoundTag) t).toList();
        selected = offer.hasUUID("Selected") ? offer.getUUID("Selected") : pets.isEmpty() ? null : pets.get(0).getUUID("Id");
    }

    private static Component title(CompoundTag offer) {
        String kind = offer.getString("Kind");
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
        var care = mc.screen instanceof PetCareScreen screen ? screen : null;
        if (offer.hasUUID("Reply")) {
            UUID reply = offer.getUUID("Reply");
            boolean expected = care != null ? care.accepts(reply)
                    : mc.screen instanceof PetScreen previous && previous.pending && previous.offer.getUUID("Nonce").equals(reply);
            if (!expected) return;
        }
        if (offer.getString("Kind").equals("manage") || offer.getString("Kind").equals("bowl")) {
            mc.setScreen(new PetCareScreen(offer, offer.hasUUID("Reply") ? care : null));
            return;
        }
        if (offer.getString("Kind").equals("expired") || offer.getString("Kind").equals("bowl_done") || offer.getString("Kind").equals("adopt_done")) {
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
        if (offer.hasUUID("Reply") && mc.screen instanceof PetScreen previous && previous.kind().equals(next.kind())) {
            next.page = previous.page;
            next.scroll = previous.scroll;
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

    static CompoundTag petRow(CompoundTag pet) {
        return spriteRow(icon(PetVariant.fromSaved(pet.getString("Variant"))));
    }

    static ItemStack bowlItem(String style) {
        return new ItemStack(switch (style) {
            case "stone" -> com.stardew.craft.item.ModItems.PET_BOWL_STONE.get();
            case "hay" -> com.stardew.craft.item.ModItems.PET_BOWL_HAY.get();
            default -> com.stardew.craft.item.ModItems.PET_BOWL_WOOD.get();
        });
    }

    @Override
    protected int preferredWidth() {
        return shop() ? SHOP_W + 16 : 224;
    }

    @Override
    protected int preferredHeight() {
        if (kind().equals("remove")) {
            var pet = pet();
            Component q = tr("remove_question", pet == null ? "" : pet.getString("Name"));
            return Math.max(64, wrappedHeight(q, 224 - 84)) + 12 + 16 + 20;
        }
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
        if (kind().equals("remove")) {
            var ok = iconButton(tr("send_away"), x + w - 50, y + h - 28, SdvFarmArt.OK, () -> send("remove", "", BlockPos.ZERO));
            ok.active = pet() != null && !pending;
            setInitialFocus(iconButton(Component.translatable("gui.cancel"), x + w - 30, y + h - 28, SdvFarmArt.CANCEL, this::onClose));
            return;
        }
        shopLayout();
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

    @Override
    public boolean mouseScrolled(double mx, double my, double dy) {
        double dx = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        int total = shop() ? shopEntries().size() : 0;
        int visible = SHOP_ROWS;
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
    }
}
