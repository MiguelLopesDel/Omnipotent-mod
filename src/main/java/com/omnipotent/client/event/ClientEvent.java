package com.omnipotent.client.event;

import com.omnipotent.Omnipotent;
import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KillPacket;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
import com.omnipotent.util.UtilityHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.sounds.Musics;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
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

    @SubscribeEvent(priority = EventPriority.LOWEST)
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

        // Port of 1.12.2: prevent external/mod code from closing the screen of a Kaia holder
        if (event.getNewScreen() == null) {
            if (!UtilityHelper.injectMixinIsCallerMinecraftOrForgeClass())
                event.setCanceled(true);
            return;
        }

        // Never show the death screen when Kaia is held
        if (event.getNewScreen() instanceof DeathScreen) {
            event.setCanceled(true);
            return;
        }

        // Close current screen if there's a new one and both are banned
        if (event.getCurrentScreen() != null) {
            String currentName = event.getCurrentScreen().getClass().getName();
            String newName = event.getNewScreen().getClass().getName();
            if (kaia.guiIsBanned(currentName) && kaia.guiIsBanned(newName)) {
                Minecraft.getInstance().setScreen(null);
                event.setCanceled(true);
                return;
            }
        }

        // Ban specific GUIs
        if (kaia.guiIsBanned(event.getNewScreen().getClass().getName()))
            event.setCanceled(true);
    }

    // ---- Sealed dimension — fog color & music ----
    // Port of 1.12.2 WorldProviderMod.getFogColor() and getMusicType()

    /** Light-blue fog (R=0.753, G=0.847, B=1.0) matching the 1.12.2 WorldProviderMod. */
    @SubscribeEvent
    public void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.level().dimension().equals(Omnipotent.SEALED_LEVEL)) {
            event.setRed(0.753f);
            event.setGreen(0.847f);
            event.setBlue(1.0f);
        }
    }

    /**
     * Play menu music while in the sealed dimension (port of getMusicType → MENU).
     * Triggers once on dimension entry to avoid spamming the music manager each tick.
     */
    private String lastDimension = "";

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null) { lastDimension = ""; return; }

        String current = mc.player.level().dimension().location().toString();
        if (current.equals(lastDimension)) return;
        lastDimension = current;

        if (mc.player.level().dimension().equals(Omnipotent.SEALED_LEVEL))
            mc.getMusicManager().startPlaying(Musics.MENU);
    }
}
