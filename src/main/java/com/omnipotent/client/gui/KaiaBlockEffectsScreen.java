package com.omnipotent.client.gui;

import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KaiaNbtPacket;
import com.omnipotent.util.KaiaConstantsNbt;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * Toggle which mob effects are blocked for the Kaia holder.
 * Active (blocked) effects are highlighted. Click to toggle.
 */
public class KaiaBlockEffectsScreen extends KaiaListScreen {

    public KaiaBlockEffectsScreen(Screen parent) {
        super(Component.translatable("guikaia.blockeffects"), parent);
    }

    @Override
    protected void buildRows() {
        allRows.clear();
        List<String> blocked = getBlockedList();

        for (var entry : ForgeRegistries.MOB_EFFECTS.getEntries()) {
            MobEffect effect = entry.getValue();
            String id = entry.getKey().location().toString();
            boolean isBlocked = blocked.contains(id);

            Component label = Component.literal(
                    effect.getDisplayName().getString()
                    + (isBlocked ? "  [BLOCKED]" : ""));

            Row row = new Row(id, effect.getDisplayName().getString(), label);
            row.color = isBlocked ? 0xFF5555 : effect.isBeneficial() ? 0xA8FFCF : 0xFFAA00;
            row.highlighted = isBlocked;
            row.payload = effect;
            allRows.add(row);
        }
    }

    @Override
    protected void extraWidgets() {
        // Back button provided by KaiaListScreen base class
    }

    @Override
    protected void renderExtra(GuiGraphics gfx, int mouseX, int mouseY) {
        gfx.drawCenteredString(font,
                Component.literal("Click to toggle effect blocking"),
                width / 2, height - extraPanelHeight() + 10, 0xAAAAAA);
    }

    @Override
    protected void onRowClicked(Row row) {
        boolean isBlocked = row.highlighted;
        NetworkRegister.sendToServer(
                new KaiaNbtPacket(KaiaConstantsNbt.effectsBlockeds, row.id, isBlocked ? 1 : 0));
        // Optimistic update — restore original beneficial/harmful color when unblocking
        MobEffect effect = (MobEffect) row.payload;
        row.highlighted = !isBlocked;
        row.color = !isBlocked ? 0xFF5555
                : effect != null && effect.isBeneficial() ? 0xA8FFCF : 0xFFAA00;
    }

    private List<String> getBlockedList() {
        var player = Minecraft.getInstance().player;
        if (player == null) return List.of();
        return KaiaUtil.findKaiaInInventory(player)
                .map(kaia -> kaia.getStringList(KaiaConstantsNbt.effectsBlockeds))
                .orElse(List.of());
    }
}
