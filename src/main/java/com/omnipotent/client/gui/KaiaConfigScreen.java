package com.omnipotent.client.gui;

import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.KaiaNbtPacket;
import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.constant.NbtNumberValues;
import com.omnipotent.constant.NbtStringValues;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Kaia configuration screen — clean reimplementation of the original spaghetti KaiaGui.
 *
 * Layout:
 *   - Top bar: search box + title
 *   - Scrollable entry list: one row per config key, showing current value inline
 *   - Bottom panel: description of the selected entry + an inline editor
 *
 * Scroll: simple integer pixel offset (not the original's broken float/1/x math).
 * Entry rows: rendered manually, not backed by GuiTextField widgets.
 */
public class KaiaConfigScreen extends Screen {

    // ---- layout constants ----
    private static final int SEARCH_H     = 14;
    private static final int SEARCH_Y     = 5;
    private static final int NAV_H        = 14;  // tab nav row height
    private static final int NAV_Y        = SEARCH_Y + SEARCH_H + 3;
    private static final int LIST_TOP     = NAV_Y + NAV_H + 3;
    private static final int ENTRY_H      = 14;
    private static final int ENTRY_PAD    = 2;
    private static final int ENTRY_STEP   = ENTRY_H + ENTRY_PAD;
    private static final int PANEL_H      = 52; // bottom description panel
    private static final int SCROLL_SPEED = 3;  // pixels per wheel notch

    // ---- state ----
    private final Player player;
    private KaiaWrapper kaia;

    private EditBox searchBox;
    private int scrollPx   = 0;  // pixel scroll offset into the list
    private int maxScrollPx = 0;

    private final List<ConfigEntry> allEntries   = new ArrayList<>();
    private final List<ConfigEntry> shownEntries = new ArrayList<>();
    private ConfigEntry selected = null;

    // detail panel editor (only active when selectedEntry != null)
    private EditBox valueEditor;  // for number / string
    private Button toggleBtn;     // for boolean
    private Button linkedNumBtn;  // "Edit range" button next to boolean

    // ---- inner model ----

    /** Unified entry type — boolean, number, or string. */
    private sealed interface ConfigEntry {
        String label();      // localised display name
        String description();

        record BoolEntry(NbtBooleanValues flag,
                         NbtNumberValues linkedNum,
                         NbtStringValues linkedStr) implements ConfigEntry {
            @Override public String label() {
                return lang("guikaia.config." + flag.getValue());
            }
            @Override public String description() { return flag.getDescription(); }
        }

        record NumEntry(NbtNumberValues num) implements ConfigEntry {
            @Override public String label() {
                return lang("guikaia.config." + num.getValue());
            }
            @Override public String description() { return num.getDescription(); }
        }
    }

    private static String lang(String key) {
        Component c = Component.translatable(key);
        String s = c.getString();
        // If translation is missing (same as key), use the key itself stripped of prefix
        if (s.equals(key)) s = key.contains(".") ? key.substring(key.lastIndexOf('.') + 1) : key;
        return s;
    }

    // ---- constructor ----

    public KaiaConfigScreen(Player player) {
        super(Component.translatable("guikaia.config"));
        this.player  = player;
        this.kaia    = KaiaUtil.findKaiaInInventory(player).orElse(null);
        buildEntries();
    }

    private void buildEntries() {
        allEntries.clear();
        // Boolean entries (excluding internal-only flags)
        for (NbtBooleanValues flag : NbtBooleanValues.values()) {
            if (flag.getDescription().isEmpty()) continue; // internal — skip
            NbtNumberValues linked = flag == NbtBooleanValues.autoKill
                    ? NbtNumberValues.rangeAutoKill : null;
            NbtStringValues linkedStr = flag == NbtBooleanValues.activeCustomPlayerName
                    ? NbtStringValues.customPlayerName : null;
            allEntries.add(new ConfigEntry.BoolEntry(flag, linked, linkedStr));
        }
        // Number entries (excluding rangeAutoKill — it's shown inline with autoKill)
        for (NbtNumberValues num : NbtNumberValues.values()) {
            if (num.getDescription().isEmpty()) continue;
            if (num == NbtNumberValues.rangeAutoKill) continue;
            allEntries.add(new ConfigEntry.NumEntry(num));
        }
    }

    // ---- lifecycle ----

    @Override
    protected void init() {
        super.init();
        kaia = KaiaUtil.findKaiaInInventory(player).orElse(null);

        int searchW = Math.min(200, width / 2);
        int searchX = (width - searchW) / 2;
        searchBox = new EditBox(font, searchX, SEARCH_Y, searchW, SEARCH_H, Component.literal("Search..."));
        searchBox.setHint(Component.literal("Search..."));
        searchBox.setResponder(s -> rebuildShown());
        addRenderableWidget(searchBox);

        // Tab navigation row — sits between search bar and the entry list
        int btnW = 54;
        int spacing = btnW + 2;
        int totalW = spacing * 5 + btnW;  // 6 buttons
        int startX = (width - totalW) / 2;

        addRenderableWidget(Button.builder(Component.literal("Enchant"),
                b -> net.minecraft.client.Minecraft.getInstance().setScreen(new KaiaEnchantmentScreen(this)))
                .bounds(startX, NAV_Y, btnW, NAV_H).build());
        addRenderableWidget(Button.builder(Component.literal("Effect"),
                b -> net.minecraft.client.Minecraft.getInstance().setScreen(new KaiaPotionApplyScreen(this)))
                .bounds(startX + spacing, NAV_Y, btnW, NAV_H).build());
        addRenderableWidget(Button.builder(Component.literal("Block"),
                b -> net.minecraft.client.Minecraft.getInstance().setScreen(new KaiaBlockEffectsScreen(this)))
                .bounds(startX + spacing * 2, NAV_Y, btnW, NAV_H).build());
        addRenderableWidget(Button.builder(Component.literal("Entity"),
                b -> net.minecraft.client.Minecraft.getInstance().setScreen(new KaiaEntityBlacklistScreen(this)))
                .bounds(startX + spacing * 3, NAV_Y, btnW, NAV_H).build());
        addRenderableWidget(Button.builder(Component.literal("Player"),
                b -> net.minecraft.client.Minecraft.getInstance().setScreen(new KaiaPlayerManagerScreen(this)))
                .bounds(startX + spacing * 4, NAV_Y, btnW, NAV_H).build());
        addRenderableWidget(Button.builder(Component.literal("Dim"),
                b -> net.minecraft.client.Minecraft.getInstance().setScreen(new KaiaDimensionScreen(this)))
                .bounds(startX + spacing * 5, NAV_Y, btnW, NAV_H).build());

        rebuildShown();
        resetEditor();
    }

    private void rebuildShown() {
        shownEntries.clear();
        String q = searchBox == null ? "" : searchBox.getValue().trim();
        if (q.isEmpty()) {
            shownEntries.addAll(allEntries);
        } else {
            Pattern pat = null;
            try { pat = Pattern.compile(q, Pattern.CASE_INSENSITIVE); } catch (PatternSyntaxException ignored) {}
            Pattern finalPat = pat;
            for (ConfigEntry e : allEntries) {
                boolean match = finalPat == null
                        ? e.label().toLowerCase().contains(q.toLowerCase())
                        : finalPat.matcher(e.label()).find();
                if (match) shownEntries.add(e);
            }
        }
        if (!shownEntries.contains(selected)) selected = null;
        recalcMaxScroll();
        scrollPx = 0;
    }

    private void recalcMaxScroll() {
        int listH = listBottom() - LIST_TOP;
        int contentH = shownEntries.size() * ENTRY_STEP;
        maxScrollPx = Math.max(0, contentH - listH);
    }

    private int listBottom() { return height - (selected != null ? PANEL_H : 0); }

    // ---- rendering ----

    @Override
    public void render(GuiGraphics gfx, int mx, int my, float pt) {
        renderBackground(gfx);

        // title (right of search)
        int titleX = searchBox.getX() + searchBox.getWidth() + 8;
        gfx.drawString(font, title, titleX, SEARCH_Y + 4, 0x00FFFF);

        // entry list with scissor clip
        recalcMaxScroll();
        int listBot = listBottom();
        gfx.enableScissor(0, LIST_TOP, width, listBot);
        renderEntries(gfx, mx, my, listBot);
        gfx.disableScissor();

        // bottom panel
        if (selected != null) {
            renderPanel(gfx, mx, my, pt);
        }

        super.render(gfx, mx, my, pt);
    }

    private void renderEntries(GuiGraphics gfx, int mx, int my, int listBot) {
        int y = LIST_TOP - scrollPx;
        for (ConfigEntry entry : shownEntries) {
            if (y + ENTRY_H < LIST_TOP || y > listBot) { y += ENTRY_STEP; continue; }

            boolean hover   = mx >= 0 && mx <= width && my >= y && my < y + ENTRY_H;
            boolean isSel   = entry == selected;
            int bgColor     = isSel ? 0x80_40_60_FF : hover ? 0x40_FF_FF_FF : 0;
            if (bgColor != 0) gfx.fill(0, y, width, y + ENTRY_H, bgColor);

            // label (cyan)
            gfx.drawString(font, entry.label(), 6, y + 2, 0x00FFFF, false);

            // inline value (right side)
            drawInlineValue(gfx, entry, y);
            y += ENTRY_STEP;
        }
    }

    private void drawInlineValue(GuiGraphics gfx, ConfigEntry entry, int y) {
        if (kaia == null) return;
        int rightX = width - 4;
        int textY  = y + 2;

        if (entry instanceof ConfigEntry.BoolEntry be) {
            boolean val = kaia.getBoolean(be.flag());
            String tag = val ? "§a[ON]" : "§c[OFF]";
            gfx.drawString(font, tag, rightX - font.width(tag.replaceAll("§.", "")), textY, 0xFFFFFF, false);
            // linked number inline
            if (be.linkedNum() != null) {
                String linked = " r:" + kaia.getInteger(be.linkedNum());
                int lx = rightX - font.width(tag.replaceAll("§.", "")) - font.width(linked) - 4;
                gfx.drawString(font, linked, lx, textY, 0xAAAAAA, false);
            }
        } else if (entry instanceof ConfigEntry.NumEntry ne) {
            String val = String.valueOf(kaia.getInteger(ne.num()));
            gfx.drawString(font, val, rightX - font.width(val), textY, 0xFFFFAA, false);
        }
    }

    private void renderPanel(GuiGraphics gfx, int mx, int my, float pt) {
        int panelY = height - PANEL_H;
        gfx.fill(0, panelY, width, height, 0xCC_10_10_18);
        gfx.hLine(0, width - 1, panelY, 0xFF_00_FF_FF);

        // description text
        if (!selected.description().isEmpty()) {
            String desc = lang(selected.description());
            List<net.minecraft.util.FormattedCharSequence> lines = font.split(
                    Component.literal(desc), width - 4);
            int ty = panelY + 3;
            for (var line : lines) {
                gfx.drawString(font, line, 4, ty, 0xDDDDDD, false);
                ty += 10;
                if (ty > height - 14) break;
            }
        }

        // widgets (drawn by super.render via addRenderableWidget, but we set their Y here)
        int controlY = height - 18;
        if (toggleBtn != null) toggleBtn.setY(controlY);
        if (valueEditor != null) valueEditor.setY(controlY);
        if (linkedNumBtn != null) linkedNumBtn.setY(controlY);
    }

    // ---- input ----

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (super.mouseClicked(mx, my, btn)) return true;
        // check entry list click
        int y = LIST_TOP - scrollPx;
        for (ConfigEntry entry : shownEntries) {
            if (my >= y && my < y + ENTRY_H) {
                if (selected == entry) {
                    selected = null;
                } else {
                    selected = entry;
                }
                resetEditor();
                return true;
            }
            y += ENTRY_STEP;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (super.mouseScrolled(mx, my, delta)) return true;
        int newScroll = (int) Math.round(scrollPx - delta * SCROLL_SPEED * ENTRY_STEP);
        scrollPx = Math.max(0, Math.min(maxScrollPx, newScroll));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        // Esc closes
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            flushEditor();
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    // ---- editor panel management ----

    private void resetEditor() {
        // Remove old editor widgets
        if (toggleBtn    != null) { removeWidget(toggleBtn);    toggleBtn    = null; }
        if (valueEditor  != null) { removeWidget(valueEditor);  valueEditor  = null; }
        if (linkedNumBtn != null) { removeWidget(linkedNumBtn); linkedNumBtn = null; }

        if (selected == null || kaia == null) return;
        rebuildEditorWidgets();
    }

    private void rebuildEditorWidgets() {
        int controlY = height - 18; // will be repositioned in renderPanel
        int editorW  = Math.min(100, width / 4);

        if (selected instanceof ConfigEntry.BoolEntry be) {
            boolean cur = kaia.getBoolean(be.flag());
            toggleBtn = Button.builder(
                    Component.literal(cur ? "§a ON " : "§cOFF"),
                    b -> sendBoolToggle(be.flag())
            ).pos(4, controlY).size(50, 14).build();
            addRenderableWidget(toggleBtn);

            if (be.linkedNum() != null) {
                NbtNumberValues num = be.linkedNum();
                linkedNumBtn = Button.builder(
                        Component.literal("Range: " + kaia.getInteger(num)),
                        b -> openNumEditor(num, b.getX() + b.getWidth() + 4, controlY, editorW)
                ).pos(58, controlY).size(60, 14).build();
                addRenderableWidget(linkedNumBtn);
            }
            if (be.linkedStr() != null) {
                openStrEditor(be.linkedStr(), 58, controlY, editorW);
            }

        } else if (selected instanceof ConfigEntry.NumEntry ne) {
            openNumEditor(ne.num(), 4, controlY, editorW);
        }
    }

    private void openNumEditor(NbtNumberValues num, int x, int y, int w) {
        if (valueEditor != null) removeWidget(valueEditor);
        valueEditor = new EditBox(font, x, y, w, 14,
                Component.literal(String.valueOf(kaia.getInteger(num))));
        valueEditor.setValue(String.valueOf(kaia.getInteger(num)));
        valueEditor.setMaxLength(12);
        valueEditor.setResponder(text -> tryCommitInt(num, text));
        addRenderableWidget(valueEditor);
    }

    private void openStrEditor(NbtStringValues str, int x, int y, int w) {
        if (valueEditor != null) removeWidget(valueEditor);
        valueEditor = new EditBox(font, x, y, w, 14,
                Component.literal(kaia.getString(str)));
        valueEditor.setValue(kaia.getString(str));
        valueEditor.setMaxLength(64);
        valueEditor.setResponder(text -> tryCommitStr(str, text));
        addRenderableWidget(valueEditor);
    }

    // ---- network sends ----

    private void sendBoolToggle(NbtBooleanValues flag) {
        if (kaia == null) return;
        boolean newVal = !kaia.getBoolean(flag);
        NetworkRegister.sendToServer(new KaiaNbtPacket(flag.getValue(), newVal));
        // Optimistic local update so toggle button reflects immediately
        kaia.getNbt().putBoolean(flag.getValue(), newVal);
        resetEditor(); // refresh button label
    }

    private void tryCommitInt(NbtNumberValues num, String text) {
        try {
            int val = Integer.parseInt(text.trim());
            if (val < 0) return;
            NetworkRegister.sendToServer(new KaiaNbtPacket(num.getValue(), val));
            kaia.getNbt().putInt(num.getValue(), val);
            // refresh linked button label if it exists
            if (linkedNumBtn != null)
                linkedNumBtn.setMessage(Component.literal("Range: " + val));
        } catch (NumberFormatException ignored) {}
    }

    private void tryCommitStr(NbtStringValues str, String text) {
        NetworkRegister.sendToServer(new KaiaNbtPacket(str.getValue(), text, 0));
        kaia.getNbt().putString(str.getValue(), text);
    }

    private void flushEditor() {
        if (valueEditor != null && selected != null) {
            if (selected instanceof ConfigEntry.NumEntry ne)
                tryCommitInt(ne.num(), valueEditor.getValue());
            else if (selected instanceof ConfigEntry.BoolEntry be && be.linkedStr() != null)
                tryCommitStr(be.linkedStr(), valueEditor.getValue());
        }
    }

    @Override
    public void onClose() {
        flushEditor();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
