package dev.chaossuper.client;

import dev.chaossuper.item.EmeraldColor;
import dev.chaossuper.item.GemSet;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.net.Net;
import dev.chaossuper.power.SuperForms;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

/**
 * The form wheel: opens when the Super key is pressed and more than one form is available. Left-click a form to
 * become it; right-click two (of the same kind: both solo or both team) and click the centre to merge them.
 * Number keys pick too.
 */
public class FormWheelScreen extends Screen {
    private record Entry(int form, float power, boolean team) {}

    private final List<Entry> entries = new ArrayList<>();
    private final List<Integer> merge = new ArrayList<>();
    private final boolean mergeEnabled;
    private final float mergeMultiplier;
    private int hovered = -1;
    private float opened;

    public FormWheelScreen(Net.FormChoicesPayload p) {
        super(Text.translatable("screen.chaossuper.form_wheel"));
        for (int i = 0; i < p.forms().length; i++) entries.add(new Entry(p.forms()[i], p.powers()[i], p.team()[i]));
        mergeEnabled = p.mergeEnabled();
        mergeMultiplier = p.mergeMultiplier();
    }

    public static String label(int form) {
        return switch (form) {
            case SuperForms.HYPER -> "Hyper";
            case SuperForms.MASTER -> "Master";
            case SuperForms.BURNING -> "Burning";
            case SuperForms.OMEGA -> "Omega";
            case SuperForms.DARK -> "Dark";
            case SuperForms.NEO -> "Neo";
            case SuperForms.MIRROR -> "Mirror";
            case SuperForms.CYBER -> "Cyber";
            case SuperForms.SHARD -> "Shard";
            case SuperForms.PARADOX -> "Paradox";
            case SuperForms.VOID -> "Void";
            case SuperForms.DARKSPINE -> "Darkspine";
            case SuperForms.WISP -> "Wisp";
            case SuperForms.CRYSTAL -> "Crystal";
            case SuperForms.FLEETWAY -> "Fleetway";
            case SuperForms.TRUE_SUPER -> "TRUE";
            default -> "Super";
        };
    }

    private static ItemStack icon(int form) {
        return switch (form) {
            case SuperForms.HYPER -> new ItemStack(ModItems.EMERALDS.get(EmeraldColor.WHITE));
            case SuperForms.MASTER -> new ItemStack(ModItems.MASTER_EMERALD);
            case SuperForms.BURNING -> new ItemStack(ModItems.SOL.get(EmeraldColor.RED));
            case SuperForms.OMEGA -> new ItemStack(ModItems.FRACTURED.get(GemSet.CHAOS));
            case SuperForms.DARK -> new ItemStack(ModItems.SETS.get(GemSet.DARK).get(EmeraldColor.PURPLE));
            case SuperForms.NEO -> new ItemStack(ModItems.TRUE_EMERALDS.get(EmeraldColor.CYAN));
            case SuperForms.MIRROR -> new ItemStack(ModItems.SETS.get(GemSet.INVERTED).get(EmeraldColor.WHITE));
            case SuperForms.CYBER, SuperForms.SHARD, SuperForms.PARADOX, SuperForms.VOID, SuperForms.DARKSPINE, SuperForms.WISP, SuperForms.CRYSTAL -> new ItemStack(ModItems.SETS.get(SuperForms.setOf(form)).get(EmeraldColor.GREEN));
            case SuperForms.TRUE_SUPER -> new ItemStack(ModItems.FRACTURED.get(GemSet.DARK));
            default -> new ItemStack(ModItems.EMERALDS.get(EmeraldColor.YELLOW));
        };
    }

    private float radius() {
        return Math.min(105f, height * 0.33f);
    }

    private float angleOf(int i) {
        return (float) (-Math.PI / 2 + i * (Math.PI * 2 / entries.size()));
    }

    private void updateHover(double mx, double my) {
        if (entries.isEmpty()) {
            hovered = -1;
            return;
        }
        double dx = mx - width / 2.0, dy = my - height / 2.0;
        double d = Math.sqrt(dx * dx + dy * dy);
        if (d < 30 || d > radius() + 50) {
            hovered = -1;
            return;
        }
        double a = Math.atan2(dy, dx) + Math.PI / 2;
        double step = Math.PI * 2 / entries.size();
        hovered = (int) Math.floorMod(Math.round(a / step), entries.size());
    }

    private boolean overCenter(double mx, double my) {
        double dx = mx - width / 2.0, dy = my - height / 2.0;
        return dx * dx + dy * dy < 30 * 30;
    }

    /** Time travel (needs all seven Time Stones): jump to the same spot in another time. */
    @Override
    protected void init() {
        super.init();
        if (client == null || client.world == null) return;
        var here = client.world.getRegistryKey();
        if (!dev.chaossuper.time.TimeTravel.isTimeWorld(here)) return;
        // time travel has its own page: the timeline, with its branches
        addDrawableChild(net.minecraft.client.gui.widget.ButtonWidget.builder(Text.literal("Time jump \u00BB"),
            b -> client.setScreen(new TimelineScreen(this))).dimensions(width - 128, 6, 122, 20).build());
    }

    private void pick(Entry e, Entry second) {
        ClientPlayNetworking.send(new Net.ChooseFormPayload(e.form(), second == null ? SuperForms.NONE : second.form(), e.team()));
        close();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        updateHover(mx, my);
        if (button == 0 && overCenter(mx, my) && merge.size() == 2) {
            pick(entries.get(merge.get(0)), entries.get(merge.get(1)));
            return true;
        }
        if (hovered < 0) return super.mouseClicked(mx, my, button);
        if (button == 0) {
            pick(entries.get(hovered), null);
            return true;
        }
        if (button == 1 && mergeEnabled) {
            Entry e = entries.get(hovered);
            if (merge.contains(hovered)) {
                merge.remove(Integer.valueOf(hovered));
            } else {
                // only like with like: two solo forms, or two team forms, and never the same form twice
                merge.removeIf(i -> entries.get(i).team() != e.team() || entries.get(i).form() == e.form());
                merge.add(hovered);
                while (merge.size() > 2) merge.remove(0);
            }
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_9) {
            int i = keyCode - GLFW.GLFW_KEY_1;
            if (i < entries.size()) {
                pick(entries.get(i), null);
                return true;
            }
        }
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) && merge.size() == 2) {
            pick(entries.get(merge.get(0)), entries.get(merge.get(1)));
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        updateHover(mx, my);
        opened = Math.min(1f, opened + delta * 0.25f);
        int cx = width / 2, cy = height / 2;
        float r = radius() * (0.6f + 0.4f * opened);
        float time = ClientState.ticks + delta;

        // the ring itself: a dotted golden circle that slowly turns
        for (int a = 0; a < 360; a += 4) {
            double ang = Math.toRadians(a + time * 0.6);
            int x = cx + (int) (Math.cos(ang) * r), y = cy + (int) (Math.sin(ang) * r);
            ctx.fill(x - 1, y - 1, x + 1, y + 1, 0x90FFD23C);
        }

        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            int col = 0xFF000000 | SuperAuraFeature.formColor(e.form(), time);
            int x = cx + (int) (Math.cos(angleOf(i)) * r), y = cy + (int) (Math.sin(angleOf(i)) * r);
            boolean hov = i == hovered, sel = merge.contains(i);
            if (hov || sel) {
                // a line from the centre and a glowing tile
                int steps = 24;
                for (int k = 1; k < steps; k++) {
                    int lx = cx + (x - cx) * k / steps, ly = cy + (y - cy) * k / steps;
                    ctx.fill(lx, ly, lx + 1, ly + 1, sel ? 0xFFE070FF : col);
                }
                ctx.fill(x - 20, y - 20, x + 20, y + 20, sel ? 0x80B040FF : 0x60FFFFFF);
            }
            ctx.fill(x - 18, y - 18, x + 18, y + 18, 0xA0101018);
            ctx.getMatrices().push();
            float sc = hov ? 2.0f + 0.1f * MathHelper.sin(time * 0.3f) : 1.6f;
            ctx.getMatrices().translate(x - 8 * sc, y - 8 * sc - 2, 0);
            ctx.getMatrices().scale(sc, sc, 1f);
            ctx.drawItem(icon(e.form()), 0, 0);
            ctx.getMatrices().pop();
            Text name = Text.literal(label(e.form())).styled(st -> st.withColor(col & 0xFFFFFF).withBold(hov));
            ctx.drawCenteredTextWithShadow(textRenderer, name, x, y + 22, 0xFFFFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(Math.round(e.power() * 100) + "%"), x, y + 32, 0xFFAAAAAA);
            if (e.team()) ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("screen.chaossuper.team").formatted(Formatting.GOLD), x, y - 30, 0xFFFFFFFF);
            ctx.drawTextWithShadow(textRenderer, Text.literal(String.valueOf(i + 1)), x - 17, y - 17, 0xFF777777);
        }

        // the centre: what you're pointing at, or the merge you've lined up
        if (merge.size() == 2) {
            Entry a = entries.get(merge.get(0)), b = entries.get(merge.get(1));
            boolean over = overCenter(mx, my);
            ctx.fill(cx - 28, cy - 14, cx + 28, cy + 14, over ? 0xC0B040FF : 0x90602090);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("screen.chaossuper.merge").formatted(Formatting.BOLD), cx, cy - 9, 0xFFFFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(Math.round((a.power() + b.power()) * mergeMultiplier * 100) + "%"),
                cx, cy + 2, 0xFFE0B0FF);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(label(a.form()) + " + " + label(b.form()) + (a.team() ? " (team)" : "")),
                cx, cy + r * 0.5f > 0 ? (int) (cy + 18) : cy + 18, 0xFFE0B0FF);
        } else if (hovered >= 0) {
            Entry e = entries.get(hovered);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(label(e.form())).formatted(Formatting.BOLD),
                cx, cy - 4, 0xFF000000 | SuperAuraFeature.formColor(e.form(), time));
        } else {
            ctx.drawCenteredTextWithShadow(textRenderer, getTitle(), cx, cy - 4, 0xFFFFD23C);
        }
        var hint = textRenderer.wrapLines(Text.translatable(mergeEnabled ? "screen.chaossuper.wheel_hint_merge" : "screen.chaossuper.wheel_hint"),
            Math.max(120, width - 40));
        for (int i = 0; i < hint.size(); i++) {
            ctx.drawCenteredTextWithShadow(textRenderer, hint.get(i), cx, height - 12 - (hint.size() - i) * 10, 0xFFAAAAAA);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
