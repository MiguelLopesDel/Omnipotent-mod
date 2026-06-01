package com.omnipotent.client.render;

import com.omnipotent.common.item.Kaia;
import com.omnipotent.constant.NbtBooleanValues;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.IItemDecorator;

/**
 * rgbEnchantmentGlitch: draws a cycling-hue semi-transparent color wash over
 * the Kaia item slot, giving a rainbow "aura" effect.
 *
 * The previous implementation tried to fetch a TextureAtlasSprite from the
 * block atlas (wrong atlas), which produced the magenta error texture.
 * GuiGraphics.fill() is the correct, atlas-independent way to paint a tinted
 * overlay on a slot in a GUI context.
 */
public class KaiaItemDecorator implements IItemDecorator {

    public static final KaiaItemDecorator INSTANCE = new KaiaItemDecorator();

    @Override
    public boolean render(GuiGraphics gfx, Font font, ItemStack stack, int x, int y) {
        if (!(stack.getItem() instanceof Kaia)) return false;
        if (stack.getTag() == null) return false;
        if (!stack.getTag().getBoolean(NbtBooleanValues.rgbEnchantmentGlitch.getValue())) return false;

        float hue = (System.currentTimeMillis() % 3000) / 3000f;
        int[] rgb = hsvToRgb(hue, 1f, 1f);
        // 0x60 alpha ≈ 38 % opacity — visible overlay without hiding the item
        int argb = (0x60 << 24) | (rgb[0] << 16) | (rgb[1] << 8) | rgb[2];
        gfx.fill(x, y, x + 16, y + 16, argb);
        return false; // don't suppress other decorators
    }

    private static int[] hsvToRgb(float h, float s, float v) {
        int hi = (int)(h * 6) % 6;
        float f  = h * 6 - (int)(h * 6);
        float p  = v * (1 - s);
        float q  = v * (1 - f * s);
        float t  = v * (1 - (1 - f) * s);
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
