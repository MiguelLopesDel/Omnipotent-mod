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

@Mixin(GameRenderer.class)
public abstract class MixinGameRenderer {

    // Reset rainbow glint flag at the start of each render frame so it only
    // applies to frames where a rainbow Kaia actually rendered.
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void resetRainbowGlint(float partialTick, long finishNanoTime, PoseStack poseStack, CallbackInfo ci) {
        KaiaGlintColor.active = false;
    }

    // TODO: porta de 1.12.2 MixinEntityRenderer.applyBobbing — limitava cameraYaw e
    // cameraPitch a 5.0F por frame para Kaia holders (proteção contra mods que giram
    // câmera + efeito "câmera divina"). Em 1.20.1 bobView/bobHurt são os equivalentes
    // mais próximos, mas o campo prevCameraYaw/prevCameraPitch não existe mais na mesma
    // forma. Reativar quando houver caminho claro para o equivalente 1.20.1.
    //
    // @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    // private void cancelBobForKaia(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
    //     net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
    //     if (mc.player != null && KaiaUtil.hasInInventoryKaia(mc.player)) ci.cancel();
    // }
    //
    // @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    // private void cancelHurtBobForKaia(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
    //     net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
    //     if (mc.player != null && KaiaUtil.hasInInventoryKaia(mc.player)) ci.cancel();
    // }
}
