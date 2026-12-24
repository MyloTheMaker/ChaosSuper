package dev.chaossuper.client;

import dev.chaossuper.habitat.Habitats;
import dev.chaossuper.habitat.Habitats.Habitat;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Pick a habitat: list on the left, its perks and drawbacks on the right. */
public class HabitatScreen extends Screen {
    private Habitat picked = HabitatClient.current;

    public HabitatScreen() { super(Text.literal("Habitat")); }

    @Override protected void init() {
        clearChildren();
        int x = width / 2 - 170, y = height / 2 - 100;
        Habitat[] all = Habitat.values();
        for (int i = 0; i < all.length; i++) {
            Habitat h = all[i];
            Text t = Text.literal((h == picked ? "> " : "") + h.title + (h == HabitatClient.current ? " ✔" : "")).withColor(h.color);
            addDrawableChild(ButtonWidget.builder(t, b -> { picked = h; init(); }).dimensions(x, y + i * 22, 110, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Choose " + picked.title).formatted(Formatting.GREEN), b -> {
            if (ClientPlayNetworking.canSend(Habitats.HabitatPayload.C2S)) ClientPlayNetworking.send(new Habitats.HabitatPayload(picked.ordinal()));
            HabitatClient.current = picked;
            close();
        }).dimensions(x + 130, y + 180, 120, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Close"), b -> close()).dimensions(x + 260, y + 180, 80, 20).build());
    }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        super.render(c, mx, my, d);
        int x = width / 2 - 40, y = height / 2 - 100;
        c.drawCenteredTextWithShadow(textRenderer, title, width / 2, y - 18, 0xFFFFFF);
        c.drawTextWithShadow(textRenderer, Text.literal(picked.title).formatted(Formatting.BOLD), x, y, picked.color);
        int ly = y + 16;
        for (String s : picked.perks) ly = line(c, "+ " + s, x, ly, 0x6BE36B);
        ly += 4;
        for (String s : picked.drawbacks) ly = line(c, "- " + s, x, ly, 0xFF6B6B);
        if (picked == Habitat.AQUATIC) line(c, "Tip: put any glass block in your helmet slot.", x, ly + 6, 0xAADDFF);
    }

    private int line(DrawContext c, String s, int x, int y, int col) {
        for (var l : textRenderer.wrapLines(Text.literal(s), 200)) { c.drawTextWithShadow(textRenderer, l, x, y, col); y += 10; }
        return y;
    }

    @Override public boolean shouldPause() { return false; }
}
