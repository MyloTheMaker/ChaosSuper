package dev.chaossuper.client;

import java.util.Locale;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

/** A proper colour picker: saturation/brightness square, hue bar, hex box, RGB sliders and swatches. */
public class ColorPickerScreen extends Screen {
    private static final int[] SWATCHES = {0xFFFFFF, 0xC0C0C0, 0x404040, 0x000000, 0xFF2A2A, 0xFF7A1A, 0xFFD21A, 0x7CFF3A, 0x1AFF9E,
        0x1AE5FF, 0x3A7BFF, 0x2B3AFF, 0x9B3AFF, 0xFF3AE0, 0xFF8FB8, 0x8B5A2B};
    private static int[] recent = new int[0];
    private final Screen parent;
    private final IntConsumer done;
    private final boolean allowDefault;
    private final String what;
    private float hue, sat, val;
    private TextFieldWidget hex;
    private Slider rs, gs, bs;
    private int dragging; // 1 square, 2 hue
    private boolean syncing;

    /** allowDefault adds a "Form's own" button that returns -1. */
    public ColorPickerScreen(Screen parent, String what, int initial, boolean allowDefault, IntConsumer done) {
        super(Text.literal("Colour: " + what));
        this.parent = parent;
        this.what = what;
        this.done = done;
        this.allowDefault = allowDefault;
        setRgb(initial < 0 ? 0x3A7BFF : initial);
    }

    private int sqX() { return width / 2 - 150; }
    private int sqY() { return 34; }
    private int size() { return Math.max(60, Math.min(120, height - 110)); }

    private int rgb() {
        return MathHelper.hsvToRgb(hue, sat, val) & 0xFFFFFF;
    }

    private void setRgb(int c) {
        float[] hsb = java.awt.Color.RGBtoHSB((c >> 16) & 255, (c >> 8) & 255, c & 255, null);
        if (hsb[1] > 0.001f && hsb[2] > 0.001f) hue = hsb[0];
        sat = hsb[1];
        val = hsb[2];
    }

    @Override
    protected void init() {
        int x = sqX() + size() + 24, y = sqY();
        hex = new TextFieldWidget(textRenderer, x, y, 70, 20, Text.literal("Hex"));
        hex.setMaxLength(7);
        hex.setChangedListener(s -> {
            if (syncing) return;
            String h = s.startsWith("#") ? s.substring(1) : s;
            if (h.matches("[0-9a-fA-F]{6}")) { setRgb(Integer.parseInt(h, 16)); sync(false); }
        });
        addDrawableChild(hex);
        rs = addDrawableChild(new Slider(x, y + 24, "R", 16));
        gs = addDrawableChild(new Slider(x, y + 46, "G", 8));
        bs = addDrawableChild(new Slider(x, y + 68, "B", 0));
        int sy = sqY() + size() + 8;
        for (int i = 0; i < SWATCHES.length; i++) {
            int c = SWATCHES[i];
            addDrawableChild(ButtonWidget.builder(Text.empty(), b -> { setRgb(c); sync(true); }).dimensions(sqX() + i * 19, sy, 17, 14).build());
        }
        for (int i = 0; i < recent.length; i++) {
            int c = recent[i];
            addDrawableChild(ButtonWidget.builder(Text.empty(), b -> { setRgb(c); sync(true); }).dimensions(sqX() + i * 19, sy + 17, 17, 14).build());
        }
        int by = height - 28;
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE.copy().formatted(Formatting.GOLD), b -> {
            int c = rgb();
            remember(c);
            done.accept(c);
            client.setScreen(parent);
        }).dimensions(width / 2 - 154, by, 100, 20).build());
        if (allowDefault) addDrawableChild(ButtonWidget.builder(Text.literal("Form's own"), b -> { done.accept(-1); client.setScreen(parent); })
            .dimensions(width / 2 - 50, by, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(ScreenTexts.CANCEL, b -> client.setScreen(parent)).dimensions(width / 2 + 54, by, 100, 20).build());
        sync(true);
    }

    private static void remember(int c) {
        java.util.List<Integer> l = new java.util.ArrayList<>();
        l.add(c);
        for (int r : recent) if (r != c && l.size() < 16) l.add(r);
        recent = l.stream().mapToInt(Integer::intValue).toArray();
    }

    private void sync(boolean hexToo) {
        syncing = true;
        int c = rgb();
        if (hexToo) hex.setText(String.format(Locale.ROOT, "#%06X", c));
        rs.set((c >> 16) & 255);
        gs.set((c >> 8) & 255);
        bs.set(c & 255);
        syncing = false;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (pick(mx, my, true)) return true;
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging != 0 && pick(mx, my, false)) return true;
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = 0;
        return super.mouseReleased(mx, my, button);
    }

    private boolean pick(double mx, double my, boolean start) {
        int x = sqX(), y = sqY(), s = size();
        if (start) {
            if (mx >= x && mx < x + s && my >= y && my < y + s) dragging = 1;
            else if (mx >= x + s + 6 && mx < x + s + 18 && my >= y && my < y + s) dragging = 2;
            else return false;
        }
        if (dragging == 1) { sat = (float) MathHelper.clamp((mx - x) / s, 0, 1); val = (float) MathHelper.clamp(1 - (my - y) / s, 0, 1); }
        else if (dragging == 2) hue = (float) MathHelper.clamp((my - y) / s, 0, 0.999);
        sync(true);
        return true;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFD21A);
        int x = sqX(), y = sqY(), s = size(), cell = 3;
        for (int i = 0; i < s; i += cell) for (int j = 0; j < s; j += cell)
            ctx.fill(x + i, y + j, x + i + cell, y + j + cell, 0xFF000000 | MathHelper.hsvToRgb(hue, i / (float) s, 1 - j / (float) s));
        for (int j = 0; j < s; j += 2) ctx.fill(x + s + 6, y + j, x + s + 18, y + j + 2, 0xFF000000 | MathHelper.hsvToRgb(j / (float) s, 1, 1));
        int px = x + (int) (sat * s), py = y + (int) ((1 - val) * s), hy = y + (int) (hue * s);
        ctx.drawBorder(px - 2, py - 2, 5, 5, 0xFFFFFFFF);
        ctx.fill(x + s + 4, hy - 1, x + s + 20, hy + 1, 0xFFFFFFFF);
        int c = rgb();
        int bx = sqX() + s + 100;
        ctx.fill(bx, y, bx + 50, y + 42, 0xFF000000 | c);
        ctx.drawBorder(bx - 1, y - 1, 52, 44, 0xFFFFFFFF);
        ctx.drawTextWithShadow(textRenderer, Text.literal(what).formatted(Formatting.GRAY), bx, y + 46, 0xAAAAAA);
        int sy = sqY() + s + 8;
        for (int i = 0; i < SWATCHES.length; i++) ctx.fill(sqX() + i * 19 + 2, sy + 2, sqX() + i * 19 + 15, sy + 12, 0xFF000000 | SWATCHES[i]);
        for (int i = 0; i < recent.length; i++) ctx.fill(sqX() + i * 19 + 2, sy + 19, sqX() + i * 19 + 15, sy + 29, 0xFF000000 | recent[i]);
    }

    private class Slider extends SliderWidget {
        private final String label;
        private final int shift;

        Slider(int x, int y, String label, int shift) {
            super(x, y, 70, 20, Text.empty(), 0);
            this.label = label;
            this.shift = shift;
        }

        void set(int v) {
            value = v / 255.0;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.literal(label + ": " + (int) Math.round(value * 255)));
        }

        @Override
        protected void applyValue() {
            if (syncing) return;
            int c = rgb();
            int v = (int) Math.round(value * 255);
            c = (c & ~(255 << shift)) | (v << shift);
            setRgb(c);
            sync(true);
        }
    }
}
