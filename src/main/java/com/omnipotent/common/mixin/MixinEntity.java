package com.omnipotent.common.mixin;

import com.omnipotent.acessor.IEntity;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.UtilityHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(Entity.class)
public abstract class MixinEntity implements IEntity {

    @Unique
    private boolean absoluteDead;

    // Prevent external code from changing a player's UUID
    @Inject(method = "setUUID(Ljava/util/UUID;)V", at = @At("HEAD"), cancellable = true)
    private void preventUuidChange(UUID uuid, CallbackInfo ci) {
        Entity entity = (Entity)(Object)this;
        if (entity instanceof Player && entity.getUUID() != null
                && !UtilityHelper.injectMixinIsCallerMinecraftOrForgeClass())
            ci.cancel();
    }

    // Prevent Kaia player from being teleported into the void (explicit descriptor avoids overload ambiguity)
    @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"), cancellable = true)
    private void preventVoidTeleport(double x, double y, double z, CallbackInfo ci) {
        Entity entity = (Entity)(Object)this;
        if (y < -10 && KaiaUtil.hasInInventoryKaia(entity)
                && !UtilityHelper.injectMixinIsCallerMinecraftOrForgeClass())
            ci.cancel();
    }

    // kill() bypasses hurt() — block it for Kaia players
    @Inject(method = "kill", at = @At("HEAD"), cancellable = true)
    private void preventKill(CallbackInfo ci) {
        Entity entity = (Entity)(Object)this;
        if (entity instanceof Player && KaiaUtil.hasInInventoryKaia(entity))
            ci.cancel();
    }

    @Override
    public void setAbsoluteDead() {
        this.absoluteDead = true;
        ((Entity)(Object)this).discard();
    }

    @Override
    public boolean isAbsoluteDead() {
        return absoluteDead;
    }
}
