package com.stardew.craft.menu;

import com.stardew.craft.StardewCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredHolder;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 菜单类型注册
 */
public class ModMenuTypes {
    
    @SuppressWarnings("null")
    public static final DeferredRegister<MenuType<?>> MENU_TYPES = 
        DeferredRegister.create(Registries.MENU, StardewCraft.MODID);

    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<StardewGameMenu>> STARDEW_GAME_MENU =
        MENU_TYPES.register("stardew_game_menu",
            () -> new MenuType<>(StardewGameMenu::new, FeatureFlags.DEFAULT_FLAGS));
    

    public static final DeferredHolder<MenuType<?>, MenuType<com.stardew.craft.forest.RaccoonMenu>> RACCOON_REQUEST =
            MENU_TYPES.register("raccoon_request", () -> net.minecraftforge.common.extensions.IForgeMenuType.create(
                    com.stardew.craft.forest.RaccoonMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<DyePotsMenu>> DYE_POTS =
        MENU_TYPES.register("dye_pots", () -> new MenuType<>(DyePotsMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<ClothingDyeMenu>> CLOTHING_DYE =
        MENU_TYPES.register("clothing_dye", () -> new MenuType<>(ClothingDyeMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<TailoringMenu>> TAILORING =
        MENU_TYPES.register("tailoring", () -> new MenuType<>(TailoringMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<AquariumMenu>> AQUARIUM =
        MENU_TYPES.register("aquarium", () -> new MenuType<>(AquariumMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<AquariumMenu>> COMMUNITY_AQUARIUM =
        MENU_TYPES.register("community_aquarium", () -> new MenuType<>(AquariumMenu::community, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<AquariumMenu>> AQUATIC_SANCTUARY =
        MENU_TYPES.register("aquatic_sanctuary", () -> new MenuType<>(AquariumMenu::sanctuary, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<AquariumMenu>> JUNGLE_FISH_TANK =
        MENU_TYPES.register("jungle_fish_tank", () -> new MenuType<>(AquariumMenu::jungle, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<AquariumMenu>> SMALL_FISH_TANK =
        MENU_TYPES.register("small_fish_tank", () -> new MenuType<>(AquariumMenu::small, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<AquariumMenu>> DELUXE_FISH_TANK =
        MENU_TYPES.register("deluxe_fish_tank", () -> new MenuType<>(AquariumMenu::deluxe, FeatureFlags.DEFAULT_FLAGS));

    // 矿井电梯菜单
    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<ElevatorMenu>> ELEVATOR =
        MENU_TYPES.register("elevator", 
            () -> new MenuType<>(ElevatorMenu::new, FeatureFlags.DEFAULT_FLAGS));

    // 鸡舍管理器菜单
    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<CoopManagerMenu>> COOP_MANAGER =
        MENU_TYPES.register("coop_manager",
            () -> new MenuType<>(CoopManagerMenu::new, FeatureFlags.DEFAULT_FLAGS));

    // 畜棚管理器菜单
    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<BarnManagerMenu>> BARN_MANAGER =
        MENU_TYPES.register("barn_manager",
            () -> new MenuType<>(BarnManagerMenu::new, FeatureFlags.DEFAULT_FLAGS));

    // 筒仓管理器菜单
    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<SiloManagerMenu>> SILO_MANAGER =
        MENU_TYPES.register("silo_manager",
            () -> new MenuType<>(SiloManagerMenu::new, FeatureFlags.DEFAULT_FLAGS));

    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<FishPondManagerMenu>> FISH_POND_MANAGER =
        MENU_TYPES.register("fish_pond_manager",
            () -> new MenuType<>(FishPondManagerMenu::new, FeatureFlags.DEFAULT_FLAGS));

    // 动物信息面板菜单
    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<AnimalQueryMenu>> ANIMAL_QUERY =
        MENU_TYPES.register("animal_query",
            () -> new MenuType<>(AnimalQueryMenu::new, FeatureFlags.DEFAULT_FLAGS));

    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<com.stardew.craft.fishing.TreasureChestMenu>> TREASURE_CHEST =
        MENU_TYPES.register("treasure_chest",
            () -> new MenuType<>(com.stardew.craft.fishing.TreasureChestMenu::new, FeatureFlags.DEFAULT_FLAGS));

    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<CookingPotMenu>> COOKING_POT =
        MENU_TYPES.register("cooking_pot",
            () -> new MenuType<>(CookingPotMenu::new, FeatureFlags.DEFAULT_FLAGS));

    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<MiniForgeMenu>> MINI_FORGE =
        MENU_TYPES.register("mini_forge",
            () -> new MenuType<>(MiniForgeMenu::new, FeatureFlags.DEFAULT_FLAGS));

    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<WoodenChestMenu>> ENRICHER =
            MENU_TYPES.register("enricher", () -> new MenuType<>(WoodenChestMenu::enricherClient, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<WoodenChestMenu>> WOODEN_CHEST =
        MENU_TYPES.register("wooden_chest",
            () -> new MenuType<>(WoodenChestMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<WoodenChestMenu>> BIG_CHEST =
        MENU_TYPES.register("big_chest", () -> new MenuType<>((id, inv) ->
                WoodenChestMenu.variantClient(id, inv, com.stardew.craft.block.utility.ChestVariant.BIG_WOOD), FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<WoodenChestMenu>> BIG_STONE_CHEST =
        MENU_TYPES.register("big_stone_chest", () -> new MenuType<>((id, inv) ->
                WoodenChestMenu.variantClient(id, inv, com.stardew.craft.block.utility.ChestVariant.BIG_STONE), FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<WoodenChestMenu>> JUNIMO_CHEST =
        MENU_TYPES.register("junimo_chest", () -> new MenuType<>((id, inv) ->
                WoodenChestMenu.variantClient(id, inv, com.stardew.craft.block.utility.ChestVariant.JUNIMO), FeatureFlags.DEFAULT_FLAGS));

    // The old wooden menu is also used by 27-slot mine and festival rewards.
    public static final DeferredHolder<MenuType<?>, MenuType<WoodenChestMenu>> WOODEN_STORAGE =
        MENU_TYPES.register("wooden_storage",
            () -> new MenuType<>(WoodenChestMenu::storageClient, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<StoneChestMenu>> STONE_CHEST_RECOVERY =
        MENU_TYPES.register("stone_chest_recovery",
            () -> new MenuType<>(StoneChestMenu::recoveryClient, FeatureFlags.DEFAULT_FLAGS));

    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<StoneChestMenu>> STONE_CHEST =
        MENU_TYPES.register("stone_chest",
            () -> new MenuType<>(StoneChestMenu::new, FeatureFlags.DEFAULT_FLAGS));

    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<net.minecraft.world.inventory.ChestMenu>> MINI_SHIPPING_BIN =
        MENU_TYPES.register("mini_shipping_bin",
            () -> new MenuType<>(MiniShippingBinMenu::new, FeatureFlags.DEFAULT_FLAGS));

    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<ShippingBinMenu>> SHIPPING_BIN =
        MENU_TYPES.register("shipping_bin",
            () -> new MenuType<>(ShippingBinMenu::new, FeatureFlags.DEFAULT_FLAGS));

    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<SpecialOrderDropBoxMenu>> SPECIAL_ORDER_DROPBOX =
        MENU_TYPES.register("special_order_dropbox",
            () -> new MenuType<>(SpecialOrderDropBoxMenu::new, FeatureFlags.DEFAULT_FLAGS));

    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<FairGrangeDisplayMenu>> FAIR_GRANGE_DISPLAY =
        MENU_TYPES.register("fair_grange_display",
            () -> new MenuType<>(FairGrangeDisplayMenu::new, FeatureFlags.DEFAULT_FLAGS));

    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<com.stardew.craft.communitycenter.menu.BundleMenu>> BUNDLE =
        MENU_TYPES.register("bundle",
            () -> new MenuType<>(com.stardew.craft.communitycenter.menu.BundleMenu::new, FeatureFlags.DEFAULT_FLAGS));

    @SuppressWarnings("null")
    public static final DeferredHolder<MenuType<?>, MenuType<com.stardew.craft.communitycenter.menu.BundleRewardMenu>> BUNDLE_REWARD =
        MENU_TYPES.register("bundle_reward",
            () -> new MenuType<>(com.stardew.craft.communitycenter.menu.BundleRewardMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<com.stardew.craft.communitycenter.menu.BundleRewardMenu>> MISSED_BUNDLE_REWARDS =
        MENU_TYPES.register("missed_bundle_rewards", () -> new MenuType<>((id, inv) -> new com.stardew.craft.communitycenter.menu.BundleRewardMenu(id, inv, -1), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<com.stardew.craft.communitycenter.menu.VaultSafeMenu>> VAULT_SAFE =
        MENU_TYPES.register("vault_safe", () -> new MenuType<>(com.stardew.craft.communitycenter.menu.VaultSafeMenu::new,FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<com.stardew.craft.communitycenter.menu.YarnCabinetMenu>> YARN_CABINET =
        MENU_TYPES.register("yarn_cabinet", () -> new MenuType<>(com.stardew.craft.communitycenter.menu.YarnCabinetMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<com.stardew.craft.gingerisland.ParcelOverflowMenu>> PARCEL_OVERFLOW =
        MENU_TYPES.register("parcel_overflow",
            () -> new MenuType<>(com.stardew.craft.gingerisland.ParcelOverflowMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<com.stardew.craft.festival.squid.SquidFestRewards>> SQUID_FEST_REWARDS =
        MENU_TYPES.register("squid_fest_rewards", () -> new MenuType<>(com.stardew.craft.festival.squid.SquidFestRewards::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<SpiritEveRewardMenu>> SPIRIT_EVE_REWARD =
        MENU_TYPES.register("spirit_eve_reward", () -> new MenuType<>(SpiritEveRewardMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<com.stardew.craft.shop.GilRewardMenu>> GIL_REWARD =
        MENU_TYPES.register("gil_reward",
            () -> new MenuType<>(com.stardew.craft.shop.GilRewardMenu::new, FeatureFlags.DEFAULT_FLAGS));
}
