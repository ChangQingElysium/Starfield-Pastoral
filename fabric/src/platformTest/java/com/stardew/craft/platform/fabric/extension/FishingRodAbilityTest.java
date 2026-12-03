package com.stardew.craft.platform.fabric.extension;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stardew.craft.item.tool.FishingRodItem;
import com.stardew.craft.platform.mixin.extension.mixin.FishingRodAbilityMixin;
import java.io.InputStreamReader;
import java.util.Arrays;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

class FishingRodAbilityTest {
    @BeforeAll static void bootstrap() { SharedConstants.tryDetectVersion(); Bootstrap.bootStrap(); }

    @Test void eachRealModRodTierIsAcceptedAlthoughItIsNotTheVanillaItem() throws Exception {
        for (var tier : FishingRodItem.RodTier.values()) {
            var rod = allocate(Rod.class); var field = FishingRodItem.class.getDeclaredField("tier"); field.setAccessible(true); field.set(rod, tier);
            var stack = new ItemStack(rod);
            assertFalse(stack.is(Items.FISHING_ROD), "The native item-identity check must reproduce the reported rejection");
            assertTrue(canKeepFishing(stack), tier.toString());
        }
        assertTrue(canKeepFishing(new ItemStack(Items.FISHING_ROD)));
    }

    @Test void emptyOrOrdinaryItemsAreRejectedAndProvidersMayOptInOrOut() throws Exception {
        assertFalse(canKeepFishing(ItemStack.EMPTY)); assertFalse(canKeepFishing(new ItemStack(Items.STICK)));
        assertFalse(canKeepFishing(new ItemStack(allocate(RejectingRod.class))));
        assertTrue(canKeepFishing(new ItemStack(allocate(GrantedItem.class))));
    }

    @Test void preservesAcceptanceFromOtherWrappers() throws Exception {
        var stack = new ItemStack(Items.STICK);
        assertTrue(canKeepFishing(stack, args -> {
            assertSame(stack, args[0]);
            assertSame(Items.FISHING_ROD, args[1]);
            return true;
        }));
    }

    @Test void registeredPatchOnlyReplacesTheTwoRodChecksAndLeavesOwnerSafetyGuardsNative() throws Exception {
        try (var input = getClass().getClassLoader().getResourceAsStream("stardewcraft.fabric.mixins.json")) {
            assertNotNull(input); var config = JsonParser.parseReader(new InputStreamReader(input)).getAsJsonObject();
            assertTrue(config.getAsJsonArray("mixins").asList().stream().anyMatch(value -> value.getAsString().equals("extension.mixin.FishingRodAbilityMixin")));
        }
        var handler = FishingRodAbilityMixin.class.getDeclaredMethod("stardewcraft$canKeepFishing", ItemStack.class, Item.class, Operation.class);
        var wrapper = handler.getAnnotation(WrapOperation.class);
        assertEquals(2, wrapper.require());
        assertArrayEquals(new String[]{"shouldStopFishing"}, wrapper.method());
        var nativeType = new ClassNode();
        try (var input = getClass().getClassLoader().getResourceAsStream("net/minecraft/world/entity/projectile/FishingHook.class")) { assertNotNull(input); new ClassReader(input).accept(nativeType, 0); }
        var method = nativeType.methods.stream().filter(m -> m.name.equals("shouldStopFishing")).findFirst().orElseThrow();
        var calls = Arrays.stream(method.instructions.toArray()).filter(MethodInsnNode.class::isInstance).map(MethodInsnNode.class::cast).toList();
        assertEquals(2, calls.stream().filter(call -> call.owner.equals("net/minecraft/world/item/ItemStack") && call.name.equals("is")).count());
        for (String name : new String[]{"isRemoved", "isAlive", "distanceToSqr", "discard"}) assertTrue(calls.stream().anyMatch(call -> call.name.equals(name)), name);
    }

    private static boolean canKeepFishing(ItemStack stack) throws Exception {
        return canKeepFishing(stack, args -> ((ItemStack) args[0]).is((Item) args[1]));
    }
    private static boolean canKeepFishing(ItemStack stack, Operation<Boolean> original) throws Exception {
        var method = FishingRodAbilityMixin.class.getDeclaredMethod("stardewcraft$canKeepFishing", ItemStack.class, Item.class, Operation.class);
        method.setAccessible(true); return (boolean) method.invoke(new Patch(), stack, Items.FISHING_ROD, original);
    }
    private static <T> T allocate(Class<T> type) throws Exception {
        var allocator = Class.forName("sun.misc.Unsafe"); var field = allocator.getDeclaredField("theUnsafe"); field.setAccessible(true);
        return type.cast(allocator.getMethod("allocateInstance", Class.class).invoke(field.get(null), type));
    }
    private static final class Patch extends FishingRodAbilityMixin { }
    private static class Rod extends FishingRodItem {
        private Rod() { super(RodTier.BAMBOO_POLE, new Item.Properties()); }
        @Override public DataComponentMap components() { return Items.FISHING_ROD.components(); }
    }
    private static final class RejectingRod extends Rod {
        @Override public boolean canPerformAction(ItemStack stack, ItemAbility ability) { return false; }
    }
    private static final class GrantedItem extends Item implements ItemAbilityProvider {
        private GrantedItem() { super(new Item.Properties()); }
        @Override public DataComponentMap components() { return Items.STICK.components(); }
        @Override public boolean canPerformAction(ItemStack stack, ItemAbility ability) { return ability == ItemAbilities.FISHING_ROD_CAST; }
    }
}
