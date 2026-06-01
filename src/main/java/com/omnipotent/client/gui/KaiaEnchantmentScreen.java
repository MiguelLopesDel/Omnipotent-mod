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
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;

/**
 * Manages enchantments on the Kaia item.
 * Click an enchantment to add it at the given level; click again to remove.
 */
public class KaiaEnchantmentScreen extends KaiaListScreen {

    private EditBox levelBox;

    private static final int PANEL = 46;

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

        for (var entry : ForgeRegistries.ENCHANTMENTS.getEntries()) {
            Enchantment ench = entry.getValue();
            String id = entry.getKey().location().toString();
            int lvl = current.getOrDefault(ench, 0);

            Component label = lvl > 0
                    ? Component.literal(ench.getFullname(lvl).getString() + "  [" + lvl + "]")
                    : ench.getFullname(1);

            Row row = new Row(id, ench.getFullname(1).getString(), label);
            row.color = ench.isCurse() ? 0xFF5555 : lvl > 0 ? 0xFFFF55 : 0xA8FFCF;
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
                Component.literal("Click to add / remove enchantment"),
                width / 2, height - PANEL + 6, 0xAAAAAA);
        gfx.drawString(font, Component.literal("Level:"),
                width / 2 - 68, height - PANEL + 29, 0xCCCCCC, false);
        levelBox.render(gfx, 0, 0, 0);
    }

    @Override
    protected void onRowClicked(Row row) {
        Enchantment ench = (Enchantment) row.payload;
        KaiaWrapper kaia = getKaia();
        if (kaia == null) return;

        int currentLvl = EnchantmentHelper.getEnchantments(kaia.getStack())
                .getOrDefault(ench, 0);

        int targetLvl = currentLvl > 0 ? 0 : parseLevelBox();
        NetworkRegister.sendToServer(
                new KaiaNbtPacket(KaiaConstantsNbt.kaiaEnchant, row.id, targetLvl));
        // optimistic update
        buildRows();
        updateFilter();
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

    private int parseLevelBox() {
        try { return Math.max(1, Integer.parseInt(levelBox.getValue().trim())); }
        catch (NumberFormatException e) { return 1; }
    }

    private KaiaWrapper getKaia() {
        var player = Minecraft.getInstance().player;
        if (player == null) return null;
        return KaiaUtil.findKaiaInInventory(player).orElse(null);
    }
}
