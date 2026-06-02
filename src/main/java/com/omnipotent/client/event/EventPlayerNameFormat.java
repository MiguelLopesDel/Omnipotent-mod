package com.omnipotent.client.event;

import com.omnipotent.acessor.IEntityPlayer;
import com.omnipotent.util.KaiaUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Port of 1.12.2 EventPlayerNameFormat.
 *
 * Renders a rainbow animated name for players who have a Kaia in their inventory.
 *
 * Local player: checked directly via KaiaUtil.hasInInventoryKaia().
 * Other players: checked via IEntityPlayer.renderSpecialName(), which is set by
 * the server-side ChangedValuePacket broadcast (sent when a player logs in with Kaia).
 */
@OnlyIn(Dist.CLIENT)
public class EventPlayerNameFormat {

    private static final ChatFormatting[] COLORS = {
            ChatFormatting.YELLOW, ChatFormatting.GOLD, ChatFormatting.AQUA,
            ChatFormatting.BLUE, ChatFormatting.RED, ChatFormatting.GREEN,
            ChatFormatting.LIGHT_PURPLE
    };

    private int curColor = 0;
    private int tick = 0;

    @SubscribeEvent
    public void getName(PlayerEvent.NameFormat event) {
        if (++tick >= 3) {
            tick = 0;
            if (--curColor < 0) curColor = COLORS.length - 1;
        }

        Player player = event.getEntity();
        if (!player.hasCustomName()) return;

        boolean shouldRainbow;
        Player localPlayer = Minecraft.getInstance().player;
        if (player == localPlayer) {
            shouldRainbow = KaiaUtil.hasInInventoryKaia(player);
        } else {
            shouldRainbow = ((IEntityPlayer) player).renderSpecialName();
        }

        if (!shouldRainbow) return;

        String name = player.getCustomName().getString();
        MutableComponent rainbow = Component.empty();
        for (int i = 0; i < name.length(); i++) {
            rainbow.append(Component.literal(String.valueOf(name.charAt(i)))
                    .withStyle(COLORS[(curColor + i) % COLORS.length]));
        }
        event.setDisplayname(rainbow);
    }
}
