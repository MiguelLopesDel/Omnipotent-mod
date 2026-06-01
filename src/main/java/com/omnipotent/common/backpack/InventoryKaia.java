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
 *
 * SERVER side (serverSide=true):
 *   Items live in pages[]. Marked dirty on change, persisted on explicit saveToNBT().
 *
 * CLIENT side (serverSide=false):
 *   Items live in a flat displaySlots[] buffer. No writes to pages[] and
 *   no NBT saves ever occur. This prevents the cross-page contamination
 *   that happens when the server sends page-Y slot packets before the
 *   DataSlot page-index sync arrives.
 */
public class InventoryKaia implements Container {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int SLOTS_PER_PAGE = 81;
    private static final int MAX_PAGES = 100;

    private final ItemStack kaiaStack;
    private final boolean serverSide;

    // Server: multi-page NBT-backed storage
    private final List<NonNullList<ItemStack>> pages;
    private int currentPage;

    // Client: flat display buffer — never touches pages[], never saves NBT
    private final NonNullList<ItemStack> displaySlots;

    /** True when items changed since last saveToNBT.  Persist on GUI close or world save. */
    private boolean dirty;

    public InventoryKaia(ItemStack stack, boolean serverSide) {
        this.kaiaStack = stack;
        this.serverSide = serverSide;
        this.pages = Lists.newArrayList();
        this.currentPage = 0;
        this.displaySlots = NonNullList.withSize(SLOTS_PER_PAGE, ItemStack.EMPTY);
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
    // NBT LOAD / SAVE  (server side only)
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
            pageList.add(new CompoundTag());
            pagesTag.put("PageList", pageList);
        }
        for (int i = 0; i < pageList.size(); i++) {
            CompoundTag pageTag = pageList.getCompound(i);
            NonNullList<ItemStack> stacks = NonNullList.withSize(SLOTS_PER_PAGE, ItemStack.EMPTY);
            loadPageItems(pageTag, stacks);
            pages.add(stacks);
        }

        // On client, pre-populate displaySlots with the current page from NBT
        // so the initial render shows the correct items before the server packet arrives
        if (!serverSide) {
            NonNullList<ItemStack> initialPage = getPage(currentPage);
            for (int i = 0; i < SLOTS_PER_PAGE; i++)
                displaySlots.set(i, initialPage.get(i).copy());
        }

        int totalItems = pages.stream().mapToInt(p -> (int) p.stream().filter(s -> !s.isEmpty()).count()).sum();
        LOGGER.debug("[InventoryKaia] loadFromNBT — side={} curPage={} pages={} totalItems={}",
                serverSide ? "SERVER" : "CLIENT", currentPage, pages.size(), totalItems);
        logPageContents("loadFromNBT", currentPage);
    }

    private void loadPageItems(CompoundTag pageTag, NonNullList<ItemStack> list) {
        ListTag items = pageTag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) {
            CompoundTag slot = items.getCompound(i);
            int slotIndex = slot.getByte("Slot") & 255;
            if (slotIndex >= 0 && slotIndex < list.size()) {
                ItemStack stack = ItemStack.of(slot);
                if (slot.contains("Count", Tag.TAG_INT))
                    stack.setCount(slot.getInt("Count"));
                list.set(slotIndex, stack);
            }
        }
    }

    public void saveToNBT() {
        if (!dirty) return;
        dirty = false;

        CompoundTag root = kaiaStack.getOrCreateTag();
        CompoundTag pagesTag = new CompoundTag();
        pagesTag.putInt("CurPage", currentPage);
        ListTag pageList = new ListTag();
        for (NonNullList<ItemStack> page : pages) {
            if (isEmptyPage(page)) continue;   // skip empty pages — save NBT space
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
        if (!serverSide) {
            for (ItemStack s : displaySlots)
                if (!s.isEmpty()) return false;
            return true;
        }
        for (NonNullList<ItemStack> page : pages)
            for (ItemStack s : page)
                if (!s.isEmpty()) return false;
        return true;
    }

    @Override
    public ItemStack getItem(int index) {
        if (index < 0 || index >= SLOTS_PER_PAGE) return ItemStack.EMPTY;
        if (!serverSide) return displaySlots.get(index);
        return getPage(currentPage).get(index);
    }

    @Override
    public ItemStack removeItem(int index, int count) {
        if (!serverSide) {
            ItemStack stack = displaySlots.get(index);
            if (stack.isEmpty()) return ItemStack.EMPTY;
            ItemStack result = stack.split(count);
            if (stack.isEmpty()) displaySlots.set(index, ItemStack.EMPTY);
            return result;
        }
        NonNullList<ItemStack> page = getPage(currentPage);
        ItemStack stack = page.get(index);
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack result = stack.split(count);
        if (stack.isEmpty()) page.set(index, ItemStack.EMPTY);
        setChanged();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int index) {
        if (!serverSide) {
            ItemStack stack = displaySlots.get(index);
            if (stack.isEmpty()) return ItemStack.EMPTY;
            displaySlots.set(index, ItemStack.EMPTY);
            return stack;
        }
        NonNullList<ItemStack> page = getPage(currentPage);
        ItemStack stack = page.get(index);
        if (stack.isEmpty()) return ItemStack.EMPTY;
        page.set(index, ItemStack.EMPTY);
        setChanged();
        return stack;
    }

    @Override
    public void setItem(int index, ItemStack stack) {
        if (!serverSide) {
            // Client: update display buffer only — no page writes, no NBT saves
            if (index >= 0 && index < SLOTS_PER_PAGE) {
                displaySlots.set(index, stack);
                int limit = getMaxStackSize();
                if (!stack.isEmpty() && stack.getCount() > limit)
                    stack.setCount(limit);
            }
            return;
        }
        getPage(currentPage).set(index, stack);
        int limit = getMaxStackSize();
        if (!stack.isEmpty() && stack.getCount() > limit)
            stack.setCount(limit);
        setChanged();
    }

    @Override
    public int getMaxStackSize() {
        CompoundTag tag = kaiaStack.getTag();
        if (tag != null && tag.contains(maxCountSlot.getValue()))
            return tag.getInt(maxCountSlot.getValue());
        return 200_000_000;
    }

    @Override
    public void setChanged() {
        if (serverSide) dirty = true;
    }

    /** Returns true if this page has zero items. Used by saveToNBT to skip empty pages. */
    private static boolean isEmptyPage(NonNullList<ItemStack> page) {
        for (ItemStack s : page)
            if (!s.isEmpty()) return false;
        return true;
    }

    @Override public boolean stillValid(Player player) { return !kaiaStack.isEmpty(); }

    @Override public boolean canPlaceItem(int index, ItemStack stack) { return true; }

    @Override
    public void clearContent() {
        if (!serverSide) {
            for (int i = 0; i < SLOTS_PER_PAGE; i++)
                displaySlots.set(i, ItemStack.EMPTY);
            return;
        }
        for (NonNullList<ItemStack> page : pages) page.clear();
        pages.clear();
        setChanged();
    }

    // ====================================================================
    // Bulk operations (server side)
    // ====================================================================

    private void logPageContents(String ctx, int pageIdx) {
        NonNullList<ItemStack> page = serverSide ? getPage(pageIdx) : displaySlots;
        StringBuilder sb = new StringBuilder();
        for (ItemStack s : page) {
            if (!s.isEmpty()) {
                if (sb.length() > 0) sb.append(", ");
                // Use item registry path as name (e.g. "minecraft:diamond x64")
                String name = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem()) != null
                        ? net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem()).getPath()
                        : s.getItem().toString();
                sb.append(name).append(" x").append(s.getCount());
            }
        }
        LOGGER.info("  [{}] page{} items: [{}]", ctx, pageIdx, sb.length() > 0 ? sb : "empty");
    }

    /**
     * Add items into the backpack: merge into existing stacks first, then fill empty slots.
     * Searches ALL pages (not just loaded ones) — matches original 1.12.2 behavior.
     */
    public void addItems(List<ItemStack> items) {
        int limit = getMaxStackSize();
        for (ItemStack incoming : items) {
            if (incoming.isEmpty()) continue;

            // Pass 1: merge into existing matching stacks across all pages
            outer:
            for (int p = 0; p < MAX_PAGES; p++) {
                NonNullList<ItemStack> page = getPage(p);
                for (int s = 0; s < page.size(); s++) {
                    ItemStack slot = page.get(s);
                    if (!slot.isEmpty() && ItemStack.isSameItemSameTags(slot, incoming)) {
                        int space = limit - slot.getCount();
                        if (space > 0) {
                            int toMove = Math.min(space, incoming.getCount());
                            slot.grow(toMove);
                            incoming.shrink(toMove);
                        }
                    }
                    if (incoming.isEmpty()) break outer;
                }
            }

            // Pass 2: place remainder in the first empty slot across all pages
            if (!incoming.isEmpty()) {
                outer2:
                for (int p = 0; p < MAX_PAGES; p++) {
                    NonNullList<ItemStack> page = getPage(p);
                    for (int s = 0; s < page.size(); s++) {
                        if (page.get(s).isEmpty()) {
                            page.set(s, incoming.copy());
                            incoming.setCount(0);
                            break outer2;
                        }
                    }
                }
            }
        }
        setChanged();
    }

    // ====================================================================
    // SORT
    // ====================================================================

    /**
     * Sort all items across all pages by registry name, merge same-type stacks,
     * and compact into contiguous pages (no gaps).  Server-side only.
     */
    public void sortAllPages() {
        // 1. Collect all non-empty stacks from all pages
        List<ItemStack> all = new java.util.ArrayList<>();
        for (NonNullList<ItemStack> page : pages)
            for (ItemStack s : page)
                if (!s.isEmpty()) all.add(s.copy());

        // 2. Sort by registry key path
        all.sort((a, b) -> {
            var ka = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(a.getItem());
            var kb = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(b.getItem());
            String sa = ka != null ? ka.getPath() : a.getItem().toString();
            String sb_ = kb != null ? kb.getPath() : b.getItem().toString();
            return sa.compareTo(sb_);
        });

        // 3. Merge same-item stacks (respecting max stack size)
        int limit = getMaxStackSize();
        List<ItemStack> merged = new java.util.ArrayList<>();
        for (ItemStack incoming : all) {
            if (incoming.isEmpty()) continue;
            for (ItemStack existing : merged) {
                if (ItemStack.isSameItemSameTags(existing, incoming)) {
                    int space = limit - existing.getCount();
                    if (space > 0) {
                        int move = Math.min(space, incoming.getCount());
                        existing.grow(move);
                        incoming.shrink(move);
                    }
                }
            }
            if (!incoming.isEmpty()) merged.add(incoming.copy());
        }

        // 4. Clear all pages and redistribute
        for (NonNullList<ItemStack> page : pages) page.clear();
        int pageIdx = 0, slotIdx = 0;
        for (ItemStack stack : merged) {
            if (pageIdx >= MAX_PAGES) break;
            getPage(pageIdx).set(slotIdx, stack);
            if (++slotIdx >= SLOTS_PER_PAGE) { slotIdx = 0; pageIdx++; }
        }

        setChanged();
    }

    /**
     * Search all pages for items whose registry name contains {@code query}
     * (case-insensitive). Returns pairs of (pageIndex, slotIndex).
     */
    public java.util.List<java.util.Map.Entry<Integer,Integer>> search(String query) {
        var results = new java.util.ArrayList<java.util.Map.Entry<Integer,Integer>>();
        if (query.isEmpty()) return results;
        String lower = query.toLowerCase();
        for (int p = 0; p < pages.size(); p++) {
            NonNullList<ItemStack> page = pages.get(p);
            for (int s = 0; s < page.size(); s++) {
                ItemStack stack = page.get(s);
                if (stack.isEmpty()) continue;
                var key = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
                if (key != null && key.getPath().toLowerCase().contains(lower))
                    results.add(new java.util.AbstractMap.SimpleEntry<>(p, s));
            }
        }
        return results;
    }
}
