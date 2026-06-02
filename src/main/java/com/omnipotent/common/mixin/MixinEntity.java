package com.omnipotent.common.mixin;

import com.omnipotent.acessor.IEntity;
import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.UtilityHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class MixinEntity implements IEntity {

    @Unique
    private boolean absoluteDead;

    // TODO: re-enable when verified safe in 1.20.1 — prevents external mods from
    // changing a player's UUID (would cause Kaia to not recognize them as owner).
    //
    // @Inject(method = "setUUID(Ljava/util/UUID;)V", at = @At("HEAD"), cancellable = true)
    // private void preventUuidChange(UUID uuid, CallbackInfo ci) { ... }

    // TODO: re-enable when verified safe in 1.20.1 — prevents external mods from
    // teleporting Kaia holders into the void.
    //
    // @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"), cancellable = true)
    // private void preventVoidTeleport(double x, double y, double z, CallbackInfo ci) { ... }

    @Inject(method = "kill", at = @At("HEAD"), cancellable = true)
    private void preventKill(CallbackInfo ci) {
        Entity entity = (Entity)(Object)this;
        if (entity instanceof Player && KaiaUtil.hasInInventoryKaia(entity))
            ci.cancel();
    }

    @Inject(method = "setRemainingFireTicks", at = @At("HEAD"), cancellable = true)
    private void preventFireOnKaia(int ticks, CallbackInfo ci) {
        if (ticks <= 0) return;
        Entity entity = (Entity)(Object)this;
        if (entity instanceof Player && KaiaUtil.hasInInventoryKaia(entity))
            ci.cancel();
    }

    @Inject(method = "pick", at = @At("HEAD"), cancellable = true)
    private void interactLiquidRayTrace(double range, float partialTick, boolean waterHit,
            CallbackInfoReturnable<HitResult> cir) {
        Entity entity = (Entity)(Object)this;
        if (!(entity instanceof Player player)) return;
        KaiaUtil.findKaiaInMainHand(player).ifPresent(kaia -> {
            if (!kaia.getBoolean(NbtBooleanValues.interactLiquid)) return;

            Vec3 eye = entity.getEyePosition(partialTick);
            Vec3 look = entity.getViewVector(partialTick);
            Vec3 end = eye.add(look.x * range, look.y * range, look.z * range);
            cir.setReturnValue(entity.level().clip(
                    new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, entity)));
        });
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
