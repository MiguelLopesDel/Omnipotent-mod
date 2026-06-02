package com.omnipotent.client.gui;

import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KaiaNbtPacket;
import com.omnipotent.util.KaiaConstantsNbt;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * Apply permanent effects to the Kaia holder (stored in kaiaPotion NBT).
 *
 * Color legend:
 *   Yellow (highlighted)  = effect is active at the shown level
 *   Green                  = beneficial effect, not active
 *   Red                    = harmful effect, not active
 *
 * Click: if active → remove (level 0). If inactive → apply at the level in the box.
 */
public class KaiaPotionApplyScreen extends KaiaListScreen {

    private static final int PANEL = 46;
    private EditBox levelBox;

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
            if (!effect.isBeneficial()) continue; // port of 1.12.2: only show beneficial effects
            String id = entry.getKey().location().toString();
            int lvl = 0;
            MobEffectInstance inst = active.get(effect);
            if (inst != null) lvl = inst.getAmplifier() + 1;

            // Build rich label with coloured indicators
            Component label;
            if (lvl > 0) {
                label = Component.literal("✔ ").withStyle(ChatFormatting.GREEN)
                        .append(effect.getDisplayName().plainCopy()
                                .withStyle(ChatFormatting.YELLOW))
                        .append(Component.literal("  [" + lvl + "]").withStyle(ChatFormatting.GOLD));
            } else {
                label = Component.literal("   ").append(effect.getDisplayName().plainCopy()
                        .withStyle(effect.isBeneficial() ? ChatFormatting.GREEN : ChatFormatting.RED));
            }

            Row row = new Row(id, effect.getDisplayName().getString(), label);
            row.color = lvl > 0 ? 0xFFFF55 : effect.isBeneficial() ? 0xA8FFCF : 0xFF7777;
            row.highlighted = lvl > 0;
            row.payload = effect;
            allRows.add(row);
        }
    }

    @Override
    protected void extraWidgets() {
        int row2Y = height - PANEL + 26;
        levelBox = new EditBox(font, width / 2 - 35, row2Y, 70, 14, Component.literal("Level"));
        levelBox.setValue("1");
        levelBox.setMaxLength(3);
        levelBox.setHint(Component.literal("Level"));
        addWidget(levelBox);
    }

    @Override
    protected void renderExtra(GuiGraphics gfx, int mouseX, int mouseY) {
        // Row 1: help
        gfx.drawCenteredString(font,
                Component.literal("✔ = Active  |  Click to toggle  |  Type level in box below"),
                width / 2, height - PANEL + 6, 0xAAAAAA);
        // Row 2: Level label + box
        gfx.drawString(font, Component.literal("Level:"),
                width / 2 - 68, height - PANEL + 29, 0xCCCCCC, false);
        levelBox.render(gfx, 0, 0, 0);
    }

    @Override
    protected void onRowClicked(Row row) {
        MobEffect effect = (MobEffect) row.payload;
        boolean wasActive = row.highlighted;
        int lvl = wasActive ? 0 : parseLevelBox();

        NetworkRegister.sendToServer(
                new KaiaNbtPacket(KaiaConstantsNbt.kaiaPotion, row.id, lvl));

        // Optimistic update: flip immediately so feedback is instant
        row.highlighted = !wasActive;
        row.color = !wasActive ? 0xFFFF55
                : effect.isBeneficial() ? 0xA8FFCF : 0xFF7777;

        // Update label text immediately too
        if (!wasActive) {
            row.label = Component.literal("✔ ").withStyle(ChatFormatting.GREEN)
                    .append(effect.getDisplayName().plainCopy().withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal("  [" + lvl + "]").withStyle(ChatFormatting.GOLD));
        } else {
            row.label = Component.literal("   ").append(effect.getDisplayName().plainCopy()
                    .withStyle(effect.isBeneficial() ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
    }

    @Override public boolean charTyped(char c, int mods) {
        if (levelBox.isFocused()) return levelBox.charTyped(c, mods);
        return super.charTyped(c, mods);
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (levelBox.isFocused() && levelBox.keyPressed(key, scan, mods)) return true;
        return super.keyPressed(key, scan, mods);
    }
    @Override public boolean mouseClicked(double mx, double my, int btn) {
        if (levelBox.mouseClicked(mx, my, btn)) { setFocused(levelBox); return true; }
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
