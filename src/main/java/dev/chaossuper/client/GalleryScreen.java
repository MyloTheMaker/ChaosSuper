package dev.chaossuper.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

import java.util.List;

/** Browse the online animation gallery: search, filter by slot, preview on yourself, download; and share your own. */
public class GalleryScreen extends Screen {
    private final Screen parent;
    private TextFieldWidget search;
    private static String query = "";
    private static int slotFilter = 0; // 0 = all, else a category
    private static final String[] CATS = {"All slots", "Super", "Moves", "Events", "Abilities", "Emotes"};
    private int page;
    private AnimGallery.Entry selected;
    private String note = "";
    private int shareIndex;
    /** Test hook: preview the first result as soon as the list arrives. */
    public static boolean autoPreview;
    /** Test hook: presses Upload once the screen opens. */
    public static boolean autoUpload;

    public GalleryScreen(Screen parent) {
        super(Text.literal("Animation gallery"));
        this.parent = parent;
        if (!AnimGallery.loading)
            AnimGallery.refresh().thenRun(() -> net.minecraft.client.MinecraftClient.getInstance().execute(() -> { if (client != null) clearAndInit(); }));
    }

    static String category(String slot) {
        if (java.util.List.of(CustomAnims.SLOTS).contains(slot)) return "Super";
        if (java.util.List.of(AnimPlayer.MOVES).contains(slot)) return "Moves";
        if (java.util.List.of(AnimPlayer.EVENTS).contains(slot)) return "Events";
        if (slot.startsWith("ab_")) return "Abilities";
        if (slot.equals("aura")) return "Emotes";
        if (slot.startsWith("swing") || slot.equals("suit_fly")) return "Events";
        return slot.startsWith("emote") ? "Emotes" : "Super";
    }

    private String slot() {
        return "";
    }

    private List<AnimGallery.Entry> results() {
        return AnimGallery.entries.stream().filter(e -> e.matches(query, slot()) && (slotFilter == 0 || category(e.slot()).equals(CATS[slotFilter]))).toList();
    }

    private int left() { return width / 2 - 40; }

    @Override
    protected void init() {
        int x = left(), y = 34;
        search = new TextFieldWidget(textRenderer, x, y, 150, 20, Text.literal("Search"));
        search.setText(query);
        search.setPlaceholder(Text.literal("Search names, tags, authors...").formatted(Formatting.DARK_GRAY));
        search.setChangedListener(s -> { query = s; page = 0; rebuildList(); setFocused(search); search.setFocused(true); });
        rebuildList();
    }

    private static final int ROWS = 6;

    private void rebuildList() {
        clearChildren();
        addDrawableChild(search);
        int x = left(), y = 34;
        addDrawableChild(ButtonWidget.builder(Text.literal(CATS[slotFilter]), b -> {
            slotFilter = (slotFilter + 1) % CATS.length;
            page = 0;
            rebuildList();
        }).dimensions(x + 154, y, 70, 20).build());
        List<AnimGallery.Entry> list = results();
        int pages = Math.max(1, (list.size() + ROWS - 1) / ROWS);
        page = Math.min(page, pages - 1);
        if (autoPreview && !list.isEmpty() && selected == null) {
            autoPreview = false;
            AnimGallery.Entry e0 = list.get(0);
            selected = e0;
            AnimGallery.fetch(e0).thenAccept(text -> client.execute(() -> {
                try { CustomAnims.previewClip = firstClip(text); } catch (Exception ignored) {}
                preview(e0.slot(), CustomAnims.previewClip);
                rebuildList();
            }));
        }
        for (int i = 0; i < ROWS; i++) {
            int idx = page * ROWS + i;
            if (idx >= list.size()) break;
            AnimGallery.Entry e = list.get(idx);
            String label = e.name() + (e.author().isEmpty() ? "" : " - " + e.author());
            if (label.length() > 34) label = label.substring(0, 33) + "\u2026";
            addDrawableChild(ButtonWidget.builder(Text.literal(label).formatted(e == selected ? Formatting.GOLD : Formatting.WHITE), b -> {
                selected = e;
                note = "Loading preview...";
                AnimGallery.fetch(e).thenAccept(text -> client.execute(() -> {
                    try {
                        CustomAnims.Clip c = firstClip(text);
                        CustomAnims.previewClip = c;
                        preview(e.slot(), c);
                        note = c == null ? "Couldn't read that animation." : "";
                    } catch (Exception ex) {
                        note = "Couldn't read that animation.";
                    }
                    rebuildList();
                })).exceptionally(ex -> { client.execute(() -> note = "Download failed."); return null; });
            }).dimensions(x, 60 + i * 22, 224, 20).tooltip(Tooltip.of(Text.literal(
                e.name() + "\nSlot: " + e.slot() + (e.author().isEmpty() ? "" : "\nBy " + e.author())
                    + (e.tags().isEmpty() ? "" : "\nTags: " + e.tags()) + (e.description().isEmpty() ? "" : "\n" + e.description())))).build());
        }
        int by = 60 + ROWS * 22 + 2;
        addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> { page = Math.max(0, page - 1); rebuildList(); }).dimensions(x, by, 20, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> { page++; rebuildList(); }).dimensions(x + 24, by, 20, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Download").formatted(Formatting.GREEN), b -> {
            if (selected == null) { note = "Pick an animation first."; return; }
            AnimGallery.Entry e = selected;
            AnimGallery.fetch(e).thenAccept(text -> client.execute(() -> {
                try {
                    AnimGallery.save(e, text);
                    note = "Downloaded! It's in your " + e.slot() + " list now.";
                } catch (Exception ex) {
                    note = "Couldn't save it: " + ex.getMessage();
                }
            })).exceptionally(ex -> { client.execute(() -> note = "Download failed."); return null; });
        }).dimensions(x + 48, by, 70, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Refresh"), b -> AnimGallery.refresh().thenRun(() -> client.execute(this::rebuildList)))
            .dimensions(x + 122, by, 50, 20).build());
        // sharing one of your own
        List<CustomAnims.Clip> mine = new java.util.ArrayList<>();
        for (var l : CustomAnims.LOCAL.values()) for (var c : l) if (!mine.contains(c) && !BuiltinAnims.NAMES.contains(c.name)) mine.add(c);
        if (!mine.isEmpty()) {
            shareIndex = Math.min(shareIndex, mine.size() - 1);
            addDrawableChild(ButtonWidget.builder(Text.literal("Share: " + mine.get(shareIndex).name), b -> {
                shareIndex = (shareIndex + 1) % mine.size();
                rebuildList();
            }).dimensions(x, by + 24, 170, 20).tooltip(Tooltip.of(Text.literal("Which of your animations to share (click to change)."))).build());
            ButtonWidget up = addDrawableChild(ButtonWidget.builder(Text.literal("Upload").formatted(Formatting.AQUA), b -> {
                CustomAnims.Clip c = mine.get(shareIndex);
                String slot = c.name.contains(".") ? c.name.substring(0, c.name.indexOf('.')) : "";
                if (!CustomAnims.LOCAL.containsKey(slot)) {
                    slot = "victory";
                    for (var en : CustomAnims.LOCAL.entrySet()) if (en.getValue().contains(c)) { slot = en.getKey(); break; }
                }
                note = "Sending...";
                AnimGallery.share(c, slot, "", "").thenAccept(msg -> client.execute(() -> note = msg));
            }).dimensions(x + 174, by + 24, 50, 20).tooltip(Tooltip.of(Text.literal(
                "Sends it to the gallery, under your Minecraft name. It's checked automatically and shows up for everyone in about 5 minutes."))).build());
            if (autoUpload) { autoUpload = false; up.onPress(); }
        }
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> close()).dimensions(width - 58, 6, 52, 20).build());
    }

    /** Previews on your model: the Super slots through the Style preview, everything else through the animation player. */
    private static void preview(String slot, CustomAnims.Clip c) {
        int i = slotIndex(slot);
        if (i >= 0) {
            AnimPlayer.galleryClip = null;
            StyleClient.previewAnim = i + 1;
            StyleClient.previewStart = StyleClient.ticks();
        } else {
            StyleClient.previewAnim = 0;
            AnimPlayer.galleryClip = c;
            AnimPlayer.previewAt = System.currentTimeMillis();
        }
    }

    private static int slotIndex(String slot) {
        for (int i = 0; i < CustomAnims.SLOTS.length; i++) if (CustomAnims.SLOTS[i].equals(slot)) return i;
        return 5;
    }

    private static CustomAnims.Clip firstClip(String text) throws Exception {
        var tmp = java.nio.file.Files.createTempFile("chaossuper_anim", ".json");
        try {
            java.nio.file.Files.writeString(tmp, text);
            var list = CustomAnims.parseFile(tmp);
            return list.isEmpty() ? null : list.get(0);
        } finally {
            java.nio.file.Files.deleteIfExists(tmp);
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFD21A);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(AnimGallery.status).formatted(Formatting.GRAY), width / 2, 22, 0xAAAAAA);
        int px = left() - 90, top = 34, bottom = height - 36;
        ctx.fill(px - 60, top, px + 60, bottom, 0x66000000);
        if (client.player != null) {
            float spin = (StyleClient.ticks() + delta) * 0.04f;
            InventoryScreen.drawEntity(ctx, px - 58, top + 2, px + 58, bottom - 4, Math.max(20, (bottom - top) / 3), 0.0625f,
                px + MathHelper.sin(spin) * 60, top + 40, client.player);
        }
        List<AnimGallery.Entry> list = results();
        int pages = Math.max(1, (list.size() + ROWS - 1) / ROWS);
        ctx.drawTextWithShadow(textRenderer, Text.literal((page + 1) + "/" + pages).formatted(Formatting.GRAY), left() + 178, 60 + ROWS * 22 + 8, 0xAAAAAA);
        if (!note.isEmpty()) ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(note), width / 2, height - 12, 0xFFFF80);
        if (list.isEmpty() && !AnimGallery.loading)
            ctx.drawTextWithShadow(textRenderer, Text.literal("Nothing here yet.").formatted(Formatting.GRAY), left(), 64, 0xAAAAAA);
    }

    @Override
    public void close() {
        CustomAnims.previewClip = null;
        StyleClient.previewAnim = 0;
        client.setScreen(parent);
    }
}
