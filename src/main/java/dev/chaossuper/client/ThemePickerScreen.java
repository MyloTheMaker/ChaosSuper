package dev.chaossuper.client;

import dev.chaossuper.power.SuperForms;
import dev.chaossuper.sonic.Themes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** A searchable list of themes for one form: type to filter, scroll, click to pick. */
public class ThemePickerScreen extends Screen {
    private static final int ROW = 22;
    private final Screen parent;
    private final int form;
    private TextFieldWidget search;
    private String query = "";
    private int scroll;
    private final List<ButtonWidget> rows = new ArrayList<>();

    public ThemePickerScreen(Screen parent, int form) {
        super(Text.literal("Theme for " + SuperForms.name(form)));
        this.parent = parent;
        this.form = form;
    }

    private List<String> matches() {
        List<String> all = new ArrayList<>();
        all.add("");
        all.add("off");
        all.addAll(Themes.ALL);
        for (String n : CustomThemes.list()) all.add(CustomThemes.PREFIX + n);
        String q = query.toLowerCase(Locale.ROOT).trim();
        if (q.isEmpty()) return all;
        List<String> out = new ArrayList<>();
        for (String t : all) if (shown(t).toLowerCase(Locale.ROOT).contains(q)) out.add(t);
        return out;
    }

    private static String shown(String t) {
        return t.isEmpty() ? "Default" : t.equals("off") ? "Off (no theme)" : CustomThemes.shown(t);
    }

    private int visible() {
        return Math.max(1, (height - 100) / ROW);
    }

    @Override
    protected void init() {
        search = new TextFieldWidget(textRenderer, width / 2 - 100, 34, 200, 18, Text.literal("Search"));
        search.setPlaceholder(Text.literal("Search themes...").formatted(Formatting.DARK_GRAY));
        search.setText(query);
        search.setChangedListener(s -> {
            query = s;
            scroll = 0;
            rebuild();
        });
        addDrawableChild(search);
        setInitialFocus(search);
        addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), b -> close()).dimensions(width / 2 - 50, height - 28, 100, 20).build());
        rebuild();
    }

    private void rebuild() {
        for (ButtonWidget b : rows) remove(b);
        rows.clear();
        List<String> m = matches();
        scroll = Math.max(0, Math.min(scroll, m.size() - visible()));
        String current = ClientConfig.v.formThemes.getOrDefault(SuperForms.name(form), "");
        for (int i = 0; i < visible() && scroll + i < m.size(); i++) {
            String t = m.get(scroll + i);
            Text label = Text.literal(shown(t)).formatted(t.equals(current) ? Formatting.GREEN : Formatting.WHITE);
            ButtonWidget b = ButtonWidget.builder(label, btn -> pick(t)).dimensions(width / 2 - 100, 60 + i * ROW, 200, 20).build();
            rows.add(b);
            addDrawableChild(b);
        }
    }

    private void pick(String t) {
        String key = SuperForms.name(form);
        if (t.isEmpty()) ClientConfig.v.formThemes.remove(key);
        else ClientConfig.v.formThemes.put(key, t);
        ClientConfig.save();
        ThemeClient.sendPrefs();
        close();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        int before = scroll;
        scroll -= (int) Math.signum(v);
        scroll = Math.max(0, Math.min(scroll, matches().size() - visible()));
        if (scroll != before) rebuild();
        return true;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 16, 0xFFFFFF);
        int n = matches().size();
        if (n == 0) ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("No themes match"), width / 2, 70, 0xAAAAAA);
        else if (n > visible()) ctx.drawTextWithShadow(textRenderer, Text.literal((scroll + 1) + "-" + Math.min(n, scroll + visible()) + " of " + n),
            width / 2 + 108, 64, 0x888888);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
