package com.omnipotent.common.mixin;

import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.omnipotent.constant.NbtBooleanValues.*;

@Mixin(Gui.class)
public abstract class MixinGuiOverlay {

    // Render Kaia status info when showInfo is enabled and Kaia is in main hand
    @Inject(method = "render", at = @At("RETURN"))
    private void renderKaiaInfo(GuiGraphics gfx, float partialTick, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;

        Optional<KaiaWrapper> opt = KaiaUtil.findKaiaInMainHand(mc.player);
        if (opt.isEmpty()) return;
        KaiaWrapper kaia = opt.get();
        if (!kaia.getBoolean(showInfo)) return;

        List<Component> lines = new ArrayList<>();
        for (NbtBooleanValues flag : NbtBooleanValues.values()) {
            String key = flag.getValue();
            if (key.equals(showInfo.getValue())
                    || key.equals(playersWhoShouldNotBeKilledInCounterAttack.getValue())
                    || key.equals(playerDontKillInDirectAttack.getValue()))
                continue;
            boolean val = kaia.getBoolean(flag);
            String label = net.minecraft.client.resources.language.I18n.get("guikaia.config." + key);
            lines.add(Component.literal(net.minecraft.ChatFormatting.GOLD
                    + label + ": "
                    + (val ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.RED)
                    + val));
        }

        int x = gfx.guiWidth() - 10;
        int y = gfx.guiHeight() - 10;
        gfx.renderComponentTooltip(mc.font, lines, x, y);
    }
}
