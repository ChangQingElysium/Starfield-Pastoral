package com.stardew.craft.core;

import com.stardew.craft.StardewCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * TagKey helpers for this mod.
 */
public final class ModTags {
	private ModTags() {
	}

	public static final class Blocks {
        public static final TagKey<Block> WALL_DECOR = tag("furniture/wall_decor");
		public static final TagKey<Block> MACHINES = tag("machines");
		public static final TagKey<Block> ARTISAN_MACHINES = tag("machines/artisan");
		public static final TagKey<Block> UTILITY_MACHINES = tag("machines/utility");
		public static final TagKey<Block> FURNITURE = tag("furniture");
		public static final TagKey<Block> STARDEW_MINERALS = tag("stardew_minerals");
		public static final TagKey<Block> QUARRY_RESOURCES = tag("quarry_resources");
		public static final TagKey<Block> CUSHION_USES_COLLISION_SHAPE = tag("cushion_uses_collision_shape");
		public static final TagKey<Block> INTERACTION_HINT_NONE = tag("interaction_hints/none");
		public static final TagKey<Block> INTERACTION_HINT_GRAB = tag("interaction_hints/grab");
		public static final TagKey<Block> INTERACTION_HINT_GIFT = tag("interaction_hints/gift");
		public static final TagKey<Block> INTERACTION_HINT_TALK = tag("interaction_hints/talk");
		public static final TagKey<Block> INTERACTION_HINT_LOOK = tag("interaction_hints/look");
		public static final TagKey<Block> INTERACTION_HINT_HARVEST = tag("interaction_hints/harvest");

		public static final TagKey<Block> REQUIRES_STARDEW_PICKAXE_TIER1 = tag("requires_stardew_pickaxe_tier1");
		public static final TagKey<Block> REQUIRES_STARDEW_PICKAXE_TIER2 = tag("requires_stardew_pickaxe_tier2");
		public static final TagKey<Block> REQUIRES_STARDEW_PICKAXE_TIER3 = tag("requires_stardew_pickaxe_tier3");

		@SuppressWarnings("null")
		private static TagKey<Block> tag(String name) {
			return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, name));
		}
	}

	public static final class EntityTypes {
		public static final TagKey<EntityType<?>> INTERACTION_HINT_NONE = tag("interaction_hints/none");
		public static final TagKey<EntityType<?>> INTERACTION_HINT_GRAB = tag("interaction_hints/grab");
		public static final TagKey<EntityType<?>> INTERACTION_HINT_GIFT = tag("interaction_hints/gift");
		public static final TagKey<EntityType<?>> INTERACTION_HINT_TALK = tag("interaction_hints/talk");
		public static final TagKey<EntityType<?>> INTERACTION_HINT_LOOK = tag("interaction_hints/look");
		public static final TagKey<EntityType<?>> INTERACTION_HINT_HARVEST = tag("interaction_hints/harvest");

		@SuppressWarnings("null")
		private static TagKey<EntityType<?>> tag(String name) {
			return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, name));
		}
	}

	public static final class Items {
        public static final TagKey<Item> TRASH_CATALOGUE = tag("furniture_catalogue/trash");
        public static final TagKey<Item> RETRO_CATALOGUE = tag("furniture_catalogue/retro");
        public static final TagKey<Item> JUNIMO_CATALOGUE = tag("furniture_catalogue/junimo");
        public static final TagKey<Item> WIZARD_CATALOGUE = tag("furniture_catalogue/wizard");
        public static final TagKey<Item> JOJA_CATALOGUE = tag("furniture_catalogue/joja");
        public static final TagKey<Item> FURNITURE_CATALOGUE_INCLUDED = tag("furniture_catalogue/included");
        public static final TagKey<Item> FURNITURE_CATALOGUE_EXCLUDED = tag("furniture_catalogue/excluded");
		public static final TagKey<Item> UPRIGHT_TABLE_DECOR = tag("upright_table_decor");
		public static final TagKey<Item> TOOLS = tag("tools");
		public static final TagKey<Item> PICKAXES = tag("pickaxes");
		public static final TagKey<Item> HOES = tag("hoes");
		public static final TagKey<Item> WATERING_CANS = tag("watering_cans");
		public static final TagKey<Item> SCYTHES = tag("scythes");
		public static final TagKey<Item> CROPS = tag("crops");
		public static final TagKey<Item> KEG_WINE_INPUTS = tag("keg_wine_inputs");
		public static final TagKey<Item> KEG_JUICE_INPUTS = tag("keg_juice_inputs");
		public static final TagKey<Item> SEEDMAKER_BANNED = tag("seedmaker_banned");
		public static final TagKey<Item> CRYSTALARIUM_BANNED = tag("crystalarium_banned");
		public static final TagKey<Item> BONE_ITEMS = tag("bone_items");
		public static final TagKey<Item> ALL_FISHING_CATCHES = tag("all_fishing_catches");
		public static final TagKey<Item> FISHES = tag("fishes");
		public static final TagKey<Item> CRAB_POT_ITEMS = tag("crab_pot_items");
		public static final TagKey<Item> CRAFTING_LOGS = tag("crafting_logs");
		public static final TagKey<Item> CRAFTING_PLANKS = tag("crafting_planks");
		public static final TagKey<Item> CRAFTING_HARDWOOD_LOGS = tag("crafting_hardwood_logs");
		public static final TagKey<Item> CRAFTING_HARDWOOD_PLANKS = tag("crafting_hardwood_planks");
		public static final TagKey<Item> ORES = tag("ores");
		public static final TagKey<Item> BARS = tag("bars");
		public static final TagKey<Item> BLACKSMITH_PRICE_ITEMS = tag("profession_price/blacksmith");
		public static final TagKey<Item> GEMOLOGIST_PRICE_ITEMS = tag("profession_price/gemologist");
		public static final TagKey<Item> TAPPER_PRICE_ITEMS = tag("profession_price/tapper");
		public static final TagKey<Item> HIDDEN = tag("hidden");
		public static final TagKey<Item> WARDROBE_ACCEPTED = tag("wardrobe_accepted");
		/** SDV prevent_loss_on_death 等价：标记这些物品在死亡时不可丢失 */
		public static final TagKey<Item> BIG_CRAFTABLES = tag("big_craftables");
		public static final TagKey<Item> PREVENT_LOSS_ON_DEATH = tag("prevent_loss_on_death");
		/** Items which the player may not deliberately destroy through an inventory trash can. */
		public static final TagKey<Item> PREVENT_TRASHING = tag("prevent_trashing");

		@SuppressWarnings("null")
		private static TagKey<Item> tag(String name) {
			return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, name));
		}
	}
}
