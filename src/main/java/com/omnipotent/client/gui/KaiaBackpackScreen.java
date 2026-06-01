package com.omnipotent.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.omnipotent.Omnipotent;
import com.omnipotent.common.container.KaiaContainerMenu;
import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KaiaPagePacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * Client screen for the Kaia backpack — 9×9 grid + pagination.
 */
public class KaiaBackpackScreen extends AbstractContainerScreen<KaiaContainerMenu> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Omnipotent.MODID, "textures/container/kaiacontainer.png");

    private Button prevButton;
    private Button nextButton;

    public KaiaBackpackScreen(KaiaContainerMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth = 256;
        this.imageHeight = 256;
        this.inventoryLabelY = -1000; // hide vanilla "Inventory" label — we have custom layout
        this.titleLabelX = 173;
        this.titleLabelY = 8;
    }

    @Override
    protected void init() {
        super.init();

        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;

        prevButton = addRenderableWidget(Button.builder(Component.literal("<"), b -> {
            NetworkRegister.sendToServer(new KaiaPagePacket(0));
        }).pos(x + 173, y + 22).size(20, 20).build());

        nextButton = addRenderableWidget(Button.builder(Component.literal(">"), b -> {
            NetworkRegister.sendToServer(new KaiaPagePacket(1));
        }).pos(x + 213, y + 22).size(20, 20).build());

        updateButtonState();
    }

    private void updateButtonState() {
        int page = menu.getCurrentPage();
        prevButton.active = page > 0;
        nextButton.active = page < menu.getMaxPage() - 1;
    }

    @Override
    protected void renderBg(GuiGraphics gfx, float partialTick, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;
        gfx.blit(TEXTURE, x, y, 0, 0, imageWidth, imageHeight);
    }

    @Override
    protected void renderLabels(GuiGraphics gfx, int mouseX, int mouseY) {
        // Page indicator (centered between buttons)
        String page = String.valueOf(menu.getCurrentPage() + 1);
        int pw = this.font.width(page);
        gfx.drawString(this.font, page, 203 - pw / 2, 27, 0x404040, false);

        // Title
        if (title != null && !title.getString().isEmpty())
            gfx.drawString(this.font, title.getString(), titleLabelX, titleLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        super.render(gfx, mouseX, mouseY, partialTick);
        renderTooltip(gfx, mouseX, mouseY);
        // Refresh button state from synced data
        updateButtonState();
    }
}
