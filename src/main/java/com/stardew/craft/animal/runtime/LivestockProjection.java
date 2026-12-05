package com.stardew.craft.animal.runtime;

import com.stardew.craft.mixin.ServerLevelEntityManagerAccessor;
import net.minecraft.server.level.ServerLevel;
import java.util.UUID;
import net.minecraft.world.entity.PathfinderMob;
import com.stardew.craft.entity.animal.BaseCoopAnimalEntity;

public final class LivestockProjection {
    private LivestockProjection(){}

    // getEntity only sees accessible sections. The vanilla UUID index also covers hidden
    // entities during unload. Check before constructing a replacement, just as vanilla
    // tryAddFreshEntityWithPassengers checks before insertion. No chunk tickets are needed.
    static boolean alreadyPresent(ServerLevel level, UUID id) {
        return ((ServerLevelEntityManagerAccessor) level).stardewcraft$entityManager().isLoaded(id);
    }

    public static PathfinderMob create(ServerLevel level,LivestockRecord animal){
        var type=projectionType(animal.species());if(type==null)return null;
        var entity=type.create(level);
        if(entity instanceof LivestockEntity builtin)return animal.species().builtinAsset()?builtin:null;
        if(entity instanceof BaseCoopAnimalEntity addon){addon.bindLivestockProjection();return addon;}
        return null;
    }
    private static net.minecraft.world.entity.EntityType<?> projectionType(LivestockSpecies species){
        var type=species.entityType();if(type==null || !species.builtinAsset()) return type;
        var key=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type);
        // A coat can have its own rig while sharing a registered entity type. Only
        // replace the shipped type, so addon overrides still use their own entity.
        String baseType = switch (species.definitionId()) {
            case "brown_chicken", "blue_chicken" -> "white_chicken";
            case "brown_cow" -> "cow";
            default -> species.definitionId();
        };
        boolean builtIn = key.getNamespace().equals("stardewcraft") && key.getPath().equals(baseType);
        return builtIn ? com.stardew.craft.entity.ModEntities.LIVESTOCK_ANIMAL.get() : type;
    }
    public static boolean matches(PathfinderMob entity,LivestockRecord record){return entity.getType()==projectionType(record.species());}
    public static boolean supported(ServerLevel level,LivestockSpecies species){
        var type=projectionType(species);if(type==null)return false;var candidate=type.create(level);
        return candidate instanceof LivestockEntity&&species.builtinAsset()||candidate instanceof BaseCoopAnimalEntity;
    }
    public static void refresh(PathfinderMob entity,LivestockRecord record){
        if(entity instanceof LivestockEntity builtin)builtin.refresh(record);
        else if(entity instanceof BaseCoopAnimalEntity addon){
            addon.bindLivestockProjection();addon.setManagedAnimalType(record.species().definitionId());
            addon.setAge(record.baby()?-24000:0);addon.setCustomName(net.minecraft.network.chat.Component.literal(record.name()));
        }
    }
}
