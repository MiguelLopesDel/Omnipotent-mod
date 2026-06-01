package com.omnipotent.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.constant.NbtBooleanValues;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.IItemDecorator;

/**
 * rgbEnchantmentGlitch: replaces the default purple enchantment glint with a
 * cycling rainbow-coloured shimmer using the vanilla glint texture and shader.
 *
 * Port of 1.12.2 MixinRenderItem.renderKaiaEffect — uses RenderSystem.setShaderColor
 * to tint the glint sprite before the blended render pass.
 */
public class KaiaItemDecorator implements IItemDecorator {

    public static final KaiaItemDecorator INSTANCE = new KaiaItemDecorator();

    @Override
    public boolean render(GuiGraphics gfx, Font font, ItemStack stack, int x, int y) {
        if (!(stack.getItem() instanceof Kaia)) return false;
        if (stack.getTag() == null) return false;
        if (!stack.getTag().getBoolean(NbtBooleanValues.rgbEnchantmentGlitch.getValue())) return false;

        // Render the glint sprite with horizontal scrolling UV + rainbow tint
        // (matches 1.12.2: GlStateManager.translate(time-based offset, 0, 0))
        long time = System.currentTimeMillis();
        float hue  = (time % 3000) / 3000f;
        int[] rgb  = hsvToRgb(hue, 1f, 1f);
        // Scroll UV across the 64x64 glint texture; wrap every 3 seconds
        float uOff = (time % 3000L) / 3000.0f * 48.0f; // 48 = 64-16 (scroll range)

        RenderSystem.setShaderColor(rgb[0] / 255f, rgb[1] / 255f, rgb[2] / 255f, 0.5f);
        RenderSystem.enableBlend();
        gfx.blit(ItemRenderer.ENCHANTED_GLINT_ITEM, x, y, 16, 16, uOff, 0.0f, 16, 16, 64, 64);
        RenderSystem.disableBlend();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);

        return false;
    }

    private static int[] hsvToRgb(float h, float s, float v) {
        int hi = (int)(h * 6) % 6;
        float f  = h * 6 - (int)(h * 6);
        float p  = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
        return switch (hi) {
            case 0 -> new int[]{(int)(v*255), (int)(t*255), (int)(p*255)};
            case 1 -> new int[]{(int)(q*255), (int)(v*255), (int)(p*255)};
            case 2 -> new int[]{(int)(p*255), (int)(v*255), (int)(t*255)};
            case 3 -> new int[]{(int)(p*255), (int)(q*255), (int)(v*255)};
            case 4 -> new int[]{(int)(t*255), (int)(p*255), (int)(v*255)};
            default -> new int[]{(int)(v*255), (int)(p*255), (int)(q*255)};
        };
    }
}
