package com.omnipotent.common.mixin;

import com.omnipotent.client.gui.KaiaBackpackScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Abbreviates stack count text in the Kaia backpack:
 *   1 000 000 000 → "1G"   1 000 000 → "1M"   1 000 → "1K"
 *
 * Mirrors the 1.12.2 MixinRenderItem.renderItemOverlayIntoGUI logic.
 * The full count is still shown in the tooltip (handled by KaiaBackpackScreen).
 */
@Mixin(GuiGraphics.class)
public class MixinGuiGraphics {

    @ModifyVariable(
            method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private String abbreviateStackCount(String text, Font font, ItemStack stack, int x, int y) {
        boolean inKaiaGui = Minecraft.getInstance().screen instanceof KaiaBackpackScreen;
        if (!inKaiaGui || stack.isEmpty() || text != null) return text;

        int count = stack.getCount();
        if (count <= 999) return text; // vanilla renders the number as-is

        if (count >= 1_000_000_000)
            return (count / 1_000_000_000) + "G";
        else if (count >= 1_000_000)
            return (count / 1_000_000) + "M";
        else
            return (count / 1_000) + "K";
    }
}
