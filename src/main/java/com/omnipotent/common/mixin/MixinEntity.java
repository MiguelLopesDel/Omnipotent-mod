package com.omnipotent.common.mixin;

import com.omnipotent.acessor.IEntity;
import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.UtilityHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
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
    // Disabled: may interfere with legitimate UUID operations in 1.20.1.
    //
    // @Inject(method = "setUUID(Ljava/util/UUID;)V", at = @At("HEAD"), cancellable = true)
    // private void preventUuidChange(UUID uuid, CallbackInfo ci) {
    //     Entity entity = (Entity)(Object)this;
    //     if (entity instanceof Player && entity.getUUID() != null
    //             && !UtilityHelper.injectMixinIsCallerMinecraftOrForgeClass())
    //         ci.cancel();
    // }

    // TODO: re-enable when verified safe in 1.20.1 — prevents external mods from
    // teleporting Kaia holders into the void (forced teleport abuse).
    // Disabled: may interfere with legitimate teleport mechanics in 1.20.1.
    //
    // @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"), cancellable = true)
    // private void preventVoidTeleport(double x, double y, double z, CallbackInfo ci) {
    //     Entity entity = (Entity)(Object)this;
    //     if (y < -10 && KaiaUtil.hasInInventoryKaia(entity)
    //             && !UtilityHelper.injectMixinIsCallerMinecraftOrForgeClass())
    //         ci.cancel();
    // }

    // kill() bypasses hurt() — block it for Kaia players
    @Inject(method = "kill", at = @At("HEAD"), cancellable = true)
    private void preventKill(CallbackInfo ci) {
        Entity entity = (Entity)(Object)this;
        if (entity instanceof Player && KaiaUtil.hasInInventoryKaia(entity))
            ci.cancel();
    }

    // Prevent fire from sticking to Kaia holders at the source — cleaner than clearing every tick.
    // Note: this does NOT block setRemainingFireTicks when the Kaia itself sets fire on mobs.
    @Inject(method = "setRemainingFireTicks", at = @At("HEAD"), cancellable = true)
    private void preventFireOnKaia(int ticks, CallbackInfo ci) {
        if (ticks <= 0) return; // allow clearing fire
        Entity entity = (Entity)(Object)this;
        if (entity instanceof Player && KaiaUtil.hasInInventoryKaia(entity))
            ci.cancel();
    }

    /**
     * Port of 1.12.2 MixinEntity.rayTrace() @Overwrite:
     * interactLiquid=true → liquids stop the ray trace → crosshair selects liquid blocks
     *                        → player can target and break them.
     * interactLiquid=false (default) → vanilla behaviour (liquids ignored by ray trace).
     *
     * In 1.20.1, Entity.pick(range, partialTick, waterHit) replaces rayTrace().
     * waterHit=false (vanilla default) → ClipContext.Fluid.NONE → liquids transparent.
     * waterHit=true                   → ClipContext.Fluid.SOURCE_ONLY → liquids solid.
     * We force waterHit=true when interactLiquid=true on the main-hand Kaia.
     */
    @Inject(method = "pick", at = @At("HEAD"), cancellable = true)
    private void interactLiquidRayTrace(double range, float partialTick, boolean waterHit,
            CallbackInfoReturnable<net.minecraft.world.phys.HitResult> cir) {
        Entity entity = (Entity)(Object)this;
        if (!(entity instanceof Player player)) return;
        KaiaUtil.findKaiaInMainHand(player).ifPresent(kaia -> {
            if (kaia.getBoolean(NbtBooleanValues.interactLiquid)) {
                net.minecraft.world.phys.Vec3 eye = entity.getEyePosition(partialTick);
                net.minecraft.world.phys.Vec3 look = entity.getViewVector(partialTick);
                net.minecraft.world.phys.Vec3 end = eye.add(
                        look.x * range, look.y * range, look.z * range);
                cir.setReturnValue(entity.level().clip(
                        new net.minecraft.world.level.ClipContext(
                                eye, end,
                                net.minecraft.world.level.ClipContext.Block.OUTLINE,
                                net.minecraft.world.level.ClipContext.Fluid.SOURCE_ONLY,
                                entity)));
                cir.cancel();
            }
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
