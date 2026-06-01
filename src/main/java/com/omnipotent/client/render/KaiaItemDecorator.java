package com.omnipotent.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.constant.NbtBooleanValues;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.IItemDecorator;

/**
 * rgbEnchantmentGlitch: renders a cycling-hue enchantment glint over the Kaia item.
 * Registered via ForgeRegistries during client setup.
 */
public class KaiaItemDecorator implements IItemDecorator {

    public static final KaiaItemDecorator INSTANCE = new KaiaItemDecorator();

    @Override
    public boolean render(GuiGraphics gfx, net.minecraft.client.gui.Font font,
                          ItemStack stack, int xOffset, int yOffset) {
        if (!(stack.getItem() instanceof Kaia)) return false;
        if (stack.getTag() == null) return false;
        if (!stack.getTag().getBoolean(NbtBooleanValues.rgbEnchantmentGlitch.getValue())) return false;

        long time = System.currentTimeMillis();
        float hue = (time % 3000) / 3000f; // full cycle every 3 seconds
        int[] rgb = hsvToRgb(hue, 1f, 1f);

        renderGlint(gfx, stack, xOffset, yOffset, rgb[0], rgb[1], rgb[2]);
        return false; // return false so other decorators still run
    }

    private void renderGlint(GuiGraphics gfx, ItemStack stack, int x, int y, int r, int g, int b) {
        RenderSystem.setShaderColor(r / 255f, g / 255f, b / 255f, 0.5f);
        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(new ResourceLocation("minecraft", "item/enchanted_glint_item"));
        gfx.blit(x, y, 0, 16, 16, sprite);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    private static int[] hsvToRgb(float h, float s, float v) {
        int hi = (int)(h * 6) % 6;
        float f = h * 6 - (int)(h * 6);
        float p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
        float r, g, b;
        switch (hi) {
            case 0 -> { r=v; g=t; b=p; }
            case 1 -> { r=q; g=v; b=p; }
            case 2 -> { r=p; g=v; b=t; }
            case 3 -> { r=p; g=q; b=v; }
            case 4 -> { r=t; g=p; b=v; }
            default -> { r=v; g=p; b=q; }
        }
        return new int[]{(int)(r*255), (int)(g*255), (int)(b*255)};
    }
}
