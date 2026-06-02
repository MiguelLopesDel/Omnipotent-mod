package com.omnipotent.common.mixin;

import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.loading.FMLLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dev-only: when the system property {@code omnipotent.devOfflineMode=true} is set
 * (configured in the runClient Gradle task), the integrated server (LAN world)
 * runs in offline mode so a second runClient2 instance can connect without a
 * valid Mojang session.
 *
 * Never activates in production builds ({@link FMLLoader#isProduction()} guard).
 */
@Mixin(MinecraftServer.class)
public abstract class MixinMinecraftServer {

    @Inject(method = "usesAuthentication", at = @At("HEAD"), cancellable = true)
    private void devOfflineMode(CallbackInfoReturnable<Boolean> cir) {
        if (!FMLLoader.isProduction() && Boolean.getBoolean("omnipotent.devOfflineMode")) {
            cir.setReturnValue(false);
            cir.cancel();
        }
    }
}
