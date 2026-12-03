package com.stardew.craft.economy.sell;

import com.stardew.craft.book.BookPowerEffects;
import com.stardew.craft.api.v1.item.StardewItemDataApi;
import com.stardew.craft.item.artisan.SmokedFishItem;
import com.stardew.craft.item.PowerSpecialItemService;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.ProfessionType;
import com.stardew.craft.player.ProfessionData;
import com.stardew.craft.secretnote.SecretNote23Service;
import com.stardew.craft.secretnote.SecretNoteStoryFlags;
import com.stardew.craft.api.v1.profession.StardewProfessionEffectHandlers;
import com.stardew.craft.core.ModTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

public final class ProfessionSellPriceService {
    private static final Set<String> CROP_TYPES = Set.of(
        "stardewcraft.type.crop"
    );

    private static final Set<String> ANIMAL_PRODUCT_TYPES = Set.of(
        "stardewcraft.type.animal_product"
    );

    private static final Set<String> ARTISAN_TYPES = Set.of(
        "stardewcraft.type.artisan_goods",
        "stardewcraft.type.artisan_animal_quality"
    );

    private static final Set<String> FISH_TYPES = Set.of(
        "stardewcraft.type.fish",
        "stardewcraft.type.fish_quality"
    );

    private static final Set<String> METAL_BAR_TYPES = Set.of(
        "stardewcraft.type.metal_bar"
    );

    private static final Set<String> GEM_TYPES = Set.of(
        "stardewcraft.type.gem"
    );

    private static final Set<String> TAPPER_TYPES = Set.of(
        "stardewcraft.type.syrup"
    );

    private ProfessionSellPriceService() {
    }

    public static SellQuote quoteItem(ServerPlayer player, ItemStack stack, SellSource source) {
        PlayerStardewData data = PlayerStardewDataAPI.getData(player);
        return quoteItemWithChecker(player, stack, source, foragingMultiplier(data, stack),
                false, profession -> hasProfession(player, profession));
    }

    public static SellQuote quoteItem(PlayerStardewData data, ItemStack stack, SellSource source) {
        return quoteItemWithData(data, stack, source, foragingMultiplier(data, stack),
                profession -> hasProfession(data, profession));
    }

    public static SellQuote quoteItemForProfessionNames(Set<String> professionNames, ItemStack stack, SellSource source) {
        return quoteItemForProfessionNames(professionNames, Set.of(), Set.of(), stack, source);
    }

    public static SellQuote quoteItemForProfessionNames(Set<String> professionNames, Set<String> mailFlags,
                                                         ItemStack stack, SellSource source) {
        return quoteItemForProfessionNames(professionNames, mailFlags, Set.of(), stack, source);
    }

    public static SellQuote quoteItemForProfessionNames(Set<String> professionNames, Set<String> mailFlags,
                                                         Set<String> specialItems, ItemStack stack,
                                                         SellSource source) {
        return quoteItemForProfessionNames(professionNames, mailFlags, specialItems, false, stack, source);
    }

    /** Client preview variant with the Price Catalogue book state supplied by the synced player cache. */
    public static SellQuote quoteItemForProfessionNames(Set<String> professionNames, Set<String> mailFlags,
                                                         Set<String> specialItems, boolean hasArtifactPriceBook,
                                                         ItemStack stack, SellSource source) {
        Set<String> normalizedNames = new HashSet<>();
        for (String name : professionNames) {
            if (name != null && !name.isBlank()) {
                normalizedNames.add(name.toLowerCase(Locale.ROOT));
            }
        }
        double foragingMultiplier = foragingMultiplier(stack,
                flag -> mailFlags != null && mailFlags.contains(flag),
                id -> specialItems != null && specialItems.contains(id));
        return quoteItemWithChecker(null, stack, source, foragingMultiplier, hasArtifactPriceBook,
                profession -> normalizedNames.contains(profession.getName().toLowerCase(Locale.ROOT)));
    }

    private static double foragingMultiplier(PlayerStardewData data, ItemStack stack) {
        return data == null ? 1.0 : foragingMultiplier(stack, data::hasMailFlag, data::hasSpecialItem);
    }

    private static final ResourceLocation SPRING_ONION = ResourceLocation.fromNamespaceAndPath("stardewcraft", "spring_onion");

    private static double foragingMultiplier(ItemStack stack, Predicate<String> hasFlag, Predicate<String> hasItem) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (SPRING_ONION.equals(id)) {
            boolean mastered = hasFlag.test(PowerSpecialItemService.SPRING_ONION_MASTERY_FLAG)
                    || hasItem.test(PowerSpecialItemService.SPRING_ONION_MASTERY_ID);
            return mastered ? 5.0 : 1.0;
        }
        boolean bearKnowledge = hasFlag.test(SecretNoteStoryFlags.BEAR_KNOWLEDGE)
                || hasItem.test(SecretNote23Service.SPECIAL_ITEM_ID);
        return SecretNote23Service.sellPriceMultiplier(bearKnowledge, id);
    }

    private static SellQuote quoteItemWithChecker(ServerPlayer player, ItemStack stack, SellSource source,
                                                   double foragingMultiplier, boolean hasArtifactPriceBook,
                                                   ProfessionChecker checker) {
        String typeKey = StardewItemDataApi.getTypeKey(stack);
        int baseUnitPrice = StardewItemDataApi.getSellPrice(stack);
        if (typeKey.isBlank() || baseUnitPrice < 0) {
            return SellQuote.unsellable(SellContext.forItem(source, ""), stack.getCount());
        }

        SellContext context = SellContext.forItem(source, typeKey);
        if (player != null) {
            PlayerStardewData data = PlayerStardewDataAPI.getData(player);
            baseUnitPrice = BookPowerEffects.applyArtifactSellPrice(data, context.itemTypeKey(), baseUnitPrice);
        } else if (hasArtifactPriceBook && ("stardewcraft.type.artifact".equals(typeKey)
                || "stardewcraft.type.artifact_quality".equals(typeKey))) {
            baseUnitPrice *= 3;
        }
        return quote(baseUnitPrice, stack.getCount(), context, stack, player, foragingMultiplier, checker);
    }

    private static SellQuote quoteItemWithData(PlayerStardewData data, ItemStack stack, SellSource source,
                                                double foragingMultiplier, ProfessionChecker checker) {
        String typeKey = StardewItemDataApi.getTypeKey(stack);
        int baseUnitPrice = StardewItemDataApi.getSellPrice(stack);
        if (typeKey.isBlank() || baseUnitPrice < 0) {
            return SellQuote.unsellable(SellContext.forItem(source, ""), stack.getCount());
        }

        SellContext context = SellContext.forItem(source, typeKey);
        if (data != null) {
            baseUnitPrice = BookPowerEffects.applyArtifactSellPrice(data, context.itemTypeKey(), baseUnitPrice);
        }
        return quote(baseUnitPrice, stack.getCount(), context, stack, null, foragingMultiplier, checker);
    }

    public static SellQuote quoteAnimal(ServerPlayer player, int basePrice, SellSource source) {
        return quote(basePrice, 1, SellContext.forAnimal(source), ItemStack.EMPTY, player, 1.0,
            profession -> hasProfession(player, profession));
    }

    public static int payoutItem(ServerPlayer player, ItemStack stack, SellSource source) {
        SellQuote quote = quoteItem(player, stack, source);
        payout(player, quote);
        return quote.totalPrice();
    }

    public static int payoutAnimal(ServerPlayer player, int basePrice, SellSource source) {
        SellQuote quote = quoteAnimal(player, basePrice, source);
        payout(player, quote);
        return quote.totalPrice();
    }

    public static void payout(ServerPlayer player, SellQuote quote) {
        if (quote.sellable() && quote.totalPrice() > 0) {
            PlayerStardewDataAPI.addMoney(player, quote.totalPrice());
        }
    }

    private static SellQuote quote(int baseUnitPrice, int count, SellContext context, ItemStack stack,
                                   ServerPlayer player, double foragingMultiplier, ProfessionChecker checker) {
        if (baseUnitPrice <= 0 || count <= 0) {
            return SellQuote.unsellable(context, count);
        }

        double multiplier = resolveMultiplier(context, stack, player, foragingMultiplier, checker);
        int finalUnitPrice = Math.max(0, (int) Math.floor(baseUnitPrice * multiplier));
        int totalPrice = finalUnitPrice * count;
        return new SellQuote(baseUnitPrice, finalUnitPrice, count, totalPrice, multiplier, context, true);
    }

    private static double resolveMultiplier(SellContext context, ItemStack stack, ServerPlayer player,
                                            double foragingMultiplier, ProfessionChecker checker) {
        String typeKey = context.itemTypeKey();
        double multiplier = foragingMultiplier;
        boolean isCrop = CROP_TYPES.contains(typeKey);
        boolean isAnimalProduct = ANIMAL_PRODUCT_TYPES.contains(typeKey);
        boolean isArtisan = ARTISAN_TYPES.contains(typeKey);
        boolean isFish = FISH_TYPES.contains(typeKey) || isInTag(stack, ModTags.Items.FISHES);
        // SDV Object.getPriceAfterMultipliers 对 PreserveType.SmokedFish 额外触发
        // Fisher/Angler 加成（与 Category=-4 鱼并行），与 Artisan 1.4× 乘法叠加。
        boolean isSmokedFish = stack != null && stack.getItem() instanceof SmokedFishItem;
        boolean isMetalBar = METAL_BAR_TYPES.contains(typeKey) || isInTag(stack, ModTags.Items.BLACKSMITH_PRICE_ITEMS);
        boolean isGem = GEM_TYPES.contains(typeKey) || isInTag(stack, ModTags.Items.GEMOLOGIST_PRICE_ITEMS);
        boolean isTapperProduct = TAPPER_TYPES.contains(typeKey) || isInTag(stack, ModTags.Items.TAPPER_PRICE_ITEMS);

        if (isCrop && checker.hasProfession(ProfessionType.TILLER)) {
            multiplier *= 1.10;
        }

        if (isAnimalProduct && checker.hasProfession(ProfessionType.RANCHER)) {
            multiplier *= 1.20;
        }

        if (isArtisan && checker.hasProfession(ProfessionType.ARTISAN)) {
            multiplier *= 1.40;
        }

        if (isFish) {
            multiplier *= getFishingMultiplier(checker);
        } else if (isSmokedFish) {
            // 熏鱼走 Artisan 分支拿 1.4×，再额外叠加 Fisher/Angler（SDV 显式 SmokedFish 例外）
            multiplier *= getFishingMultiplier(checker);
        }

        if (isMetalBar && checker.hasProfession(ProfessionType.BLACKSMITH)) {
            multiplier *= 1.50;
        }

        if (isGem && checker.hasProfession(ProfessionType.GEMOLOGIST)) {
            multiplier *= 1.30;
        }

        if (isTapperProduct && checker.hasProfession(ProfessionType.TAPPER)) {
            multiplier *= 1.25;
        }

        for (ProfessionType profession : ProfessionType.values()) {
            if (checker.hasProfession(profession)) {
                multiplier = ProfessionData.applyEffect(profession,
                        StardewProfessionEffectHandlers.SELL_PRICE_MULTIPLIER,
                        player, stack, multiplier);
            }
        }

        return multiplier;
    }

    private static double getFishingMultiplier(ProfessionChecker checker) {
        if (checker.hasProfession(ProfessionType.ANGLER)) {
            return 1.50;
        }
        if (checker.hasProfession(ProfessionType.FISHER)) {
            return 1.25;
        }
        return 1.0;
    }

    private static boolean hasProfession(ServerPlayer player, ProfessionType profession) {
        return PlayerStardewDataAPI.hasProfession(player, profession);
    }

    private static boolean hasProfession(PlayerStardewData data, ProfessionType profession) {
        return data != null && data.hasProfession(profession);
    }

    @SuppressWarnings("null")
    private static boolean isInTag(ItemStack stack, TagKey<Item> tag) {
        return stack.is(tag);
    }

    @FunctionalInterface
    private interface ProfessionChecker {
        boolean hasProfession(ProfessionType profession);
    }
}
