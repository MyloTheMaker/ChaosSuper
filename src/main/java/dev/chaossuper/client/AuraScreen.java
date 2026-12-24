package dev.chaossuper.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Aura farming settings: which aura, which pose, and the camera/bars/sound/HUD toggles. */
public class AuraScreen extends Screen {
    private final Screen parent;

    public AuraScreen(Screen parent) {
        super(Text.literal("Aura farming"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        clearChildren();
        var c = ClientConfig.v;
        int x = width / 2 - 100, y = height / 2 - 70;
        var poses = BuiltinAnims.all().get("aura");
        addDrawableChild(ButtonWidget.builder(Text.literal("Aura: " + AuraClient.STYLES[c.auraStyle % AuraClient.STYLES.length]).withColor(AuraClient.COLORS[c.auraStyle % AuraClient.COLORS.length]), b -> {
            c.auraStyle = (c.auraStyle + 1) % AuraClient.STYLES.length; init();
        }).dimensions(x, y, 200, 20).tooltip(Tooltip.of(Text.literal("Also: sneak + the aura key."))).build());
        String pose = poses.get(Math.floorMod(c.auraPose, poses.size())).name.substring(5).replace('_', ' ');
        addDrawableChild(ButtonWidget.builder(Text.literal("Pose: " + pose), b -> {
            c.auraPose = (c.auraPose + 1) % poses.size(); CustomAnims.PICKED.remove("aura"); init();
        }).dimensions(x, y + 24, 200, 20).tooltip(Tooltip.of(Text.literal("Or pick any animation (your own too) for the Aura slot in Animation Slots."))).build());
        toggle(x, y + 48, "Orbit camera", c.auraCam, v -> c.auraCam = v);
        toggle(x + 102, y + 48, "Letterbox", c.auraBars, v -> c.auraBars = v);
        toggle(x, y + 72, "Sounds", c.auraSound, v -> c.auraSound = v);
        toggle(x + 102, y + 72, "Aura counter", c.auraHud, v -> c.auraHud = v);
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> close()).dimensions(x, y + 110, 200, 20).build());
    }

    private void toggle(int x, int y, String name, boolean v, java.util.function.Consumer<Boolean> set) {
        addDrawableChild(ButtonWidget.builder(Text.literal(name + ": " + (v ? "on" : "off")), b -> { set.accept(!v); init(); }).dimensions(x, y, 98, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("AURA FARMING").formatted(Formatting.GOLD, Formatting.BOLD), width / 2, height / 2 - 100, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Press U to farm aura. Stand still: it's faster while people look at you.", width / 2, height / 2 - 86, 0xAAAAAA);
        ctx.drawCenteredTextWithShadow(textRenderer, "Getting hit mid-farm costs aura. /aura shows the leaderboard.", width / 2, height / 2 + 64, 0x888888);
    }

    @Override
    public void close() {
        ClientConfig.save();
        client.setScreen(parent);
    }
}
