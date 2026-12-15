package dev.chaossuper.client;

import dev.chaossuper.robot.CustomParts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CheckboxWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;

/**
 * Importing a custom robot part: pick a .bbmodel from your chaossuper_parts folder, the slot it's for, and whether
 * it takes the robot's paint colours; it's uploaded to the server and shared with everyone there.
 */
public class PartImportScreen extends Screen {
    private final Screen parent;
    private final List<Path> files = new ArrayList<>();
    private int selected = -1, slot, scroll;
    private boolean tint = true;
    private Text status = Text.empty();

    public PartImportScreen(Screen parent) {
        super(Text.translatable("gui.chaossuper.import"));
        this.parent = parent;
    }

    public static Path folder() {
        return FabricLoader.getInstance().getGameDir().resolve("chaossuper_parts");
    }

    @Override
    protected void init() {
        files.clear();
        try {
            Files.createDirectories(folder());
            try (var s = Files.walk(folder(), 2)) {
                s.filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".bbmodel")).sorted().forEach(files::add);
            }
        } catch (IOException ignored) {
            // shown as an empty list
        }
        int cx = width / 2;
        int y = 38;
        int rows = Math.max(2, (height - 74 - 24 - 14 - 38) / 20);
        for (int i = scroll; i < Math.min(files.size(), scroll + rows); i++) {
            final int idx = i;
            String name = folder().relativize(files.get(i)).toString().replace('\\', '/');
            addDrawableChild(ButtonWidget.builder(Text.literal((idx == selected ? "> " : "") + name), b -> {
                selected = idx;
                guessSlot(name);
                clearAndInit();
            }).dimensions(cx - 150, y, 300, 18).build());
            y += 20;
        }
        if (files.size() > rows) {
            addDrawableChild(ButtonWidget.builder(Text.literal("^"), b -> { scroll = Math.max(0, scroll - rows); clearAndInit(); }).dimensions(cx + 154, 38, 20, 18).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("v"), b -> { scroll = Math.min(files.size() - 1, scroll + rows); clearAndInit(); })
                .dimensions(cx + 154, 58, 20, 18).build());
        }
        int by = height - 74;
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.chaossuper.import.slot",
                Text.translatable("slot.chaossuper." + CustomParts.SLOTS[slot])), b -> { slot = (slot + 1) % CustomParts.SLOTS.length; clearAndInit(); })
            .dimensions(cx - 150, by, 145, 20).build());
        addDrawableChild(CheckboxWidget.builder(Text.translatable("gui.chaossuper.import.tint"), textRenderer).pos(cx + 5, by).checked(tint)
            .callback((c, on) -> tint = on).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.chaossuper.import.upload").formatted(Formatting.GREEN), b -> upload())
            .dimensions(cx - 150, by + 24, 98, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.chaossuper.import.folder"), b -> Util.getOperatingSystem().open(folder().toFile()))
            .dimensions(cx - 49, by + 24, 98, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.back"), b -> close()).dimensions(cx + 52, by + 24, 98, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.chaossuper.import.templates"), b -> {
            int n = saveTemplates();
            status = Text.translatable("gui.chaossuper.import.templates_saved", n).formatted(Formatting.GREEN);
            clearAndInit();
        }).dimensions(cx - 150, by - 24, 300, 18).build());
    }

    /**
     * Copies a Blockbench template of every built-in part (from the mod) into chaossuper_parts/templates, ready to
     * open in Blockbench and change.
     */
    public static int saveTemplates() {
        int n = 0;
        try {
            Path out = folder().resolve("templates");
            Files.createDirectories(out);
            String base = "/assets/chaossuper/robot_templates/";
            try (var in = PartImportScreen.class.getResourceAsStream(base + "index.json")) {
                if (in == null) return 0;
                var names = com.google.gson.JsonParser.parseString(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonArray();
                for (var e : names) {
                    String name = e.getAsString().replaceAll("[^a-z0-9_]", "");
                    try (var t = PartImportScreen.class.getResourceAsStream(base + name + ".bbmodel")) {
                        if (t == null) continue;
                        Files.write(out.resolve(name + ".bbmodel"), t.readAllBytes());
                        n++;
                    }
                }
            }
        } catch (IOException ex) {
            dev.chaossuper.ChaosSuper.LOGGER.warn("Couldn't save robot part templates", ex);
        }
        return n;
    }

    private void guessSlot(String file) {
        String f = file.toLowerCase(java.util.Locale.ROOT).replaceFirst("^templates/", "");
        for (int i = 0; i < CustomParts.SLOTS.length; i++) if (f.startsWith(CustomParts.SLOTS[i])) slot = i;
    }

    private void upload() {
        if (selected < 0 || selected >= files.size()) {
            status = Text.translatable("gui.chaossuper.import.pick").formatted(Formatting.RED);
            return;
        }
        try {
            byte[] raw = Files.readAllBytes(files.get(selected));
            byte[] gz = gzip(raw);
            int chunks = (gz.length + CustomParts.CHUNK - 1) / CustomParts.CHUNK;
            String name = CustomParts.clean(files.get(selected).getFileName().toString());
            for (int i = 0; i < chunks; i++) {
                int from = i * CustomParts.CHUNK, to = Math.min(gz.length, from + CustomParts.CHUNK);
                ClientPlayNetworking.send(new CustomParts.UploadPayload(name, slot, tint, i, chunks, java.util.Arrays.copyOfRange(gz, from, to)));
            }
            status = Text.translatable("gui.chaossuper.import.sent", name).formatted(Formatting.GREEN);
        } catch (IOException ex) {
            status = Text.literal(String.valueOf(ex.getMessage())).formatted(Formatting.RED);
        }
    }

    private static byte[] gzip(byte[] raw) throws IOException {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        try (java.util.zip.GZIPOutputStream z = new java.util.zip.GZIPOutputStream(o)) {
            z.write(raw);
        }
        return o.toByteArray();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = width / 2;
        ctx.drawCenteredTextWithShadow(textRenderer, title, cx, 10, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("gui.chaossuper.import.help").formatted(Formatting.GRAY), cx, 22, 0xA0A0A0);
        if (files.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("gui.chaossuper.import.empty").formatted(Formatting.YELLOW), cx, 60, 0xFFFF55);
        }
        ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("gui.chaossuper.import.bones").formatted(Formatting.DARK_GRAY), cx, height - 110, 0x808080);
        ctx.drawCenteredTextWithShadow(textRenderer, status, cx, height - 24, 0xFFFFFF);
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(parent);
    }
}
