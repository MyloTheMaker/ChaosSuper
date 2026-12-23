package dev.chaossuper.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

/** Drag the HUD panel wherever you like, scroll to resize it, and set its backdrop. */
public class HudEditorScreen extends Screen {
    private final Screen parent;
    private boolean dragging;
    private double grabX, grabY;

    public HudEditorScreen(Screen parent) {
        super(Text.literal("Move & resize HUD"));
        this.parent = parent;
    }

    private float sc() { return MathHelper.clamp(ClientConfig.v.hudScale, 0.5f, 2.5f); }
    private int pw() { return (int) (128 * sc()); }
    private int ph() { return (int) (SuperHud.panelHeight() * sc()); }

    private int px() {
        var c = ClientConfig.v;
        if (c.hudX >= 0) return (int) (c.hudX * Math.max(1, width - pw()));
        return c.hudCorner == 1 || c.hudCorner == 3 ? width - pw() - 4 : 4;
    }

    private int py() {
        var c = ClientConfig.v;
        if (c.hudY >= 0) return (int) (c.hudY * Math.max(1, height - ph()));
        return c.hudCorner >= 2 ? height - ph() - 40 : 4;
    }

    @Override
    protected void init() {
        var c = ClientConfig.v;
        int cx = width / 2, y = height - 52;
        addDrawableChild(new ChaosMenuScreen.FloatSlider(cx - 155, y, 150, "Size", 0.5f, 2.5f, c.hudScale, v -> c.hudScale = v));
        addDrawableChild(new ChaosMenuScreen.FloatSlider(cx + 5, y, 150, "Backdrop", 0f, 1f, c.hudBackdrop, v -> c.hudBackdrop = v));
        addDrawableChild(ButtonWidget.builder(Text.literal("Reset"), b -> {
            c.hudX = c.hudY = -1;
            c.hudScale = 1;
            c.hudBackdrop = 0;
            ClientConfig.save();
            clearAndInit();
        }).dimensions(cx - 155, y + 24, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(cx + 5, y + 24, 150, 20).build());
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (mx >= px() && mx <= px() + pw() && my >= py() && my <= py() + ph()) {
            dragging = true;
            grabX = mx - px();
            grabY = my - py();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging) {
            var c = ClientConfig.v;
            c.hudX = (float) MathHelper.clamp((mx - grabX) / Math.max(1, width - pw()), 0, 1);
            c.hudY = (float) MathHelper.clamp((my - grabY) / Math.max(1, height - ph()), 0, 1);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging) {
            dragging = false;
            ClientConfig.save();
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        var c = ClientConfig.v;
        c.hudScale = MathHelper.clamp(c.hudScale + (float) Math.signum(v) * 0.1f, 0.5f, 2.5f);
        clearAndInit();
        return true;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        // the real HUD, live, then a frame round it
        SuperHud.render(ctx, client.getRenderTickCounter());
        int x = px(), y = py();
        ctx.fill(x - 1, y - 1, x + pw() + 1, y, 0xFFFFD24A);
        ctx.fill(x - 1, y + ph(), x + pw() + 1, y + ph() + 1, 0xFFFFD24A);
        ctx.fill(x - 1, y, x, y + ph(), 0xFFFFD24A);
        ctx.fill(x + pw(), y, x + pw() + 1, y + ph(), 0xFFFFD24A);
        ctx.fill(x, y, x + pw(), y + ph(), 0x22FFD24A);
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Drag the HUD anywhere · scroll to resize").formatted(Formatting.YELLOW), width / 2, height / 2 - 4, 0xFFFFFF);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        // no dimming: see the HUD where it really sits
    }

    @Override
    public void close() {
        ClientConfig.save();
        client.setScreen(parent);
    }
}
