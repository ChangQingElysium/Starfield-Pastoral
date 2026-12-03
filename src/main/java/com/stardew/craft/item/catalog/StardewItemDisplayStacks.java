package com.stardew.craft.item.catalog;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.api.v1.item.StardewItemDataApi;
import com.stardew.craft.core.ModTags;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.SecretNoteItem;
import com.stardew.craft.item.SpecificBaitItem;
import com.stardew.craft.item.StardewQualityItem;
import com.stardew.craft.item.artisan.ArtisanDrinkItem;
import com.stardew.craft.item.artisan.DehydratorIngredientHelper;
import com.stardew.craft.item.artisan.FlavoredArtisanDrinkItem;
import com.stardew.craft.item.artisan.PreserveType;
import com.stardew.craft.item.artisan.PreservesCropTypeHelper;
import com.stardew.craft.item.artisan.PreservesItem;
import com.stardew.craft.item.artisan.SmokedFishItem;
import com.stardew.craft.item.quality.QualityHelper;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomModelData;

import java.util.ArrayList;
import java.util.List;

public final class StardewItemDisplayStacks {
    private StardewItemDisplayStacks() {
    }

    public static List<ItemStack> stacksForItem(Item item) {
        if (isHiddenBaseItem(item)) {
            return List.of();
        }
        if (com.stardew.craft.gingerisland.GingerIslandVariantStacks.supports(item)) {
            return com.stardew.craft.gingerisland.GingerIslandVariantStacks.stacksFor(item);
        }
        if (item instanceof com.stardew.craft.item.StyledFurnitureBlockItem styled) {
            return styled.styleStacks();
        }
        if (item == ModItems.JOJA_DISPLAY_GOODS.get()) {
            return java.util.stream.IntStream.range(0, com.stardew.craft.item.JojaDisplayGoodsItem.VARIANTS.size())
                    .mapToObj(com.stardew.craft.item.JojaDisplayGoodsItem::stack).toList();
        }
        if (item == ModItems.SUPPLY_CRATE.get()) {
            return java.util.stream.IntStream.range(0, 3)
                    .mapToObj(com.stardew.craft.block.ModBlocks.SUPPLY_CRATE.get()::variantStack).toList();
        }
        if (item instanceof net.minecraft.world.item.BlockItem blockItem
                && blockItem.getBlock() instanceof com.stardew.craft.block.decor.NaturalPlantBlock plant
                && plant.kind().variants > 1) {
            List<ItemStack> variants = new ArrayList<>();
            for (int i = 0; i < plant.kind().variants; i++) {
                ItemStack stack = new ItemStack(item);
                PortItemData.set(stack, DataComponents.BLOCK_STATE, com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties.EMPTY
                        .with(com.stardew.craft.block.decor.NaturalPlantBlock.VARIANT,
                                plant.defaultBlockState().setValue(com.stardew.craft.block.decor.NaturalPlantBlock.VARIANT, i)));
                variants.add(stack);
            }
            return variants;
        }

        if (item == ModItems.MINE_CHEST.get()) {
            ItemStack special = new ItemStack(item);
            PortItemData.set(special, DataComponents.BLOCK_STATE, new com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties(
                    java.util.Map.of("special", "true")));
            PortItemData.set(special, DataComponents.ITEM_NAME, net.minecraft.network.chat.Component.translatable("item.stardewcraft.special_mine_chest"));
            return List.of(new ItemStack(item), special);
        }
        if (item == ModItems.MINE_COAL_BACKPACK.get()) {
            List<ItemStack> variants = new ArrayList<>();
            for (int theme = 0; theme < 3; theme++) for (boolean open : new boolean[]{false, true}) {
                ItemStack stack = new ItemStack(item);
                PortItemData.set(stack, DataComponents.BLOCK_STATE, new com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties(
                        java.util.Map.of("dark", Boolean.toString(theme == 1), "desert", Boolean.toString(theme == 2),
                                "open", Boolean.toString(open))));
                variants.add(stack);
            }
            return variants;
        }

        if (item == ModItems.MINE_SERPENT_PILLAR.get()) {
            List<ItemStack> variants = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                ItemStack stack = new ItemStack(item);
                PortItemData.set(stack, DataComponents.BLOCK_STATE, new com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties(
                        java.util.Map.of("variant", Integer.toString(i))));
                variants.add(stack);
            }
            return variants;
        }

        if (item instanceof net.minecraft.world.item.BlockItem themedItem
                && themedItem.getBlock().defaultBlockState().hasProperty(com.stardew.craft.block.mine.MineBuildingTheme.PROPERTY)) {
            List<ItemStack> variants = new ArrayList<>();
            boolean container = themedItem.getBlock() instanceof com.stardew.craft.block.mine.MineBarrelBlock;
            for (var theme : com.stardew.craft.block.mine.MineBuildingTheme.values()) {
                if (container && theme.id().endsWith("_dark")) continue;
                if (themedItem.getBlock() instanceof com.stardew.craft.block.mine.MineTimberSupportBlock
                        && (theme.id().startsWith("frost") || theme.id().startsWith("desert"))) continue;
                ItemStack stack = new ItemStack(item);
                PortItemData.set(stack, DataComponents.BLOCK_STATE, new com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties(
                        java.util.Map.of("theme", theme.id())));
                variants.add(stack);
            }
            if (item == ModItems.MINE_MASONRY.get()) {
                ItemStack slate = new ItemStack(item);
                PortItemData.set(slate, DataComponents.BLOCK_STATE, new com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties(
                        java.util.Map.of("theme", "earth_dark", "slate", "true")));
                variants.add(slate);
            }
            if (item == ModItems.ELEVATOR.get()) {
                ItemStack elevator = new ItemStack(item);
                PortItemData.set(elevator, DataComponents.BLOCK_STATE, new com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties(
                        java.util.Map.of("theme", "earth_dark", "shale", "true")));
                variants.add(elevator);
            }
            return variants;
        }

        if (item == ModItems.MINE_EXIT.get() || item == ModItems.MINE_STEP_STONE.get() || item == ModItems.MINE_LADDER.get()) {
            List<ItemStack> variants = new ArrayList<>();
            for (var theme : com.stardew.craft.block.mine.MineLadderBlock.Theme.values()) {
                ItemStack stack = new ItemStack(item);
                PortItemData.set(stack, DataComponents.BLOCK_STATE, new com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties(
                        java.util.Map.of("theme", theme.getSerializedName())));
                variants.add(stack);
            }
            if (item == ModItems.MINE_LADDER.get()) for (String theme : java.util.List.of("desert", "desert_dark")) {
                ItemStack stack = new ItemStack(item);
                PortItemData.set(stack, DataComponents.BLOCK_STATE, new com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties(java.util.Map.of("theme", theme, "shaft", "true")));
                variants.add(stack);
            }
            if (item == ModItems.MINE_EXIT.get() || item == ModItems.MINE_STEP_STONE.get()) {
                ItemStack stack = new ItemStack(item);
                PortItemData.set(stack, DataComponents.BLOCK_STATE, new com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties(
                        java.util.Map.of("theme", "earth_dark", "shale", "true")));
                variants.add(stack);
            }
            return variants;
        }

        if (item == ModItems.MEDICAL_PRIVACY_SCREEN.get()) {
            return List.of(new ItemStack(item), com.stardew.craft.item.MedicalPrivacyScreenItem.stack(item, true));
        }

        if (item == ModItems.MINE_LAMP.get()) {
            List<ItemStack> variants = new ArrayList<>();
            for (var theme : com.stardew.craft.block.mine.MineLampBlock.Theme.values()) {
                ItemStack stack = new ItemStack(item);
                PortItemData.set(stack, DataComponents.BLOCK_STATE, new com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties(
                        java.util.Map.of("theme", theme.getSerializedName())));
                variants.add(stack);
            }
            return variants;
        }

        if (item == ModItems.SECRET_NOTE.get()) {
            List<ItemStack> stacks = new ArrayList<>();
            for (int displayNumber = SecretNoteItem.FIRST_DISPLAY_NOTE;
                 displayNumber <= SecretNoteItem.LAST_DISPLAY_NOTE;
                 displayNumber++) {
                stacks.add(SecretNoteItem.createCreativeVariant(displayNumber));
            }
            return stacks;
        }

        Integer colorCount = getFlowerColorVariantCount(item);
        if (colorCount != null && colorCount > 0) {
            List<ItemStack> stacks = new ArrayList<>();
            for (int color = 0; color < colorCount; color++) {
                addQualitySet(stacks, item, color);
            }
            return stacks;
        }

        if (usesQualityDisplay(item)) {
            List<ItemStack> stacks = new ArrayList<>();
            addQualitySet(stacks, item, null);
            return stacks;
        }

        return List.of(new ItemStack(item));
    }

    public static List<ItemStack> preserveVariants() {
        List<ItemStack> stacks = new ArrayList<>();
        for (Item item : StardewItemCatalog.visibleItems()) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            String typeKey = StardewItemDataApi.getTypeKey(new ItemStack(item));
            if (typeKey.isBlank()) continue;
            if (isPreserveCropIngredient(typeKey)) {
                PreserveType preserveType = PreservesCropTypeHelper.getCropPreserveType(id);
                if (preserveType != null) {
                    stacks.add(buildPreserveVariant(preserveType, item, getPreserveBaseItem(preserveType)));
                }
            } else if (isPreserveFishIngredient(typeKey)) {
                stacks.add(buildPreserveVariant(PreserveType.ROE, item, ModItems.ROE.get()));
                stacks.add(buildPreserveVariant(PreserveType.AGED_ROE, item, ModItems.AGED_ROE.get()));
                if (isSturgeon(id)) {
                    stacks.add(buildPreserveVariant(PreserveType.CAVIAR, item, ModItems.CAVIAR.get()));
                }
            }

            if (isDehydratorFruitIngredient(typeKey, id)) {
                stacks.add(buildPreserveVariant(PreserveType.DRIED_FRUIT, item, ModItems.DRIED_FRUIT.get()));
            } else if (isDehydratorMushroomIngredient(id)) {
                stacks.add(buildPreserveVariant(PreserveType.DRIED_MUSHROOMS, item, ModItems.DRIED_MUSHROOMS.get()));
            }
        }
        return stacks;
    }

    public static List<ItemStack> specificBaitVariants() {
        List<ItemStack> stacks = new ArrayList<>();
        int variantIndex = 0;
        for (Item item : StardewItemCatalog.specificBaitTargetItems()) {
            ItemStack fishStack = new ItemStack(item);
            if (fishStack.isEmpty()) {
                continue;
            }
            ItemStack baitStack = SpecificBaitItem.createForFish(fishStack, 1);
            SpecificBaitItem.applyCreativeVariantMarker(baitStack, variantIndex);
            stacks.add(baitStack);
            variantIndex++;
        }
        return stacks;
    }

    public static List<ItemStack> flavoredDrinkVariants() {
        List<ItemStack> stacks = new ArrayList<>();

        // Keep the source-less base Wine because vanilla uses object 348 in
        // generic gift pools, then expose every source-specific output.
        stacks.add(new ItemStack(ModItems.WINE.get()));
        addFlavoredDrinkVariants(stacks, PreserveType.WINE, ModItems.WINE.get(), ModTags.Items.KEG_WINE_INPUTS);
        addFlavoredDrinkVariants(stacks, PreserveType.JUICE, ModItems.JUICE.get(), ModTags.Items.KEG_JUICE_INPUTS);
        return stacks;
    }

    public static List<ItemStack> junimoNoteAreaVariants() {
        List<ItemStack> stacks = new ArrayList<>();
        for (int area = 0; area <= 6; area++) {
            ItemStack stack = new ItemStack(ModItems.JUNIMO_NOTE.get());
            PortItemData.set(stack, DataComponents.BLOCK_STATE,
                    new com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties(
                            java.util.Map.of("area", String.valueOf(area))));
            stacks.add(stack);
        }
        return stacks;
    }

    public static boolean isHiddenBaseItem(Item item) {
        if (item instanceof com.stardew.craft.item.UpholsteredSeatItem) return true;
        if (com.stardew.craft.gingerisland.GingerIslandVariantStacks.isLegacyAlias(item)) return true;
        if (item instanceof FlavoredArtisanDrinkItem drink && drink.isLegacyCompatibilityItem()) {
            return true;
        }
        return item == ModItems.TARGETED_BAIT.get()
                || item == ModItems.JELLY.get()
                || item == ModItems.PICKLES.get()
                || item == ModItems.ROE.get()
                || item == ModItems.AGED_ROE.get()
                || item == ModItems.CAVIAR.get()
                || item == ModItems.DRIED_FRUIT.get()
                || item == ModItems.DRIED_MUSHROOMS.get()
                || item == ModItems.WINE.get()
                || item == ModItems.JUICE.get()
                || item == ModItems.JUNIMO_NOTE.get();
    }

    public static boolean isSpecificBaitTargetType(String typeKey) {
        return "stardewcraft.type.fish".equals(typeKey)
                || "stardewcraft.type.crabpot".equals(typeKey)
                || "stardewcraft.type.legendary_fish".equals(typeKey);
    }

    public static Integer getFlowerColor(ItemStack stack) {
        CustomData customData = PortItemData.getOrDefault(stack, DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        var tag = customData.copyTag();
        if (tag.contains("FlowerColor")) {
            return tag.getInt("FlowerColor");
        }
        return null;
    }

    /** Whether JEI and creative displays should enumerate Stardew quality variants for this item. */
    public static boolean hasQualityVariants(Item item) {
        return usesQualityDisplay(item);
    }

    private static boolean usesQualityDisplay(Item item) {
        String typeKey = StardewItemDataApi.getTypeKey(new ItemStack(item));
        if (typeKey.isBlank()) {
            return false;
        }
        if (item instanceof StardewQualityItem qualityItem && qualityItem.supportsQuality()) {
            return true;
        }
        if (item instanceof ArtisanDrinkItem drink && drink.supportsQuality()) {
            return true;
        }
        if (item instanceof SmokedFishItem) {
            return true;
        }
        return "stardewcraft.type.crop".equals(typeKey)
                || "stardewcraft.type.crop_seed".equals(typeKey)
                || "stardewcraft.type.fruit".equals(typeKey)
                || "stardewcraft.type.forage".equals(typeKey)
                || "stardewcraft.type.fish".equals(typeKey)
                || "stardewcraft.type.crabpot".equals(typeKey)
                || "stardewcraft.type.legendary_fish".equals(typeKey)
                || "stardewcraft.type.animal_product".equals(typeKey)
                || "stardewcraft.type.artisan_animal_quality".equals(typeKey)
                || "stardewcraft.type.artifact_quality".equals(typeKey);
    }

    private static void addQualitySet(List<ItemStack> stacks, Item item, Integer flowerColor) {
        stacks.add(createVariant(item, QualityHelper.NORMAL, flowerColor));
        stacks.add(createVariant(item, QualityHelper.SILVER, flowerColor));
        stacks.add(createVariant(item, QualityHelper.GOLD, flowerColor));
        stacks.add(createVariant(item, QualityHelper.IRIDIUM, flowerColor));
    }

    private static ItemStack createVariant(Item item, int quality, Integer flowerColor) {
        ItemStack stack = new ItemStack(item);
        QualityHelper.setQuality(stack, quality);
        if (flowerColor != null) {
            CustomData customData = PortItemData.getOrDefault(stack, DataComponents.CUSTOM_DATA, CustomData.EMPTY);
            var tag = customData.copyTag();
            tag.putInt("FlowerColor", Math.max(0, flowerColor));
            PortItemData.set(stack, DataComponents.CUSTOM_DATA, CustomData.of(tag));
            PortItemData.set(stack, DataComponents.CUSTOM_MODEL_DATA,
                    new CustomModelData(100 + (quality * 10) + Math.max(0, flowerColor)));
        }
        return stack;
    }

    private static Integer getFlowerColorVariantCount(Item item) {
        if (item == ModItems.BLUE_JAZZ.get()) return 6;
        if (item == ModItems.POPPY.get()) return 3;
        if (item == ModItems.TULIP.get()) return 5;
        if (item == ModItems.SUMMER_SPANGLE.get()) return 6;
        if (item == ModItems.FAIRY_ROSE.get()) return 6;
        return null;
    }

    private static boolean isPreserveCropIngredient(String typeKey) {
        return "stardewcraft.type.crop".equals(typeKey);
    }

    private static boolean isPreserveFishIngredient(String typeKey) {
        return isSpecificBaitTargetType(typeKey);
    }

    private static boolean isDehydratorFruitIngredient(String typeKey, ResourceLocation id) {
        if (!"stardewcraft.type.crop".equals(typeKey)) {
            return false;
        }
        if (isGrape(id)) {
            return false;
        }
        return DehydratorIngredientHelper.isFruitCrop(id);
    }

    private static boolean isDehydratorMushroomIngredient(ResourceLocation id) {
        return DehydratorIngredientHelper.isMushroom(id);
    }

    private static boolean isSturgeon(ResourceLocation id) {
        return id != null && "sturgeon".equals(id.getPath());
    }

    private static boolean isGrape(ResourceLocation id) {
        return id != null && "grape".equals(id.getPath());
    }

    private static ItemStack buildPreserveVariant(PreserveType type, Item ingredient, Item baseItem) {
        ItemStack ingredientStack = new ItemStack(ingredient);
        ItemStack resultStack = new ItemStack(baseItem);
        PreservesItem.createFlavored(type, ingredientStack, resultStack);
        return resultStack;
    }

    private static void addFlavoredDrinkVariants(
            List<ItemStack> stacks,
            PreserveType type,
            Item baseItem,
            net.minecraft.tags.TagKey<Item> inputTag
    ) {
        for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(inputTag)) {
            ItemStack ingredient = new ItemStack(holder.value());
            ItemStack normal = FlavoredArtisanDrinkItem.createFlavored(
                    type, ingredient, new ItemStack(baseItem));
            stacks.add(normal);
            if (type == PreserveType.WINE) {
                for (int quality = QualityHelper.SILVER; quality <= QualityHelper.IRIDIUM; quality++) {
                    ItemStack aged = normal.copy();
                    QualityHelper.setQuality(aged, quality);
                    stacks.add(aged);
                }
            }
        }
    }

    private static Item getPreserveBaseItem(PreserveType type) {
        return switch (type) {
            case WINE -> ModItems.WINE.get();
            case JUICE -> ModItems.JUICE.get();
            case JELLY -> ModItems.JELLY.get();
            case PICKLES -> ModItems.PICKLES.get();
            case ROE -> ModItems.ROE.get();
            case AGED_ROE -> ModItems.AGED_ROE.get();
            case CAVIAR -> ModItems.CAVIAR.get();
            case DRIED_FRUIT -> ModItems.DRIED_FRUIT.get();
            case DRIED_MUSHROOMS -> ModItems.DRIED_MUSHROOMS.get();
        };
    }
}
