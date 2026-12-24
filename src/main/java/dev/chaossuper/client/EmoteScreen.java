package dev.chaossuper.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Pick an emote to play (everyone near you sees it). Emotes are the animations in the emote1-8 slots. */
public class EmoteScreen extends Screen {
    public EmoteScreen() {
        super(Text.literal("Emotes"));
    }

    @Override
    protected void init() {
        var me = client.player;
        int cx = width / 2, cy = height / 2;
        for (int i = 0; i < 8; i++) {
            String slot = "emote" + (i + 1);
            var c = me == null ? null : CustomAnims.forPlayer(me, slot);
            double a = i * Math.PI / 4 - Math.PI / 2;
            int x = cx + (int) (Math.cos(a) * 90) - 50, y = cy + (int) (Math.sin(a) * 60) - 10;
            ButtonWidget b = ButtonWidget.builder(Text.literal(c == null ? "(empty)" : c.name.replaceFirst("^emote\\\\d\\\\.", "")).formatted(c == null ? Formatting.DARK_GRAY : Formatting.WHITE), bb -> {
                AnimPlayer.trigger(slot, false);
                close();
            }).dimensions(x, y, 100, 20).build();
            b.active = c != null;
            addDrawableChild(b);
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Set up..."), b -> client.setScreen(new AnimSlotsScreen(this))).dimensions(cx - 40, cy - 10, 80, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("EMOTES").formatted(Formatting.GOLD, Formatting.BOLD), width / 2, height / 2 - 90, 0xFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
