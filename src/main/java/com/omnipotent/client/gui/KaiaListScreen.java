package com.omnipotent.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Base for all Kaia scrollable-list sub-screens.
 *
 * Layout:
 *   [Search bar]
 *   [Scrollable rows]
 *   [Bottom panel: extra widgets + Back button]
 *
 * Subclasses provide:
 *   buildRows()      — populate allRows on init
 *   onRowClicked()   — called when the user clicks a row
 *   extraWidgets()   — optional widgets in the bottom panel (level input, etc.)
 *   renderExtra()    — optional rendering in the bottom panel
 */
public abstract class KaiaListScreen extends Screen {

    // ---- layout ----
    protected static final int SEARCH_Y   = 6;
    protected static final int SEARCH_H   = 14;
    protected static final int LIST_TOP   = SEARCH_Y + SEARCH_H + 4;
    protected static final int ROW_H      = 12;
    protected static final int ROW_PAD    = 2;
    protected static final int ROW_STEP   = ROW_H + ROW_PAD;
    protected static final int SCROLL_SPD = ROW_STEP * 3;

    /** Override per-screen to change how tall the bottom panel is. */
    protected int extraPanelHeight() { return 32; }

    // ---- parent screen (for Back button) ----
    protected final Screen parent;

    // ---- shared state ----
    protected EditBox searchBox;
    protected int scrollPx    = 0;
    protected int maxScrollPx = 0;

    protected final List<Row> allRows   = new ArrayList<>();
    protected final List<Row> shownRows = new ArrayList<>();

    protected KaiaListScreen(Component title, Screen parent) {
        super(title);
        this.parent = parent;
    }

    // ---- subclass hooks ----

    protected abstract void buildRows();
    protected abstract void onRowClicked(Row row);

    protected void extraWidgets() {}
    protected void renderExtra(GuiGraphics gfx, int mouseX, int mouseY) {}

    // ---- Screen lifecycle ----

    @Override
    protected void init() {
        searchBox = new EditBox(font, width / 2 - 80, SEARCH_Y, 160, SEARCH_H, Component.empty());
        searchBox.setMaxLength(64);
        searchBox.setHint(Component.literal("Search..."));
        addWidget(searchBox);

        buildRows();
        updateFilter();
        extraWidgets();

        // Back button — always bottom-left
        addRenderableWidget(Button.builder(
                Component.literal("← Back"),
                b -> Minecraft.getInstance().setScreen(parent))
                .bounds(4, height - extraPanelHeight() + (extraPanelHeight() - 14) / 2, 60, 14)
                .build());
    }

    // ---- rendering ----

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partial) {
        renderBackground(gfx);
        searchBox.render(gfx, mouseX, mouseY, partial);

        int listBottom = height - extraPanelHeight();
        gfx.enableScissor(0, LIST_TOP, width, listBottom);
        int y = LIST_TOP - scrollPx;
        for (Row row : shownRows) {
            if (y + ROW_H > LIST_TOP && y < listBottom) {
                boolean hovered = mouseX >= 0 && mouseX < width
                        && mouseY >= y && mouseY < y + ROW_H;
                renderRow(gfx, row, 4, y, width - 8, ROW_H, hovered);
            }
            y += ROW_STEP;
        }
        gfx.disableScissor();

        // divider above bottom panel
        gfx.fill(0, listBottom, width, listBottom + 1, 0x88FFFFFF);
        renderExtra(gfx, mouseX, mouseY);
        super.render(gfx, mouseX, mouseY, partial);
    }

    protected void renderRow(GuiGraphics gfx, Row row, int x, int y, int w, int h, boolean hovered) {
        if (hovered)       gfx.fill(x, y, x + w, y + h, 0x44FFFFFF);
        if (row.highlighted) gfx.fill(x, y, x + w, y + h, 0x44FFFF00);
        gfx.drawString(font, row.label, x + 2, y + 2, row.color, false);
    }

    // ---- input ----

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (searchBox.mouseClicked(mx, my, btn)) {
            setFocused(searchBox);
            return true;
        }
        if (btn == 0) {
            int listBottom = height - extraPanelHeight();
            int y = LIST_TOP - scrollPx;
            for (Row row : shownRows) {
                if (mx >= 0 && mx < width && my >= y && my < y + ROW_H && my < listBottom) {
                    onRowClicked(row);
                    return true;
                }
                y += ROW_STEP;
            }
        }
        return super.mouseClicked(mx, my, btn);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scrollPx = Math.max(0, Math.min(maxScrollPx, (int)(scrollPx - delta * SCROLL_SPD)));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (searchBox.isFocused() && searchBox.keyPressed(key, scan, mods)) {
            updateFilter();
            return true;
        }
        if (key == 256) {
            Minecraft.getInstance().setScreen(parent);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (searchBox.isFocused()) {
            boolean r = searchBox.charTyped(c, mods);
            updateFilter();
            return r;
        }
        return super.charTyped(c, mods);
    }

    protected void updateFilter() {
        String query = searchBox.getValue().toLowerCase();
        shownRows.clear();
        for (Row r : allRows) {
            if (query.isEmpty() || r.searchKey.toLowerCase().contains(query))
                shownRows.add(r);
        }
        int totalH  = shownRows.size() * ROW_STEP;
        int visible = height - extraPanelHeight() - LIST_TOP;
        maxScrollPx = Math.max(0, totalH - visible);
        scrollPx    = Math.min(scrollPx, maxScrollPx);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    // ---- Row ----

    public static class Row {
        public final String    id;
        public final Component label;
        public final String    searchKey;
        public int     color       = 0xA8FFCF;
        public boolean highlighted = false;
        public Object  payload;

        public Row(String id, Component label) {
            this.id        = id;
            this.label     = label;
            this.searchKey = label.getString();
        }

        public Row(String id, String searchKey, Component label) {
            this.id        = id;
            this.label     = label;
            this.searchKey = searchKey;
        }
    }
}
