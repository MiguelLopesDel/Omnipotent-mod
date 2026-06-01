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
import net.minecraft.network.chat.Component;
import net.minecraft.server.players.PlayerList;

import java.util.List;

/**
 * Manages the protected-players list (playersDontKill).
 * Also toggles playersWhoShouldNotBeKilledInCounterAttack and playerDontKillInDirectAttack.
 */
public class KaiaPlayerManagerScreen extends KaiaListScreen {

    private EditBox nameBox;
    private Button counterBtn;
    private Button directBtn;

    public KaiaPlayerManagerScreen() {
        super(Component.translatable("guikaia.playermanager"));
    }

    @Override
    protected void buildRows() {
        allRows.clear();
        for (String entry : getProtectedPlayers()) {
            Row row = new Row(entry, Component.literal(entry));
            row.color = 0xFFAA00;
            allRows.add(row);
        }
    }

    @Override
    protected void extraWidgets() {
        nameBox = new EditBox(font, width / 2 - 70, height - EXTRA_H + 2, 100, 12,
                Component.literal("Player name"));
        nameBox.setMaxLength(40);
        nameBox.setHint(Component.literal("Player name..."));
        addWidget(nameBox);

        addRenderableWidget(Button.builder(
                Component.literal("Add"),
                b -> addPlayer())
                .bounds(width / 2 + 34, height - EXTRA_H + 1, 40, 14)
                .build());

        addRenderableWidget(Button.builder(
                Component.literal("← Back"),
                b -> onClose())
                .bounds(4, height - EXTRA_H + 1, 50, 14)
                .build());

        KaiaWrapper kaia = getKaia();
        String counterVal = kaia != null
                ? (kaia.getBoolean(NbtBooleanValues.playersWhoShouldNotBeKilledInCounterAttack) ? "ON" : "OFF")
                : "?";
        String directVal = kaia != null
                ? (kaia.getBoolean(NbtBooleanValues.playerDontKillInDirectAttack) ? "ON" : "OFF")
                : "?";

        counterBtn = addRenderableWidget(Button.builder(
                Component.literal("No Counter Kill: " + counterVal),
                b -> toggleFlag(NbtBooleanValues.playersWhoShouldNotBeKilledInCounterAttack, b))
                .bounds(width - 180, height - EXTRA_H + 1, 85, 14)
                .build());

        directBtn = addRenderableWidget(Button.builder(
                Component.literal("No Direct Kill: " + directVal),
                b -> toggleFlag(NbtBooleanValues.playerDontKillInDirectAttack, b))
                .bounds(width - 90, height - EXTRA_H + 1, 85, 14)
                .build());
    }

    @Override
    protected void renderExtra(GuiGraphics gfx, int mouseX, int mouseY) {
        nameBox.render(gfx, mouseX, mouseY, 0);
        gfx.drawString(font, Component.literal("Click a player to remove"),
                4, height - EXTRA_H - 10, 0xAAAAAA, false);
    }

    @Override
    protected void onRowClicked(Row row) {
        // Click a player entry to remove them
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
            if (key == 257 || key == 335) { addPlayer(); return true; } // Enter
            if (nameBox.keyPressed(key, scan, mods)) return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (nameBox.mouseClicked(mx, my, btn)) {
            setFocused(nameBox);
            return true;
        }
        return super.mouseClicked(mx, my, btn);
    }

    private void addPlayer() {
        String name = nameBox.getValue().trim();
        if (name.isEmpty()) return;
        NetworkRegister.sendToServer(
                new KaiaNbtPacket(KaiaConstantsNbt.playersDontKill, name, 0));
        nameBox.setValue("");
        buildRows();
        updateFilter();
    }

    private void toggleFlag(NbtBooleanValues flag, Button btn) {
        KaiaWrapper kaia = getKaia();
        if (kaia == null) return;
        boolean newVal = !kaia.getBoolean(flag);
        NetworkRegister.sendToServer(new KaiaNbtPacket(flag.getValue(), newVal));
        String label = flag == NbtBooleanValues.playersWhoShouldNotBeKilledInCounterAttack
                ? "No Counter Kill: " : "No Direct Kill: ";
        btn.setMessage(Component.literal(label + (newVal ? "ON" : "OFF")));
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
