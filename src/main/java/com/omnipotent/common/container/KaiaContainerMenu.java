package com.omnipotent.common.container;

import com.mojang.logging.LogUtils;
import com.omnipotent.common.backpack.InventoryKaia;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.util.OmniLog;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;

import java.util.List;

/**
 * Container menu for the Kaia multi-page backpack.
 * Slot positions match the original 1.12.2 ContainerKaia exactly.
 *
 * GUI: 240×256 (texture is 256×256, right 16px unused)
 */
public class KaiaContainerMenu extends AbstractContainerMenu {

    private static final Logger LOGGER = LogUtils.getLogger();

    public static final int CRAFT_RESULT = 0;
    static final int CRAFT_MATRIX_START = 1;
    static final int CRAFT_MATRIX_END = 9;
    public  static final int BACKPACK_START = 10;
    static final int BACKPACK_END = 90;
    static final int PLAYER_INV_START = 91;
    static final int PLAYER_HOTBAR_START = 118;
    static final int PLAYER_LAST       = 126;

    // Furnace — 2 slots: input + output (no fuel, instant smelt — port of 1.12.2 SlotFurnaceKaia)
    static final int FURNACE_INPUT  = 127;
    static final int FURNACE_OUTPUT = 128;

    final ItemStack kaiaStack;
    public final InventoryKaia kaiaInventory;
    final TransientCraftingContainer craftMatrix;
    final ResultContainer craftResult;
    private Player player;

    private final SimpleContainer furnaceInput  = new SimpleContainer(1) {
        @Override public int getMaxStackSize() { return kaiaInventory.getMaxStackSize(); }
    };
    private final SimpleContainer furnaceOutput = new SimpleContainer(1) {
        @Override public int getMaxStackSize() { return kaiaInventory.getMaxStackSize(); }
    };

    /**
     * Client constructor — receives server NBT in extraData to avoid stale-state issues.
     * The server writes the Kaia tag via OpenBackpackPacket; we apply it before loadFromNBT
     * so the client always starts from the authoritative server state.
     */
    public KaiaContainerMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, applyServerNbt(findKaia(playerInv), extraData), false);
    }

    /** Apply the server's authoritative NBT tag to the client stack before building the container. */
    private static ItemStack applyServerNbt(ItemStack stack, FriendlyByteBuf buf) {
        try {
            CompoundTag serverTag = buf.readNbt();
            if (serverTag != null && !stack.isEmpty())
                stack.setTag(serverTag);
        } catch (Exception e) {
            LOGGER.warn("[KaiaContainer] Failed to read server NBT from buf: {}", e.getMessage());
        }
        return stack;
    }

    public KaiaContainerMenu(int containerId, Inventory playerInv, ItemStack stack) {
        this(containerId, playerInv, stack, true);
    }

    private KaiaContainerMenu(int containerId, Inventory playerInv, ItemStack stack, boolean serverSide) {
        super(ModMenuTypes.KAIA_CONTAINER.get(), containerId);
        this.kaiaStack = stack;
        this.player = playerInv.player;
        this.kaiaInventory = new InventoryKaia(stack, serverSide);
        this.kaiaInventory.loadFromNBT();

        this.addDataSlot(new DataSlot() {
            @Override public int get() { return kaiaInventory.getCurrentPageIndex(); }
            @Override public void set(int value) { kaiaInventory.setCurrentPage(value); }
        });

        this.craftMatrix = new TransientCraftingContainer(this, 3, 3);
        this.craftResult = new ResultContainer();

        // Restore craft matrix items persisted from previous session
        loadCraftMatrix();

        // Craft result — slot 0, position from 1.12.2
        this.addSlot(new ResultSlot(playerInv.player, craftMatrix, craftResult, 0, 199, 105));

        // Craft matrix 3×3 — slots 1-9, positions from 1.12.2
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 3; col++)
                this.addSlot(new Slot(craftMatrix, col + row * 3, 181 + col * 18, 52 + row * 18));

        // Backpack 9×9 grid — slots 10-90, positions from 1.12.2
        for (int row = 0; row < 9; row++)
            for (int col = 0; col < 9; col++)
                this.addSlot(new KaiaSlot(kaiaInventory, row * 9 + col, col * 18 + 8, row * 18 + 8));

        // Player main inventory — slots 91-117, positions from 1.12.2
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, col * 18 + 8, row * 18 + 174));

        // Player hotbar — slots 118-126, positions from 1.12.2
        for (int col = 0; col < 9; col++)
            this.addSlot(new Slot(playerInv, col, col * 18 + 8, 232));

        // Furnace — 2 slots: input (181,125) + output (199,125); no fuel, smelt is instant
        // Input slot calls trySmelt() on every change via setChanged() override.
        this.addSlot(new KaiaSlot(furnaceInput, 0, 181, 125) {   // FURNACE_INPUT
            @Override public void setChanged() { super.setChanged(); trySmelt(); }
        });
        this.addSlot(new KaiaSlot(furnaceOutput, 0, 199, 125) {  // FURNACE_OUTPUT
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
    }

    private static ItemStack findKaia(Inventory playerInv) {
        for (ItemStack s : playerInv.items)
            if (s.getItem() instanceof Kaia) return s;
        return playerInv.player.getMainHandItem();
    }

    public int getCurrentPage() { return kaiaInventory.getCurrentPageIndex(); }
    public int getMaxPage() { return kaiaInventory.getMaxPage(); }

    /** Called when items arrive externally (e.g. floor-sweep, mining drops) while the GUI is open. */
    public void addItemsExtern(List<ItemStack> drops) {
        kaiaInventory.addItems(drops);
        kaiaInventory.saveToNBT();
        broadcastChanges();
    }

    /**
     * Intercept server→client slot initialization to suppress saveToNBT calls.
     * Without this, each of the 81 backpack slots being initialized from server data
     * would trigger a saveToNBT(), potentially writing server's page-Y items into
     * client's stale page-X and corrupting the multi-page structure.
     */
    // Vanilla override for prev/next — called from old single-int packets
    @Override
    public boolean clickMenuButton(Player player, int dir) {
        return clickMenuButton(player, dir, 0);
    }

    /** Extended version: dir=0/1 prev/next, dir=2 sort, dir=3 jump to extra */
    public boolean clickMenuButton(Player player, int dir, int extra) {
        if (dir == 2) {
            kaiaInventory.sortAllPages();
            kaiaInventory.setCurrentPage(0);
            kaiaInventory.saveToNBT();
            refreshBackpackSlots();
            broadcastChanges();
            return true;
        }
        if (dir == 3) {
            int target = extra;
            if (target >= 0 && target < kaiaInventory.getMaxPage()) {
                kaiaInventory.setCurrentPage(target);
                kaiaInventory.saveToNBT();
                refreshBackpackSlots();
                broadcastChanges();
            }
            return true;
        }

        // dir 0/1: prev/next
        int oldPage = kaiaInventory.getCurrentPageIndex();
        if (dir == 0) kaiaInventory.setCurrentPage(oldPage - 1);
        else if (dir == 1) kaiaInventory.setCurrentPage(oldPage + 1);

        refreshBackpackSlots();
        kaiaInventory.saveToNBT();
        broadcastChanges();
        return true;
    }

    private void refreshBackpackSlots() {
        for (int i = BACKPACK_START; i <= BACKPACK_END; i++) {
            int idx = i - BACKPACK_START;
            this.slots.get(i).set(kaiaInventory.getItem(idx).copy());
        }
    }

    @Override
    public void slotsChanged(Container container) {
        String name = container == craftMatrix ? "craftMatrix"
                    : container == craftResult  ? "craftResult"
                    : container == furnaceInput  ? "furnaceInput"
                    : container == furnaceOutput ? "furnaceOutput"
                    : "backpack/other";
        OmniLog.dev(() -> "slotsChanged: container=" + name);
        super.slotsChanged(container);
        if (container == this.craftMatrix) {
            Level level = this.player.level();
            level.getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, craftMatrix, level)
                .ifPresentOrElse(
                    recipe -> craftResult.setItem(0, recipe.assemble(craftMatrix, level.registryAccess())),
                    () -> craftResult.setItem(0, ItemStack.EMPTY)
                );
        }
        if (container == this.furnaceInput) {
            trySmelt();
        }
    }

    /**
     * Instant smelt — no fuel, no cook time.
     * Port of 1.12.2 SlotFurnaceKaia.onSlotChanged(): places result immediately
     * when input changes. Fuel slot exists in GUI for visual parity but is not consumed.
     */
    private void trySmelt() {
        if (this.player.level().isClientSide) return;
        ItemStack input = furnaceInput.getItem(0);
        if (input.isEmpty()) return;  // guard before log — avoids noise on empty calls

        OmniLog.dev(() -> "trySmelt: input=" + input.getItem().getDescriptionId() + " x" + input.getCount());

        var recipeOpt = this.player.level().getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, furnaceInput, this.player.level());
        if (recipeOpt.isEmpty()) {
            OmniLog.dev(() -> "trySmelt: no smelting recipe for " + input.getItem().getDescriptionId());
            return;
        }

        ItemStack resultOne = recipeOpt.get().getResultItem(this.player.level().registryAccess());
        int inputCount    = input.getCount();
        int newOutput     = resultOne.getCount() * inputCount;
        ItemStack current = furnaceOutput.getItem(0);

        if (!current.isEmpty()) {
            if (!ItemStack.isSameItem(current, resultOne)) return;
            newOutput = current.getCount() + newOutput; // merge into existing
        }

        final int finalOutput = newOutput;
        // Consume entire input stack and produce full output at once
        furnaceInput.setItem(0, ItemStack.EMPTY);
        furnaceOutput.setItem(0, resultOne.copyWithCount(finalOutput));

        OmniLog.dev(() -> "trySmelt: " + inputCount + "x → " + finalOutput + "x "
                + resultOne.getItem().getDescriptionId());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;

        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        OmniLog.dev(() -> "quickMove: slot=" + index + " (" + slotCategory(index) + ")"
                + " item=" + stack.getItem().getDescriptionId() + " x" + stack.getCount());

        if (index == CRAFT_RESULT || index == FURNACE_OUTPUT) {
            if (!moveItemStackTo(stack, BACKPACK_START, FURNACE_INPUT, true))
                return ItemStack.EMPTY;
            slot.onTake(player, stack);
        } else if (index <= BACKPACK_END) {
            if (!moveItemStackTo(stack, PLAYER_INV_START, this.slots.size(), false))
                return ItemStack.EMPTY;
        } else if (index < FURNACE_INPUT) {
            // Player inventory → backpack
            if (!moveItemStackTo(stack, BACKPACK_START, BACKPACK_END + 1, false))
                return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();

        return copy;
    }

    /**
     * Custom moveItemStackTo — uses slot.getMaxStackSize(stack) instead of
     * Math.min(slot limit, item limit). This allows stacks > 64 to merge
     * correctly in the Kaia backpack, matching 1.12.2 behavior.
     */
    @Override
    protected boolean moveItemStackTo(ItemStack stack, int startIndex, int endIndex, boolean reverse) {
        boolean changed = false;
        int i = reverse ? endIndex - 1 : startIndex;

        if (stack.isStackable()) {
            while (!stack.isEmpty()) {
                if (reverse) { if (i < startIndex) break; }
                else { if (i >= endIndex) break; }

                Slot slot = this.slots.get(i);
                ItemStack existing = slot.getItem();
                if (!existing.isEmpty() && ItemStack.isSameItemSameTags(stack, existing)) {
                    int total = existing.getCount() + stack.getCount();
                    // Use slot's item-aware limit (KaiaSlot ignores vanilla item cap)
                    int maxSize = slot.getMaxStackSize(stack);
                    if (total <= maxSize) {
                        stack.setCount(0);
                        existing.setCount(total);
                        slot.setChanged();
                        changed = true;
                    } else if (existing.getCount() < maxSize) {
                        stack.shrink(maxSize - existing.getCount());
                        existing.setCount(maxSize);
                        slot.setChanged();
                        changed = true;
                    }
                }

                if (reverse) --i; else ++i;
            }
        }

        if (!stack.isEmpty()) {
            i = reverse ? endIndex - 1 : startIndex;
            while (true) {
                if (reverse) { if (i < startIndex) break; }
                else { if (i >= endIndex) break; }

                Slot slot = this.slots.get(i);
                if (slot.getItem().isEmpty() && slot.mayPlace(stack)) {
                    int limit = slot.getMaxStackSize(stack);
                    if (stack.getCount() > limit) {
                        slot.setByPlayer(stack.split(limit));
                    } else {
                        slot.setByPlayer(stack.split(stack.getCount()));
                    }
                    slot.setChanged();
                    changed = true;
                    break;
                }

                if (reverse) --i; else ++i;
            }
        }

        return changed;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        // Always allow pick-all for backpack slots — matching 1.12.2 behavior
        return slot.container != this.craftResult;
    }

    /**
     * Override PICKUP_ALL (double-click collect) to use 200M limit instead of vanilla 64.
     * doClick() is private in AbstractContainerMenu so we intercept at the clicked() level.
     * Matches the original 1.12.2 ContainerKaia behavior exactly.
     */
    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        String slotInfo = slotId >= 0 && slotId < slots.size()
                ? "slot=" + slotId + "(" + slotCategory(slotId) + ")"
                  + " item=" + (slots.get(slotId).hasItem()
                        ? slots.get(slotId).getItem().getDescriptionId() + "x" + slots.get(slotId).getItem().getCount()
                        : "empty")
                : "slot=" + slotId + "(outside)";
        String carriedStr = getCarried().isEmpty() ? "empty" : getCarried().getItem().getDescriptionId() + "x" + getCarried().getCount();
        OmniLog.dev(() -> "clicked: " + slotInfo + " btn=" + button + " type=" + clickType + " carried=" + carriedStr);

        if (clickType == ClickType.PICKUP_ALL && button == 0 && slotId >= 0 && slotId < this.slots.size()) {
            Slot targetSlot = this.slots.get(slotId);
            ItemStack carried = this.getCarried();
            boolean slotBlocked = targetSlot.hasItem() ? !targetSlot.mayPickup(player) : true;
            if (!carried.isEmpty() && slotBlocked) {
                int maxCount = kaiaInventory.getMaxStackSize(); // 200M
                // Pass 0 = partial stacks first, pass 1 = full stacks
                for (int pass = 0; pass <= 1; ++pass) {
                    for (Slot candidate : this.slots) {
                        if (carried.getCount() >= maxCount) break;
                        if (!candidate.hasItem()) continue;
                        if (!candidate.mayPickup(player)) continue;
                        if (!canTakeItemForPickAll(carried, candidate)) continue;
                        ItemStack candidateItem = candidate.getItem();
                        if (!ItemStack.isSameItemSameTags(carried, candidateItem)) continue;
                        // Pass 0: skip slots already at their slot limit
                        if (pass == 0 && candidateItem.getCount() >= candidate.getMaxStackSize(candidateItem)) continue;
                        int toTake = Math.min(maxCount - carried.getCount(), candidateItem.getCount());
                        carried.grow(candidate.safeTake(toTake, toTake, player).getCount());
                    }
                }
                this.setCarried(carried);
                this.broadcastChanges();
                return;
            }
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public boolean stillValid(Player player) {
        return !kaiaStack.isEmpty() && kaiaStack.getItem() instanceof Kaia;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide) {
            kaiaInventory.saveToNBT();
            saveCraftMatrix();
            // Return furnace items to player or drop on ground
            clearContainer(player, furnaceInput);
            clearContainer(player, furnaceOutput);
        }
    }

    // ====================================================================
    // Craft matrix persistence
    // ====================================================================

    private static final String CRAFT_MATRIX_KEY = "CraftMatrix";

    /** Save the 9 craft slots into the Kaia stack's NBT under "CraftMatrix". */
    private void saveCraftMatrix() {
        ListTag items = new ListTag();
        for (int i = 0; i < craftMatrix.getContainerSize(); i++) {
            ItemStack stack = craftMatrix.getItem(i);
            if (!stack.isEmpty()) {
                CompoundTag slotTag = new CompoundTag();
                slotTag.putByte("Slot", (byte) i);
                stack.save(slotTag);
                items.add(slotTag);
            }
        }
        CompoundTag root = kaiaStack.getOrCreateTag();
        if (!items.isEmpty()) {
            root.put(CRAFT_MATRIX_KEY, items);
        } else {
            root.remove(CRAFT_MATRIX_KEY);
        }
    }

    /** Human-readable slot category for debug logs. */
    public String slotCategory(int id) {
        if (id == CRAFT_RESULT)    return "craft_result";
        if (id <= CRAFT_MATRIX_END) return "craft[" + (id - CRAFT_MATRIX_START) + "]";
        if (id <= BACKPACK_END)    return "bp[" + (id - BACKPACK_START) + "]";
        if (id < PLAYER_HOTBAR_START) return "inv[" + (id - PLAYER_INV_START) + "]";
        if (id <= PLAYER_LAST)    return "hotbar[" + (id - PLAYER_HOTBAR_START) + "]";
        if (id == FURNACE_INPUT)  return "furnace_in";
        if (id == FURNACE_OUTPUT) return "furnace_out";
        return "unknown";
    }

    /**
     * Dumps all slot IDs with screen-relative positions and categories.
     * Called once from KaiaBackpackScreen.init() for layout debugging.
     */
    public void dumpSlotMap() {
        if (!OmniLog.DEV) return;
        StringBuilder sb = new StringBuilder("SlotMap (total=" + slots.size() + "):\n");
        for (int i = 0; i < slots.size(); i++) {
            Slot s = slots.get(i);
            sb.append(String.format("  [%3d] %-20s x=%-4d y=%-4d item=%s\n",
                    i, slotCategory(i), s.x, s.y,
                    s.hasItem() ? s.getItem().getItem().getDescriptionId() + "x" + s.getItem().getCount() : "-"));
        }
        OmniLog.dev(sb::toString);
    }

    /** Restore craft matrix items from NBT saved in a previous session. */
    private void loadCraftMatrix() {
        CompoundTag root = kaiaStack.getTag();
        if (root == null || !root.contains(CRAFT_MATRIX_KEY, Tag.TAG_LIST)) return;
        ListTag items = root.getList(CRAFT_MATRIX_KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) {
            CompoundTag slotTag = items.getCompound(i);
            int slot = slotTag.getByte("Slot") & 255;
            if (slot < craftMatrix.getContainerSize()) {
                craftMatrix.setItem(slot, ItemStack.of(slotTag));
            }
        }
    }
}
