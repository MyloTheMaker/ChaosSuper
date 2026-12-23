package dev.chaossuper.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Strengths, sizes and colours for every effect: shake, FOV, cinematics, title cards, wind, the sound barrier... */
public class EffectsTuneScreen extends Screen {
    private final Screen parent;

    public EffectsTuneScreen(Screen parent) {
        super(Text.literal("Fine-tune effects"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        var c = ClientConfig.v;
        int l = width / 2 - 155, r = width / 2 + 5, y = 32;
        addDrawableChild(new ChaosMenuScreen.FloatSlider(l, y, 150, "Camera shake", 0f, 2f, c.shakeScale, v -> c.shakeScale = v));
        addDrawableChild(new ChaosMenuScreen.FloatSlider(r, y, 150, "Speed FOV", 0f, 2f, c.fovScale, v -> c.fovScale = v));
        addDrawableChild(new ChaosMenuScreen.FloatSlider(l, y + 24, 150, "Letterbox", 0f, 2f, c.letterboxScale, v -> c.letterboxScale = v));
        addDrawableChild(new ChaosMenuScreen.FloatSlider(r, y + 24, 150, "Title cards", 0.5f, 1.5f, c.cardScale, v -> c.cardScale = v));
        addDrawableChild(new ChaosMenuScreen.FloatSlider(l, y + 48, 150, "Shot length", 0.5f, 1.8f, c.shotScale, v -> c.shotScale = v));
        addDrawableChild(new ChaosMenuScreen.FloatSlider(r, y + 48, 150, "Super glow", 0f, 2f, c.glowScale, v -> c.glowScale = v));
        addDrawableChild(new ChaosMenuScreen.FloatSlider(l, y + 72, 150, "Wind streaks", 0f, 3f, c.streakAmount, v -> c.streakAmount = v));
        addDrawableChild(new ChaosMenuScreen.FloatSlider(r, y + 72, 150, "Streak length", 0.4f, 2f, c.streakLength, v -> c.streakLength = v));
        addDrawableChild(new ChaosMenuScreen.FloatSlider(l, y + 96, 150, "Sound barrier speed", 1.0f, 2.5f, c.barrierSpeed, v -> c.barrierSpeed = v));
        String[] streakModes = {"white", "aura colour", "custom"};
        addDrawableChild(ButtonWidget.builder(Text.literal("Streaks: " + streakModes[c.streakColorMode % 3]), b -> {
            c.streakColorMode = (c.streakColorMode + 1) % 3;
            if (c.streakColorMode == 2) client.setScreen(new ColorPickerScreen(this, "wind streaks", c.streakColor, false, v -> c.streakColor = v));
            else clearAndInit();
        }).dimensions(r, y + 96, 150, 20).build());
        String[] cardModes = {"the moment's colour", "white", "custom"};
        addDrawableChild(ButtonWidget.builder(Text.literal("Cards: " + cardModes[c.cardColorMode % 3]), b -> {
            c.cardColorMode = (c.cardColorMode + 1) % 3;
            if (c.cardColorMode == 2) client.setScreen(new ColorPickerScreen(this, "title cards", c.cardColor, false, v -> c.cardColor = v));
            else clearAndInit();
        }).dimensions(l, y + 120, 150, 20).build());
        String[] impact = {"dark", "light", "off"};
        addDrawableChild(ButtonWidget.builder(Text.literal("Impact frames: " + impact[c.impactStyle % 3]), b -> {
            c.impactStyle = (c.impactStyle + 1) % 3;
            clearAndInit();
        }).dimensions(r, y + 120, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Preview a title card"), b ->
            Cinematics.card("SUPER SONIC", client.player == null ? "" : client.player.getName().getString(), 0xFFD24A)).dimensions(l, y + 150, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Reset all"), b -> {
            c.shakeScale = c.fovScale = c.letterboxScale = c.cardScale = c.shotScale = c.glowScale = c.streakAmount = c.streakLength = 1f;
            c.barrierSpeed = 1.6f;
            c.streakColorMode = c.cardColorMode = c.impactStyle = 0;
            ClientConfig.save();
            clearAndInit();
        }).dimensions(r, y + 150, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(width / 2 - 75, height - 28, 150, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("FINE-TUNE EFFECTS").formatted(Formatting.AQUA, Formatting.BOLD), width / 2, 12, 0xFFFFFF);
    }

    @Override
    public void close() {
        ClientConfig.save();
        client.setScreen(parent);
    }
}
