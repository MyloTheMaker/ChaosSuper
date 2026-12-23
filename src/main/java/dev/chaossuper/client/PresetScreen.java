package dev.chaossuper.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Style presets: save, apply, share codes, and the online preset gallery. */
public class PresetScreen extends Screen {
    private final Screen parent;
    private boolean onlineMode;
    private int page;
    private Presets.Preset selected;
    private Presets.Entry selectedOnline;
    private String query = "", newName = "My look", note = "";
    private TextFieldWidget search, name;
    /** Test hooks. */
    public static boolean autoSave, autoOnline, autoUpload;

    public PresetScreen(Screen parent) {
        super(Text.literal("Style presets"));
        this.parent = parent;
    }

    private int left() { return width / 2 - 150; }

    @Override
    protected void init() {
        if (autoOnline) { autoOnline = false; onlineMode = true; }
        if (onlineMode) Presets.refresh().thenRun(() -> client.execute(this::rebuild));
        rebuild();
        if (autoSave) { autoSave = false; Presets.save(Presets.current("My look")); note = "Saved \"My look\""; rebuild(); }
        if (autoUpload) {
            autoUpload = false;
            List<Presets.Preset> s = Presets.saved();
            if (!s.isEmpty()) { note = "Sending..."; Presets.share(s.get(0)).thenAccept(m -> client.execute(() -> note = m)); }
        }
    }

    private void rebuild() {
        clearChildren();
        int x = left();
        addDrawableChild(ButtonWidget.builder(Text.literal("My presets").formatted(onlineMode ? Formatting.WHITE : Formatting.GOLD),
            b -> { onlineMode = false; page = 0; rebuild(); }).dimensions(width / 2 - 102, 24, 100, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Online").formatted(onlineMode ? Formatting.GOLD : Formatting.AQUA), b -> {
            onlineMode = true; page = 0; rebuild(); Presets.refresh().thenRun(() -> client.execute(this::rebuild));
        }).dimensions(width / 2 + 2, 24, 100, 18).build());
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> close()).dimensions(width - 58, 6, 52, 20).build());
        int bottom = height - 58;
        if (onlineMode) online(x, bottom); else mine(x, bottom);
    }

    private void mine(int x, int bottom) {
        List<Presets.Preset> list = Presets.saved();
        int rows = Math.max(1, (bottom - 48) / 22), pages = Math.max(1, (list.size() + rows - 1) / rows);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < rows && page * rows + i < list.size(); i++) {
            Presets.Preset p = list.get(page * rows + i);
            boolean sel = selected != null && selected.name().equals(p.name());
            addDrawableChild(ButtonWidget.builder(Text.literal(p.name()).formatted(sel ? Formatting.GOLD : Formatting.WHITE), b -> { selected = p; rebuild(); })
                .dimensions(x, 48 + i * 22, 300, 20).build());
        }
        if (list.isEmpty()) note = note.isEmpty() ? "No presets yet: name your current look below and press Save." : note;
        pager(x, bottom, pages);
        name = new TextFieldWidget(textRenderer, x, bottom + 4, 150, 20, Text.literal("Name"));
        name.setMaxLength(32);
        name.setText(newName);
        name.setChangedListener(s -> newName = s);
        addDrawableChild(name);
        addDrawableChild(ButtonWidget.builder(Text.literal("Save current"), b -> {
            String n = newName.isBlank() ? "My look" : newName.trim();
            Presets.save(Presets.current(n));
            note = "Saved \"" + n + "\".";
            rebuild();
        }).dimensions(x + 154, bottom + 4, 70, 20).tooltip(Tooltip.of(Text.literal("Saves your look as it is in the Style menu now, including Super themes."))).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Paste code"), b -> {
            Presets.Preset p = Presets.parse(client.keyboard.getClipboard());
            if (p == null) { note = "Your clipboard doesn't have a preset code (CS1-...)."; return; }
            Presets.save(p);
            selected = p;
            note = "Added \"" + p.name() + "\" from the code.";
            rebuild();
        }).dimensions(x + 228, bottom + 4, 72, 20).tooltip(Tooltip.of(Text.literal("Adds a preset someone shared with you as a code."))).build());
        int by = bottom + 28;
        addDrawableChild(ButtonWidget.builder(Text.literal("Apply").formatted(Formatting.GOLD), b -> {
            if (selected == null) { note = "Pick a preset first."; return; }
            Presets.apply(selected);
            close();
        }).dimensions(x, by, 70, 20).tooltip(Tooltip.of(Text.literal("Puts it in the Style menu. Press Save there to keep it."))).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Copy code"), b -> {
            if (selected == null) { note = "Pick a preset first."; return; }
            client.keyboard.setClipboard(Presets.code(selected));
            note = "Code copied! Paste it in chat or send it to a friend.";
        }).dimensions(x + 74, by, 72, 20).tooltip(Tooltip.of(Text.literal("Copies a short code anyone with the mod can paste in to get this look."))).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Upload").formatted(Formatting.AQUA), b -> {
            if (selected == null) { note = "Pick a preset first."; return; }
            note = "Sending...";
            Presets.share(selected).thenAccept(m -> client.execute(() -> note = m));
        }).dimensions(x + 150, by, 72, 20).tooltip(Tooltip.of(Text.literal("Shares it in the online preset gallery under your Minecraft name."))).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Delete").formatted(Formatting.RED), b -> {
            if (selected == null) { note = "Pick a preset first."; return; }
            Presets.delete(selected);
            note = "Deleted \"" + selected.name() + "\".";
            selected = null;
            rebuild();
        }).dimensions(x + 226, by, 74, 20).build());
    }

    private void online(int x, int bottom) {
        search = new TextFieldWidget(textRenderer, x, 48, 300, 20, Text.literal("Search"));
        search.setText(query);
        search.setPlaceholder(Text.literal("Search presets...").formatted(Formatting.DARK_GRAY));
        search.setChangedListener(s -> {
            query = s; page = 0;
            int c = search.getCursor();
            rebuild();
            setFocused(search); search.setFocused(true); search.setCursor(c, false);
        });
        addDrawableChild(search);
        List<Presets.Entry> list = new ArrayList<>();
        for (Presets.Entry e : Presets.online()) if (e.matches(query)) list.add(e);
        int rows = Math.max(1, (bottom - 72) / 22), pages = Math.max(1, (list.size() + rows - 1) / rows);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < rows && page * rows + i < list.size(); i++) {
            Presets.Entry e = list.get(page * rows + i);
            addDrawableChild(ButtonWidget.builder(Text.literal(e.name() + " by " + e.author()).formatted(e.equals(selectedOnline) ? Formatting.GOLD : Formatting.WHITE),
                b -> { selectedOnline = e; rebuild(); }).dimensions(x, 72 + i * 22, 300, 20)
                .tooltip(e.description().isEmpty() ? null : Tooltip.of(Text.literal(e.description()))).build());
        }
        pager(x, bottom, pages);
        int by = bottom + 28;
        addDrawableChild(ButtonWidget.builder(Text.literal("Apply").formatted(Formatting.GOLD), b -> {
            Presets.Preset p = selectedOnline == null ? null : Presets.parse(selectedOnline.code());
            if (p == null) { note = "Pick a preset first."; return; }
            Presets.apply(p);
            close();
        }).dimensions(x, by, 96, 20).tooltip(Tooltip.of(Text.literal("Puts it in the Style menu. Press Save there to keep it."))).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Save to mine"), b -> {
            Presets.Preset p = selectedOnline == null ? null : Presets.parse(selectedOnline.code());
            if (p == null) { note = "Pick a preset first."; return; }
            Presets.save(new Presets.Preset(p.name() + " (" + selectedOnline.author() + ")", p.data(), p.themes(), p.picked()));
            note = "Saved to your presets.";
        }).dimensions(x + 102, by, 96, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Refresh"), b -> Presets.refresh().thenRun(() -> client.execute(this::rebuild)))
            .dimensions(x + 204, by, 96, 20).build());
    }

    private void pager(int x, int bottom, int pages) {
        if (pages <= 1) return;
        addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> { page = (page + pages - 1) % pages; rebuild(); }).dimensions(x + 302, 48, 16, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> { page = (page + 1) % pages; rebuild(); }).dimensions(x + 302, 70, 16, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 10, 0xFFD21A);
        if (onlineMode) ctx.drawTextWithShadow(textRenderer, Text.literal(Presets.status), 6, 12, 0xAAAAAA);
        if (!note.isEmpty()) ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(note), width / 2, height - 8, 0xFFFF80);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
