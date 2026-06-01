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
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B,
            "key.categories.omnipotent");

    public static final KeyMapping OPEN_KAIA_CONFIG = new KeyMapping(
            "key.omnipotent.open_config",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R,
            "key.categories.omnipotent");

    /** H — open player manager screen */
    public static final KeyMapping OPEN_PLAYER_MANAGER = new KeyMapping(
            "key.omnipotent.player_manager",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H,
            "key.categories.omnipotent");

    /** J — toggle Block Spectator mode */
    public static final KeyMapping BLOCK_SPECTATOR = new KeyMapping(
            "key.omnipotent.block_spectator",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J,
            "key.categories.omnipotent");

    /** F — toggle Block Creative mode */
    public static final KeyMapping BLOCK_CREATIVE = new KeyMapping(
            "key.omnipotent.block_creative",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F,
            "key.categories.omnipotent");

    /** Numpad + — summon 5 KaiaEntity companions */
    public static final KeyMapping SUMMON_KAIA = new KeyMapping(
            "key.omnipotent.summon_kaia",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_KP_ADD,
            "key.categories.omnipotent");

    /** Numpad - — direct summoned KaiaEntities to attack the targeted entity */
    public static final KeyMapping KAIA_ATTACK = new KeyMapping(
            "key.omnipotent.kaia_attack",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_KP_SUBTRACT,
            "key.categories.omnipotent");

    /** Numpad * — toggle showInfo HUD */
    public static final KeyMapping TOGGLE_SHOW_INFO = new KeyMapping(
            "key.omnipotent.show_info",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_KP_MULTIPLY,
            "key.categories.omnipotent");

    /** G — return branded Kaias to owner inventory */
    public static final KeyMapping RETURN_KAIA = new KeyMapping(
            "key.omnipotent.return_kaia",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G,
            "key.categories.omnipotent");

    /** Numpad 2 — recover Kaia from save files (between saves) */
    public static final KeyMapping GET_KAIA_BETWEEN_SAVES = new KeyMapping(
            "key.omnipotent.get_kaia_between_saves",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_KP_2,
            "key.categories.omnipotent");

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_KAIA_BACKPACK);
        event.register(OPEN_KAIA_CONFIG);
        event.register(OPEN_PLAYER_MANAGER);
        event.register(BLOCK_SPECTATOR);
        event.register(BLOCK_CREATIVE);
        event.register(SUMMON_KAIA);
        event.register(KAIA_ATTACK);
        event.register(TOGGLE_SHOW_INFO);
        event.register(RETURN_KAIA);
        event.register(GET_KAIA_BETWEEN_SAVES);
    }
}
