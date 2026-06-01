package com.omnipotent.common.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.constant.NbtBooleanValues;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tints the enchantment glint with a rainbow colour when
 * {@code rgbEnchantmentGlitch} is enabled on the Kaia item.
 *
 * Injects BEFORE the ItemRenderer.render() call to set a rainbow
 * shader colour, and restores white AFTER the render completes.
 * The colour multiplier affects both the item and the glint, but at
 * low alpha the item remains mostly unchanged while the glint
 * (originally white/purple) picks up the rainbow hue prominently.
 */
@Mixin(ItemRenderer.class)
public abstract class MixinItemRenderer {

    @Inject(method = "render", at = @At("HEAD"))
    private void setRainbowTint(ItemStack stack, net.minecraft.world.item.ItemDisplayContext ctx,
                                 boolean leftHand, com.mojang.blaze3d.vertex.PoseStack pose,
                                 net.minecraft.client.renderer.MultiBufferSource buffer,
                                 int light, int overlay,
                                 net.minecraft.client.resources.model.BakedModel model,
                                 CallbackInfo ci) {
        if (!(stack.getItem() instanceof Kaia)) return;
        if (stack.getTag() == null) return;
        if (!stack.getTag().getBoolean(NbtBooleanValues.rgbEnchantmentGlitch.getValue())) return;

        long time = System.currentTimeMillis();
        float hue = (time % 3000) / 3000f;
        int hi = (int)(hue * 6) % 6;
        float f = hue * 6 - hi;
        float[] rgb = switch (hi) {
            case 0 -> new float[]{1, f, 0};
            case 1 -> new float[]{1-f, 1, 0};
            case 2 -> new float[]{0, 1, f};
            case 3 -> new float[]{0, 1-f, 1};
            case 4 -> new float[]{f, 0, 1};
            default -> new float[]{1, 0, 1-f};
        };
        RenderSystem.setShaderColor(rgb[0], rgb[1], rgb[2], 0.6f);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void resetTint(ItemStack stack, net.minecraft.world.item.ItemDisplayContext ctx,
                            boolean leftHand, com.mojang.blaze3d.vertex.PoseStack pose,
                            net.minecraft.client.renderer.MultiBufferSource buffer,
                            int light, int overlay,
                            net.minecraft.client.resources.model.BakedModel model,
                            CallbackInfo ci) {
        if (stack.getItem() instanceof Kaia && stack.hasTag()
                && stack.getTag().getBoolean(NbtBooleanValues.rgbEnchantmentGlitch.getValue()))
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }
}
