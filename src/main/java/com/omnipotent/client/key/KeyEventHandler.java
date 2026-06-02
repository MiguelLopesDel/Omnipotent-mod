package com.omnipotent.client.key;

import com.omnipotent.client.gui.KaiaConfigScreen;
import com.omnipotent.client.gui.KaiaPlayerManagerScreen;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KaiaNbtPacket;
import com.omnipotent.common.network.packets.MoveAndBanItemsPacket;
import com.omnipotent.common.network.packets.OpenBackpackPacket;
import com.omnipotent.common.network.packets.ReturnKaiaPacket;
import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.util.KaiaConstantsNbt;
import com.omnipotent.util.KaiaUtil;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

@Mod.EventBusSubscriber(value = Dist.CLIENT, modid = com.omnipotent.Omnipotent.MODID)
public class KeyEventHandler {

    private static final Logger LOG = LogUtils.getLogger();

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;

        boolean kaiaInMain = mc.player.getMainHandItem().getItem() instanceof Kaia;
        boolean kaiaInOff  = mc.player.getOffhandItem().getItem() instanceof Kaia;

        // B — open Kaia backpack (main or offhand)
        if (ModKeybindings.OPEN_KAIA_BACKPACK.consumeClick()) {
            if (kaiaInMain || kaiaInOff)
                NetworkRegister.sendToServer(new OpenBackpackPacket());
        }

        // G and Numpad2 work even without Kaia in hand (recovery keys)
        if (ModKeybindings.RETURN_KAIA.consumeClick()) {
            LOG.warn("[GaiaG] CLIENT — G pressed, sending packet to server");
            mc.player.displayClientMessage(
                    Component.literal("[DEBUG] G pressed — sending return packet")
                            .withStyle(ChatFormatting.AQUA), false);
            NetworkRegister.sendToServer(new ReturnKaiaPacket());
        }

        if (ModKeybindings.GET_KAIA_BETWEEN_SAVES.consumeClick())
            NetworkRegister.sendToServer(new KaiaNbtPacket("getKaiaBetweenSaves", false));

        // Ctrl+H — move all inventory items into Kaia backpack (requires Kaia anywhere)
        if (event.getAction() == GLFW.GLFW_PRESS
                && event.getKey() == GLFW.GLFW_KEY_H
                && (event.getModifiers() & GLFW.GLFW_MOD_CONTROL) != 0
                && (kaiaInMain || kaiaInOff)) {
            NetworkRegister.sendToServer(new MoveAndBanItemsPacket());
            return;
        }

        // All remaining keys require Kaia in MAIN hand
        if (!kaiaInMain) return;

        // R — open Kaia config screen
        if (ModKeybindings.OPEN_KAIA_CONFIG.consumeClick())
            mc.setScreen(new KaiaConfigScreen(mc.player));

        // H — open player manager screen
        if (ModKeybindings.OPEN_PLAYER_MANAGER.consumeClick())
            mc.setScreen(new KaiaPlayerManagerScreen(new KaiaConfigScreen(mc.player)));

        // J — toggle block spectator
        if (ModKeybindings.BLOCK_SPECTATOR.consumeClick())
            NetworkRegister.sendToServer(new KaiaNbtPacket(KaiaConstantsNbt.kaiaBlockSpectator, false));

        // F — toggle block creative
        if (ModKeybindings.BLOCK_CREATIVE.consumeClick())
            NetworkRegister.sendToServer(new KaiaNbtPacket(KaiaConstantsNbt.kaiaBlockCreative, false));

        // Numpad+ — summon 5 KaiaEntities
        if (ModKeybindings.SUMMON_KAIA.consumeClick())
            NetworkRegister.sendToServer(new KaiaNbtPacket("kaiasummonswords", false));

        // Numpad- — attack with summoned entities
        if (ModKeybindings.KAIA_ATTACK.consumeClick())
            NetworkRegister.sendToServer(new KaiaNbtPacket("kaiaattackshow", "", false, -1));

        // Numpad* — toggle showInfo HUD
        if (ModKeybindings.TOGGLE_SHOW_INFO.consumeClick()) {
            KaiaUtil.findKaiaInMainHand(mc.player).ifPresent(kaia -> {
                boolean current = kaia.getBoolean(NbtBooleanValues.showInfo);
                NetworkRegister.sendToServer(new KaiaNbtPacket(
                        NbtBooleanValues.showInfo.getValue(), !current));
            });
        }
    }

    /**
     * Port of 1.12.2 GuiScreenKeyboardInputEvent.
     * Fires the "othersKeyBindingList" keys even when a screen is open.
     * Keys: G (return Kaia), Numpad2 (between saves), J (block spectator),
     *       F (block creative), Ctrl+H (move items), Ctrl+P (ban current GUI).
     */
    @SubscribeEvent
    public static void onScreenKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        int key = event.getKeyCode();
        int mods = event.getModifiers();
        boolean ctrl = (mods & GLFW.GLFW_MOD_CONTROL) != 0;

        boolean hasKaia = KaiaUtil.hasInInventoryKaia(mc.player);

        // G — return Kaia (recovery key, works anywhere)
        if (ModKeybindings.RETURN_KAIA.matches(key, event.getScanCode())) {
            NetworkRegister.sendToServer(new ReturnKaiaPacket());
            event.setCanceled(true);
            return;
        }

        // Numpad2 — get Kaia between saves
        if (ModKeybindings.GET_KAIA_BETWEEN_SAVES.matches(key, event.getScanCode())) {
            NetworkRegister.sendToServer(new KaiaNbtPacket("getKaiaBetweenSaves", false));
            event.setCanceled(true);
            return;
        }

        if (!hasKaia) return;

        // J — toggle block spectator
        if (ModKeybindings.BLOCK_SPECTATOR.matches(key, event.getScanCode())) {
            NetworkRegister.sendToServer(new KaiaNbtPacket(KaiaConstantsNbt.kaiaBlockSpectator, false));
            event.setCanceled(true);
            return;
        }

        // F — toggle block creative
        if (ModKeybindings.BLOCK_CREATIVE.matches(key, event.getScanCode())) {
            NetworkRegister.sendToServer(new KaiaNbtPacket(KaiaConstantsNbt.kaiaBlockCreative, false));
            event.setCanceled(true);
            return;
        }

        // Ctrl+H — move all inventory items to Kaia backpack
        if (ctrl && key == GLFW.GLFW_KEY_H) {
            NetworkRegister.sendToServer(new MoveAndBanItemsPacket());
            event.setCanceled(true);
            return;
        }

        // Ctrl+P — ban current screen so it can't be opened while holding Kaia
        if (ctrl && key == GLFW.GLFW_KEY_P && mc.screen != null) {
            String screenClass = mc.screen.getClass().getCanonicalName();
            NetworkRegister.sendToServer(new KaiaNbtPacket(KaiaConstantsNbt.bannedGuis, screenClass, 0));
            mc.setScreen(null);
            event.setCanceled(true);
        }
    }
}
