package com.omnipotent.client.gui;

import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KaiaNbtPacket;
import com.omnipotent.util.KaiaConstantsNbt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * Apply permanent mob effects to the Kaia holder.
 * Shows all effects; active ones are highlighted. Click to add at the given level, or remove.
 */
public class KaiaPotionApplyScreen extends KaiaListScreen {

    private EditBox levelBox;

    private static final int PANEL = 46;

    public KaiaPotionApplyScreen(Screen parent) {
        super(Component.translatable("guikaia.potion"), parent);
    }

    @Override protected int extraPanelHeight() { return PANEL; }

    @Override
    protected void buildRows() {
        allRows.clear();
        Map<MobEffect, MobEffectInstance> active = getActiveEffects();

        for (var entry : ForgeRegistries.MOB_EFFECTS.getEntries()) {
            MobEffect effect = entry.getValue();
            String id = entry.getKey().location().toString();
            MobEffectInstance inst = active.get(effect);
            int currentLvl = inst != null ? inst.getAmplifier() + 1 : 0;

            Component label = currentLvl > 0
                    ? Component.literal(effect.getDisplayName().getString() + "  [" + currentLvl + "]")
                    : effect.getDisplayName();

            Row row = new Row(id, effect.getDisplayName().getString(), label);
            row.color = currentLvl > 0 ? 0xFFFF55 : effect.isBeneficial() ? 0xA8FFCF : 0xFF7777;
            row.highlighted = currentLvl > 0;
            row.payload = effect;
            allRows.add(row);
        }
    }

    @Override
    protected void extraWidgets() {
        // Row 2 (bottom row): Level label + input box — Back is added by base class
        int row2Y = height - PANEL + 26;
        levelBox = new EditBox(font, width / 2 - 35, row2Y, 70, 14, Component.literal("Level"));
        levelBox.setValue("1");
        levelBox.setMaxLength(3);
        levelBox.setHint(Component.literal("Level"));
        addWidget(levelBox);
    }

    @Override
    protected void renderExtra(GuiGraphics gfx, int mouseX, int mouseY) {
        // Row 1: help text
        gfx.drawCenteredString(font,
                Component.literal("Click to apply / remove effect"),
                width / 2, height - PANEL + 6, 0xAAAAAA);
        // Row 2: Level label + box
        gfx.drawString(font, Component.literal("Level:"),
                width / 2 - 68, height - PANEL + 29, 0xCCCCCC, false);
        levelBox.render(gfx, 0, 0, 0);
    }

    @Override
    protected void onRowClicked(Row row) {
        MobEffect effect = (MobEffect) row.payload;
        // Use row.highlighted as the authoritative "is active" state for optimistic updates.
        // getActiveEffects() lags behind because the server applies the effect asynchronously.
        boolean isActive = row.highlighted;

        int lvl = isActive ? 0 : parseLevelBox();
        NetworkRegister.sendToServer(
                new KaiaNbtPacket(KaiaConstantsNbt.kaiaPotion, row.id, lvl));

        // Optimistic update: flip the highlight immediately so feedback is instant
        row.highlighted = !isActive;
        row.color = !isActive ? 0xFFFF55 : effect.isBeneficial() ? 0xA8FFCF : 0xFF7777;
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (levelBox.isFocused()) return levelBox.charTyped(c, mods);
        return super.charTyped(c, mods);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (levelBox.isFocused() && levelBox.keyPressed(key, scan, mods)) return true;
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (levelBox.mouseClicked(mx, my, btn)) {
            setFocused(levelBox);
            return true;
        }
        return super.mouseClicked(mx, my, btn);
    }

    private Map<MobEffect, MobEffectInstance> getActiveEffects() {
        var player = Minecraft.getInstance().player;
        if (player == null) return Map.of();
        return player.getActiveEffects().stream()
                .collect(Collectors.toMap(MobEffectInstance::getEffect, e -> e));
    }

    private int parseLevelBox() {
        try { return Math.max(1, Math.min(255, Integer.parseInt(levelBox.getValue().trim()))); }
        catch (NumberFormatException e) { return 1; }
    }
}
