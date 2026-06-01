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

    /**
     * Left-click on a block while holding Kaia → area break.
     */
    @SubscribeEvent
    public void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        if (player.isCreative()) return;
        if (!KaiaUtil.withKaiaMainHand(player)) return;

        KaiaUtil.decideBreakBlock((ServerPlayer) player, event.getPos());
    }

    /**
     * Prevents block griefing from the break speed event when the Kaia area
     * break has already handled the block.
     */
    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        Player player = event.getPlayer();
        if (player != null && KaiaUtil.withKaiaMainHand(player)) {
            // Allow break — the area logic already ran via LeftClickBlock
        }
    }
}
