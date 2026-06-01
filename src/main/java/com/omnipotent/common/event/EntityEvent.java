package com.omnipotent.common.event;

import com.omnipotent.acessor.IEntityPlayer;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class EntityEvent {

    @SubscribeEvent
    public void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        boolean hasKaia = KaiaUtil.hasInInventoryKaia(player);

        if (hasKaia) {
            // Health never drops below 5
            if (player.getHealth() < 5f)
                player.setHealth(player.getMaxHealth());

            // Always extinguish fire
            if (player.isOnFire())
                player.clearFire();

            // Mark the accessor for rainbow name rendering
            if (player instanceof IEntityPlayer iep) {
                iep.setHasKaia(true);
                iep.setRenderSpecialName(true);
            }

            // Enable creative-style flight
            var abilities = player.getAbilities();
            if (!abilities.mayfly) {
                abilities.mayfly = true;
                abilities.flying = player.getAbilities().flying; // preserve state
                player.onUpdateAbilities();
            }
        }

        if (!hasKaia) {
            if (player instanceof IEntityPlayer iep) {
                iep.setHasKaia(false);
                iep.setRenderSpecialName(false);
            }
            // Remove flight if player never had it naturally
            var abilities = player.getAbilities();
            if (abilities.mayfly && !player.isCreative() && !player.isSpectator()) {
                abilities.mayfly = false;
                abilities.flying = false;
                player.onUpdateAbilities();
            }
        }
    }
}
