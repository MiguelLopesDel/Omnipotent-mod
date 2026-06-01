package com.omnipotent.common.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.omnipotent.client.render.KaiaGlintColor;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.constant.NbtBooleanValues;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws a rainbow enchantment glint on Kaia when {@code rgbEnchantmentGlitch} is enabled.
 *
 * Why not HEAD/RETURN setShaderColor:
 *   The glint uses a deferred MultiBufferSource. endBatch() fires long after render()
 *   returns, at which point any setShaderColor from HEAD has been reset to white.
 *
 * Correct approach (mirrors 1.12.2 @Overwrite renderItem logic):
 *   1. Kaia.isFoil() returns false → vanilla purple glint suppressed.
 *   2. This inject fires BEFORE popPose(), while all item transforms are still on the
 *      PoseStack. It writes the model quads to the same deferred MultiBufferSource via
 *      RenderType.glintDirect(), matching exactly what getFoilBufferDirect() would use.
 *      Because we're in the same buffer source as the item model, the depth ordering is
 *      correct — the item model is flushed first (writing depth), then the glint batch
 *      (EQUAL_DEPTH_TEST passes).
 *   3. MixinShaderInstance.apply() intercepts the glint shader and overrides
 *      ColorModulator with the rainbow color stored in KaiaGlintColor.
 *   4. MixinGameRenderer resets KaiaGlintColor.active at the start of each frame.
 */
@Mixin(ItemRenderer.class)
public abstract class MixinItemRenderer {

    @Shadow
    public abstract void renderModelLists(BakedModel model, ItemStack stack,
                                          int combinedLight, int combinedOverlay,
                                          PoseStack poseStack, VertexConsumer buffer);

    @Inject(
            method = "render",
            at = @At(value = "INVOKE",
                     target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V",
                     shift = At.Shift.BEFORE)
    )
    private void drawRainbowGlint(ItemStack stack, ItemDisplayContext ctx, boolean leftHand,
                                   PoseStack poseStack, MultiBufferSource buffers,
                                   int light, int overlay, BakedModel model, CallbackInfo ci) {
        if (!(stack.getItem() instanceof Kaia)) return;
        if (stack.getTag() == null) return;
        if (!stack.getTag().getBoolean(NbtBooleanValues.rgbEnchantmentGlitch.getValue())) return;

        // Rainbow HSV cycle — 3-second period
        long time = System.currentTimeMillis();
        float hue = (time % 3000) / 3000f;
        int hi = (int)(hue * 6) % 6;
        float f = hue * 6 - hi;
        float[] rgb = switch (hi) {
            case 0 -> new float[]{1f, f,    0f  };
            case 1 -> new float[]{1f - f, 1f, 0f};
            case 2 -> new float[]{0f, 1f,   f   };
            case 3 -> new float[]{0f, 1f - f, 1f};
            case 4 -> new float[]{f,  0f,   1f  };
            default -> new float[]{1f, 0f, 1f - f};
        };

        // Tell MixinShaderInstance which color to use when the glint shader applies this frame
        KaiaGlintColor.color = new float[]{rgb[0], rgb[1], rgb[2], 0.8f};
        KaiaGlintColor.active = true;

        // Write glint quads into the same deferred MultiBufferSource as the item model.
        // This matches exactly what getFoilBufferDirect(..., glint=true) would use for items.
        // Depth ordering: item model (entityTranslucentCull) flushes before glint (glintDirect)
        // in the fixed-buffer iteration order, so EQUAL_DEPTH_TEST passes correctly.
        VertexConsumer glintConsumer = buffers.getBuffer(RenderType.glintDirect());
        this.renderModelLists(model, stack, light, overlay, poseStack, glintConsumer);
    }
}
