package com.omnipotent.client.gui;

import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KaiaNbtPacket;
import com.omnipotent.common.network.packets.RequestDimensionsPacket;
import com.omnipotent.util.KaiaConstantsNbt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Dimension teleport screen. Lists all registered dimensions,
 * provides X/Y/Z coordinate inputs, and a Teleport button.
 * Port of 1.12.2 KaiaGuiDimension.
 *
 * Dimension discovery:
 *   - Integrated server (getSingleplayerServer() != null): access server directly,
 *     no packet needed — same physical machine is the logical server.
 *   - Remote client (dedicated server or someone else's LAN world): send
 *     RequestDimensionsPacket C2S; server replies with DimensionsListPacket S2C.
 *
 * Teleport: sends dimension ResourceLocation string (not index) so the server can
 * look it up reliably regardless of registry iteration order.
 */
public class KaiaDimensionScreen extends KaiaListScreen {

    private static final int PANEL = 56;

    // Pending dimension list received from S2C packet (null = not yet received)
    private static volatile List<String> pendingDims = null;

    private EditBox xBox, yBox, zBox;

    public KaiaDimensionScreen(Screen parent) {
        super(Component.translatable("guikaia.dimension"), parent);
    }

    /** Called by DimensionsListPacket when the server responds (remote client path). */
    public static void onDimensionsReceived(List<String> dims) {
        pendingDims = dims;
        // If the dimension screen is currently open, refresh it
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof KaiaDimensionScreen screen) {
            screen.buildRows();
            screen.updateFilter();
        }
    }

    @Override protected int extraPanelHeight() { return PANEL; }

    @Override
    protected void init() {
        pendingDims = null; // reset on open so we always get fresh data
        super.init();
        requestDimensions();
    }

    private void requestDimensions() {
        var singleplayer = Minecraft.getInstance().getSingleplayerServer();
        if (singleplayer != null) {
            // Integrated server — access directly, no packet needed
            List<String> dims = StreamSupport
                    .stream(singleplayer.getAllLevels().spliterator(), false)
                    .map(level -> level.dimension().location().toString())
                    .sorted()
                    .collect(Collectors.toList());
            pendingDims = dims;
            buildRows();
            updateFilter();
        } else {
            // Remote client — request from server via packet
            NetworkRegister.sendToServer(new RequestDimensionsPacket());
            // buildRows() will be triggered when DimensionsListPacket arrives
        }
    }

    @Override
    protected void buildRows() {
        allRows.clear();
        if (pendingDims == null) return;

        var player = Minecraft.getInstance().player;
        String currentDim = player != null ? player.level().dimension().location().toString() : "";

        for (String id : pendingDims) {
            Row row = new Row(id, id, Component.literal(id));
            row.highlighted = id.equals(currentDim);
            allRows.add(row);
        }
    }

    @Override
    protected void extraWidgets() {
        int panelTop = height - PANEL;

        var player = Minecraft.getInstance().player;
        String px = player != null ? String.valueOf((int) player.getX()) : "0";
        String py = player != null ? String.valueOf((int) player.getY()) : "64";
        String pz = player != null ? String.valueOf((int) player.getZ()) : "0";

        int row1Y = panelTop + 6;
        xBox = new EditBox(font, width / 2 - 110, row1Y, 65, 14, Component.literal("X"));
        xBox.setValue(px); xBox.setMaxLength(10);
        yBox = new EditBox(font, width / 2 - 35,  row1Y, 65, 14, Component.literal("Y"));
        yBox.setValue(py); yBox.setMaxLength(10);
        zBox = new EditBox(font, width / 2 + 40,  row1Y, 65, 14, Component.literal("Z"));
        zBox.setValue(pz); zBox.setMaxLength(10);
        addWidget(xBox); addWidget(yBox); addWidget(zBox);

        addRenderableWidget(Button.builder(
                Component.literal("Teleport"),
                b -> doTeleport())
                .bounds(width / 2 + 110, row1Y, 60, 14)
                .build());
    }

    @Override
    protected void renderExtra(GuiGraphics gfx, int mouseX, int mouseY) {
        xBox.render(gfx, 0, 0, 0);
        yBox.render(gfx, 0, 0, 0);
        zBox.render(gfx, 0, 0, 0);
        int y = height - PANEL + 6;
        gfx.drawString(font, "X", width / 2 - 122, y + 3, 0xCCCCCC, false);
        gfx.drawString(font, "Y", width / 2 - 47,  y + 3, 0xCCCCCC, false);
        gfx.drawString(font, "Z", width / 2 + 28,  y + 3, 0xCCCCCC, false);

        if (pendingDims == null) {
            gfx.drawCenteredString(font, Component.literal("Loading dimensions..."),
                    width / 2, LIST_TOP + 20, 0xAAAAAA);
        } else {
            gfx.drawString(font, "Select a dimension and click Teleport",
                    4, height - PANEL - 10, 0xAAAAAA, false);
        }
    }

    private void doTeleport() {
        try {
            int x = Integer.parseInt(xBox.getValue().trim());
            int y = Integer.parseInt(yBox.getValue().trim());
            int z = Integer.parseInt(zBox.getValue().trim());

            // Find selected dimension (highlighted row)
            String selectedId = shownRows.stream()
                    .filter(r -> r.highlighted)
                    .map(r -> r.id)
                    .findFirst()
                    .orElse(null);
            if (selectedId == null) return;

            // Send dimension ID as string — server looks it up by ResourceLocation,
            // not by index, so registry iteration order doesn't matter.
            NetworkRegister.sendToServer(new KaiaNbtPacket(
                    KaiaConstantsNbt.kaiaDimension, selectedId + "|" + x + "," + y + "," + z, 0));
        } catch (NumberFormatException ignored) {}
    }

    @Override
    protected void onRowClicked(Row row) {
        for (Row r : shownRows) r.highlighted = false;
        row.highlighted = true;
    }

    @Override public boolean charTyped(char c, int mods) {
        if (xBox != null && xBox.isFocused()) return xBox.charTyped(c, mods);
        if (yBox != null && yBox.isFocused()) return yBox.charTyped(c, mods);
        if (zBox != null && zBox.isFocused()) return zBox.charTyped(c, mods);
        return super.charTyped(c, mods);
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (xBox != null && xBox.isFocused() && xBox.keyPressed(key, scan, mods)) return true;
        if (yBox != null && yBox.isFocused() && yBox.keyPressed(key, scan, mods)) return true;
        if (zBox != null && zBox.isFocused() && zBox.keyPressed(key, scan, mods)) return true;
        return super.keyPressed(key, scan, mods);
    }

    @Override public boolean mouseClicked(double mx, double my, int btn) {
        if (xBox != null && xBox.mouseClicked(mx, my, btn)) { setFocused(xBox); return true; }
        if (yBox != null && yBox.mouseClicked(mx, my, btn)) { setFocused(yBox); return true; }
        if (zBox != null && zBox.mouseClicked(mx, my, btn)) { setFocused(zBox); return true; }
        return super.mouseClicked(mx, my, btn);
    }
}
