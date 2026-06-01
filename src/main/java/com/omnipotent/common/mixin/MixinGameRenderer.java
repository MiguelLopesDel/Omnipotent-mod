package com.omnipotent.common.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.omnipotent.acessor.IEntityPlayer;
import com.omnipotent.client.render.KaiaGlintColor;
import com.omnipotent.util.KaiaUtil;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prevents view-bobbing for Kaia holders.
 * The original MixinEntityRenderer.applyBobbing prevented excessive camera yaw/pitch
 * changes. Here we simply cancel bobView entirely for Kaia holders so the camera stays
 * perfectly steady — matching the 1.12.2 "godlike" feel.
 */
@Mixin(GameRenderer.class)
public abstract class MixinGameRenderer {

    // Reset rainbow glint flag at the start of each render frame so it only
    // applies to frames where a rainbow Kaia actually rendered.
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void resetRainbowGlint(float partialTick, long finishNanoTime, PoseStack poseStack, CallbackInfo ci) {
        KaiaGlintColor.active = false;
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void cancelBobForKaia(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null && KaiaUtil.hasInInventoryKaia(mc.player)) {
            ci.cancel();
        }
    }

    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    private void cancelHurtBobForKaia(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null && KaiaUtil.hasInInventoryKaia(mc.player)) {
            ci.cancel();
        }
    }
}
