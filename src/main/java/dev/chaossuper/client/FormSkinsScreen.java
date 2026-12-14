package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.net.Net;
import dev.chaossuper.power.SuperForms;
import dev.chaossuper.skin.FormSkins;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/**
 * Pick a skin for each form from the PNGs in {@code config/chaossuper/skins/}. Press Apply and the server stores
 * them, and everyone sees you change skin when you transform.
 */
public class FormSkinsScreen extends Screen {
    private static final int KEEP = -2, NONE = -1;

    private final Screen parent;
    private final List<Path> files = new ArrayList<>();
    private final Map<Path, Identifier> previews = new HashMap<>();
    /** Per form: KEEP, NONE or an index into files. */
    private final Map<Integer, Integer> choice = new HashMap<>();
    private final Map<Integer, Boolean> slim = new HashMap<>();
    private Text status = Text.empty();

    public FormSkinsScreen(Screen parent) {
        super(Text.literal("Form Skins"));
        this.parent = parent;
    }

    public static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("chaossuper").resolve("skins");
    }

    private void scan() {
        for (Identifier id : previews.values()) client.getTextureManager().destroyTexture(id);
        previews.clear();
        files.clear();
        try {
            Files.createDirectories(folder());
            try (Stream<Path> s = Files.list(folder())) {
                s.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".png")).sorted().forEach(files::add);
            }
        } catch (IOException e) {
            status = Text.literal("Couldn't open " + folder()).formatted(Formatting.RED);
        }
        int i = 0;
        for (Path p : files) {
            try (var in = Files.newInputStream(p)) {
                NativeImage img = NativeImage.read(in);
                if (img.getWidth() != 64 || img.getHeight() != 64) {
                    img.close();
                    continue;
                }
                Identifier id = ChaosSuper.id("skin_preview/" + i++);
                client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(img));
                previews.put(p, id);
            } catch (Exception ignored) {
                // not a usable image; it just won't have a preview
            }
        }
    }

    @Override
    protected void init() {
        if (files.isEmpty() && previews.isEmpty()) scan();
        int cx = width / 2, y = 44;
        for (int form : FormSkins.FORMS) {
            int c = choice.getOrDefault(form, KEEP);
            addDrawableChild(ButtonWidget.builder(Text.literal(label(form, c)), b -> {
                int n = choice.getOrDefault(form, KEEP) + 1;
                if (n >= files.size()) n = KEEP;
                choice.put(form, n);
                clearAndInit();
            }).dimensions(cx - 40, y, 150, 20).tooltip(Tooltip.of(Text.literal("Click to cycle through the skins in your skins folder."))).build());
            boolean s = slim.getOrDefault(form, current(form) != null && current(form).slim());
            addDrawableChild(ButtonWidget.builder(Text.literal(s ? "Slim arms" : "Classic arms"), b -> {
                slim.put(form, !slim.getOrDefault(form, current(form) != null && current(form).slim()));
                clearAndInit();
            }).dimensions(cx + 114, y, 80, 20).build());
            y += 23;
        }
        y += 6;
        addDrawableChild(ButtonWidget.builder(Text.literal("Open skins folder"), b -> Util.getOperatingSystem().open(folder().toFile()))
            .dimensions(cx - 154, y, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Rescan"), b -> { scan(); clearAndInit(); }).dimensions(cx - 50, y, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Apply").formatted(Formatting.GOLD), b -> apply()).dimensions(cx + 54, y, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> close()).dimensions(cx - 75, height - 28, 150, 20).build());
    }

    private FormSkinsClient.Entry current(int form) {
        return client.player == null ? null : FormSkinsClient.get(client.player.getUuid(), form);
    }

    private String label(int form, int c) {
        if (c == KEEP) return current(form) != null ? "(keep custom skin)" : "(normal skin)";
        if (c == NONE) return "Remove custom skin";
        String n = files.get(c).getFileName().toString();
        return n.length() > 22 ? n.substring(0, 21) + "..." : n;
    }

    private void apply() {
        if (!ClientPlayNetworking.canSend(Net.SetFormSkinPayload.ID)) {
            status = Text.literal("This server doesn't have ChaosSuper.").formatted(Formatting.RED);
            return;
        }
        int sent = 0;
        for (int form : FormSkins.FORMS) {
            int c = choice.getOrDefault(form, KEEP);
            boolean s = slim.getOrDefault(form, current(form) != null && current(form).slim());
            byte[] png;
            if (c == KEEP) {
                FormSkinsClient.Entry cur = current(form);
                if (cur == null || cur.slim() == s) continue;
                png = new byte[] {1}; // "just change the arm shape"
            } else if (c == NONE) {
                png = new byte[0];
            } else {
                try {
                    png = Files.readAllBytes(files.get(c));
                } catch (IOException e) {
                    status = Text.literal("Couldn't read " + files.get(c).getFileName()).formatted(Formatting.RED);
                    return;
                }
                if (!previews.containsKey(files.get(c))) {
                    status = Text.literal(files.get(c).getFileName() + " isn't a 64x64 skin PNG.").formatted(Formatting.RED);
                    return;
                }
                if (png.length > 30 * 1024) {
                    status = Text.literal(files.get(c).getFileName() + " is too big (over 30 KB).").formatted(Formatting.RED);
                    return;
                }
            }
            ClientPlayNetworking.send(new Net.SetFormSkinPayload(form, s, png));
            choice.put(form, KEEP);
            sent++;
        }
        status = sent == 0 ? Text.literal("Nothing to change: pick a skin for a form first.").formatted(Formatting.GRAY)
            : Text.literal("Sent " + sent + " skin change(s).").formatted(Formatting.GREEN);
        clearAndInit();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = width / 2, y = 44;
        ctx.drawCenteredTextWithShadow(textRenderer, title.copy().formatted(Formatting.GOLD), cx, 12, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Put 64x64 skin PNGs in the skins folder, pick one per form, then Apply.")
            .formatted(Formatting.GRAY), cx, 26, 0xFFFFFF);
        for (int form : FormSkins.FORMS) {
            ctx.drawTextWithShadow(textRenderer, Text.translatable("form.chaossuper." + SuperForms.name(form)), cx - 154, y + 6, 0xFFE070);
            // the face of the skin it'll use
            int c = choice.getOrDefault(form, KEEP);
            Identifier face = c >= 0 ? previews.get(files.get(c)) : c == KEEP && current(form) != null ? current(form).texture() : null;
            if (face != null) {
                ctx.drawTexture(face, cx - 62, y + 2, 16, 16, 8, 8, 8, 8, 64, 64);
                ctx.drawTexture(face, cx - 62, y + 2, 16, 16, 40, 8, 8, 8, 64, 64);
            }
            y += 23;
        }
        ctx.drawCenteredTextWithShadow(textRenderer, status, cx, y + 34, 0xFFFFFF);
        if (files.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("No skins found yet. Open the folder and drop some in.").formatted(Formatting.YELLOW),
                cx, y + 46, 0xFFFFFF);
        }
    }

    @Override
    public void close() {
        for (Identifier id : previews.values()) client.getTextureManager().destroyTexture(id);
        client.setScreen(parent);
    }
}
