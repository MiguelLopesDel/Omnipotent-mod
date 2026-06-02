package com.omnipotent.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.omnipotent.Omnipotent;
import com.omnipotent.common.container.KaiaContainerMenu;
import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KaiaPagePacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import com.omnipotent.util.UtilityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/**
 * Client screen — matches 1.12.2 GUIContainerKaia layout (240×256).
 *
 * Left panel header (y=2–13):  [Find... search EditBox spanning the backpack width]
 * Right panel header  (y=8):   "Kaia X/Y" (rainbow title + page indicator)
 * Right panel nav     (y=22):  [<][*][>][jump box]
 * Right panel y=52:            craft matrix 3×3
 * Right panel y=105:           craft result
 * Right panel y=124:           F / I / Out labels (above furnace)
 * Right panel y=135:           furnace slots
 */
public class KaiaBackpackScreen extends AbstractContainerScreen<KaiaContainerMenu> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Omnipotent.MODID, "textures/container/kaiacontainer.png");

    private Button prevButton;
    private Button nextButton;
    private Button sortButton;
    private EditBox jumpBox;
    private EditBox searchBox;

    private String lastSearch = "";
    private final Set<Integer> highlightedSlots = new HashSet<>();

    public KaiaBackpackScreen(KaiaContainerMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth = 240;
        this.imageHeight = 256;
        this.inventoryLabelY = -1000; // suppress vanilla "Inventory" label
        this.titleLabelY     = -1000; // suppress vanilla title — we draw it manually with page info
    }

    @Override
    protected void init() {
        super.init();

        // ── LEFT panel header: search field spanning the backpack width ──────
        // Height=9 matches the 8 px font + 1 px padding, staying flush with the
        // header strip above the backpack grid (slots start at y=8).
        searchBox = new EditBox(font, leftPos + 8, topPos + 2, 158, 9,
                Component.literal(""));
        searchBox.setHint(Component.literal("Find..."));
        searchBox.setMaxLength(40);
        searchBox.setResponder(this::onSearchChanged);
        addRenderableWidget(searchBox);

        // ── RIGHT panel nav row: [<][*][>] at y=22 ───────────────────────────
        prevButton = addRenderableWidget(Button.builder(Component.literal("<"), b ->
                NetworkRegister.sendToServer(new KaiaPagePacket(0, 0)))
                .pos(leftPos + 173, topPos + 22).size(13, 18).build());

        sortButton = addRenderableWidget(Button.builder(Component.literal("*"), b ->
                NetworkRegister.sendToServer(new KaiaPagePacket(2, 0)))
                .pos(leftPos + 188, topPos + 22).size(13, 18).build());

        nextButton = addRenderableWidget(Button.builder(Component.literal(">"), b ->
                NetworkRegister.sendToServer(new KaiaPagePacket(1, 0)))
                .pos(leftPos + 203, topPos + 22).size(13, 18).build());

        // Jump-to-page box — sits in the 10 px gap between nav row (ends y=40)
        // and craft matrix (starts y=52). Width=63 gives plenty of room for 3 digits.
        // Shows the current page when not focused; user types to jump.
        jumpBox = new EditBox(font, leftPos + 173, topPos + 42, 63, 10,
                Component.literal(""));
        jumpBox.setMaxLength(3);
        jumpBox.setHint(Component.literal("pg"));
        jumpBox.setValue(String.valueOf(menu.getCurrentPage() + 1));
        jumpBox.setResponder(s -> {
            try {
                int page = Integer.parseInt(s.trim());
                if (page >= 1 && page <= menu.getMaxPage() && page - 1 != menu.getCurrentPage())
                    NetworkRegister.sendToServer(new KaiaPagePacket(3, page - 1));
            } catch (NumberFormatException ignored) {}
        });
        addRenderableWidget(jumpBox);
    }

    private void onSearchChanged(String query) {
        if (query.equals(lastSearch)) return;
        lastSearch = query;
        highlightedSlots.clear();
        if (!query.isEmpty()) {
            for (var entry : this.menu.kaiaInventory.search(query))
                highlightedSlots.add(entry.getKey() * 81 + entry.getValue());
        }
    }

    @Override
    protected void renderBg(GuiGraphics gfx, float partialTick, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        gfx.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        // ── Right panel header: rainbow "Kaia" + " X/Y" page indicator ───────
        String pageInfo = " " + (menu.getCurrentPage() + 1) + "/" + menu.getMaxPage();
        Component rainbow = UtilityHelper.coloringRainbow("Kaia", 50);
        gfx.drawString(this.font, rainbow,   leftPos + 173, topPos + 8, 0xFFFFFF, false);
        int titleW = this.font.width("Kaia");
        gfx.drawString(this.font, pageInfo,  leftPos + 173 + titleW, topPos + 8, 0x555555, false);

        // ── Furnace labels — above furnace slots (slots at y=135) ─────────────
        gfx.drawString(this.font, "F",   leftPos + 190, topPos + 124, 0x404040, false);
        gfx.drawString(this.font, "I",   leftPos + 208, topPos + 124, 0x404040, false);
        gfx.drawString(this.font, "Out", leftPos + 222, topPos + 124, 0x404040, false);

        // ── Highlight search results on current page ───────────────────────────
        if (!highlightedSlots.isEmpty() && lastSearch.equals(searchBox.getValue())) {
            int curPage = menu.getCurrentPage();
            for (int idx : highlightedSlots) {
                int slotPage = idx / 81;
                if (slotPage != curPage) continue;
                int slotIdx = idx % 81;
                int slotX = leftPos + 8 + (slotIdx % 9) * 18;
                int slotY = topPos + 8 + (slotIdx / 9) * 18;
                gfx.fill(slotX, slotY, slotX + 16, slotY + 16, 0x80FFFF00);
            }
        }
    }

    @Override
    protected void renderTooltip(GuiGraphics gfx, int x, int y) {
        if (this.hoveredSlot != null && this.hoveredSlot.hasItem() && this.menu.getCarried().isEmpty()) {
            ItemStack stack = this.hoveredSlot.getItem();
            List<Component> tip = this.getTooltipFromContainerItem(stack);
            if (stack.getCount() > 1000)
                tip.add(Component.translatable("container.kaia.stackCount")
                        .append(Component.literal(" " + stack.getCount()))
                        .withStyle(ChatFormatting.GREEN));
            gfx.renderTooltip(this.font, tip, stack.getTooltipImage(), stack, x, y);
        }
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        super.render(gfx, mouseX, mouseY, partialTick);
        renderTooltip(gfx, mouseX, mouseY);

        prevButton.active = menu.getCurrentPage() > 0;
        nextButton.active = menu.getCurrentPage() < menu.getMaxPage() - 1;

        // Keep jump box synced with current page (only when user isn't typing)
        String pageStr = String.valueOf(menu.getCurrentPage() + 1);
        if (!jumpBox.isFocused() && !jumpBox.getValue().equals(pageStr))
            jumpBox.setValue(pageStr);
    }
}
