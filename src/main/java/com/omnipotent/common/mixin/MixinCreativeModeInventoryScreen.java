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
 * Port of 1.12.2 MixinGuiContainerCreative — two distinct animations for the Omnipotent tab:
 *   renderLabels    → rainbow (delay=50)  — shown as the tab header title when on the tab
 *   renderTabButton → spacial (delay=100) — shown as the hover tooltip on the tab button
 *
 * The title Component is set once at registration, so getDisplayName() must be redirected
 * to return a freshly-computed animated Component each render frame.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class MixinCreativeModeInventoryScreen {

    // Tab header title — rainbow cycling (matches 1.12.2 OmnipotentTab.getTranslationKey())
    @Redirect(method = "renderLabels",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/CreativeModeTab;getDisplayName()Lnet/minecraft/network/chat/Component;"))
    private Component rainbowTabTitle(CreativeModeTab tab) {
        if (Omnipotent.KAIA_TAB.get().equals(tab))
            return UtilityHelper.coloringRainbow("Omnipotent Mod", 50);
        return tab.getDisplayName();
    }

    // Tab button hover tooltip — spacial cycling WHITE→AQUA→BLUE (matches 1.12.2 OmnipotentTab.getSpacialName())
    @Redirect(method = "renderTabButton",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/CreativeModeTab;getDisplayName()Lnet/minecraft/network/chat/Component;"))
    private Component spacialTabTooltip(CreativeModeTab tab) {
        if (Omnipotent.KAIA_TAB.get().equals(tab))
            return UtilityHelper.coloringSpacial("Omnipotent Mod", 100);
        return tab.getDisplayName();
    }
}
