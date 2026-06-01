package com.omnipotent.client.key;

import com.omnipotent.client.gui.KaiaConfigScreen;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.OpenBackpackPacket;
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

        if (ModKeybindings.OPEN_KAIA_BACKPACK.consumeClick()) {
            var main = mc.player.getMainHandItem();
            var off = mc.player.getOffhandItem();
            if (main.getItem() instanceof Kaia || off.getItem() instanceof Kaia) {
                NetworkRegister.sendToServer(new OpenBackpackPacket());
            }
        }

        if (ModKeybindings.OPEN_KAIA_CONFIG.consumeClick()) {
            if (KaiaUtil.hasInInventoryKaia(mc.player)) {
                mc.setScreen(new KaiaConfigScreen(mc.player));
            }
        }
    }
}
