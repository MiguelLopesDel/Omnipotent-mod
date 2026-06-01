package com.omnipotent.common.backpack;

import com.google.common.collect.Lists;
import com.mojang.logging.LogUtils;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

import java.util.List;

import static com.omnipotent.constant.NbtNumberValues.maxCountSlot;

/**
 * Multi-page backpack inventory stored in the Kaia ItemStack NBT.
 * Ported from 1.12.2 — implements {@link Container} for 1.20.1 compatibility.
 *
 * Structure in NBT:
 *   Pages { CurPage: 0, PageList: [ { Items: [...] }, ... ] }
 * Each page has 81 slots. Max 100 pages.
 */
public class InventoryKaia implements Container {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int SLOTS_PER_PAGE = 81;
    private static final int MAX_PAGES = 100;

    private final ItemStack kaiaStack;
    private final List<NonNullList<ItemStack>> pages;
    private int currentPage;

    /** When true, setChanged() won't trigger saveToNBT (used during batch slot updates). */
    public boolean suppressSave;

    public InventoryKaia(ItemStack stack) {
        this.kaiaStack = stack;
        this.pages = Lists.newArrayList();
        this.currentPage = 0;
    }

    // ====================================================================
    // PAGE ACCESS
    // ====================================================================

    public NonNullList<ItemStack> getPage(int index) {
        if (index >= 0 && index < MAX_PAGES) {
            while (index >= pages.size())
                pages.add(NonNullList.withSize(SLOTS_PER_PAGE, ItemStack.EMPTY));
            return pages.get(index);
        }
        return NonNullList.withSize(SLOTS_PER_PAGE, ItemStack.EMPTY);
    }

    public int getCurrentPageIndex() { return currentPage; }

    public int getMaxPage() { return MAX_PAGES; }

    public int getLoadedPageCount() { return pages.size(); }

    public void setCurrentPage(int page) {
        if (page < 0) page = 0;
        else if (page >= MAX_PAGES) page = MAX_PAGES - 1;
        this.currentPage = page;
    }

    // ====================================================================
    // NBT LOAD / SAVE
    // ====================================================================

    public void loadFromNBT() {
        pages.clear();
        CompoundTag root = kaiaStack.getOrCreateTag();
        CompoundTag pagesTag = root.getCompound("Pages");
        if (pagesTag.contains("CurPage"))
            currentPage = pagesTag.getInt("CurPage");
        else
            currentPage = 0;

        ListTag pageList = pagesTag.getList("PageList", Tag.TAG_COMPOUND);
        if (pageList.isEmpty()) {
            pageList.add(new CompoundTag()); // at least one page
            pagesTag.put("PageList", pageList);
        }
        for (int i = 0; i < pageList.size(); i++) {
            CompoundTag pageTag = pageList.getCompound(i);
            NonNullList<ItemStack> stacks = NonNullList.withSize(SLOTS_PER_PAGE, ItemStack.EMPTY);
            loadPageItems(pageTag, stacks);
            pages.add(stacks);
        }

        int totalItems = pages.stream().mapToInt(p -> (int) p.stream().filter(s -> !s.isEmpty()).count()).sum();
        LOGGER.debug("[InventoryKaia] loadFromNBT — curPage={} pages={} totalItems={}", currentPage, pages.size(), totalItems);
    }

    private void loadPageItems(CompoundTag pageTag, NonNullList<ItemStack> list) {
        ListTag items = pageTag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) {
            CompoundTag slot = items.getCompound(i);
            int slotIndex = slot.getByte("Slot") & 255;
            if (slotIndex >= 0 && slotIndex < list.size()) {
                ItemStack stack = ItemStack.of(slot);
                // Restore correct count from int (matching 1.12.2 save format)
                if (slot.contains("Count", Tag.TAG_INT))
                    stack.setCount(slot.getInt("Count"));
                list.set(slotIndex, stack);
            }
        }
    }

    public void saveToNBT() {
        CompoundTag root = kaiaStack.getOrCreateTag();
        CompoundTag pagesTag = new CompoundTag();
        pagesTag.putInt("CurPage", currentPage);
        ListTag pageList = new ListTag();
        for (NonNullList<ItemStack> page : pages) {
            CompoundTag pageTag = new CompoundTag();
            savePageItems(pageTag, page);
            pageList.add(pageTag);
        }
        pagesTag.put("PageList", pageList);
        root.put("Pages", pagesTag);

        int totalItems = pages.stream().mapToInt(p -> (int) p.stream().filter(s -> !s.isEmpty()).count()).sum();
        LOGGER.debug("[InventoryKaia] saveToNBT — curPage={} pages={} totalItems={}", currentPage, pages.size(), totalItems);
    }

    private void savePageItems(CompoundTag pageTag, NonNullList<ItemStack> list) {
        ListTag items = new ListTag();
        for (int i = 0; i < list.size(); i++) {
            ItemStack stack = list.get(i);
            if (!stack.isEmpty()) {
                CompoundTag slot = new CompoundTag();
                slot.putByte("Slot", (byte) i);
                stack.save(slot);
                // Fix byte overflow: replace byte Count with int Count (matching 1.12.2)
                slot.remove("Count");
                slot.putInt("Count", stack.getCount());
                items.add(slot);
            }
        }
        if (!items.isEmpty())
            pageTag.put("Items", items);
    }

    // ====================================================================
    // Container interface
    // ====================================================================

    @Override public int getContainerSize() { return SLOTS_PER_PAGE; }

    @Override public boolean isEmpty() {
        for (NonNullList<ItemStack> page : pages)
            for (ItemStack s : page)
                if (!s.isEmpty()) return false;
        return true;
    }

    @Override public ItemStack getItem(int index) {
        return (index >= 0 && index < SLOTS_PER_PAGE)
                ? getPage(currentPage).get(index)
                : ItemStack.EMPTY;
    }

    @Override public ItemStack removeItem(int index, int count) {
        NonNullList<ItemStack> page = getPage(currentPage);
        ItemStack stack = page.get(index);
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack result = stack.split(count);
        if (stack.isEmpty()) page.set(index, ItemStack.EMPTY);
        setChanged();
        return result;
    }

    @Override public ItemStack removeItemNoUpdate(int index) {
        NonNullList<ItemStack> page = getPage(currentPage);
        ItemStack stack = page.get(index);
        if (stack.isEmpty()) return ItemStack.EMPTY;
        page.set(index, ItemStack.EMPTY);
        setChanged();
        return stack;
    }

    @Override public void setItem(int index, ItemStack stack) {
        getPage(currentPage).set(index, stack);
        int limit = getMaxStackSize();
        if (!stack.isEmpty() && stack.getCount() > limit)
            stack.setCount(limit);
        setChanged();
    }

    @Override public int getMaxStackSize() {
        CompoundTag tag = kaiaStack.getTag();
        if (tag != null && tag.contains(maxCountSlot.getValue()))
            return tag.getInt(maxCountSlot.getValue());
        return 200_000_000;
    }

    @Override public void setChanged() {
        if (!suppressSave) saveToNBT();
    }

    @Override public boolean stillValid(Player player) {
        return !kaiaStack.isEmpty();
    }

    @Override public boolean canPlaceItem(int index, ItemStack stack) {
        return true;
    }

    @Override public void clearContent() {
        for (NonNullList<ItemStack> page : pages)
            page.clear();
        pages.clear();
        setChanged();
    }

    // ====================================================================
    // Bulk operations
    // ====================================================================

    /**
     * Add a list of items into the backpack, respecting existing stacks.
     */
    public void addItems(List<ItemStack> items) {
        for (ItemStack incoming : items) {
            if (incoming.isEmpty()) continue;
            // Try to merge into existing stacks first
            for (int p = 0; p < pages.size(); p++) {
                NonNullList<ItemStack> page = pages.get(p);
                for (int s = 0; s < page.size(); s++) {
                    ItemStack slot = page.get(s);
                    if (ItemStack.isSameItemSameTags(slot, incoming)) {
                        int space = getMaxStackSize() - slot.getCount();
                        if (space > 0) {
                            int toMove = Math.min(space, incoming.getCount());
                            slot.grow(toMove);
                            incoming.shrink(toMove);
                        }
                    }
                    if (incoming.isEmpty()) break;
                }
                if (incoming.isEmpty()) break;
            }
            // Put remainder in empty slot
            if (!incoming.isEmpty()) {
                for (int p = 0; p <= currentPage + 1 && p < MAX_PAGES; p++) {
                    NonNullList<ItemStack> page = getPage(p);
                    for (int s = 0; s < page.size(); s++) {
                        if (page.get(s).isEmpty()) {
                            page.set(s, incoming.copy());
                            incoming.setCount(0);
                            break;
                        }
                    }
                    if (incoming.isEmpty()) break;
                }
            }
        }
        setChanged();
    }
}
