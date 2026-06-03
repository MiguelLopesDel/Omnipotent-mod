package com.omnipotent.common.mixin;

import com.omnipotent.common.item.Kaia;
import com.omnipotent.util.KaiaUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.KillCommand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

@Mixin(KillCommand.class)
public abstract class MixinKillCommand {

    /**
     * Port of 1.12.2 MixinKillCommand.execute() @Overwrite.
     * Blocks /kill for Kaia holders and Kaia item entities.
     * When a protected entity is targeted, broadcasts "KAIA CANNOT BE KILLED"
     * to all players (port of KaiaUtil.kaiaKillCommandMessage()).
     *
     * Note: findEntities() returns .toList() (unmodifiable) — we must NOT call
     * removeIf() on the original collection. We copy to a mutable list first.
     */
    @Inject(method = "kill", at = @At("HEAD"), cancellable = true)
    private static void blockKillForKaia(CommandSourceStack source,
            Collection<? extends Entity> targets, CallbackInfoReturnable<Integer> cir) {

        boolean hasProtected = targets.stream().anyMatch(MixinKillCommand::isProtected);
        if (!hasProtected) return;

        // Broadcast to all players — port of KaiaUtil.kaiaKillCommandMessage()
        Component msg = Component.translatable("omnipotent.message.kaia_cannot_be_killed")
                .withStyle(ChatFormatting.DARK_PURPLE);
        source.getServer().getPlayerList().broadcastSystemMessage(msg, false);

        // Kill only the non-protected entities, replicating KillCommand.kill() logic
        List<Entity> allowed = targets.stream()
                .filter(e -> !isProtected(e))
                .collect(Collectors.toList());

        for (Entity entity : allowed) {
            entity.kill();
        }

        if (!allowed.isEmpty()) {
            if (allowed.size() == 1) {
                Entity single = allowed.get(0);
                source.sendSuccess(() -> Component.translatable(
                        "commands.kill.success.single", single.getDisplayName()), true);
            } else {
                source.sendSuccess(() -> Component.translatable(
                        "commands.kill.success.multiple", allowed.size()), true);
            }
        }

        cir.setReturnValue(allowed.size());
        cir.cancel();
    }

    private static boolean isProtected(Entity entity) {
        if (entity instanceof ItemEntity ie && ie.getItem().getItem() instanceof Kaia)
            return true;
        return KaiaUtil.hasInInventoryKaia(entity);
    }
}
