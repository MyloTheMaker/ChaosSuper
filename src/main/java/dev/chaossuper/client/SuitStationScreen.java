package dev.chaossuper.client;

import dev.chaossuper.exo.ExoSuit;
import dev.chaossuper.item.ModItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** The Suit Station: pick your suit's body and trim colours (or keep each mark's own), with a live preview. */
public class SuitStationScreen extends Screen {
    private static final int[] PALETTE = {0xB0161E, 0xE8B030, 0xC8CCD4, 0x707378, 0x1A1C22, 0x3A5CFF, 0x1E7A3A, 0x6A2AB0,
        0xF06A1A, 0x18B8C8, 0xF0F0F0, 0x8A5A2A, 0xE0407A, 0x2A3A6A, 0xD8C890, 0x40E080};
    private int body, trim;
    /** Texture choices: "" (plating), the built-ins, then PNGs in config/chaossuper/suits. */
    private final java.util.List<String[]> textures = new java.util.ArrayList<>();
    private int texIndex;
    private String note = "";
    static final java.nio.file.Path DIR = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("chaossuper/suits");
    private TextFieldWidget bodyHex, trimHex;

    public SuitStationScreen() {
        super(Text.literal("Suit Station"));
        body = ClientConfig.v.exoBody;
        trim = ClientConfig.v.exoTrim;
        textures.add(new String[]{"", "Standard plating (uses your colours)"});
        for (var e : SuitSkinClient.BUILTIN.entrySet()) textures.add(new String[]{e.getKey(), (String) e.getValue()[0]});
        try {
            java.nio.file.Files.createDirectories(DIR);
            try (var s = java.nio.file.Files.list(DIR)) {
                s.filter(p -> p.toString().toLowerCase().endsWith(".png")).sorted()
                    .forEach(p -> textures.add(new String[]{"custom:" + p.getFileName(), p.getFileName().toString()}));
            }
        } catch (Exception ignored) {}
        for (int i = 0; i < textures.size(); i++) if (textures.get(i)[0].equals(ClientConfig.v.exoSkin)) texIndex = i;
    }

    @Override
    protected void init() {
        clearChildren();
        int x = width / 2 - 150, y = height / 2 - 70;
        row(x, y, true);
        row(x, y + 70, false);
        addDrawableChild(ButtonWidget.builder(Text.literal("Texture: " + textures.get(texIndex)[1]), b -> { texIndex = (texIndex + 1) % textures.size(); note = ""; init(); })
            .dimensions(x, y + 124, 220, 20).tooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.literal(
                "Your own: put a 64x64 PNG in player-skin layout in config/chaossuper/suits (Open folder), then reopen this screen."))).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Open folder"), b -> net.minecraft.util.Util.getOperatingSystem().open(DIR.toFile()))
            .dimensions(x + 224, y + 124, 76, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Save design").formatted(Formatting.GREEN), b -> save()).dimensions(width / 2 - 100, y + 150, 98, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), b -> close()).dimensions(width / 2 + 2, y + 150, 98, 20).build());
    }

    private void row(int x, int y, boolean isBody) {
        for (int i = 0; i < PALETTE.length; i++) {
            int c = PALETTE[i];
            addDrawableChild(ButtonWidget.builder(Text.literal("\u25a0").withColor(c), b -> { set(isBody, c); init(); })
                .dimensions(x + (i % 8) * 22, y + 12 + (i / 8) * 22, 20, 20).build());
        }
        TextFieldWidget f = new TextFieldWidget(textRenderer, x + 180, y + 12, 60, 18, Text.literal("hex"));
        int cur = isBody ? body : trim;
        f.setText(cur < 0 ? "" : String.format("%06X", cur));
        f.setMaxLength(7);
        f.setChangedListener(s -> {
            try { set(isBody, Integer.parseInt(s.replace("#", ""), 16) & 0xFFFFFF); } catch (NumberFormatException ignored) {}
        });
        addDrawableChild(f);
        if (isBody) bodyHex = f; else trimHex = f;
        addDrawableChild(ButtonWidget.builder(Text.literal("Mark's own"), b -> { set(isBody, -1); init(); }).dimensions(x + 180, y + 34, 80, 20).build());
    }

    private void set(boolean isBody, int c) {
        if (isBody) body = c; else trim = c;
    }

    private void save() {
        String id = textures.get(texIndex)[0];
        byte[] png = new byte[0];
        if (id.startsWith("custom:")) {
            try {
                png = java.nio.file.Files.readAllBytes(DIR.resolve(id.substring(7)));
                var img = net.minecraft.client.texture.NativeImage.read(png);
                boolean ok = img.getWidth() == 64 && img.getHeight() == 64;
                img.close();
                if (!ok || png.length > dev.chaossuper.exo.SuitSkins.MAX_PNG) { note = "That texture needs to be a 64x64 PNG (skin layout), under 32 KB."; return; }
            } catch (Exception e) { note = "Couldn't read that file."; return; }
        }
        ClientConfig.v.exoBody = body;
        ClientConfig.v.exoTrim = trim;
        ClientConfig.v.exoSkin = id;
        ClientConfig.save();
        ClientPlayNetworking.send(new ExoSuit.DesignPayload(body, trim));
        ClientPlayNetworking.send(new dev.chaossuper.exo.SuitSkins.SkinPayload(0, id, png));
        close();
    }

    private ItemStack piece(net.minecraft.item.Item i, int c) {
        ItemStack s = new ItemStack(i);
        s.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(c, false));
        return s;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        int x = width / 2 - 150, y = height / 2 - 70;
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("SUIT STATION").formatted(Formatting.GOLD, Formatting.BOLD), width / 2, y - 26, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Your colours, for whichever Suit Core you use. Saved designs repaint a suit you're wearing.", width / 2, y - 14, 0xAAAAAA);
        ctx.drawTextWithShadow(textRenderer, "Body" + (body < 0 ? " (mark's own)" : ""), x, y, 0xFFFFFF);
        if (!note.isEmpty()) ctx.drawCenteredTextWithShadow(textRenderer, note, width / 2, y + 174, 0xFF6060);
        ctx.drawTextWithShadow(textRenderer, "Trim / helmet" + (trim < 0 ? " (mark's own)" : ""), x, y + 70, 0xFFFFFF);
        // preview: the four pieces, big, using Crimson's colours for whichever is left as the mark's own
        int b = body < 0 ? ExoSuit.MARKS[2].color() : body, t = trim < 0 ? ExoSuit.MARKS[2].trim() : trim;
        int px = x + 266, py = y + 6;
        ctx.fill(px - 4, py - 4, px + 40, py + 132, 0x80000000);
        ItemStack[] ps = {piece(ModItems.EXO_HELMET, t), piece(ModItems.EXO_CHESTPLATE, b), piece(ModItems.EXO_LEGGINGS, b), piece(ModItems.EXO_BOOTS, b)};
        for (int i = 0; i < 4; i++) {
            ctx.getMatrices().push();
            ctx.getMatrices().translate(px + 2, py + i * 32, 0);
            ctx.getMatrices().scale(2, 2, 1);
            ctx.drawItem(ps[i], 0, 0);
            ctx.getMatrices().pop();
        }
    }
}
