package com.omnipotent.common.event;

import com.omnipotent.util.KaiaUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Handles Kaia mining — area block breaking, fortune, auto-smelting.
 */
public class MiningEvent {

    /** Left-click on a block while holding Kaia → instant area break. */
    @SubscribeEvent
    public void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        if (player.isCreative()) return;
        if (!KaiaUtil.withKaiaMainHand(player)) return;

        KaiaUtil.decideBreakBlock((ServerPlayer) player, event.getPos());
        event.setCanceled(true); // prevent vanilla from starting a parallel break
    }

    /** Cancel BreakEvent so vanilla doesn't double-drop the already-removed block. */
    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        Player player = event.getPlayer();
        if (player != null && KaiaUtil.withKaiaMainHand(player)) {
            event.setCanceled(true); // our code already handled drops via decideBreakBlock
        }
    }
}
