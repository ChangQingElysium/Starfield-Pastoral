package com.stardew.craft.api.v1.building;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.item.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import java.util.*;
import java.util.function.Supplier;

/** Runtime bindings complement data/<namespace>/farm_building_prefabs/<family>.json. */
public final class StardewBuildingFamilies {
    private static final Map<ResourceLocation,Binding> REGISTERED=new java.util.concurrent.ConcurrentHashMap<>();
    private StardewBuildingFamilies(){}
    public record Display(String nameKey,ResourceLocation texture,int width,int height){
        public Display {Objects.requireNonNull(nameKey);Objects.requireNonNull(texture);if(width<1||height<1)throw new IllegalArgumentException("Invalid building artwork dimensions");}
    }
    public record Binding(Supplier<? extends Block> manager,Supplier<? extends Item> blueprint,
                          Map<Integer,Supplier<? extends Item>> upgrades,Map<Integer,Display> displays){
        public Binding{Objects.requireNonNull(manager);Objects.requireNonNull(blueprint);upgrades=Map.copyOf(upgrades);displays=Map.copyOf(displays);}
    }
    public static void register(ResourceLocation family,Binding binding){
        Objects.requireNonNull(family);Objects.requireNonNull(binding);
        if(builtin(family)!=null||REGISTERED.putIfAbsent(family,binding)!=null)throw new IllegalStateException("Duplicate building family "+family);
    }
    public static Optional<Binding> find(ResourceLocation family){
        Binding binding=REGISTERED.get(family);return Optional.ofNullable(binding==null?builtin(family):binding);
    }
    public static net.minecraft.network.chat.MutableComponent title(ResourceLocation family,int tier){
        if (family.getNamespace().equals("stardewcraft") && (tier == 2 || tier == 3)
                && (family.getPath().equals("coop") || family.getPath().equals("barn"))) {
            return net.minecraft.network.chat.Component.translatable("building.stardewcraft." + family.getPath() + "_" + tier);
        }
        var display=find(family).map(b->b.displays().get(tier)).orElse(null);
        return display!=null?net.minecraft.network.chat.Component.translatable(display.nameKey()):family.getNamespace().equals("stardewcraft")?net.minecraft.network.chat.Component.translatable("stardewcraft.manager.building."+family.getPath()):net.minecraft.network.chat.Component.literal(family.toString());
    }
    public static Item managerItem(ResourceLocation family,Item.Properties properties){
        return new com.stardew.craft.building.runtime.BuildingManagerItem(family,properties);
    }
    public static Item blueprintItem(ResourceLocation family,Item.Properties properties){
        return new com.stardew.craft.building.runtime.BuildingBlueprintItem(family,properties);
    }
    public static Item upgradeItem(ResourceLocation family,int tier,Item.Properties properties){
        return new com.stardew.craft.building.runtime.BuildingUpgradePermitItem(family,tier,properties);
    }
    public static boolean openManager(net.minecraft.server.level.ServerPlayer player,net.minecraft.core.BlockPos pos){
        return com.stardew.craft.building.runtime.BuildingManagerInteraction.open(player,pos);
    }
    private static Binding builtin(ResourceLocation id){
        if(!id.getNamespace().equals("stardewcraft"))return null;
        if (com.stardew.craft.building.runtime.UtilityBuildings.authoredCabin(id)) {
            String name = id.getPath();
            var displays = new HashMap<Integer,Display>();
            for (int i=0;i<3;i++) displays.put(i+1,new Display("stardewcraft.manager.building."+name,
                    id.withPath("textures/gui/robin_buildings/"+name+"_"+i+".png"),80,112));
            return new Binding(ModBlocks.CABIN_MANAGER,ModItems.CABIN_STYLE_BLUEPRINTS.get(name.substring("cabin_".length())),Map.of(),displays);
        }
        return switch(id.getPath()){
            case "coop" -> new Binding(ModBlocks.COOP_MANAGER,ModItems.COOP_BLUEPRINT,Map.of(2,ModItems.COOP_UPGRADE_2_PERMIT,3,ModItems.COOP_UPGRADE_3_PERMIT),Map.of());
            case "barn" -> new Binding(ModBlocks.BARN_MANAGER,ModItems.BARN_BLUEPRINT,Map.of(2,ModItems.BARN_UPGRADE_2_PERMIT,3,ModItems.BARN_UPGRADE_3_PERMIT),Map.of());
            case "cabin" -> new Binding(ModBlocks.CABIN_MANAGER, ModItems.CABIN_BLUEPRINT, Map.of(), Map.of(1,
                    new Display("stardewcraft.manager.building.cabin", ResourceLocation.parse("stardewcraft:textures/gui/robin_buildings/cabin.png"), 80, 112)));
            case "slime_hutch" -> new Binding(ModBlocks.SLIME_HUTCH_MANAGER, ModItems.SLIME_HUTCH_BLUEPRINT, Map.of(), Map.of(1,
                    new Display("stardewcraft.manager.building.slime_hutch", id.withPath("textures/gui/robin_buildings/slime_hutch.png"), 112, 112)));
            case "stable" -> new Binding(ModBlocks.STABLE_MANAGER, ModItems.STABLE_BLUEPRINT, Map.of(), Map.of(1,
                    new Display("stardewcraft.manager.building.stable", ResourceLocation.parse("stardewcraft:textures/gui/robin_buildings/stable.png"), 64, 96)));
            case "fish_pond" -> new Binding(ModBlocks.FISH_POND_MANAGER,ModItems.FISH_POND_BLUEPRINT,Map.of(),Map.of());
            case "greenhouse" -> new Binding(ModBlocks.GREENHOUSE_MANAGER,ModItems.GREENHOUSE_BLUEPRINT,Map.of(),Map.of());
            case "silo" -> new Binding(ModBlocks.SILO_MANAGER,ModItems.SILO_BLUEPRINT,Map.of(),Map.of());
            case "pet_bowl_wood" -> new Binding(ModBlocks.PET_BOWL_WOOD,ModItems.PET_BOWL_WOOD_MOVE,Map.of(),Map.of());
            case "pet_bowl_stone" -> new Binding(ModBlocks.PET_BOWL_STONE,ModItems.PET_BOWL_STONE_MOVE,Map.of(),Map.of());
            case "pet_bowl_hay" -> new Binding(ModBlocks.PET_BOWL_HAY,ModItems.PET_BOWL_HAY_MOVE,Map.of(),Map.of());
            default -> null;
        };
    }
}
