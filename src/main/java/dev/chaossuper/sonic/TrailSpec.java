package dev.chaossuper.sonic;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A custom speed trail made in the trail editor, stored as a short text so it syncs with the rest of your look:
 * "t=0;c=ff0000,00ff00;m=1;s=14;w=3;d=2;h=1;p=1;n=0;v=0".
 */
public final class TrailSpec {
    public static final String[] PARTICLES = {"Dust", "Fading dust", "Sparks", "End rod", "Flame", "Soul flame", "Snow", "Bubbles",
        "Petals", "Hearts", "Notes", "Glow", "Portal", "Ash", "Smoke", "Totem", "Witch", "Crit", "Enchant", "Cloud"};
    /** Particles that take your colours. */
    public static boolean coloured(int type) {
        return type <= 1;
    }
    public static final String[] MODES = {"Solid", "Gradient", "Cycle", "Rainbow", "Random"};
    public static final String[] HEIGHTS = {"Feet", "Waist", "Head", "Whole body"};
    public static final String[] SHAPES = {"Line", "Helix", "Double helix", "Zigzag", "Scatter"};
    public static final String[] WHEN = {"Running fast", "Any movement", "Only Super"};

    public int type = 0, mode = 0, size = 12, spread = 3, density = 2, height = 1, shape = 0, when = 0, drift = 0;
    public List<Integer> colors = new ArrayList<>(List.of(0x3A7BFF));

    public static TrailSpec parse(String s) {
        TrailSpec t = new TrailSpec();
        if (s == null || s.isEmpty()) return t;
        for (String part : s.split(";")) {
            int eq = part.indexOf('=');
            if (eq < 1) continue;
            String k = part.substring(0, eq), v = part.substring(eq + 1);
            try {
                switch (k) {
                    case "t" -> t.type = clamp(Integer.parseInt(v), 0, PARTICLES.length - 1);
                    case "m" -> t.mode = clamp(Integer.parseInt(v), 0, MODES.length - 1);
                    case "s" -> t.size = clamp(Integer.parseInt(v), 2, 40);
                    case "w" -> t.spread = clamp(Integer.parseInt(v), 0, 20);
                    case "d" -> t.density = clamp(Integer.parseInt(v), 1, 6);
                    case "h" -> t.height = clamp(Integer.parseInt(v), 0, HEIGHTS.length - 1);
                    case "p" -> t.shape = clamp(Integer.parseInt(v), 0, SHAPES.length - 1);
                    case "n" -> t.when = clamp(Integer.parseInt(v), 0, WHEN.length - 1);
                    case "v" -> t.drift = clamp(Integer.parseInt(v), -10, 10);
                    case "c" -> {
                        List<Integer> cs = new ArrayList<>();
                        for (String c : v.split(",")) if (!c.isEmpty() && cs.size() < 4) cs.add(Integer.parseInt(c, 16) & 0xFFFFFF);
                        if (!cs.isEmpty()) t.colors = cs;
                    }
                    default -> {}
                }
            } catch (NumberFormatException ignored) {}
        }
        return t;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    @Override
    public String toString() {
        StringBuilder c = new StringBuilder();
        for (int col : colors) { if (c.length() > 0) c.append(','); c.append(String.format(Locale.ROOT, "%06x", col & 0xFFFFFF)); }
        return "t=" + type + ";c=" + c + ";m=" + mode + ";s=" + size + ";w=" + spread + ";d=" + density + ";h=" + height + ";p=" + shape
            + ";n=" + when + ";v=" + drift;
    }

    /** The colour for particle i of a trail at a time (in ticks). */
    public int color(int i, float time, java.util.Random r) {
        int n = colors.size();
        return switch (mode) {
            case 1 -> lerp(colors.get((i / 3) % n), colors.get((i / 3 + 1) % n), (i % 3) / 3f);
            case 2 -> {
                float f = time / 20f % n;
                int a = (int) f;
                yield lerp(colors.get(a % n), colors.get((a + 1) % n), f - a);
            }
            case 3 -> java.awt.Color.HSBtoRGB((time / 60f + i * 0.04f) % 1f, 0.85f, 1f) & 0xFFFFFF;
            case 4 -> colors.get(r.nextInt(n));
            default -> colors.get(0);
        };
    }

    public static int lerp(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }
}
