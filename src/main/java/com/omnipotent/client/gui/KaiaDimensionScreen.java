package com.omnipotent.client.gui;

import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KaiaNbtPacket;
import com.omnipotent.util.KaiaConstantsNbt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Dimension teleport screen. Lists all registered dimensions,
 * provides X/Y/Z coordinate inputs, and a Teleport button.
 * Port of 1.12.2 KaiaGuiDimension.
 */
public class KaiaDimensionScreen extends KaiaListScreen {

    private static final int PANEL = 56;

    private EditBox xBox, yBox, zBox;

    public KaiaDimensionScreen(Screen parent) {
        super(Component.translatable("guikaia.dimension"), parent);
    }

    @Override protected int extraPanelHeight() { return PANEL; }

    @Override
    protected void buildRows() {
        allRows.clear();
        var player = Minecraft.getInstance().player;
        if (player == null) return;

        // Collect all registered dimensions from the level
        if (player.level().getServer() != null) {
            var registry = player.level().getServer().registryAccess()
                    .registryOrThrow(Registries.DIMENSION);
            for (var entry : registry.entrySet()) {
                ResourceKey<Level> key = entry.getKey();
                String id = key.location().toString();
                Component label = Component.literal(id);
                Row row = new Row(id, id, label);
                if (key.equals(player.level().dimension()))
                    row.highlighted = true;
                allRows.add(row);
            }
        }
    }

    @Override
    protected void extraWidgets() {
        int panelTop = height - PANEL;

        // Coordinate inputs
        var player = Minecraft.getInstance().player;
        String px = player != null ? String.valueOf((int) player.getX()) : "0";
        String py = player != null ? String.valueOf((int) player.getY()) : "64";
        String pz = player != null ? String.valueOf((int) player.getZ()) : "0";

        int row1Y = panelTop + 6;
        xBox = new EditBox(font, width / 2 - 110, row1Y, 65, 14, Component.literal("X"));
        xBox.setValue(px); xBox.setMaxLength(10);
        yBox = new EditBox(font, width / 2 - 35, row1Y, 65, 14, Component.literal("Y"));
        yBox.setValue(py); yBox.setMaxLength(10);
        zBox = new EditBox(font, width / 2 + 40, row1Y, 65, 14, Component.literal("Z"));
        zBox.setValue(pz); zBox.setMaxLength(10);
        addWidget(xBox); addWidget(yBox); addWidget(zBox);

        // Teleport button
        addRenderableWidget(Button.builder(
                Component.literal("Teleport"),
                b -> doTeleport())
                .bounds(width / 2 + 110, row1Y, 60, 14)
                .build());
    }

    @Override
    protected void renderExtra(GuiGraphics gfx, int mouseX, int mouseY) {
        // Coordinate labels
        xBox.render(gfx, 0, 0, 0);
        yBox.render(gfx, 0, 0, 0);
        zBox.render(gfx, 0, 0, 0);
        int y = height - PANEL + 6;
        gfx.drawString(font, "X", width / 2 - 122, y + 3, 0xCCCCCC, false);
        gfx.drawString(font, "Y", width / 2 - 47,  y + 3, 0xCCCCCC, false);
        gfx.drawString(font, "Z", width / 2 + 28,  y + 3, 0xCCCCCC, false);
        gfx.drawString(font, "Select a dimension and click Teleport",
                4, height - PANEL - 10, 0xAAAAAA, false);
    }

    private void doTeleport() {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        try {
            int x = Integer.parseInt(xBox.getValue().trim());
            int y = Integer.parseInt(yBox.getValue().trim());
            int z = Integer.parseInt(zBox.getValue().trim());
            // Find the index of the selected dimension in the allRows list
            String selectedId = shownRows.stream().filter(r -> r.highlighted)
                    .findFirst().map(r -> r.id).orElse(null);
            if (selectedId == null) return;
            int idx = -1;
            for (int i = 0; i < allRows.size(); i++) {
                if (allRows.get(i).id.equals(selectedId)) { idx = i; break; }
            }
            if (idx < 0) return;

            NetworkRegister.sendToServer(new KaiaNbtPacket(
                    KaiaConstantsNbt.kaiaDimension, x + "," + y + "," + z, idx));
        } catch (NumberFormatException ignored) {}
    }

    @Override
    protected void onRowClicked(Row row) {
        // Select dimension
        for (Row r : shownRows) r.highlighted = false;
        row.highlighted = true;
    }

    @Override public boolean charTyped(char c, int mods) {
        if (xBox.isFocused()) return xBox.charTyped(c, mods);
        if (yBox.isFocused()) return yBox.charTyped(c, mods);
        if (zBox.isFocused()) return zBox.charTyped(c, mods);
        return super.charTyped(c, mods);
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (xBox.isFocused() && xBox.keyPressed(key, scan, mods)) return true;
        if (yBox.isFocused() && yBox.keyPressed(key, scan, mods)) return true;
        if (zBox.isFocused() && zBox.keyPressed(key, scan, mods)) return true;
        return super.keyPressed(key, scan, mods);
    }

    @Override public boolean mouseClicked(double mx, double my, int btn) {
        if (xBox.mouseClicked(mx, my, btn)) { setFocused(xBox); return true; }
        if (yBox.mouseClicked(mx, my, btn)) { setFocused(yBox); return true; }
        if (zBox.mouseClicked(mx, my, btn)) { setFocused(zBox); return true; }
        return super.mouseClicked(mx, my, btn);
    }
}
