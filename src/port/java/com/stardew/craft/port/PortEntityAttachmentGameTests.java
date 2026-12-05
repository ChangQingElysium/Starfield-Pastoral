package com.stardew.craft.port;

import com.stardew.craft.StardewCraft;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(StardewCraft.MODID)
@PrefixGameTestTemplate(false)
public final class PortEntityAttachmentGameTests {
    @GameTest(templateNamespace = "stardewcraft_port_dump", template = "empty")
    public static void droppedItemRetainsFestivalExpiryStamp(GameTestHelper helper) {
        var level = helper.getLevel();
        var drop = new ItemEntity(level, 0, 0, 0, new ItemStack(Items.CARROT));
        helper.assertTrue(drop.getCapability(PortAttachments.STORE).isPresent(),
                "An item spawned after the festival must accept its expiry stamp");

        var data = drop.saveWithoutId(new CompoundTag());
        var capabilities = data.getCompound("ForgeCaps");
        var attachments = new CompoundTag();
        attachments.putInt("stardewcraft:calico_eggs_expired_through", 17);
        capabilities.put("stardewcraft:attachments", attachments);
        data.put("ForgeCaps", capabilities);
        var restored = new ItemEntity(level, 0, 0, 0, ItemStack.EMPTY);
        restored.load(data);
        var saved = restored.saveWithoutId(new CompoundTag()).getCompound("ForgeCaps");
        helper.assertTrue(restored.getItem().is(Items.CARROT)
                && saved.getCompound("stardewcraft:attachments").getInt("stardewcraft:calico_eggs_expired_through") == 17,
                "Saving the restored drop must retain its contents and the last processed festival");
        helper.succeed();
    }
}
