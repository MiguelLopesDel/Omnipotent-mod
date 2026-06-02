package com.omnipotent.common.mixin;

import com.omnipotent.Omnipotent;
import com.omnipotent.util.UtilityHelper;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import static com.omnipotent.Omnipotent.OMNIPOTENT_NAME;

@Mixin(CreativeModeInventoryScreen.class)
public abstract class MixinCreativeModeInventoryScreen {

    // Tab title (when the tab is selected and open) — rainbow cycling, same as 1.12.2
    @Redirect(method = "renderLabels",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/CreativeModeTab;getDisplayName()Lnet/minecraft/network/chat/Component;"))
    private Component rainbowTabTitle(CreativeModeTab tab) {
        if (Omnipotent.KAIA_TAB.get().equals(tab))
            return UtilityHelper.coloringRainbow(OMNIPOTENT_NAME, 50);
        return tab.getDisplayName();
    }

    // Tab hover tooltip — spacial cycling (WHITE→AQUA→BLUE), same as 1.12.2
    @Redirect(method = "checkTabHovering",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/CreativeModeTab;getDisplayName()Lnet/minecraft/network/chat/Component;"))
    private Component spacialTabTooltip(CreativeModeTab tab) {
        if (Omnipotent.KAIA_TAB.get().equals(tab))
            return UtilityHelper.coloringSpacial(OMNIPOTENT_NAME, 100);
        return tab.getDisplayName();
    }
}
