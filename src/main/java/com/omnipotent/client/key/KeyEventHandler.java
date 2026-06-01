package com.omnipotent.client.key;

import com.omnipotent.client.gui.KaiaConfigScreen;
import com.omnipotent.client.gui.KaiaPlayerManagerScreen;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KaiaNbtPacket;
import com.omnipotent.common.network.packets.OpenBackpackPacket;
import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.util.KaiaConstantsNbt;
import com.omnipotent.util.KaiaUtil;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(value = Dist.CLIENT)
public class KeyEventHandler {

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        boolean hasKaia = KaiaUtil.hasInInventoryKaia(mc.player);

        // B — open Kaia backpack
        if (ModKeybindings.OPEN_KAIA_BACKPACK.consumeClick()) {
            var main = mc.player.getMainHandItem();
            var off  = mc.player.getOffhandItem();
            if (main.getItem() instanceof Kaia || off.getItem() instanceof Kaia)
                NetworkRegister.sendToServer(new OpenBackpackPacket());
        }

        // R — open Kaia config screen
        if (ModKeybindings.OPEN_KAIA_CONFIG.consumeClick() && hasKaia)
            mc.setScreen(new KaiaConfigScreen(mc.player));

        // H — open player manager screen
        if (ModKeybindings.OPEN_PLAYER_MANAGER.consumeClick() && hasKaia)
            mc.setScreen(new KaiaPlayerManagerScreen(new KaiaConfigScreen(mc.player)));

        // J — toggle block spectator (IBlockMode.blockNoEditMode)
        if (ModKeybindings.BLOCK_SPECTATOR.consumeClick() && hasKaia)
            NetworkRegister.sendToServer(new KaiaNbtPacket(KaiaConstantsNbt.kaiaBlockSpectator, false));

        // F — toggle block creative (IBlockMode.blockCreativeMode)
        if (ModKeybindings.BLOCK_CREATIVE.consumeClick() && hasKaia)
            NetworkRegister.sendToServer(new KaiaNbtPacket(KaiaConstantsNbt.kaiaBlockCreative, false));

        // Numpad+ — summon 5 KaiaEntities
        if (ModKeybindings.SUMMON_KAIA.consumeClick() && hasKaia)
            NetworkRegister.sendToServer(new KaiaNbtPacket("kaiasummonswords", false));

        // Numpad- — direct summoned entities to attack (look target, type1)
        if (ModKeybindings.KAIA_ATTACK.consumeClick() && hasKaia)
            NetworkRegister.sendToServer(new KaiaNbtPacket("kaiaattackshow", "", false, -1));

        // Numpad* — toggle showInfo HUD
        if (ModKeybindings.TOGGLE_SHOW_INFO.consumeClick() && hasKaia) {
            KaiaUtil.findKaiaInInventory(mc.player).ifPresent(kaia -> {
                boolean current = kaia.getBoolean(NbtBooleanValues.showInfo);
                NetworkRegister.sendToServer(new KaiaNbtPacket(
                        NbtBooleanValues.showInfo.getValue(), !current));
            });
        }

        // G — return branded Kaias to inventory (works even without Kaia in hand)
        if (ModKeybindings.RETURN_KAIA.consumeClick())
            NetworkRegister.sendToServer(new com.omnipotent.common.network.packets.ReturnKaiaPacket());

        // Numpad2 — recover Kaia from other save files (between saves)
        if (ModKeybindings.GET_KAIA_BETWEEN_SAVES.consumeClick())
            NetworkRegister.sendToServer(new KaiaNbtPacket("getKaiaBetweenSaves", false));
    }
}
