package com.omnipotent.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.omnipotent.Omnipotent;
import com.omnipotent.common.container.KaiaContainerMenu;
import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KaiaPagePacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import com.omnipotent.util.UtilityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Client screen — matches 1.12.2 GUIContainerKaia layout (240×256).
 */
public class KaiaBackpackScreen extends AbstractContainerScreen<KaiaContainerMenu> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Omnipotent.MODID, "textures/container/kaiacontainer.png");

    private Button prevButton;
    private Button nextButton;

    public KaiaBackpackScreen(KaiaContainerMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth = 240;
        this.imageHeight = 256;
        this.inventoryLabelY = -1000; // hide vanilla label
        this.titleLabelX = 173;
        this.titleLabelY = 8;
    }

    @Override
    protected void init() {
        super.init();

        prevButton = addRenderableWidget(Button.builder(Component.literal("<"), b -> {
            NetworkRegister.sendToServer(new KaiaPagePacket(0));
        }).pos(leftPos + 173, topPos + 22).size(20, 20).build());

        nextButton = addRenderableWidget(Button.builder(Component.literal(">"), b -> {
            NetworkRegister.sendToServer(new KaiaPagePacket(1));
        }).pos(leftPos + 213, topPos + 22).size(20, 20).build());
    }

    @Override
    protected void renderBg(GuiGraphics gfx, float partialTick, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        // Draw 240×256 from the top-left of the 256×256 texture
        gfx.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
    }

    @Override
    protected void renderLabels(GuiGraphics gfx, int mouseX, int mouseY) {
        // Page number — centered at x=203, y=27 (1.12.2 coords)
        String page = String.valueOf(menu.getCurrentPage() + 1);
        int pw = this.font.width(page);
        gfx.drawString(this.font, page, 203 - pw / 2, 27, 0x404040, false);

        // Rainbow title — recalculated every frame
        Component rainbow = UtilityHelper.coloringRainbow(title.getString(), 50);
        gfx.drawString(this.font, rainbow, 173, 8, 0xFFFFFF, false);
    }

    @Override
    protected void renderTooltip(GuiGraphics gfx, int x, int y) {
        if (this.hoveredSlot != null && this.hoveredSlot.hasItem() && this.menu.getCarried().isEmpty()) {
            ItemStack stack = this.hoveredSlot.getItem();
            List<Component> tip = this.getTooltipFromContainerItem(stack);

            // Stack count > 1000 — show in green (port from 1.12.2)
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
    }
}
