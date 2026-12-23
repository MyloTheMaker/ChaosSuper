package dev.chaossuper.client;

import dev.chaossuper.sonic.Style;
import dev.chaossuper.sonic.TrailSpec;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

/** The trail editor: build your own speed trail (it becomes your "custom" trail and syncs to everyone). */
public class TrailEditorScreen extends Screen {
    private static final int[] TYPE_COLORS = {0, 0, 0xBFE8FF, 0xFFFFFF, 0xFF8A1A, 0x3AE5FF, 0xFFFFFF, 0xA8D8FF, 0xFFB7D5, 0xFF2A4A, 0x3AFF6A,
        0x9BFFE0, 0x9B3AFF, 0xE0E0E0, 0x707070, 0xFFE03A, 0xB03AFF, 0xFFFFFF, 0xD0C0FF, 0xF0F0F0};
    private final Screen parent;
    private final String before;
    private final TrailSpec spec;

    public TrailEditorScreen(Screen parent) {
        super(Text.literal("Trail editor"));
        this.parent = parent;
        this.before = StyleClient.editing.trailSpec();
        this.spec = TrailSpec.parse(before);
    }

    private int cx() { return width / 2 - 34; }

    private void store() {
        StyleClient.editing = StyleClient.editing.withTrailSpec(spec.toString()).with(1, Style.Data.CUSTOM_TRAIL);
    }

    @Override
    protected void init() {
        int x = cx(), y = 34;
        cycle(x, y, 184, "Particle", TrailSpec.PARTICLES, () -> spec.type, v -> spec.type = v,
            "What the trail is made of. Dust and Fading dust use your colours.");
        // colours
        for (int i = 0; i < spec.colors.size(); i++) {
            int k = i;
            addDrawableChild(ButtonWidget.builder(Text.empty(), b -> client.setScreen(new ColorPickerScreen(this, "Trail colour " + (k + 1), spec.colors.get(k), false,
                c -> { spec.colors.set(k, c); store(); }))).dimensions(x + i * 34, y + 22, 32, 20)
                .tooltip(Tooltip.of(Text.literal("Colour " + (k + 1) + " (click to change)"))).build());
        }
        if (spec.colors.size() < 4) addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> {
            spec.colors.add(spec.colors.get(spec.colors.size() - 1)); store(); clearAndInit();
        }).dimensions(x + 140, y + 22, 20, 20).tooltip(Tooltip.of(Text.literal("Add a colour (up to 4)"))).build());
        if (spec.colors.size() > 1) addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> {
            spec.colors.remove(spec.colors.size() - 1); store(); clearAndInit();
        }).dimensions(x + 164, y + 22, 20, 20).tooltip(Tooltip.of(Text.literal("Remove the last colour"))).build());
        cycle(x, y + 44, 184, "Colours", TrailSpec.MODES, () -> spec.mode, v -> spec.mode = v,
            "Solid: the first colour. Gradient: fades through your colours along the trail. Cycle: changes over time. Rainbow. Random: picks from your colours.");
        addDrawableChild(new Slider(x, y + 66, "Size", 2, 40, () -> spec.size, v -> spec.size = v, v -> String.format("%.1f", v / 10f)));
        addDrawableChild(new Slider(x + 94, y + 66, "Spread", 0, 20, () -> spec.spread, v -> spec.spread = v, v -> String.valueOf(v)));
        addDrawableChild(new Slider(x, y + 88, "Density", 1, 6, () -> spec.density, v -> spec.density = v, v -> String.valueOf(v)));
        addDrawableChild(new Slider(x + 94, y + 88, "Drift", -10, 10, () -> spec.drift, v -> spec.drift = v, v -> (v > 0 ? "up " : v < 0 ? "down " : "") + Math.abs(v)));
        cycle(x, y + 110, 90, "At", TrailSpec.HEIGHTS, () -> spec.height, v -> spec.height = v, "Where on your body the trail comes from.");
        cycle(x + 94, y + 110, 90, "Shape", TrailSpec.SHAPES, () -> spec.shape, v -> spec.shape = v, "Line, a spiral (helix), two spirals, zigzag or a loose scatter.");
        cycle(x, y + 132, 90, "When", TrailSpec.WHEN, () -> spec.when, v -> spec.when = v, "When the trail shows: running fast, any movement, or only while Super.");
        addDrawableChild(ButtonWidget.builder(Text.literal("Reset"), b -> {
            TrailSpec d = new TrailSpec();
            spec.type = d.type; spec.mode = d.mode; spec.size = d.size; spec.spread = d.spread; spec.density = d.density;
            spec.height = d.height; spec.shape = d.shape; spec.when = d.when; spec.drift = d.drift; spec.colors = d.colors;
            store();
            clearAndInit();
        }).dimensions(x + 94, y + 132, 90, 20).build());
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE.copy().formatted(Formatting.GOLD), b -> { store(); client.setScreen(parent); })
            .dimensions(width / 2 - 102, height - 28, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(ScreenTexts.CANCEL, b -> {
            StyleClient.editing = StyleClient.editing.withTrailSpec(before);
            client.setScreen(parent);
        }).dimensions(width / 2 + 2, height - 28, 100, 20).build());
        store();
    }

    private void cycle(int x, int y, int w, String label, String[] names, java.util.function.IntSupplier get, java.util.function.IntConsumer set, String tip) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label + ": " + names[get.getAsInt()]), b -> {
            int i = (get.getAsInt() + (hasShiftDown() ? names.length - 1 : 1)) % names.length;
            set.accept(i);
            store();
            b.setMessage(Text.literal(label + ": " + names[i]));
        }).dimensions(x, y, w, 20).tooltip(Tooltip.of(Text.literal(tip + "\nShift-click goes back."))).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFD21A);
        for (int i = 0; i < spec.colors.size(); i++) {
            int bx = cx() + i * 34 + 4, by = 34 + 22 + 4;
            ctx.fill(bx, by, bx + 24, by + 12, 0xFF000000 | spec.colors.get(i));
        }
        int px = width / 2 - 160, pw = 116;
        ctx.fill(px - 2, 32, px + pw + 2, 34 + 156, 0x66000000);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Preview").formatted(Formatting.GRAY), px + pw / 2, 36, 0xAAAAAA);
        drawPreview(ctx, spec, px, 100, pw, StyleClient.ticks() + delta);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(TrailSpec.PARTICLES[spec.type]).formatted(Formatting.DARK_GRAY), px + pw / 2, 34 + 142, 0x888888);
    }

    /** A little animated drawing of a custom trail (also used by the Style menu's trail preview). */
    public static void drawPreview(DrawContext ctx, TrailSpec spec, int x, int midY, int w, float t) {
        java.util.Random r = new java.util.Random(7);
        float px = Math.max(1f, spec.size / 6f);
        double amp = 6 + spec.spread * 1.2;
        for (int i = 0; i < w; i += 3) {
            float fade = i / (float) w;
            int a = (int) (255 * fade);
            for (int k = 0; k < Math.min(spec.density, spec.shape == 2 ? 2 : 3); k++) {
                double phase = (i + t * 4) * 0.12 + k * Math.PI;
                double dy = switch (spec.shape) {
                    case 1, 2 -> Math.sin(phase) * amp;
                    case 3 -> (((i / 9) % 2 == 0) ? 1 : -1) * amp * 0.6;
                    case 4 -> r.nextGaussian() * amp;
                    default -> r.nextGaussian() * spec.spread * 0.8 + (k - 1) * 1.5;
                };
                dy -= spec.drift * fade * 3;
                int c = TrailSpec.coloured(spec.type) ? spec.color(i / 3 + k, t, r) : TYPE_COLORS[spec.type];
                if (spec.type == 1) c = TrailSpec.lerp(c, 0xFFFFFF, fade * 0.6f);
                int yy = midY + (int) dy;
                ctx.fill(x + i, yy, x + i + (int) Math.ceil(px), yy + (int) Math.ceil(px), (a << 24) | c);
            }
        }
    }

    private class Slider extends SliderWidget {
        private final String label;
        private final int lo, hi;
        private final java.util.function.IntConsumer set;
        private final java.util.function.IntFunction<String> show;

        Slider(int x, int y, String label, int lo, int hi, java.util.function.IntSupplier get, java.util.function.IntConsumer set,
               java.util.function.IntFunction<String> show) {
            super(x, y, 90, 20, Text.empty(), (get.getAsInt() - lo) / (double) (hi - lo));
            this.label = label; this.lo = lo; this.hi = hi; this.set = set; this.show = show;
            updateMessage();
        }

        private int v() {
            return lo + (int) Math.round(value * (hi - lo));
        }

        @Override
        protected void updateMessage() {
            if (show != null) setMessage(Text.literal(label + ": " + show.apply(v())));
        }

        @Override
        protected void applyValue() {
            set.accept(v());
            store();
        }
    }
}
