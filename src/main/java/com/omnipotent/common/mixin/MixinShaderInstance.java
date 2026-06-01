package com.omnipotent.common.mixin;

import com.omnipotent.client.render.KaiaGlintColor;
import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.shaders.Uniform;

/**
 * Overrides ColorModulator for glint shaders when the Kaia rainbow flag is active.
 *
 * ShaderInstance.apply() uploads all uniforms (including ColorModulator) to the GPU.
 * We inject at RETURN to overwrite whatever vanilla put in ColorModulator with our
 * rainbow color, then re-upload the uniform so the GPU sees the correct value.
 *
 * We check the shader name so we only affect glint shaders, not every shader draw call.
 */
@Mixin(ShaderInstance.class)
public class MixinShaderInstance {

    @Shadow @Final private String name;

    @Inject(method = "apply", at = @At("RETURN"))
    private void overrideGlintColor(CallbackInfo ci) {
        if (!KaiaGlintColor.active) return;
        if (!name.contains("glint")) return;

        ShaderInstance self = (ShaderInstance)(Object)this;
        Uniform colorMod = self.COLOR_MODULATOR;
        if (colorMod == null) return;

        float[] c = KaiaGlintColor.color;
        colorMod.set(c[0], c[1], c[2], c[3]);
        colorMod.upload();
    }
}
