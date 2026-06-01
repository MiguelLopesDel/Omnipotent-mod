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
 * Layout:
 *   - Player hotbar: 9 slots (bottom)
 *   - Player inventory: 27 slots (above hotbar)
 *   - Backpack page: 9×9 = 81 slots
 *   - Crafting matrix: 3×3
 *   - Crafting result: 1
 */
public class KaiaContainerMenu extends AbstractContainerMenu {

    static final int HOTBAR_START = 0;
    static final int MAIN_START = 9;
    static final int PLAYER_END = 35;
    static final int BACKPACK_START = 36;
    static final int BACKPACK_END = 116;
    static final int CRAFT_START = 117;
    static final int CRAFT_RESULT = 126;

    private final ItemStack kaiaStack;
    private final InventoryKaia kaiaInventory;
    final TransientCraftingContainer craftMatrix;
    final ResultContainer craftResult;

    // IForgeMenuType factory — called on both sides
    public KaiaContainerMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, findKaia(playerInv));
    }

    public KaiaContainerMenu(int containerId, Inventory playerInv, ItemStack stack) {
        super(ModMenuTypes.KAIA_CONTAINER.get(), containerId);
        this.kaiaStack = stack;
        this.kaiaInventory = new InventoryKaia(stack);
        this.kaiaInventory.loadFromNBT();

        this.craftMatrix = new TransientCraftingContainer(this, 3, 3);
        this.craftResult = new ResultContainer();

        // Player hotbar (row at bottom)
        for (int col = 0; col < 9; col++)
            this.addSlot(new Slot(playerInv, col, 44 + col * 18, 238));

        // Player main inventory (3 rows)
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 44 + col * 18, 180 + row * 18));

        // Backpack — 9×9 grid
        for (int row = 0; row < 9; row++)
            for (int col = 0; col < 9; col++)
                this.addSlot(new Slot(kaiaInventory, col + row * 9, 44 + col * 18, 8 + row * 18));

        // Crafting matrix 3×3
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 3; col++)
                this.addSlot(new Slot(craftMatrix, col + row * 3, 5 + col * 18, 8 + row * 18));

        // Crafting result
        this.addSlot(new ResultSlot(playerInv.player, craftMatrix, craftResult, 0, 63, 26));
    }

    private static ItemStack findKaia(Inventory playerInv) {
        for (ItemStack s : playerInv.items)
            if (s.getItem() instanceof Kaia) return s;
        return playerInv.player.getMainHandItem();
    }

    public int getCurrentPage() { return kaiaInventory.getCurrentPageIndex(); }
    public int getMaxPage() { return kaiaInventory.getMaxPage(); }
    public InventoryKaia getKaiaInventory() { return kaiaInventory; }

    // Page flip via clickMenuButton (server-side)
    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (buttonId == 0) // prev
            kaiaInventory.setCurrentPage(kaiaInventory.getCurrentPageIndex() - 1);
        else if (buttonId == 1) // next
            kaiaInventory.setCurrentPage(kaiaInventory.getCurrentPageIndex() + 1);
        kaiaInventory.saveToNBT();
        broadcastChanges();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;

        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        // Craft result → player inventory
        if (index == CRAFT_RESULT) {
            if (!moveItemStackTo(stack, HOTBAR_START, PLAYER_END + 1, true))
                return ItemStack.EMPTY;
            slot.onTake(player, stack);
        }
        // Player → backpack
        else if (index <= PLAYER_END) {
            if (!moveItemStackTo(stack, BACKPACK_START, BACKPACK_END + 1, false))
                return ItemStack.EMPTY;
        }
        // Backpack / crafting → player
        else {
            if (!moveItemStackTo(stack, HOTBAR_START, PLAYER_END + 1, false))
                return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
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
        clearContainer(player, craftMatrix);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != craftResult && super.canTakeItemForPickAll(stack, slot);
    }
}
