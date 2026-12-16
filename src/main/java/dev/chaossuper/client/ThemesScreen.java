package dev.chaossuper.client;

import dev.chaossuper.power.SuperForms;
import dev.chaossuper.sonic.Themes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Pick a Super theme for each form (Default, Off, or any bundled theme), and turn themes on or off. */
public class ThemesScreen extends Screen {
    private final Screen parent;

    public ThemesScreen(Screen parent) {
        super(Text.literal("Super themes"));
        this.parent = parent;
    }

    private static List<String> options() {
        List<String> o = new ArrayList<>();
        o.add("");
        o.add("off");
        o.addAll(Themes.ALL);
        return o;
    }

    private static Text label(int form) {
        String t = ClientConfig.v.formThemes.getOrDefault(SuperForms.name(form), "");
        String shown = t.isEmpty() ? "Default" : t.equals("off") ? "Off" : t;
        return Text.literal(SuperForms.name(form) + ": " + shown);
    }

    @Override
    protected void init() {
        int x = width / 2 - 155, y = 40;
        addDrawableChild(ButtonWidget.builder(Text.literal("Themes: " + (ClientConfig.v.superThemes ? "ON" : "OFF")), b -> {
            ClientConfig.v.superThemes = !ClientConfig.v.superThemes;
            if (!ClientConfig.v.superThemes) ThemeClient.clear();
            ClientConfig.save();
            clearAndInit();
        }).dimensions(x, y, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Hear others' themes: " + (ClientConfig.v.othersThemes ? "ON" : "OFF")), b -> {
            ClientConfig.v.othersThemes = !ClientConfig.v.othersThemes;
            ClientConfig.save();
            clearAndInit();
        }).dimensions(x + 160, y, 150, 20).build());
        for (int i = 0; i < ThemeClient.FORMS.length; i++) {
            int form = ThemeClient.FORMS[i];
            addDrawableChild(ButtonWidget.builder(label(form), b -> {
                List<String> o = options();
                String key = SuperForms.name(form);
                int at = Math.max(0, o.indexOf(ClientConfig.v.formThemes.getOrDefault(key, "")));
                String next = o.get((at + 1) % o.size());
                if (next.isEmpty()) ClientConfig.v.formThemes.remove(key);
                else ClientConfig.v.formThemes.put(key, next);
                ClientConfig.save();
                ThemeClient.sendPrefs();
                b.setMessage(label(form));
            }).dimensions(x + (i % 2) * 160, y + 30 + (i / 2) * 24, 150, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(width / 2 - 50, height - 30, 100, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 16, 0xFFFFFF);
        if (Themes.ALL.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("No themes in this build: add music files to the repo's bundled_themes/ folder"),
                width / 2, height - 50, 0xFFAA55);
        }
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
