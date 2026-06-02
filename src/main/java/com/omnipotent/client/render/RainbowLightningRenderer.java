package com.omnipotent.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.omnipotent.common.entity.CustomLightningBolt;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

/**
 * Renders CustomLightningBolt with per-segment random RGB colors.
 * Port of 1.12.2 RenderCustomLightningBolt which used rand.nextInt(255) for R,G,B.
 */
@OnlyIn(Dist.CLIENT)
public class RainbowLightningRenderer extends EntityRenderer<CustomLightningBolt> {

    public RainbowLightningRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(CustomLightningBolt entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float[] xs = new float[8];
        float[] zs = new float[8];
        float fx = 0f, fz = 0f;
        RandomSource rnd = RandomSource.create(entity.seed);

        for (int i = 7; i >= 0; i--) {
            xs[i] = fx;
            zs[i] = fz;
            fx += rnd.nextInt(11) - 5;
            fz += rnd.nextInt(11) - 5;
        }

        VertexConsumer vc = buffer.getBuffer(RenderType.lightning());
        Matrix4f mat = poseStack.last().pose();

        // Use time-based hue cycling for the rainbow effect
        float hue = (System.currentTimeMillis() % 3000) / 3000f;

        boolean solid = entity.isSolidRender();

        for (int j = 0; j < 4; j++) {
            RandomSource rnd2 = RandomSource.create(entity.seed);
            for (int k = 0; k < 3; k++) {
                int l = 7, i1 = 0;
                if (k > 0) { l = 7 - k; i1 = l - 2; }

                float f2 = xs[l] - fx;
                float f3 = zs[l] - fz;

                for (int j1 = l; j1 >= i1; j1--) {
                    float f4 = f2, f5 = f3;
                    if (k == 0) {
                        f2 += rnd2.nextInt(11) - 5;
                        f3 += rnd2.nextInt(11) - 5;
                    } else {
                        f2 += rnd2.nextInt(31) - 15;
                        f3 += rnd2.nextInt(31) - 15;
                    }

                    float segHue = (hue + j1 / 8f) % 1f;
                    float[] rgb = hsvToRgb(segHue, 1f, 1f);

                    float w1 = 0.1f + j * 0.2f;
                    float w2 = 0.1f + j * 0.2f;
                    if (k == 0) { w1 *= j1 * 0.1f + 1f; w2 *= (j1 - 1f) * 0.1f + 1f; }

                    // solid: uniform alpha; fade: base bright → tip transparent (1.12.2 glow style)
                    float aBottom = solid ? 0.3f : 0.8f;
                    float aTop    = solid ? 0.3f : 0.0f;

                    quad(mat, vc, f2, f3, j1, f4, f5, rgb[0], rgb[1], rgb[2], aBottom, aTop, w1, w2, false, false, true, false);
                    quad(mat, vc, f2, f3, j1, f4, f5, rgb[0], rgb[1], rgb[2], aBottom, aTop, w1, w2, true, false, true, true);
                    quad(mat, vc, f2, f3, j1, f4, f5, rgb[0], rgb[1], rgb[2], aBottom, aTop, w1, w2, true, true, false, true);
                    quad(mat, vc, f2, f3, j1, f4, f5, rgb[0], rgb[1], rgb[2], aBottom, aTop, w1, w2, false, true, false, false);
                }
            }
        }
    }

    private static void quad(Matrix4f mat, VertexConsumer vc,
                              float x1, float z1, int idx, float x2, float z2,
                              float r, float g, float b,
                              float aBottom, float aTop,
                              float w1, float w2,
                              boolean a, boolean b2, boolean c, boolean d) {
        vc.vertex(mat, x1 + (a ? w2 : -w2), idx * 16f,     z1 + (b2 ? w2 : -w2)).color(r, g, b, aBottom).endVertex();
        vc.vertex(mat, x2 + (a ? w1 : -w1), (idx+1) * 16f, z2 + (b2 ? w1 : -w1)).color(r, g, b, aTop).endVertex();
        vc.vertex(mat, x2 + (c ? w1 : -w1), (idx+1) * 16f, z2 + (d ? w1 : -w1)).color(r, g, b, aTop).endVertex();
        vc.vertex(mat, x1 + (c ? w2 : -w2), idx * 16f,     z1 + (d ? w2 : -w2)).color(r, g, b, aBottom).endVertex();
    }

    private static float[] hsvToRgb(float h, float s, float v) {
        int hi = (int)(h * 6) % 6;
        float f = h * 6 - (int)(h * 6);
        float p = v*(1-s), q = v*(1-f*s), t = v*(1-(1-f)*s);
        return switch (hi) {
            case 0 -> new float[]{v, t, p};
            case 1 -> new float[]{q, v, p};
            case 2 -> new float[]{p, v, t};
            case 3 -> new float[]{p, q, v};
            case 4 -> new float[]{t, p, v};
            default -> new float[]{v, p, q};
        };
    }

    @Override
    public ResourceLocation getTextureLocation(CustomLightningBolt entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
