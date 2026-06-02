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
 * Port of 1.12.2 MixinGuiContainerCreative.
 *
 * Renders the Omnipotent creative tab header with rainbow-colour cycling, matching
 * the 1.12.2 {@code OmnipotentTab.getTranslationKey()} (rainbow, delay=50).
 *
 * The title Component is set once at registration — {@code getDisplayName()} must be
 * redirected to return a freshly-computed animated Component each render frame.
 *
 * Note: the tab button hover tooltip used a separate spacial-colour effect in 1.12.2
 * ({@code OmnipotentTab.getSpacialName()}, WHITE→AQUA→BLUE). In 1.20.1 the
 * {@code renderTabButton} method does NOT call {@code getDisplayName()} — it only
 * draws the icon texture. The hover tooltip text is drawn by a layered-render graph
 * that goes through a different code path. Replicating the spacial tooltip would
 * require a more complex approach; deferred until the visual impact is assessed in-game.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class MixinCreativeModeInventoryScreen {

    @Redirect(method = "renderLabels",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/CreativeModeTab;getDisplayName()Lnet/minecraft/network/chat/Component;"))
    private Component rainbowTabTitle(CreativeModeTab tab) {
        if (Omnipotent.KAIA_TAB.get().equals(tab))
            return UtilityHelper.coloringRainbow("Omnipotent Mod", 50);
        return tab.getDisplayName();
    }
}
