package com.omnipotent.common.container;

import com.omnipotent.Omnipotent;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModMenuTypes {

    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, Omnipotent.MODID);

    public static final RegistryObject<MenuType<KaiaContainerMenu>> KAIA_CONTAINER =
            MENU_TYPES.register("kaia_container",
                    () -> IForgeMenuType.create(KaiaContainerMenu::new));
}
