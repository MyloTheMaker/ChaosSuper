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

/** The online Super theme gallery: search, listen, download, and share your own (all in game). */
public class ThemeGalleryScreen extends Screen {
    private int rows = 6;
    private final Screen parent;
    private TextFieldWidget search;
    private String query = "";
    private int page;
    private ThemeGallery.Entry selected;
    private String note = "";
    private int shareIndex;
    private boolean rights, mineEmpty, hasMine;
    private final List<ButtonWidget> rowButtons = new ArrayList<>();
    /** Test hooks. */
    public static boolean autoUpload, autoListen;

    public ThemeGalleryScreen(Screen parent) {
        super(Text.literal("Online Super themes"));
        this.parent = parent;
    }

    private int left() { return width / 2 - 150; }

    private List<ThemeGallery.Entry> results() {
        List<ThemeGallery.Entry> out = new ArrayList<>();
        for (ThemeGallery.Entry e : ThemeGallery.entries()) if (e.matches(query)) out.add(e);
        return out;
    }

    @Override
    protected void init() {
        ThemeGallery.refresh().thenRun(() -> client.execute(this::rebuild));
        rebuild();
    }

    private void rebuild() {
        clearChildren();
        rowButtons.clear();
        rows = Math.max(2, Math.min(6, (height - 150) / 22));
        int x = left();
        search = new TextFieldWidget(textRenderer, x, 34, 196, 20, Text.literal("Search"));
        search.setText(query);
        search.setPlaceholder(Text.literal("Search themes...").formatted(Formatting.DARK_GRAY));
        search.setChangedListener(s -> { query = s; page = 0; rebuildKeepFocus(); });
        addDrawableChild(search);
        addDrawableChild(ButtonWidget.builder(Text.literal("Refresh"), b -> { note = ""; ThemeGallery.refresh().thenRun(() -> client.execute(this::rebuild)); })
            .dimensions(x + 200, 34, 100, 20).build());
        List<ThemeGallery.Entry> list = results();
        int pages = Math.max(1, (list.size() + rows - 1) / rows);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < rows; i++) {
            int k = page * rows + i;
            if (k >= list.size()) break;
            ThemeGallery.Entry e = list.get(k);
            String mark = ThemeGallery.downloaded(e) ? " \u2714" : "";
            Text label = Text.literal(e.name() + " by " + e.author() + mark).formatted(e.equals(selected) ? Formatting.GOLD : Formatting.WHITE);
            ButtonWidget b = ButtonWidget.builder(label, btn -> { selected = e; note = ""; rebuild(); }).dimensions(x, 60 + i * 22, 300, 20)
                .tooltip(Tooltip.of(Text.literal((e.description().isEmpty() ? "" : e.description() + "\n") + (e.tags().isEmpty() ? "" : "Tags: " + e.tags() + "\n")
                    + (e.size() > 0 ? String.format("%.1f MB", e.size() / 1048576.0) : "")))).build();
            rowButtons.add(b);
            addDrawableChild(b);
        }
        int by = 60 + rows * 22 + 4;
        if (pages > 1) {
            addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> { page = (page + pages - 1) % pages; rebuild(); }).dimensions(x + 258, by, 20, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> { page = (page + 1) % pages; rebuild(); }).dimensions(x + 280, by, 20, 20).build());
        }
        boolean playing = selected != null && CustomThemes.previewing.equals(CustomThemes.PREFIX + selected.stem());
        addDrawableChild(ButtonWidget.builder(Text.literal(playing ? "\u25A0 Stop" : "\u25B6 Listen"), b -> listen()).dimensions(x, by, 80, 20)
            .tooltip(Tooltip.of(Text.literal("Downloads it (if needed) and plays it for you."))).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Download"), b -> {
            if (selected == null) { note = "Pick a theme first."; return; }
            ThemeGallery.Entry e = selected;
            note = "Downloading...";
            ThemeGallery.download(e).thenAccept(ok -> client.execute(() -> {
                note = ok ? "Downloaded! Pick it for a form in the Music tab (\u266A " + e.stem() + ")." : "Download failed.";
                rebuild();
            }));
        }).dimensions(x + 84, by, 80, 20).build());
        // sharing one of yours
        List<String> mine = new ArrayList<>();
        for (String n : CustomThemes.list()) {
            boolean fromGallery = false;
            for (ThemeGallery.Entry e : ThemeGallery.entries()) if (e.stem().equals(n)) fromGallery = true;
            if (!fromGallery) mine.add(n);
        }
        int sy = by + 24;
        mineEmpty = CustomThemes.list().isEmpty();
        hasMine = !mine.isEmpty();
        if (mine.isEmpty()) {
            addDrawableChild(ButtonWidget.builder(Text.literal("Open my themes folder"), b -> {
                try { java.nio.file.Files.createDirectories(CustomThemes.folder()); } catch (Exception ignored) {}
                net.minecraft.util.Util.getOperatingSystem().open(CustomThemes.folder().toFile());
            }).dimensions(x, sy, 150, 20).tooltip(Tooltip.of(Text.literal(
                "To share a theme, put your .ogg file in this folder, then reopen this screen. Share and Upload appear here."))).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Reload"), b -> rebuild()).dimensions(x + 154, sy, 60, 20).build());
        } else {
            shareIndex = Math.min(shareIndex, mine.size() - 1);
            String file = mine.get(shareIndex);
            addDrawableChild(ButtonWidget.builder(Text.literal("Share: " + file), b -> { shareIndex = (shareIndex + 1) % mine.size(); rebuild(); })
                .dimensions(x, sy, 120, 20).tooltip(Tooltip.of(Text.literal("Which of your themes to share (click to change)."))).build());
            addDrawableChild(ButtonWidget.builder(Text.literal((rights ? "\u2611" : "\u2610") + " It's mine to share"), b -> { rights = !rights; rebuild(); })
                .dimensions(x + 124, sy, 122, 20).tooltip(Tooltip.of(Text.literal(
                    "Only share music you made yourself or are allowed to share (no ripped game or film soundtracks). Shared themes are public."))).build());
            ButtonWidget up = addDrawableChild(ButtonWidget.builder(Text.literal("Upload").formatted(Formatting.AQUA), b -> {
                if (!rights) { note = "Tick the box first: only share music you made or may share."; return; }
                note = "Sending...";
                ThemeGallery.share(file, file, "", "").thenAccept(msg -> client.execute(() -> note = msg));
            }).dimensions(x + 250, sy, 50, 20).tooltip(Tooltip.of(Text.literal(
                "Sends it to the gallery under your Minecraft name (8 MB max, .ogg). It's checked automatically and shows up for everyone in about 15 minutes."))).build());
            if (autoUpload) { autoUpload = false; rights = true; up.onPress(); }
        }
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> close()).dimensions(width - 58, 6, 52, 20).build());
        if (autoListen && !list.isEmpty()) { autoListen = false; selected = list.get(0); listen(); }
    }

    private void rebuildKeepFocus() {
        int cur = search.getCursor();
        rebuild();
        setFocused(search);
        search.setFocused(true);
        search.setCursor(cur, false);
    }

    private void listen() {
        if (selected == null) { note = "Pick a theme first."; return; }
        ThemeGallery.Entry e = selected;
        if (CustomThemes.previewing.equals(CustomThemes.PREFIX + e.stem())) { CustomThemes.stopPreview(); rebuild(); return; }
        note = "Loading...";
        ThemeGallery.download(e).thenAccept(ok -> client.execute(() -> {
            if (ok) { CustomThemes.togglePreview(CustomThemes.PREFIX + e.stem()); note = "Playing " + e.name() + " by " + e.author(); }
            else note = "Couldn't download it.";
            rebuild();
        }));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(ThemeGallery.status), width / 2, 22, 0xAAAAAA);
        boolean noMatch = results().isEmpty() && !ThemeGallery.entries().isEmpty();
        if (noMatch) ctx.drawTextWithShadow(textRenderer, Text.literal("No themes match."), left(), 66, 0x888888);
        if (!hasMine) ctx.drawTextWithShadow(textRenderer, Text.literal("To share: put your own .ogg in your themes folder."),
            left(), 60 + rows * 22 + 52, 0x888888);
        if (!note.isEmpty()) ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(note), width / 2, height - 22, 0xFFFF80);
    }

    @Override
    public void close() {
        CustomThemes.stopPreview();
        client.setScreen(parent);
    }
}
