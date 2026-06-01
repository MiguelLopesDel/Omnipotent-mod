package com.omnipotent.integration;

import com.omnipotent.Omnipotent;
import com.omnipotent.common.container.KaiaContainerMenu;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI integration — registers the Kaia backpack crafting grid for
 * recipe transfer (click JEI recipe → fills crafting slots).
 * Port of 1.12.2 OmniJei.
 */
@JeiPlugin
public class OmniJei implements IModPlugin {

    private static final ResourceLocation ID = new ResourceLocation(Omnipotent.MODID, "jei_plugin");

    @Override
    public ResourceLocation getPluginUid() {
        return ID;
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration reg) {
        reg.addRecipeTransferHandler(
                KaiaContainerMenu.class,
                com.omnipotent.common.container.ModMenuTypes.KAIA_CONTAINER.get(),
                RecipeTypes.CRAFTING,
                1, 9,   // craft matrix: slots 1-9
                10, 91  // inventory: slots 10-100 (81 backpack slots + misc)
        );
    }
}
