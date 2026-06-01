package com.omnipotent.client.gui;

import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KaiaNbtPacket;
import com.omnipotent.util.KaiaConstantsNbt;
import com.omnipotent.util.KaiaUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * Manages the list of entity types that Kaia will NOT kill (entitiesCantKill).
 * Shows all registered entity types; blacklisted ones highlighted.
 */
public class KaiaEntityBlacklistScreen extends KaiaListScreen {

    public KaiaEntityBlacklistScreen() {
        super(Component.translatable("guikaia.antientities"));
    }

    @Override
    protected void buildRows() {
        allRows.clear();
        List<String> blacklist = getBlacklist();

        for (var entry : ForgeRegistries.ENTITY_TYPES.getEntries()) {
            EntityType<?> type = entry.getValue();
            String id = entry.getKey().location().toString();
            boolean blocked = blacklist.contains(id);

            Component label = Component.literal(
                    type.getDescription().getString()
                    + "  (" + id + ")"
                    + (blocked ? "  [CANT KILL]" : ""));

            Row row = new Row(id, type.getDescription().getString() + " " + id, label);
            row.color = blocked ? 0xFF5555 : 0xA8FFCF;
            row.highlighted = blocked;
            allRows.add(row);
        }
    }

    @Override
    protected void extraWidgets() {
        addRenderableWidget(Button.builder(
                Component.literal("← Back"),
                b -> onClose())
                .bounds(4, height - EXTRA_H + 7, 60, 16)
                .build());
    }

    @Override
    protected void renderExtra(GuiGraphics gfx, int mouseX, int mouseY) {
        gfx.drawCenteredString(font,
                Component.literal("Click to add / remove from kill blacklist"),
                width / 2, height - EXTRA_H + 10, 0xAAAAAA);
    }

    @Override
    protected void onRowClicked(Row row) {
        List<String> blacklist = getBlacklist();
        boolean blocked = blacklist.contains(row.id);
        // 0 = add, 1 = remove
        NetworkRegister.sendToServer(
                new KaiaNbtPacket(KaiaConstantsNbt.entitiesCantKill, row.id, blocked ? 1 : 0));
        buildRows();
        updateFilter();
    }

    private List<String> getBlacklist() {
        var player = Minecraft.getInstance().player;
        if (player == null) return List.of();
        return KaiaUtil.findKaiaInInventory(player)
                .map(kaia -> kaia.getStringList(KaiaConstantsNbt.entitiesCantKill))
                .orElse(List.of());
    }
}
