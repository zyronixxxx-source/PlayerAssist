package com.webmaster.gui;

import com.webmaster.module.Module;
import com.webmaster.module.ModuleManager;
import com.webmaster.module.Setting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.HashSet;
import java.util.Set;

/** Black ClickGUI. Left-click a card to toggle, right-click or click the arrow to expand. */
public final class ClickGuiScreen extends Screen {
    private static final int BG = 0xFF050505;
    private static final int CARD = 0xFF101011;
    private static final int CARD_HOVER = 0xFF17171A;
    private static final int BORDER = 0xFF2A2A2F;
    private static final int TEXT = 0xFFEDEDED;
    private static final int MUTED = 0xFF7D7D85;
    private static final int ACCENT = 0xFFFFFFFF;

    private static final int WIDTH = 236;
    private static final int HEADER = 24;
    private static final int CARD_H = 30;
    private static final int TOGGLE_H = 17;
    private static final int SLIDER_H = 24;

    // Remembered while the game runs.
    private static int panelX = -1;
    private static int panelY = 16;
    private static final Set<String> expanded = new HashSet<>();

    private final ModuleManager manager;
    private final KeyMapping toggleKey;
    private int scroll;
    private Setting.Slider dragged;
    private boolean movingPanel;
    private double grabX;
    private double grabY;

    public ClickGuiScreen(ModuleManager manager, KeyMapping toggleKey) {
        super(Component.literal("WebMaster"));
        this.manager = manager;
        this.toggleKey = toggleKey;
    }

    @Override
    protected void init() {
        if (panelX < 0) panelX = (width - WIDTH) / 2;
        panelX = clamp(panelX, 0, Math.max(0, width - WIDTH));
        panelY = clamp(panelY, 0, Math.max(0, height - 80));
    }

    private int contentHeight() {
        int h = 6;
        for (Module m : manager.modules()) {
            h += CARD_H + 6;
            if (expanded.contains(m.name)) {
                for (Setting s : m.settings) h += s instanceof Setting.Slider ? SLIDER_H : TOGGLE_H;
                h += 6;
            }
        }
        return h;
    }

    private int bodyHeight() {
        return Math.max(20, Math.min(contentHeight(), height - panelY - HEADER - 8));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(0, 0, width, height, 0x90000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        int body = bodyHeight();
        scroll = clamp(scroll, 0, Math.max(0, contentHeight() - body));
        int x = panelX;

        box(g, x, panelY, WIDTH, HEADER + body, BG, BORDER);
        g.fill(x + 1, panelY + HEADER - 1, x + WIDTH - 1, panelY + HEADER, BORDER);
        g.text(font, "WEBMASTER", x + 10, panelY + 8, ACCENT, false);
        String hint = "F4 / ESC";
        g.text(font, hint, x + WIDTH - 10 - font.width(hint), panelY + 8, MUTED, false);

        int top = panelY + HEADER;
        g.enableScissor(x + 1, top, x + WIDTH - 1, top + body);
        int y = top + 6 - scroll;
        for (Module m : manager.modules()) {
            boolean hover = inside(mouseX, mouseY, x + 6, y, WIDTH - 12, CARD_H);
            box(g, x + 6, y, WIDTH - 12, CARD_H, hover ? CARD_HOVER : CARD, m.isEnabled() ? MUTED : BORDER);
            g.text(font, m.name, x + 14, y + 6, m.isEnabled() ? ACCENT : TEXT, false);
            g.text(font, font.plainSubstrByWidth(m.description, WIDTH - 80), x + 14, y + 18, MUTED, false);
            pill(g, x + WIDTH - 54, y + 10, m.isEnabled());
            g.text(font, expanded.contains(m.name) ? "-" : "+", x + WIDTH - 22, y + 11, TEXT, false);
            y += CARD_H + 6;

            if (!expanded.contains(m.name)) continue;
            for (Setting s : m.settings) {
                if (s instanceof Setting.Toggle t) {
                    g.text(font, s.label, x + 14, y + 4, TEXT, false);
                    pill(g, x + WIDTH - 34, y + 3, t.value);
                    y += TOGGLE_H;
                } else if (s instanceof Setting.Slider n) {
                    g.text(font, s.label, x + 14, y + 2, TEXT, false);
                    String v = n.display();
                    g.text(font, v, x + WIDTH - 14 - font.width(v), y + 2, MUTED, false);
                    int w = WIDTH - 28;
                    int fill = (int) (w * n.fraction());
                    g.fill(x + 14, y + 15, x + 14 + w, y + 17, BORDER);
                    g.fill(x + 14, y + 15, x + 14 + fill, y + 17, ACCENT);
                    g.fill(x + 13 + fill, y + 13, x + 16 + fill, y + 19, ACCENT);
                    y += SLIDER_H;
                }
            }
            y += 6;
        }
        g.disableScissor();
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int button = event.button();
        int x = panelX;

        if (inside(mx, my, x, panelY, WIDTH, HEADER)) {
            movingPanel = true;
            grabX = mx - panelX;
            grabY = my - panelY;
            return true;
        }
        int top = panelY + HEADER;
        if (!inside(mx, my, x, top, WIDTH, bodyHeight())) return super.mouseClicked(event, doubleClick);

        int y = top + 6 - scroll;
        for (Module m : manager.modules()) {
            if (inside(mx, my, x + 6, y, WIDTH - 12, CARD_H)) {
                if (button == 1 || mx >= x + WIDTH - 28) {
                    if (!expanded.remove(m.name)) expanded.add(m.name);
                } else {
                    m.setEnabled(!m.isEnabled());
                }
                return true;
            }
            y += CARD_H + 6;
            if (!expanded.contains(m.name)) continue;
            for (Setting s : m.settings) {
                int h = s instanceof Setting.Slider ? SLIDER_H : TOGGLE_H;
                if (inside(mx, my, x + 8, y, WIDTH - 16, h)) {
                    if (s instanceof Setting.Toggle t) t.value = !t.value;
                    if (s instanceof Setting.Slider n) {
                        dragged = n;
                        drag(mx);
                    }
                    return true;
                }
                y += h;
            }
            y += 6;
        }
        return true;
    }

    private void drag(double mx) {
        double f = (mx - (panelX + 14)) / (WIDTH - 28);
        dragged.set(dragged.min + Math.max(0, Math.min(1, f)) * (dragged.max - dragged.min));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragged != null) {
            drag(event.x());
            return true;
        }
        if (movingPanel) {
            panelX = clamp((int) (event.x() - grabX), 0, Math.max(0, width - WIDTH));
            panelY = clamp((int) (event.y() - grabY), 0, Math.max(0, height - 80));
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragged = null;
        movingPanel = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        scroll -= (int) (scrollY * 18);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (toggleKey.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        manager.save();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border) {
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    private static void pill(GuiGraphicsExtractor g, int x, int y, boolean on) {
        box(g, x, y, 22, 11, on ? ACCENT : BG, on ? ACCENT : BORDER);
        int knob = on ? x + 13 : x + 2;
        g.fill(knob, y + 2, knob + 7, y + 9, on ? BG : MUTED);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
