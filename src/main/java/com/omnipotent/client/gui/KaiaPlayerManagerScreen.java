package com.omnipotent.client.gui;

import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KaiaNbtPacket;
import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.util.KaiaConstantsNbt;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Manages the protected-players list (playersDontKill).
 *
 * Bottom panel layout (2 rows, 52 px tall):
 *   Row 1  [nameBox ── Add]   + "Click to remove" hint
 *   Row 2  [← Back]  [No Counter Kill: ON/OFF]  [No Direct Kill: ON/OFF]
 */
public class KaiaPlayerManagerScreen extends KaiaListScreen {

    private static final int PANEL = 52;

    private EditBox nameBox;
    private Button  counterBtn;
    private Button  directBtn;

    public KaiaPlayerManagerScreen(Screen parent) {
        super(Component.translatable("guikaia.playermanager"), parent);
    }

    @Override protected int extraPanelHeight() { return PANEL; }

    @Override
    protected void buildRows() {
        allRows.clear();
        for (String entry : getProtectedPlayers()) {
            // Entries stored as "UUID::name" — show only name, use UUID as id for removal
            String[] parts = entry.split(KaiaConstantsNbt.PLAYER_SEPARATOR, 2);
            String uuid = parts[0];
            String name = parts.length > 1 ? parts[1] : entry;
            Row row = new Row(uuid, name, Component.literal(name));
            row.color = 0xFFAA00;
            allRows.add(row);
        }
    }

    @Override
    protected void extraWidgets() {
        int panelTop = height - PANEL;

        // Row 1: input + Add (start after the divider line, 6 px margin)
        int row1Y = panelTop + 6;
        nameBox = new EditBox(font, width / 2 - 55, row1Y, 110, 14,
                Component.literal("Player name"));
        nameBox.setMaxLength(40);
        nameBox.setHint(Component.literal("Player name..."));
        addWidget(nameBox);

        addRenderableWidget(Button.builder(
                Component.literal("Add"),
                b -> addPlayer())
                .bounds(width / 2 + 59, row1Y, 40, 14)
                .build());

        // Row 2: Back (from base) + flag toggles
        int row2Y = panelTop + 24;

        // Back button — placed manually here so we control exact Y
        addRenderableWidget(Button.builder(
                Component.literal("← Back"),
                b -> net.minecraft.client.Minecraft.getInstance().setScreen(parent))
                .bounds(4, row2Y, 60, 14)
                .build());

        KaiaWrapper kaia = getKaia();
        String cv = kaia != null && kaia.getBoolean(NbtBooleanValues.playersWhoShouldNotBeKilledInCounterAttack) ? "ON" : "OFF";
        String dv = kaia != null && kaia.getBoolean(NbtBooleanValues.playerDontKillInDirectAttack) ? "ON" : "OFF";

        counterBtn = addRenderableWidget(Button.builder(
                Component.literal("No Counter: " + cv),
                b -> toggleFlag(NbtBooleanValues.playersWhoShouldNotBeKilledInCounterAttack, b))
                .bounds(width / 2 - 90, row2Y, 86, 14)
                .build());

        directBtn = addRenderableWidget(Button.builder(
                Component.literal("No Direct: " + dv),
                b -> toggleFlag(NbtBooleanValues.playerDontKillInDirectAttack, b))
                .bounds(width / 2 + 2, row2Y, 86, 14)
                .build());
    }

    // ---- rendering ----

    @Override
    protected void renderExtra(GuiGraphics gfx, int mouseX, int mouseY) {
        nameBox.render(gfx, mouseX, mouseY, 0);
        // hint above the divider
        gfx.drawString(font,
                Component.literal("Click player to remove"),
                4, height - PANEL - 10, 0xAAAAAA, false);
    }

    // ---- interaction ----

    @Override
    protected void onRowClicked(Row row) {
        NetworkRegister.sendToServer(
                new KaiaNbtPacket(KaiaConstantsNbt.playersDontKill, row.id, 1));
        buildRows();
        updateFilter();
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (nameBox.isFocused()) return nameBox.charTyped(c, mods);
        return super.charTyped(c, mods);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (nameBox.isFocused()) {
            // Enter / Numpad Enter — add player
            if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER
                    || key == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
                addPlayer();
                return true;
            }
            // Tab — cycle through online players matching current input (port of 1.12.2)
            if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_TAB) {
                tabComplete();
                return true;
            }
            if (nameBox.keyPressed(key, scan, mods)) return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    private void tabComplete() {
        var conn = Minecraft.getInstance().getConnection();
        if (conn == null) return;

        List<String> online = conn.getOnlinePlayers().stream()
                .map(info -> info.getProfile().getName())
                .sorted()
                .collect(Collectors.toList());

        String typed = nameBox.getValue();

        // Find all names that start with (or contain) what was typed
        List<String> matches = online.stream()
                .filter(n -> n.toLowerCase().startsWith(typed.toLowerCase()))
                .collect(Collectors.toList());
        if (matches.isEmpty()) return;

        // Cycle: if current text is already an exact match, advance to the next
        int idx = matches.indexOf(typed);
        String next = matches.get((idx + 1) % matches.size());
        nameBox.setValue(next);
        nameBox.moveCursorTo(next.length());
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (nameBox.mouseClicked(mx, my, btn)) { setFocused(nameBox); return true; }
        return super.mouseClicked(mx, my, btn);
    }

    // ---- helpers ----

    private void addPlayer() {
        String name = nameBox.getValue().trim();
        if (name.isEmpty()) return;
        NetworkRegister.sendToServer(new KaiaNbtPacket(KaiaConstantsNbt.playersDontKill, name, 0));
        nameBox.setValue("");
        buildRows();
        updateFilter();
    }

    private void toggleFlag(NbtBooleanValues flag, Button btn) {
        KaiaWrapper kaia = getKaia();
        if (kaia == null) return;
        boolean newVal = !kaia.getBoolean(flag);
        NetworkRegister.sendToServer(new KaiaNbtPacket(flag.getValue(), newVal));
        String prefix = flag == NbtBooleanValues.playersWhoShouldNotBeKilledInCounterAttack
                ? "No Counter: " : "No Direct: ";
        btn.setMessage(Component.literal(prefix + (newVal ? "ON" : "OFF")));
    }

    private List<String> getProtectedPlayers() {
        var player = Minecraft.getInstance().player;
        if (player == null) return List.of();
        return KaiaUtil.findKaiaInInventory(player)
                .map(kaia -> kaia.getStringList(KaiaConstantsNbt.playersDontKill))
                .orElse(List.of());
    }

    private KaiaWrapper getKaia() {
        var player = Minecraft.getInstance().player;
        if (player == null) return null;
        return KaiaUtil.findKaiaInInventory(player).orElse(null);
    }
}
