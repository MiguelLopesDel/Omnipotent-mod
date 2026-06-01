package com.omnipotent.client.gui;

import com.mojang.logging.LogUtils;
import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KaiaNbtPacket;
import com.omnipotent.util.KaiaConstantsNbt;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import java.util.Map;

/**
 * Manages enchantments on the Kaia item.
 * ✔ Green check = active  |  Click to add / remove  |  Type level in box
 */
public class KaiaEnchantmentScreen extends KaiaListScreen {

    private static final Logger LOG = LogUtils.getLogger();
    private static final int PANEL = 46;
    private EditBox levelBox;

    public KaiaEnchantmentScreen(Screen parent) {
        super(Component.translatable("guikaia.enchantment"), parent);
    }

    @Override protected int extraPanelHeight() { return PANEL; }

    @Override
    protected void buildRows() {
        allRows.clear();
        KaiaWrapper kaia = getKaia();
        Map<Enchantment, Integer> current = kaia != null
                ? EnchantmentHelper.getEnchantments(kaia.getStack()) : Map.of();

        LOG.info("EnchantmentScreen: building {} rows, {} active",
                ForgeRegistries.ENCHANTMENTS.getEntries().size(), current.size());

        for (var entry : ForgeRegistries.ENCHANTMENTS.getEntries()) {
            Enchantment ench = entry.getValue();
            String id = entry.getKey().location().toString();
            int lvl = current.getOrDefault(ench, 0);

            Component label;
            if (lvl > 0) {
                label = Component.literal("✔ ").withStyle(ChatFormatting.GREEN)
                        .append(ench.getFullname(lvl).plainCopy().withStyle(ChatFormatting.YELLOW))
                        .append(Component.literal("  [" + lvl + "]").withStyle(ChatFormatting.GOLD));
            } else {
                label = Component.literal("   ").append(ench.getFullname(1).plainCopy()
                        .withStyle(ench.isCurse() ? ChatFormatting.RED : ChatFormatting.GREEN));
            }

            Row row = new Row(id, ench.getFullname(1).getString(), label);
            row.color = lvl > 0 ? 0xFFFF55 : ench.isCurse() ? 0xFF5555 : 0xA8FFCF;
            row.highlighted = lvl > 0;
            row.payload = ench;
            allRows.add(row);
        }
    }

    @Override
    protected void extraWidgets() {
        int row2Y = height - PANEL + 26;
        levelBox = new EditBox(font, width / 2 - 35, row2Y, 70, 14, Component.literal("Level"));
        levelBox.setValue("1");
        levelBox.setMaxLength(5);
        levelBox.setHint(Component.literal("Level"));
        addWidget(levelBox);
    }

    @Override
    protected void renderExtra(GuiGraphics gfx, int mouseX, int mouseY) {
        gfx.drawCenteredString(font,
                Component.literal("✔ = Active  |  Click to toggle  |  Type level below"),
                width / 2, height - PANEL + 6, 0xAAAAAA);
        gfx.drawString(font, Component.literal("Level:"),
                width / 2 - 68, height - PANEL + 29, 0xCCCCCC, false);
        levelBox.render(gfx, 0, 0, 0);
    }

    @Override
    protected void onRowClicked(Row row) {
        Enchantment ench = (Enchantment) row.payload;
        boolean wasActive = row.highlighted;
        int lvl = wasActive ? 0 : parseLevelBox();

        LOG.info("EnchantmentScreen: clicked {} (wasActive={}, newLvl={})", row.id, wasActive, lvl);
        NetworkRegister.sendToServer(
                new KaiaNbtPacket(KaiaConstantsNbt.kaiaEnchant, row.id, lvl));

        // Optimistic update — instant visual feedback
        row.highlighted = !wasActive;
        if (!wasActive) {
            row.label = Component.literal("✔ ").withStyle(ChatFormatting.GREEN)
                    .append(ench.getFullname(lvl).plainCopy().withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal("  [" + lvl + "]").withStyle(ChatFormatting.GOLD));
            row.color = ench.isCurse() ? 0xFF5555 : 0xFFFF55;
        } else {
            row.label = Component.literal("   ").append(ench.getFullname(1).plainCopy()
                    .withStyle(ench.isCurse() ? ChatFormatting.RED : ChatFormatting.GREEN));
            row.color = ench.isCurse() ? 0xFF5555 : 0xA8FFCF;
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
        // Auto-cap levelBox value when clicking away (loses focus)
        if (levelBox.isFocused())
            capLevelBox();

        if (levelBox.mouseClicked(mx, my, btn)) { setFocused(levelBox); return true; }
        return super.mouseClicked(mx, my, btn);
    }

    private void capLevelBox() {
        try {
            int val = Integer.parseInt(levelBox.getValue().trim());
            if (val > 32767) levelBox.setValue("32767");
        } catch (NumberFormatException ignored) {}
    }

    private int parseLevelBox() {
        try { return Math.min(32767, Math.max(1, Integer.parseInt(levelBox.getValue().trim()))); }
        catch (NumberFormatException e) { return 1; }
    }

    private KaiaWrapper getKaia() {
        var player = Minecraft.getInstance().player;
        if (player == null) return null;
        return KaiaUtil.findKaiaInInventory(player).orElse(null);
    }
}
