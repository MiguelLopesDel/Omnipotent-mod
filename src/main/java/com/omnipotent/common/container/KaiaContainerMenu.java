package com.omnipotent.common.container;

import com.mojang.logging.LogUtils;
import com.omnipotent.common.backpack.InventoryKaia;
import com.omnipotent.common.item.Kaia;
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

    // Furnace — 3 slots below craft area
    static final int FURNACE_FUEL   = 127;
    static final int FURNACE_INPUT  = 128;
    static final int FURNACE_OUTPUT = 129;
    static final int FURNACE_SLOTS  = 3;

    final ItemStack kaiaStack;
    public final InventoryKaia kaiaInventory;
    final TransientCraftingContainer craftMatrix;
    final ResultContainer craftResult;
    private Player player;

    // Furnace state (server-side)
    private final SimpleContainer furnaceFuel   = new SimpleContainer(1);
    private final SimpleContainer furnaceInput  = new SimpleContainer(1);
    private final SimpleContainer furnaceOutput = new SimpleContainer(1);
    private int burnTime;
    private int cookTime;
    private int cookTotalTime = 200; // smelt tick duration

    /**
     * Client constructor — receives server NBT in extraData to avoid stale-state issues.
     * The server writes the Kaia tag via OpenBackpackPacket; we apply it before loadFromNBT
     * so the client always starts from the authoritative server state.
     */
    public KaiaContainerMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, applyServerNbt(findKaia(playerInv), extraData), false);
        LOGGER.info("[KaiaContainer] CLIENT constructor — containerId={} page={}",
                containerId, kaiaInventory.getCurrentPageIndex());
    }

    /** Apply the server's authoritative NBT tag to the client stack before building the container. */
    private static ItemStack applyServerNbt(ItemStack stack, FriendlyByteBuf buf) {
        try {
            CompoundTag serverTag = buf.readNbt();
            if (serverTag != null && !stack.isEmpty()) {
                stack.setTag(serverTag);
                LOGGER.info("[KaiaContainer] Applied server NBT to client stack (CurPage={})",
                        serverTag.contains("Pages") ? serverTag.getCompound("Pages").getInt("CurPage") : "?");
            }
        } catch (Exception e) {
            LOGGER.warn("[KaiaContainer] Failed to read server NBT from buf: {}", e.getMessage());
        }
        return stack;
    }

    public KaiaContainerMenu(int containerId, Inventory playerInv, ItemStack stack) {
        this(containerId, playerInv, stack, true);
        LOGGER.info("[KaiaContainer] SERVER constructor — containerId={} page={} pages={}",
                containerId, kaiaInventory.getCurrentPageIndex(), kaiaInventory.getLoadedPageCount());
    }

    private KaiaContainerMenu(int containerId, Inventory playerInv, ItemStack stack, boolean serverSide) {
        super(ModMenuTypes.KAIA_CONTAINER.get(), containerId);
        this.kaiaStack = stack;
        this.player = playerInv.player;
        this.kaiaInventory = new InventoryKaia(stack, serverSide);
        this.kaiaInventory.loadFromNBT();

        this.addDataSlot(new DataSlot() {
            @Override public int get() { return kaiaInventory.getCurrentPageIndex(); }
            @Override public void set(int value) {
                LOGGER.info("[KaiaContainer] DataSlot page sync: {} -> {}", kaiaInventory.getCurrentPageIndex(), value);
                kaiaInventory.setCurrentPage(value);
            }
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

        // Furnace — 3 slots below craft area (right column, y=135)
        this.addSlot(new Slot(furnaceFuel,   0, 187, 135));    // FURNACE_FUEL
        this.addSlot(new Slot(furnaceInput,  0, 205, 135));    // FURNACE_INPUT
        this.addSlot(new KaiaSlot(furnaceOutput, 0, 223, 135)); // FURNACE_OUTPUT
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
    @Override
    public void initializeContents(int containerId, List<ItemStack> items, ItemStack carried) {
        LOGGER.info("[KaiaContainer] initializeContents — containerId={} slots={} clientPage={}",
                containerId, items.size(), kaiaInventory.getCurrentPageIndex());
        super.initializeContents(containerId, items, carried);
    }

    // Vanilla override for prev/next — called from old single-int packets
    @Override
    public boolean clickMenuButton(Player player, int dir) {
        return clickMenuButton(player, dir, 0);
    }

    /** Extended version: dir=0/1 prev/next, dir=2 sort, dir=3 jump to extra */
    public boolean clickMenuButton(Player player, int dir, int extra) {
        if (dir == 2) {
            // Sort
            kaiaInventory.sortAllPages();
            kaiaInventory.setCurrentPage(0);
            kaiaInventory.saveToNBT();
            refreshBackpackSlots();
            broadcastChanges();
            LOGGER.info("[KaiaContainer] SORT executed");
            return true;
        }
        if (dir == 3) {
            // Jump to page
            int target = extra;
            if (target >= 0 && target < kaiaInventory.getMaxPage()) {
                kaiaInventory.setCurrentPage(target);
                kaiaInventory.saveToNBT();
                refreshBackpackSlots();
                broadcastChanges();
                LOGGER.info("[KaiaContainer] JUMP to page {}", target);
            }
            return true;
        }

        // dir 0/1: prev/next
        int oldPage = kaiaInventory.getCurrentPageIndex();
        if (dir == 0)
            kaiaInventory.setCurrentPage(oldPage - 1);
        else if (dir == 1)
            kaiaInventory.setCurrentPage(oldPage + 1);

        int newPage = kaiaInventory.getCurrentPageIndex();
        LOGGER.info("[KaiaContainer] clickMenuButton dir={} page {} -> {}", dir, oldPage, newPage);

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
        if (container == this.furnaceInput || container == this.furnaceFuel) {
            trySmelt();
        }
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (!this.player.level().isClientSide)
            trySmelt();
    }

    private void trySmelt() {
        if (!this.player.level().isClientSide) {
            ItemStack input = furnaceInput.getItem(0);
            ItemStack fuel  = furnaceFuel.getItem(0);

            // If no input or output is blocked, reset cook time
            if (input.isEmpty()) { cookTime = 0; return; }

            // Find recipe
            var recipe = this.player.level().getRecipeManager()
                    .getRecipeFor(RecipeType.SMELTING, furnaceInput, this.player.level());
            if (recipe.isEmpty()) { cookTime = 0; return; }

            ItemStack result = recipe.get().getResultItem(this.player.level().registryAccess());

            // Check output slot
            ItemStack current = furnaceOutput.getItem(0);
            if (!current.isEmpty()) {
                if (!ItemStack.isSameItem(current, result)) return;
                if (current.getCount() + result.getCount() > current.getMaxStackSize()) return;
            }

            // Need fuel
            if (burnTime <= 0 && !fuel.isEmpty()) {
                burnTime = net.minecraftforge.common.ForgeHooks.getBurnTime(fuel, RecipeType.SMELTING);
                if (burnTime > 0) {
                    fuel.shrink(1);
                    if (fuel.isEmpty()) furnaceFuel.setItem(0, ItemStack.EMPTY);
                }
            }

            if (burnTime <= 0) { cookTime = Math.max(0, cookTime - 2); return; }

            cookTime++;
            burnTime--;

            if (cookTime >= cookTotalTime) {
                cookTime = 0;
                input.shrink(1);
                if (input.isEmpty()) furnaceInput.setItem(0, ItemStack.EMPTY);
                if (current.isEmpty())
                    furnaceOutput.setItem(0, result.copy());
                else
                    current.grow(result.getCount());
            }
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;

        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index == CRAFT_RESULT || index == FURNACE_OUTPUT) {
            if (!moveItemStackTo(stack, BACKPACK_START, FURNACE_FUEL, true))
                return ItemStack.EMPTY;
            slot.onTake(player, stack);
        } else if (index <= BACKPACK_END) {
            if (!moveItemStackTo(stack, PLAYER_INV_START, this.slots.size(), false))
                return ItemStack.EMPTY;
        } else if (index < FURNACE_FUEL) {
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
        LOGGER.info("[KaiaContainer] removed — page={}", kaiaInventory.getCurrentPageIndex());
        if (!player.level().isClientSide) {
            kaiaInventory.saveToNBT();
            saveCraftMatrix();
            // Return furnace items to player or drop on ground
            clearContainer(player, furnaceFuel);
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
