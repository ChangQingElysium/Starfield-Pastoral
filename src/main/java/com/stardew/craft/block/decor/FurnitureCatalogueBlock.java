package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.shop.ShopItemEntry;
import com.stardew.craft.deco.DecorationType;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerDataEventHandler;
import java.util.Map;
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
    // Explicit wallpaper and flooring rows following the furniture collection in Data/Shops.
    private static final Map<TagKey<Item>, List<String>> STYLES = Map.of(
            ModTags.Items.JOJA_CATALOGUE, List.of("wallpaper:21", "flooring:8"),
            ModTags.Items.JUNIMO_CATALOGUE, List.of("wallpaper:MoreWalls:14", "wallpaper:MoreWalls:12",
                    "wallpaper:MoreWalls:13", "flooring:1", "flooring:49", "flooring:MoreFloors:5"),
            ModTags.Items.RETRO_CATALOGUE, List.of("wallpaper:MoreWalls:16", "wallpaper:MoreWalls:17",
                    "wallpaper:MoreWalls:18", "flooring:MoreFloors:1", "flooring:MoreFloors:2",
                    "flooring:MoreFloors:3", "flooring:MoreFloors:4", "flooring:MoreFloors:7"),
            ModTags.Items.TRASH_CATALOGUE, List.of("wallpaper:MoreWalls:22", "wallpaper:MoreWalls:23"),
            ModTags.Items.WIZARD_CATALOGUE, List.of("wallpaper:MoreWalls:9", "wallpaper:MoreWalls:10",
                    "wallpaper:12", "flooring:51", "flooring:1"));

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
        if (catalogue == null) return List.of();
        List<ShopItemEntry> rows = buildCatalogueItems(catalogue.contents);
        var data = PlayerDataManager.getPlayerData(player);
        for (String product : STYLES.getOrDefault(catalogue.contents, List.of())) {
            if (!data.isDecorationUnlocked(styleType(product), styleId(product))) {
                rows.add(new ShopItemEntry(product, "", "", 0, 1, null, 0, Set.of(), 1, 0, null, -1, 0, 1));
            }
        }
        return rows;
    }

    private static DecorationType styleType(String product) {
        return product.startsWith("wallpaper:") ? DecorationType.WALLPAPER : DecorationType.FLOORING;
    }

    private static String styleId(String product) {
        return product.substring(product.indexOf(':') + 1);
    }

    public static boolean takeStyle(ServerPlayer player, String product) {
        var catalogue = openedBy(player);
        if (catalogue == null || !STYLES.getOrDefault(catalogue.contents, List.of()).contains(product)) return false;
        var data = PlayerDataManager.getPlayerData(player);
        if (!data.unlockDecoration(styleType(product), styleId(product))) return false;
        PlayerDataEventHandler.syncPlayerData(player, data);
        return true;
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
        if (state.getValue(PART) == Part.MAIN && contents != ModTags.Items.FURNITURE_CATALOGUE_INCLUDED
                && !Block.canSupportCenter(level, pos.below(), Direction.UP))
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
        List<ShopItemEntry> items = openedItems(player);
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
