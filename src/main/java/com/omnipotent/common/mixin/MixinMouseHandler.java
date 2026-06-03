package com.omnipotent.common.mixin;

import com.omnipotent.util.KaiaUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Port of 1.12.2 MixinMouseHelper.grabMouseCursor @Inject.
 *
 * Blocks grabMouse() for Kaia holders when called by any code other than
 * Minecraft.setScreen() — the only legitimate path that should re-grab the
 * cursor (equivalent of 1.12.2's Minecraft.setIngameFocus()).
 *
 * Prevents external mods from forcing mouse capture state while the player
 * holds a Kaia. The internal MouseHandler click-to-grab path is also blocked,
 * matching the 1.12.2 behavior.
 *
 * Stack at injection point:
 *   [0] Thread.getStackTrace
 *   [1] this inject proxy
 *   [2] MouseHandler.grabMouse
 *   [3] the caller → must be Minecraft.setScreen
 */
@OnlyIn(Dist.CLIENT)
@Mixin(MouseHandler.class)
public abstract class MixinMouseHandler {

    @Inject(method = "grabMouse", at = @At("HEAD"), cancellable = true)
    private void blockGrabMouseForKaia(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !KaiaUtil.hasInInventoryKaia(mc.player)) return;

        StackTraceElement[] trace = Thread.currentThread().getStackTrace();
        if (trace.length > 3) {
            StackTraceElement caller = trace[3];
            if (!caller.getClassName().equals("net.minecraft.client.Minecraft")
                    || !caller.getMethodName().equals("setScreen"))
                ci.cancel();
        }
    }
}
