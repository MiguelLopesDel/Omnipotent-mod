package com.omnipotent.common.mixin;

import com.omnipotent.common.item.Kaia;
import com.omnipotent.constant.NbtBooleanValues;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Suppresses the vanilla purple enchantment glint on Kaia items when
 * {@code rgbEnchantmentGlitch} is enabled. The rainbow glint is then
 * drawn on top by {@link com.omnipotent.client.render.KaiaItemDecorator},
 * which renders the glint sprite with a cycling-hue tint.
 *
 * Port of 1.12.2 MixinRenderItem which redirected renderEffect to
 * renderKaiaEffect with rainbow colours.
 */
@Mixin(ItemRenderer.class)
public abstract class MixinItemRenderer {

    /**
     * When rendering a Kaia with rgbEnchantmentGlitch on, suppress
     * the vanilla purple glint so our rainbow glint decorator
     * is the only glint shown.
     */
    @Redirect(method = "render",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;hasFoil()Z"))
    private boolean suppressVanillaGlint(ItemStack stack) {
        if (stack.getItem() instanceof Kaia && stack.hasTag()
                && stack.getTag().getBoolean(NbtBooleanValues.rgbEnchantmentGlitch.getValue()))
            return false; // let KaiaItemDecorator handle the rainbow glint
        return stack.hasFoil();
    }
}
