package com.stardew.craft.client.pet;

import com.stardew.craft.client.gui.FarmRenameScreen;
import com.stardew.craft.client.gui.SdvFarmArt;
import com.stardew.craft.client.gui.SdvFarmMenuScreen;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.pet.PetActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

import static com.stardew.craft.client.pet.PetScreen.tr;

/** Both entry points edit the same assignment. Only a confirmed change leaves the client. */
final class PetCareScreen extends SdvFarmMenuScreen {
    private enum Page { PETS, PET, BOWL, PICK_PET, PICK_BOWL, CONFIRM, DEMOLISH }
    private record View(Page page, UUID pet, BlockPos bowl, int offset) {}
    private static final int ROW = 34, VISIBLE = 4;
    private final CompoundTag offer;
    private final List<CompoundTag> pets, bowls;
    private final Deque<View> history = new ArrayDeque<>();
    private View view;
    private String pending = "";
    private View assignment;
    private Component feedback = Component.empty();
    private boolean error;

    PetCareScreen(CompoundTag offer, PetCareScreen previous) {
        super(tr("manage"), null);
        this.offer = offer;
        pets = offer.getList("Pets", 10).stream().map(t -> (CompoundTag)t).toList();
        bowls = offer.getList("Bowls", 10).stream().map(t -> (CompoundTag)t)
                .sorted(Comparator.comparingDouble(this::distance).thenComparingLong(b -> b.getLong("Position"))).toList();
        UUID selected = offer.hasUUID("Selected") ? offer.getUUID("Selected") : null;
        if (offer.contains("BowlPosition")) {
            view = new View(Page.BOWL, null, BlockPos.of(offer.getLong("BowlPosition")), 0);
        } else {
            view = pet(selected) == null ? new View(Page.PETS, null, null, 0)
                    : new View(Page.PET, selected, null, 0);
        }
        if (previous == null) return;
        history.clear();
        history.addAll(previous.history);
        view = previous.view;
        error = offer.contains("Error");
        if (error) feedback = tr(offer.getString("Error"));
        if (previous.assignment != null) {
            // A changed offer invalidates the confirmation. Keep the picker open on failure.
            if (view.page == Page.CONFIRM) view = history.pop();
            if (!error) {
                feedback = tr("assigned", name(pet(previous.assignment.pet)), nearby(bowl(previous.assignment.bowl)));
                view = history.pop();
            }
        } else if (view.page == Page.DEMOLISH) {
            view = history.pop();
        }
        if (view.pet != null && pet(view.pet) == null) {
            while (!history.isEmpty()) view = history.pop();
            if (view.pet != null) view = new View(Page.PETS, null, null, 0);
        }
    }

    boolean accepts(UUID reply) {
        return !pending.isEmpty() && reply.equals(offer.getUUID("Nonce"));
    }

    private CompoundTag pet(UUID id) {
        return pets.stream().filter(p -> p.getUUID("Id").equals(id)).findFirst().orElse(null);
    }

    private CompoundTag bowl(BlockPos pos) {
        return pos == null ? null : bowls.stream().filter(b -> b.getLong("Position") == pos.asLong()).findFirst().orElse(null);
    }

    private CompoundTag owner(CompoundTag b) {
        return b != null && b.hasUUID("Pet") ? pet(b.getUUID("Pet")) : null;
    }

    private CompoundTag current(CompoundTag p) {
        return p != null && p.contains("Bowl") ? bowl(BlockPos.of(p.getLong("Bowl"))) : null;
    }

    private static Component name(CompoundTag p) {
        return p == null ? tr("bowl_unassigned") : Component.literal(p.getString("Name"));
    }

    private static Component style(CompoundTag b) {
        return b == null ? tr("no_bowl") : PetScreen.bowlItem(b.getString("Style")).getHoverName();
    }

    private static BlockPos pos(CompoundTag b) {
        return BlockPos.of(b.getLong("Position"));
    }

    private double distance(CompoundTag b) {
        var player = Minecraft.getInstance().player;
        return player == null ? 0 : Math.sqrt(pos(b).distToCenterSqr(player.position()));
    }

    private static Component location(CompoundTag b) {
        if (b == null) return tr("no_bowl");
        return style(b).copy().append("  (" + pos(b).toShortString() + ")");
    }

    private Component nearby(CompoundTag b) {
        if (b == null) return tr("no_bowl");
        var player = Minecraft.getInstance().player;
        if (player == null || !player.level().dimension().equals(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY))
            return location(b);
        int dx = pos(b).getX() - player.blockPosition().getX();
        int dz = pos(b).getZ() - player.blockPosition().getZ();
        var label = tr("near_bowl", style(b), Math.round(distance(b))).copy();
        if (dx != 0 || dz != 0) {
            int sector = Math.floorMod((int)Math.round(Math.atan2(dx, -dz) * 4 / Math.PI), 8);
            label.append("  ").append(tr("bearing." + sector));
        }
        return label;
    }

    private void choose(UUID id, BlockPos pos) {
        if (current(pet(id)) == null && owner(bowl(pos)) == null) {
            assign(new View(Page.CONFIRM, id, pos, 0));
        } else open(Page.CONFIRM, id, pos);
    }

    private void assign(View choice) {
        assignment = choice;
        send(owner(bowl(choice.bowl)) == null ? "bind" : "exchange", "");
    }

    private void open(Page page, UUID pet, BlockPos bowl) {
        if (!pending.isEmpty()) return;
        history.push(view);
        view = new View(page, pet, bowl, 0);
        feedback = Component.empty();
        relayout();
    }

    @Override public void onClose() {
        if (history.isEmpty() || !pending.isEmpty()) {
            super.onClose();
            return;
        }
        view = history.pop();
        feedback = Component.empty();
        relayout();
    }

    private void send(String action, String value) {
        if (!pending.isEmpty()) return;
        pending = action;
        View target = assignment == null ? view : assignment;
        PacketDistributor.sendToServer(new PetActionPayload(offer.getUUID("Nonce"),
                target.pet == null ? new UUID(0, 0) : target.pet, action, value, target.bowl == null ? BlockPos.ZERO : target.bowl));
        relayout();
    }

    private Component heading() {
        return switch (view.page) {
            case PETS -> tr("manage");
            case PET -> name(pet(view.pet));
            case BOWL -> style(bowl(view.bowl));
            case PICK_PET -> tr("choose_pet");
            case PICK_BOWL -> tr("choose_any_bowl", name(pet(view.pet)));
            case CONFIRM -> tr("confirm_assignment");
            case DEMOLISH -> tr("reclaim");
        };
    }

    private boolean listing() {
        return view.page == Page.PETS || view.page == Page.PICK_PET || view.page == Page.PICK_BOWL;
    }

    private List<CompoundTag> choices() {
        if (view.page == Page.PICK_BOWL) {
            return bowls.stream().filter(b -> b != current(pet(view.pet)))
                    .sorted(Comparator.comparing(b -> owner(b) != null)).toList();
        }
        if (view.page == Page.PICK_PET) {
            return pets.stream().filter(p -> p != owner(bowl(view.bowl)))
                    .sorted(Comparator.comparing(p -> current(p) != null)).toList();
        }
        return pets;
    }

    private int lastOffset() {
        return Math.max(0, (choices().size() - 1) / VISIBLE * VISIBLE);
    }

    private void turn(int delta) {
        view = new View(view.page, view.pet, view.bowl, com.stardew.craft.port.PortJava.clamp(view.offset + delta * VISIBLE, 0, lastOffset()));
        relayout();
    }

    @Override public boolean mouseScrolled(double mx, double my, double dy) {
        double dx = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        if (listing() && dy != 0 && lastOffset() > 0) {
            turn(dy < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(mx, my, dy);
    }

    @Override protected int preferredWidth() { return 272; }

    @Override protected int preferredHeight() {
        int body = switch (view.page) {
            case PETS, PICK_PET, PICK_BOWL -> 42 + ROW * com.stardew.craft.port.PortJava.clamp(choices().size(), 2, VISIBLE);
            case PET -> 144;
            case BOWL -> 112;
            case CONFIRM -> owner(bowl(view.bowl)) == null ? 99 : 128;
            case DEMOLISH -> 76 + wrappedHeight(tr("bowl_demolish_confirm"), 240);
        };
        return body + 42 + (feedback.getString().isEmpty() ? 0 : 18);
    }

    private void button(Component text, int left, int top, int width, Runnable action) {
        textButton(text, x + left, y + top, width, 19, action).active = pending.isEmpty();
    }

    @Override protected void layout() {
        var p = pet(view.pet);
        var b = bowl(view.bowl);
        int bottom = h - 30;
        button(Component.translatable(history.isEmpty() ? "gui.done" : "gui.back"), 14, bottom, 88, this::onClose);
        if (!history.isEmpty()) iconButton(Component.translatable("gui.done"), x + w - 14, y, SdvFarmArt.CLOSE, super::onClose);
        switch (view.page) {
            case PETS, PICK_PET, PICK_BOWL -> layoutList();
            case PET -> {
                if (history.isEmpty()) button(tr("manage"), 150, bottom, 107, () -> open(Page.PETS, null, null));
                if (!p.getBoolean("Available")) return;
                button(tr("rename"), 154, 44, 102, () -> minecraft.setScreen(new FarmRenameScreen(this, tr("rename"),
                        p.getString("Name"), 24, tr("name_required"), value -> send("rename", value.strip()))));
                if (p.getBoolean("HasHat")) button(tr("remove_hat"), 154, 67, 102, () -> send("unhat", ""));
                button(tr(current(p) == null ? "assign_bowl" : "change_bowl"), 15, 124, 242,
                        () -> open(Page.PICK_BOWL, view.pet, null));
            }
            case BOWL -> {
                var resident = owner(b);
                if (offer.getBoolean("CanChooseInitial")) {
                    button(tr("initial_title"), 15, 68, 242, () -> send("bowl_initial", ""));
                } else if (!pets.isEmpty()) {
                    if (resident == null) {
                        button(tr("choose_pet"), 15, 68, 242, () -> open(Page.PICK_PET, null, view.bowl));
                    } else {
                        button(tr("view_pet", name(resident)), 15, 68, pets.size() > 1 ? 117 : 242, () -> open(Page.PET, resident.getUUID("Id"), null));
                        if (pets.size() > 1) button(tr("change_pet"), 137, 68, 120, () -> open(Page.PICK_PET, null, view.bowl));
                    }
                }
                button(tr("manage"), 15, 92, 242, () -> open(Page.PETS, null, null));
                button(tr("move_bowl"), 111, bottom, 70, () -> send("bowl_move", ""));
                button(tr("reclaim"), 187, bottom, 70, () -> open(Page.DEMOLISH, null, view.bowl));
            }
            case CONFIRM -> button(tr(owner(b) != null && current(p) != null ? "swap" : "assign_bowl"),
                    132, bottom, 126, () -> assign(view));
            case DEMOLISH -> button(tr("reclaim"), 152, bottom, 106,
                    () -> send("bowl_demolish", ""));
        }
    }

    private void layoutList() {
        var entries = choices();
        if (view.offset > lastOffset()) view = new View(view.page, view.pet, view.bowl, lastOffset());
        boolean selectingBowl = view.page == Page.PICK_BOWL;
        for (int i = view.offset; i < Math.min(entries.size(), view.offset + VISIBLE); i++) {
            var entry = entries.get(i);
            var resident = selectingBowl ? owner(entry) : entry;
            int top = y + 43 + (i - view.offset) * ROW;
            Component title = selectingBowl ? nearby(entry) : name(entry);
            Component subtitle = selectingBowl ? (resident == null ? tr("free") : tr("used_by", name(resident)))
                    : nearby(current(entry));
            boolean available = resident == null || resident.getBoolean("Available");
            if (!available) subtitle = tr("unavailable");
            Component sub = subtitle;
            var row = tile(title.copy().append("  ").append(sub), x + 12, top, w - 24, ROW - 1, () -> {
                if (selectingBowl) choose(view.pet, pos(entry));
                else if (view.page == Page.PICK_PET) choose(entry.getUUID("Id"), view.bowl);
                else open(Page.PET, entry.getUUID("Id"), null);
            }, (g, widget) -> {
                if (widget.isHoveredOrFocused() && widget.active) SdvFarmArt.highlight(g, x + 12, top, w - 24, ROW - 1);
                else g.fill(x + 13, top + ROW - 1, x + w - 13, top + ROW, 0x4056160C);
                if (selectingBowl) drawBowl(g, entry, x + 19, top + 8);
                else portrait(g, entry, x + 13, top + 1);
                label(g, title, x + 48, top + 4, view.page == Page.PETS ? w - 150 : selectingBowl && resident != null ? w - 100 : w - 64, TEXT);
                label(g, sub, x + 48, top + 18, selectingBowl ? w - 99 : w - 82, selectingBowl && resident == null ? GREEN : MUTED);
                if (selectingBowl && resident != null) portrait(g, resident, x + w - 48, top + 1);
                if (view.page == Page.PETS) {
                    SdvFarmArt.hearts(g, x + w - 96, top + 5, entry.getInt("Friendship"));
                    CommonGuiTextures.drawAnimalPagePetIcon(g, x + w - 32, top + 3, 1, 0.8F);
                    CommonGuiTextures.drawAnimalPagePetStatus(g, x + w - 31, top + 14, entry.getBoolean("Petted") ? 2 : 0, 1, 0.8F);
                }
                var shownBowl = selectingBowl ? entry : current(entry);
                if (widget.isHovered() && inside(x + 12, top, 34, ROW - 1)) {
                    Component tip = shownBowl == null ? sub : location(shownBowl).copy().append("\n").append(water(shownBowl));
                    if (view.page == Page.PETS) tip = tip.copy().append("\n").append(tr(entry.getBoolean("Petted") ? "petted" : "not_petted"));
                    setHover(title.copy().append("\n").append(tip));
                }
            });
            row.active = pending.isEmpty() && (available || view.page == Page.PETS);
        }
        if (lastOffset() > 0) {
            arrow(false, x + 149, y + h - 28, view.offset > 0, () -> turn(-1));
            arrow(true, x + w - 32, y + h - 28, view.offset < lastOffset(), () -> turn(1));
        }
    }

    private static void portrait(GuiGraphics g, CompoundTag pet, int x, int y) {
        SdvFarmArt.portrait(g, PetScreen.petRow(pet), x, y, 32, 31, 1);
    }

    private static void drawBowl(GuiGraphics g, CompoundTag b, int x, int y) {
        if (b != null) g.renderItem(PetScreen.bowlItem(b.getString("Style")), x, y);
    }

    private void assignment(GuiGraphics g, CompoundTag p, CompoundTag b, int top) {
        portrait(g, p, x + 14, top);
        label(g, name(p), x + 52, top + 3, w - 70, TEXT);
        drawBowl(g, b, x + 51, top + 14);
        label(g, b == null ? tr("loses_bowl") : nearby(b), x + (b == null ? 52 : 71), top + 18, w - 87, b == null ? RED : MUTED);
        if (b != null && inside(x + 50, top + 13, 18, 18)) setHover(location(b));
    }

    @Override protected void paint(GuiGraphics g) {
        SdvFarmArt.dialogueBox(g, x, y + 14, w, h - 14);
        SdvFarmArt.scrollTitleCentered(g, heading(), x + w / 2, y, w - 20);
        if (!feedback.getString().isEmpty()) label(g, feedback, x + 16, y + h - 44, w - 32, error ? RED : GREEN);
        var p = pet(view.pet);
        var b = bowl(view.bowl);
        switch (view.page) {
            case PETS, PICK_PET, PICK_BOWL -> {
                Component context = switch (view.page) {
                    case PICK_PET -> nearby(b);
                    case PICK_BOWL -> current(p) == null ? tr("no_bowl") : tr("current_bowl", nearby(current(p)));
                    default -> tr("choose_pet").copy().append("  ·  " + pets.size());
                };
                label(g, context, x + 16, y + 29, w - 32, MUTED);
                if (choices().isEmpty()) paragraph(g, tr(view.page == Page.PICK_BOWL ? "no_free_bowl" : "no_pets"),
                        x + 18, y + 51, w - 36, y + h - 36, TEXT);
                if (lastOffset() > 0) label(g, Component.literal((view.offset / VISIBLE + 1) + " / " + (lastOffset() / VISIBLE + 1)),
                        x + 185, y + h - 24, 47, TEXT);
            }
            case PET -> {
                portrait(g, p, x + 15, y + 29);
                SdvFarmArt.hearts(g, x + 54, y + 33, p.getInt("Friendship"));
                label(g, tr("friendship", p.getInt("Friendship")), x + 54, y + 48, 96, TEXT);
                label(g, tr(!p.getBoolean("Available") ? "unavailable" : p.getBoolean("Petted") ? "petted" : "not_petted"),
                        x + 16, y + 68, 135, TEXT);
                if (p.contains("Position")) {
                    var at = BlockPos.of(p.getLong("Position"));
                    label(g, tr("position", at.getX(), at.getY(), at.getZ()), x + 16, y + 82, w - 32, MUTED);
                }
                drawBowl(g, current(p), x + 17, y + 101);
                label(g, nearby(current(p)), x + 39, y + 99, w - 56, TEXT);
                if (current(p) != null && inside(x + 16, y + 100, 18, 18)) setHover(location(current(p)));
                if (current(p) != null) label(g, water(current(p)), x + 39, y + 111, w - 56, MUTED);
            }
            case BOWL -> {
                if (owner(b) == null) drawBowl(g, b, x + 18, y + 35);
                else portrait(g, owner(b), x + 9, y + 26);
                label(g, water(b), x + 42, y + 29, w - 60, TEXT);
                label(g, owner(b) == null ? tr("free") : tr("used_by", name(owner(b))), x + 42, y + 45, w - 60, MUTED);
                if (inside(x + 12, y + 27, 28, 31)) setHover(location(b));
                if (pets.isEmpty() && !offer.getBoolean("CanChooseInitial")) label(g, tr("no_pets"), x + 16, y + 73, w - 32, MUTED);
            }
            case CONFIRM -> {
                assignment(g, p, b, y + 35);
                var other = owner(b);
                if (other != null) assignment(g, other, current(p), y + 76);
                else if (current(p) != null) label(g, tr("freed", nearby(current(p))), x + 17, y + 85, w - 34, MUTED);
            }
            case DEMOLISH -> {
                label(g, location(b), x + 16, y + 30, w - 32, TEXT);
                paragraph(g, tr("bowl_demolish_confirm"), x + 16, y + 49, w - 32, y + h - 36, RED);
            }
        }
    }

    private static Component water(CompoundTag b) {
        return tr(b.getBoolean("Full") ? "bowl_watered" : "bowl_empty");
    }
}
