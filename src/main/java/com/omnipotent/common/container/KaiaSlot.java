package com.omnipotent.common.container;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Slot for Kaia backpack — ignores the item's own max stack size,
 * using only the container's limit (from maxCountSlot NBT).
 * This allows stacks larger than 64 in the backpack.
 */
public class KaiaSlot extends Slot {

    public KaiaSlot(Container container, int index, int x, int y) {
        super(container, index, x, y);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        // Use ONLY the container limit, ignore the item's vanilla max (64)
        return this.container.getMaxStackSize();
    }
}
