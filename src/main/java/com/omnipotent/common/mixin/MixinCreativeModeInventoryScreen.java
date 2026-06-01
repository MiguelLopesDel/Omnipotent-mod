package com.omnipotent.common.mixin;

import com.omnipotent.Omnipotent;
import com.omnipotent.util.UtilityHelper;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Makes the Omnipotent creative tab title cycle through rainbow colours in real time.
 * The title Component is set once at registration, so we must redirect getDisplayName()
 * calls to return a freshly-computed rainbow Component each render frame.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class MixinCreativeModeInventoryScreen {

    // Tab header title (top-left of the inventory GUI)
    @Redirect(method = "renderLabels",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/CreativeModeTab;getDisplayName()Lnet/minecraft/network/chat/Component;"))
    private Component rainbowTabTitle(CreativeModeTab tab) {
        if (Omnipotent.KAIA_TAB.get().equals(tab))
            return UtilityHelper.coloringRainbow("Omnipotent Mod", 50);
        return tab.getDisplayName();
    }

    // Tab button hover tooltip
    @Redirect(method = "renderTabButton",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/CreativeModeTab;getDisplayName()Lnet/minecraft/network/chat/Component;"))
    private Component rainbowTabTooltip(CreativeModeTab tab) {
        if (Omnipotent.KAIA_TAB.get().equals(tab))
            return UtilityHelper.coloringRainbow("Omnipotent Mod", 50);
        return tab.getDisplayName();
    }
}
