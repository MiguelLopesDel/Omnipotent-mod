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
 * Client screen — matches 1.12.2 GUIContainerKaia layout (240×256) with
 * jump-to-page, sort, search, and furnace slots.
 */
public class KaiaBackpackScreen extends AbstractContainerScreen<KaiaContainerMenu> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Omnipotent.MODID, "textures/container/kaiacontainer.png");

    private Button prevButton;
    private Button nextButton;
    private Button sortButton;
    private EditBox jumpBox;
    private EditBox searchBox;

    // Search state — refreshed on each renderBg
    private String lastSearch = "";
    private final Set<Integer> highlightedSlots = new HashSet<>();

    public KaiaBackpackScreen(KaiaContainerMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth = 240;
        this.imageHeight = 256;
        this.inventoryLabelY = -1000;
        this.titleLabelX = 173;
        this.titleLabelY = 8;
    }

    @Override
    protected void init() {
        super.init();

        // Prev / Next page buttons
        prevButton = addRenderableWidget(Button.builder(Component.literal("<"), b ->
                NetworkRegister.sendToServer(new KaiaPagePacket(0, 0)))
                .pos(leftPos + 173, topPos + 22).size(20, 20).build());

        nextButton = addRenderableWidget(Button.builder(Component.literal(">"), b ->
                NetworkRegister.sendToServer(new KaiaPagePacket(1, 0)))
                .pos(leftPos + 213, topPos + 22).size(20, 20).build());

        // Sort button
        sortButton = addRenderableWidget(Button.builder(Component.literal("*"), b ->
                NetworkRegister.sendToServer(new KaiaPagePacket(2, 0)))
                .pos(leftPos + 193, topPos + 22).size(20, 20).build());

        // Jump-to-page text field
        jumpBox = new EditBox(font, leftPos + 178, topPos + 48, 50, 14,
                Component.literal("Page"));
        jumpBox.setMaxLength(3);
        jumpBox.setValue(String.valueOf(menu.getCurrentPage() + 1));
        jumpBox.setResponder(s -> {
            try {
                int page = Integer.parseInt(s.trim());
                if (page >= 1 && page <= menu.getMaxPage() && page - 1 != menu.getCurrentPage()) {
                    NetworkRegister.sendToServer(new KaiaPagePacket(3, page - 1));
                }
            } catch (NumberFormatException ignored) {}
        });
        addRenderableWidget(jumpBox);

        // Search box
        searchBox = new EditBox(font, leftPos + 13, topPos + 157, 136, 14,
                Component.literal("Search"));
        searchBox.setMaxLength(40);
        searchBox.setResponder(this::onSearchChanged);
        addRenderableWidget(searchBox);
    }

    private void onSearchChanged(String query) {
        if (!query.equals(lastSearch)) {
            lastSearch = query;
            highlightedSlots.clear();
            if (!query.isEmpty()) {
                var results = this.menu.kaiaInventory.search(query);
                for (var entry : results)
                    highlightedSlots.add(entry.getKey() * 81 + entry.getValue());
            }
        }
    }

    @Override
    protected void renderBg(GuiGraphics gfx, float partialTick, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        gfx.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        // Page indicator
        String page = (menu.getCurrentPage() + 1) + "/" + menu.getMaxPage();
        int pw = this.font.width(page);
        gfx.drawString(this.font, page, leftPos + 203 - pw / 2, topPos + 27, 0x404040, false);

        // Rainbow title
        Component rainbow = UtilityHelper.coloringRainbow(title.getString(), 50);
        gfx.drawString(this.font, rainbow, leftPos + 173, topPos + 8, 0xFFFFFF, false);

        // Furnace labels
        gfx.drawString(this.font, "fuel",    leftPos + 187, topPos + 147, 0x404040, false);
        gfx.drawString(this.font, "in",      leftPos + 205, topPos + 147, 0x404040, false);
        gfx.drawString(this.font, "out",     leftPos + 223, topPos + 147, 0x404040, false);

        // Search label
        gfx.drawString(this.font, "Find:",   leftPos + 13, topPos + 147, 0x404040, false);

        // Jump page label
        gfx.drawString(this.font, "Go to pg:", leftPos + 178, topPos + 38, 0x404040, false);

        // Highlight search results
        if (!highlightedSlots.isEmpty() && lastSearch.equals(searchBox.getValue())) {
            int curPage = menu.getCurrentPage();
            for (int idx : highlightedSlots) {
                int slotPage = idx / 81;
                if (slotPage != curPage) continue; // only highlight current page
                int slotIdx = idx % 81;
                int slotX = leftPos + 8 + (slotIdx % 9) * 18;
                int slotY = topPos + 8 + (slotIdx / 9) * 18;
                // Yellow glow around matching slots
                gfx.fill(slotX, slotY, slotX + 16, slotY + 16, 0x80FFFF00);
            }
        }
    }


    @Override
    protected void renderTooltip(GuiGraphics gfx, int x, int y) {
        if (this.hoveredSlot != null && this.hoveredSlot.hasItem() && this.menu.getCarried().isEmpty()) {
            ItemStack stack = this.hoveredSlot.getItem();
            List<Component> tip = this.getTooltipFromContainerItem(stack);

            if (stack.getCount() > 1000) {
                tip.add(Component.translatable("container.kaia.stackCount")
                        .append(Component.literal(" " + stack.getCount()))
                        .withStyle(ChatFormatting.GREEN));
            }

            gfx.renderTooltip(this.font, tip, stack.getTooltipImage(), stack, x, y);
        }
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        super.render(gfx, mouseX, mouseY, partialTick);
        renderTooltip(gfx, mouseX, mouseY);

        prevButton.active = menu.getCurrentPage() > 0;
        nextButton.active = menu.getCurrentPage() < menu.getMaxPage() - 1;

        jumpBox.render(gfx, mouseX, mouseY, partialTick);
        searchBox.render(gfx, mouseX, mouseY, partialTick);
    }
}
