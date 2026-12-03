package com.stardew.craft.communitycenter.menu;

import com.stardew.craft.communitycenter.block.VaultSafeBlockEntity;
import com.stardew.craft.menu.ModMenuTypes;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Vanilla three-row layout with the same container restriction on client and server. */
public final class VaultSafeMenu extends ChestMenu {
    public VaultSafeMenu(int id,Inventory inv) { this(id,inv,new SimpleContainer(27)); }
    public VaultSafeMenu(int id,Inventory inv,Container container) {
        super(ModMenuTypes.VAULT_SAFE.get(),id,inv,container,3);
        for(int i=0;i<27;i++) {
            final int index=i;
            var restricted=new Slot(container,i,8+(i%9)*18,18+(i/9)*18) {
                @Override public boolean mayPlace(ItemStack stack) { return container.canPlaceItem(index,stack)&&VaultSafeBlockEntity.accepts(stack); }
            };
            restricted.index=i;slots.set(i,restricted);
        }
    }
}
