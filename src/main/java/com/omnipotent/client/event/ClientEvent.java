package com.omnipotent.client.event;

import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KillPacket;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Optional;

@OnlyIn(Dist.CLIENT)
public class ClientEvent {

    /**
     * Left-click empty (swing in air) → send KillPacket to trigger cone kill on server.
     * Fires client-side only; rangeAttack > 5 check is in KaiaUtil.killArea().
     */
    @SubscribeEvent
    public void onLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        Player player = event.getEntity();
        if (!KaiaUtil.withKaiaMainHand(player)) return;
        NetworkRegister.sendToServer(new KillPacket());
    }

    @SubscribeEvent
    public void onGuiOpen(ScreenEvent.Opening event) {
        Player player = Minecraft.getInstance().player;
        if (player == null && event.getNewScreen() instanceof DeathScreen) {
            event.setCanceled(true);
            return;
        }
        if (player == null) return;

        Optional<KaiaWrapper> optKaia = KaiaUtil.findKaiaInInventory(player);
        if (optKaia.isEmpty()) return;

        KaiaWrapper kaia = optKaia.get();

        // Never show the death screen when Kaia is held
        if (event.getNewScreen() instanceof DeathScreen) {
            event.setCanceled(true);
            return;
        }

        // Close current screen if there's a new one and current is banned
        if (event.getCurrentScreen() != null && event.getNewScreen() != null) {
            String currentName = event.getCurrentScreen().getClass().getName();
            String newName = event.getNewScreen().getClass().getName();
            if (kaia.guiIsBanned(currentName) && kaia.guiIsBanned(newName)) {
                Minecraft.getInstance().setScreen(null);
                event.setCanceled(true);
            }
        }

        // Ban specific GUIs
        if (event.getNewScreen() != null && kaia.guiIsBanned(event.getNewScreen().getClass().getName())) {
            event.setCanceled(true);
        }
    }
}
