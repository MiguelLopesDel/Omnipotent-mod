package com.omnipotent.common.container;

import com.omnipotent.common.backpack.InventoryKaia;
import com.omnipotent.common.item.Kaia;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/**
 * Container menu for the Kaia multi-page backpack.
 *
 * Slot layout (matches 256×256 texture):
 *   Backpack 9×9 grid — slots 0-80   (x=8,  y=8)
 *   Player hotbar    — slots 81-89  (x=8,  y=230)
 *   Player inventory — slots 90-116 (x=8,  y=172)
 */
public class KaiaContainerMenu extends AbstractContainerMenu {

    static final int BACKPACK_START = 0;
    static final int BACKPACK_END = 80;
    static final int PLAYER_HOTBAR_START = 81;
    static final int PLAYER_INV_START = 90;

    private final ItemStack kaiaStack;
    final InventoryKaia kaiaInventory;

    // IForgeMenuType factory
    public KaiaContainerMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, findKaia(playerInv));
    }

    public KaiaContainerMenu(int containerId, Inventory playerInv, ItemStack stack) {
        super(ModMenuTypes.KAIA_CONTAINER.get(), containerId);
        this.kaiaStack = stack;
        this.kaiaInventory = new InventoryKaia(stack);
        this.kaiaInventory.loadFromNBT();

        // Backpack — 9×9 grid, starts at GUI position (8, 8)
        for (int row = 0; row < 9; row++)
            for (int col = 0; col < 9; col++)
                this.addSlot(new Slot(kaiaInventory, col + row * 9, 8 + col * 18, 8 + row * 18));

        // Player hotbar (bottom row)
        for (int col = 0; col < 9; col++)
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 230));

        // Player main inventory (3 rows above hotbar)
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 172 + row * 18));
    }

    private static ItemStack findKaia(Inventory playerInv) {
        for (ItemStack s : playerInv.items)
            if (s.getItem() instanceof Kaia) return s;
        return playerInv.player.getMainHandItem();
    }

    public int getCurrentPage() { return kaiaInventory.getCurrentPageIndex(); }
    public int getMaxPage() { return kaiaInventory.getMaxPage(); }

    @Override
    public boolean clickMenuButton(Player player, int dir) {
        if (dir == 0)
            kaiaInventory.setCurrentPage(kaiaInventory.getCurrentPageIndex() - 1);
        else if (dir == 1)
            kaiaInventory.setCurrentPage(kaiaInventory.getCurrentPageIndex() + 1);
        kaiaInventory.saveToNBT();
        broadcastChanges();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;

        ItemStack source = slot.getItem();
        ItemStack copy = source.copy();

        if (index <= BACKPACK_END) {
            // Backpack → player
            if (!moveItemStackTo(source, PLAYER_HOTBAR_START, this.slots.size(), false))
                return ItemStack.EMPTY;
        } else {
            // Player → backpack
            if (!moveItemStackTo(source, BACKPACK_START, BACKPACK_END + 1, false))
                return ItemStack.EMPTY;
        }

        if (source.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();

        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return !kaiaStack.isEmpty() && kaiaStack.getItem() instanceof Kaia;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        kaiaInventory.saveToNBT();
    }
}
