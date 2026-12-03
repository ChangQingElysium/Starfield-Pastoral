package com.stardew.craft.npc.runtime;

import com.stardew.craft.item.quality.QualityHelper;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static com.stardew.craft.npc.runtime.NpcInteractionService.GiftTaste.*;
import static com.stardew.craft.npc.runtime.NpcInteractionService.giftFriendshipDelta;
import static org.junit.jupiter.api.Assertions.*;

class NpcGiftParityTest {
    @BeforeAll
    static void initializeItems() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void weeklyAndBirthdayGiftsUseActualStackQualityOnlyForLikedAndLovedGifts() {
        ItemStack gift = new ItemStack(Items.APPLE);
        float[] factors = {1F, 1.1F, 1.25F, 1.5F};
        for (int quality = 0; quality < factors.length; quality++) {
            QualityHelper.setQuality(gift, quality);
            for (int occasion : new int[]{1, 5, 8}) {
                assertEquals((int)(80 * occasion * factors[quality]), giftFriendshipDelta(gift, LOVED, occasion));
                assertEquals((int)(45 * occasion * factors[quality]), giftFriendshipDelta(gift, LIKED, occasion));
                assertEquals(20 * occasion, giftFriendshipDelta(gift, NEUTRAL, occasion));
                assertEquals(-20 * occasion, giftFriendshipDelta(gift, DISLIKED, occasion));
                assertEquals(-40 * occasion, giftFriendshipDelta(gift, HATED, occasion));
            }
        }
        CompoundTag legacy = new CompoundTag();
        legacy.putInt("StardewQuality", 4);
        gift.set(DataComponents.CUSTOM_DATA, CustomData.of(legacy));
        assertEquals(120, giftFriendshipDelta(gift, LOVED, 1));
    }

    @Test
    void teaHasItsOwnGiftValueAndCap() {
        ItemStack tea = new ItemStack(BuiltInRegistries.ITEM.getOptional(
                ResourceLocation.fromNamespaceAndPath("stardewcraft", "stardrop_tea")).orElseThrow());
        assertEquals(250, giftFriendshipDelta(tea, LOVED, 1));
        assertEquals(750, giftFriendshipDelta(tea, LOVED, 5));
        assertEquals(750, giftFriendshipDelta(tea, LOVED, 8));
    }

    @Test
    void samUsesObjectExceptionsBeforeCategoryTaste() {
        assertEquals(VanillaGiftTasteResolver.Taste.HATED,
                VanillaGiftTasteResolver.resolve(new ItemStack(Items.RED_MUSHROOM), "sam").taste());
        assertEquals(VanillaGiftTasteResolver.Taste.DISLIKED,
                VanillaGiftTasteResolver.resolve(new ItemStack(Items.CLAY), "sam").taste());
    }

    @Test
    void jodiUsesHerOwnFavoritesAndTheUniversalRedMushroomException() {
        assertEquals(VanillaGiftTasteResolver.Taste.LOVED,
                VanillaGiftTasteResolver.resolve(new ItemStack(Items.DIAMOND), "jodi").taste());
        assertEquals(VanillaGiftTasteResolver.Taste.HATED,
                VanillaGiftTasteResolver.resolve(new ItemStack(Items.RED_MUSHROOM), "jodi").taste());
    }

    @Test
    void sewerVisitCanBeMentionedOncePerFarmerAndSurvivesReload() {
        NpcDialogueEventData events = new NpcDialogueEventData();
        UUID visitor = UUID.randomUUID();
        UUID otherFarmer = UUID.randomUUID();
        String topic = "firstVisit_Sewer";
        assertTrue(events.activate(visitor, topic));
        assertEquals(List.of(topic), events.activeKeys(visitor, "sam"));
        assertTrue(events.activeKeys(otherFarmer, "sam").isEmpty());
        events.markConsumed(visitor, "sam", topic);
        assertFalse(events.activeKeys(visitor, "sam").contains(topic));
        NpcDialogueEventData restored = NpcDialogueEventData.load(events.save(new CompoundTag(), null), null);
        for (int day = 0; day < 7; day++) restored.onNewDay();
        assertFalse(restored.activate(visitor, topic));
        assertTrue(restored.activate(otherFarmer, topic));
    }
}
