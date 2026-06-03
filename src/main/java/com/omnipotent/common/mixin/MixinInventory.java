package com.omnipotent.common.mixin;

import com.omnipotent.common.item.Kaia;
import com.omnipotent.util.KaiaUtil;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

@Mixin(Inventory.class)
public abstract class MixinInventory {

    @Shadow
    public Player player;

    // Block /clear (and effect-apply clears) for Kaia holders
    @Inject(method = "clearOrCountMatchingItems", at = @At("HEAD"), cancellable = true)
    private void blockClear(Predicate<ItemStack> predicate, int maxCount,
            net.minecraft.world.Container inventory, CallbackInfoReturnable<Integer> cir) {
        if (KaiaUtil.hasInInventoryKaia(player)) {
            net.minecraft.network.chat.Component msg = player.level().isClientSide ? null :
                    player.level().getServer() != null ? buildBeyondCommandsMsg() : null;
            if (msg != null)
                player.level().getServer().getPlayerList().broadcastSystemMessage(msg, false);
            cir.setReturnValue(0);
            cir.cancel();
        }
    }

    // Port of 1.12.2 MixinInventoryPlayer.clear() @Overwrite — blocks full inventory wipe.
    // clearContent() can be called by any mod directly, bypassing clearOrCountMatchingItems.
    @Inject(method = "clearContent", at = @At("HEAD"), cancellable = true)
    private void blockClearContent(CallbackInfo ci) {
        if (player != null && KaiaUtil.hasInInventoryKaia(player))
            ci.cancel();
    }

    // Block death inventory drops for Kaia holders
    @Inject(method = "dropAll", at = @At("HEAD"), cancellable = true)
    private void blockDropAll(CallbackInfo ci) {
        if (player != null && KaiaUtil.hasInInventoryKaia(player))
            ci.cancel();
    }

    // Block adding banned items to the inventory
    @Inject(method = "add(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void blockBannedItemAdd(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (player == null || stack.isEmpty()) return;
        KaiaUtil.findKaiaInInventory(player).filter(kaia -> kaia.itemIsBanned(stack.getItem()))
                .ifPresent(kaia -> {
                    cir.setReturnValue(false);
                    cir.cancel();
                });
    }

    // Prevent Kaia from being ejected by setItem (e.g. from external mods)
    @Inject(method = "setItem", at = @At("HEAD"), cancellable = true)
    private void protectKaiaSlot(int index, ItemStack stack, CallbackInfo ci) {
        Inventory inv = (Inventory)(Object)this;
        if (index < 0 || index >= inv.getContainerSize()) return;
        ItemStack current = inv.getItem(index);
        if (current.getItem() instanceof Kaia && !isCallerTrusted()) {
            ci.cancel();
        } else if (player != null && !stack.isEmpty()) {
            KaiaUtil.findKaiaInInventory(player).filter(kaia -> kaia.itemIsBanned(stack.getItem()))
                    .ifPresent(kaia -> ci.cancel());
        }
    }

    // protect deleteStack — only allow deletion of Kaia with "noowner" flag
    // Port of 1.12.2 MixinInventoryPlayer.deleteStack injection
    @Inject(method = "removeItem(Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void protectKaiaDelete(ItemStack stack, CallbackInfo ci) {
        if (!(stack.getItem() instanceof Kaia)) return;
        var tag = stack.getOrCreateTag();
        if (!tag.contains("noowner"))
            ci.cancel();
        else
            tag.remove("noowner");
    }

    private static boolean isCallerTrusted() {
        StackTraceElement[] trace = Thread.currentThread().getStackTrace();
        if (trace.length > 3) {
            String caller = trace[3].getClassName();
            return caller.startsWith("net.minecraft")
                    || caller.startsWith("net.minecraftforge")
                    || caller.startsWith("com.omnipotent");
        }
        return false;
    }

    private net.minecraft.network.chat.Component buildBeyondCommandsMsg() {
        // Each player sees this in their own language via the translatable component.
        // Port of 1.12.2 FMLCommonHandler.getCurrentLanguage() pt_br/en check.
        return net.minecraft.network.chat.Component
                .translatable("omnipotent.message.beyond_commands", player.getDisplayName())
                .withStyle(net.minecraft.ChatFormatting.DARK_RED);
    }
}
