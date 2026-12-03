package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.shop.ShopItemEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.LevelReader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.core.ModTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Furniture Catalogue — SDV parity (ID 1226).
 * Opens the free furniture shop, using catalogue membership and purchase exclusions.
 */
@SuppressWarnings("null")
public class FurnitureCatalogueBlock extends MapDecorStaticBlock {

    public static final String SHOP_ID = "FurnitureCatalogue";
    private record OpenCatalogue(GlobalPos location, FurnitureCatalogueBlock block) {}
    private static final java.util.Map<ServerPlayer,OpenCatalogue> OPENED = new java.util.WeakHashMap<>();
    private final TagKey<Item> contents;

    private static FurnitureCatalogueBlock openedBy(ServerPlayer player) {
        var opened = OPENED.get(player);
        if (opened == null || !player.isAlive() || player.isSpectator()) return null;
        var at = opened.location();
        if (player.level().dimension() != at.dimension() || !PortEntities.canInteractWithBlock(player, at.pos(), 2)) return null;
        return player.level().getBlockState(at.pos()).is(opened.block()) ? opened.block() : null;
    }

    public static boolean canClaim(ServerPlayer player) { return openedBy(player) != null; }

    public static List<ShopItemEntry> openedItems(ServerPlayer player) {
        var catalogue = openedBy(player);
        return catalogue == null ? List.of() : buildCatalogueItems(catalogue.contents);
    }

    /** The same server selection used by the catalogue screen, including data-pack exceptions. */
    public static int take(ServerPlayer player, Item item, int requested) {
        var stack = new ItemStack(item);
        var catalogue = openedBy(player);
        if (requested <= 0 || catalogue == null || !isListed(stack, catalogue.contents)) return 0;
        int units = com.stardew.craft.item.UpholsteredSeatItem.unitsPerPurchase(item);
        int count = Math.min(requested, stack.getMaxStackSize() / units) * units;
        stack.setCount(count);
        player.getInventory().add(stack);
        if (!stack.isEmpty()) player.drop(stack, false);
        return count;
    }

    public FurnitureCatalogueBlock(Properties properties) {
        this(properties, "stardewcraft:decor/common/furniture_catalogue", ModTags.Items.FURNITURE_CATALOGUE_INCLUDED);
    }

    public FurnitureCatalogueBlock(Properties properties, String model, TagKey<Item> contents) {
        super(properties, model);
        this.contents = contents;
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (contents != ModTags.Items.FURNITURE_CATALOGUE_INCLUDED && !Block.canSupportCenter(level, pos.below(), Direction.UP))
            return false;
        return super.canSurvive(state, level, pos);
    }

    @Override
    public InteractionResult useWithoutItem(@Nonnull BlockState state, @Nonnull Level level,
            @Nonnull BlockPos pos, @Nonnull Player player, @Nonnull BlockHitResult hit) {
        BlockPos mainPos = findMainPos(level, pos, state);
        if (mainPos == null) return InteractionResult.PASS;

        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            OPENED.put(sp, new OpenCatalogue(GlobalPos.of(level.dimension(), mainPos.immutable()), this));
            openFurnitureCatalogue(sp);
        }
        return InteractionResult.SUCCESS;
    }

    private void openFurnitureCatalogue(ServerPlayer player) {
        List<ShopItemEntry> items = buildCatalogueItems(contents);
        int money = com.stardew.craft.player.PlayerStardewDataAPI.getMoney(player);
        OpenShopScreenPayload payload = new OpenShopScreenPayload(
                SHOP_ID, money, items,
                "", // no NPC owner
                "",  // no dialogue
                new ArrayList<>() // nothing can be sold here
        );
        PacketDistributor.sendToPlayer(player, payload);
    }

    public static List<ShopItemEntry> buildCatalogueItems() {
        return buildCatalogueItems(ModTags.Items.FURNITURE_CATALOGUE_INCLUDED);
    }

    private static List<ShopItemEntry> buildCatalogueItems(TagKey<Item> contents) {
        List<ShopItemEntry> items = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (isListed(new ItemStack(item), contents)) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
                items.add(new ShopItemEntry(
                        id.toString(), "", "", 0, Integer.MAX_VALUE,
                        null, 0, Set.of(), 1, 0, null, -1, 0, com.stardew.craft.item.UpholsteredSeatItem.unitsPerPurchase(item)));
            }
        }
        return items;
    }

    public static boolean isListed(ItemStack stack) {
        return isListed(stack, ModTags.Items.FURNITURE_CATALOGUE_INCLUDED);
    }

    private static boolean isListed(ItemStack stack, TagKey<Item> contents) {
        return !stack.isEmpty() && stack.is(contents)
                && !stack.is(ModTags.Items.FURNITURE_CATALOGUE_EXCLUDED);
    }
}
