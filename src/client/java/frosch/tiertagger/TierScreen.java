package frosch.tiertagger;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.UUID;

/** Das Fenster mit den vier Tierlisten nebeneinander. */
public final class TierScreen extends Screen {
    private static final int ROW = 16;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int RED = 0xFFFF6B6B;

    private PlayerTiers data;

    public TierScreen(PlayerTiers data) {
        super(Component.literal("Froschs Tiertagger"));
        this.data = data;
    }

    @Override
    protected void init() {
        int w = 100;
        int y = height - 26;
        addRenderableWidget(Button.builder(Component.literal("Aktualisieren"), b -> refresh())
                .bounds(width / 2 - w - 4, y, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Schließen"), b -> onClose())
                .bounds(width / 2 + 4, y, w, 20).build());
    }

    private void refresh() {
        UUID known = data.uuid;
        data = TierService.lookup(data.name, known, true);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0xF00B0F0C);
        super.render(g, mouseX, mouseY, delta);

        g.drawCenteredString(font, "Froschs Tiertagger", width / 2, 8, 0xFF7CE08A);

        PlayerTiers d = data;
        String fatal = d.fatal;
        if (fatal != null) {
            g.drawCenteredString(font, d.name, width / 2, 22, WHITE);
            g.drawCenteredString(font, fatal, width / 2, height / 2 - 4, RED);
            return;
        }
        g.drawCenteredString(font, d.name, width / 2, 22, WHITE);

        int margin = 10;
        int gap = 6;
        int top = 38;
        int bottom = height - 34;
        TierList[] lists = TierList.values();
        int cols = width >= 520 ? 4 : 2;
        int rows = (lists.length + cols - 1) / cols;
        int pw = (width - 2 * margin - gap * (cols - 1)) / cols;
        int ph = (bottom - top - gap * (rows - 1)) / rows;

        for (int i = 0; i < lists.length; i++) {
            int x = margin + (i % cols) * (pw + gap);
            int y = top + (i / cols) * (ph + gap);
            drawPanel(g, lists[i], d.state(lists[i]), x, y, pw, ph);
        }
    }

    private void drawPanel(GuiGraphics g, TierList list, ListState state, int x, int y, int pw, int ph) {
        g.fill(x, y, x + pw, y + ph, 0xCC161B18);
        g.fill(x, y, x + pw, y + 3, list.color);
        g.drawString(font, list.title, x + 8, y + 8, WHITE);

        int bodyTop = y + 22;
        switch (state.status()) {
            case LOADING -> g.drawString(font, "Lade …", x + 8, bodyTop, GRAY);
            case NOT_FOUND -> g.drawString(font, "Nicht gelistet", x + 8, bodyTop, GRAY);
            case ERROR -> g.drawString(font, font.plainSubstrByWidth(state.message(), pw - 16), x + 8, bodyTop, RED);
            case READY -> drawEntries(g, state.data(), x, bodyTop, pw, y + ph);
        }
    }

    private void drawEntries(GuiGraphics g, ListData data, int x, int bodyTop, int pw, int panelBottom) {
        int rowTop = bodyTop;
        if (!data.summary().isEmpty()) {
            g.drawString(font, font.plainSubstrByWidth(data.summary(), pw - 16), x + 8, bodyTop, GRAY);
            rowTop += 14;
        }

        List<TierEntry> entries = data.entries();
        if (entries.isEmpty()) {
            g.drawString(font, "Keine Tiers", x + 8, rowTop, GRAY);
            return;
        }

        int maxRows = Math.max(1, (panelBottom - 4 - rowTop) / ROW);
        int shown = entries.size() > maxRows ? maxRows - 1 : entries.size();
        for (int i = 0; i < shown; i++) {
            TierEntry e = entries.get(i);
            int ry = rowTop + i * ROW;

            g.renderItem(ModeInfo.icon(e.modeKey()), x + 6, ry);
            String name = ModeInfo.displayName(e.modeKey());
            int textY = ry + 4;
            g.drawString(font, name, x + 26, textY, WHITE);

            String tier = e.shown();
            int tierX = x + pw - 8 - font.width(tier);
            g.drawString(font, tier, tierX, textY, e.color());

            String extra = e.extra();
            if (extra != null) {
                int extraX = tierX - 8 - font.width(extra);
                if (extraX > x + 26 + font.width(name) + 6) {
                    g.drawString(font, extra, extraX, textY, GRAY);
                }
            }
        }
        if (shown < entries.size()) {
            g.drawString(font, "+" + (entries.size() - shown) + " weitere", x + 8, rowTop + shown * ROW + 4, GRAY);
        }
    }
}
