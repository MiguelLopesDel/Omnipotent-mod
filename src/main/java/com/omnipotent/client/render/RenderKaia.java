package com.omnipotent.client.render;

import com.omnipotent.Omnipotent;
import com.omnipotent.common.entity.KaiaEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.joml.Quaternionf;

@OnlyIn(Dist.CLIENT)
public class RenderKaia extends EntityRenderer<KaiaEntity> {

    public RenderKaia(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(KaiaEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();

        // Port of 1.12.2 transform(): rotate so the item points toward the attack target.
        // Maps the Y-up vector to the direction (dx, dy, dz) via axis-angle rotation.
        LivingEntity target = entity.getAttackTarget();
        if (target != null && target.isAlive()) {
            double dx = target.getX() - entity.getX();
            double dy = target.getY() - entity.getY();
            double dz = target.getZ() - entity.getZ();
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len > 0.001f) {
                dx /= len; dy /= len; dz /= len;
                // axis = Y × dir = (dz, 0, -dx); angle = acos(dot(Y, dir)) = acos(dy)
                float angleRad = (float) Math.acos(Math.max(-1.0, Math.min(1.0, dy)));
                float axisLen = (float) Math.sqrt(dz * dz + dx * dx);
                if (axisLen > 0.001f) {
                    poseStack.mulPose(new Quaternionf().rotationAxis(
                            angleRad, (float) dz, 0f, (float) -dx));
                }
            }
        }

        Minecraft.getInstance().getItemRenderer().renderStatic(
                new ItemStack(Omnipotent.KAIA.get()),
                ItemDisplayContext.GROUND,
                packedLight,
                OverlayTexture.NO_OVERLAY,
                poseStack,
                bufferSource,
                entity.level(),
                entity.getId()
        );

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(KaiaEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    @Override
    public boolean shouldRender(KaiaEntity entity,
                                net.minecraft.client.renderer.culling.Frustum frustum,
                                double camX, double camY, double camZ) {
        return true;
    }
}
