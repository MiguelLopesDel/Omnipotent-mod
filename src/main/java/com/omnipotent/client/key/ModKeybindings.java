package com.omnipotent.client.key;

import com.mojang.blaze3d.platform.InputConstants;
import com.omnipotent.Omnipotent;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(value = Dist.CLIENT, modid = Omnipotent.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModKeybindings {

    public static final KeyMapping OPEN_KAIA_BACKPACK = new KeyMapping(
            "key.omnipotent.open_backpack",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            "key.categories.omnipotent"
    );

    public static final KeyMapping OPEN_KAIA_CONFIG = new KeyMapping(
            "key.omnipotent.open_config",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            "key.categories.omnipotent"
    );

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_KAIA_BACKPACK);
        event.register(OPEN_KAIA_CONFIG);
    }
}
