package dev.chaossuper.client;

import dev.chaossuper.oc.CatForm;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Cat Form: on or off, your fur, rim-light and accent (eyes, inner ears, tail tip) colours, and which bits show. */
public class CatFormScreen extends Screen {
    private static final int[] PALETTE = {0x0E1018, 0x3CD7FF, 0xFF3C9A, 0xF0F0F0, 0x8A5A2A, 0xE08A2A, 0x6A6A70, 0xFFD040, 0x40E080, 0xB060FF, 0x2A3A9A, 0xC02030};
    private boolean on;
    private int fur, rim, accent, flags;

    public CatFormScreen() {
        super(Text.literal("Cat Form"));
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        CatClient.Look l = CatClient.of(mc.player);
        on = l != null;
        fur = l != null ? l.fur() : ClientConfig.v.catFur;
        rim = l != null ? l.rim() : ClientConfig.v.catRim;
        accent = l != null ? l.accent() : ClientConfig.v.catAccent;
        flags = l != null ? l.flags() : ClientConfig.v.catFlags;
    }

    @Override
    protected void init() {
        clearChildren();
        int x = width / 2 - 170, y = height / 2 - 90;
        addDrawableChild(ButtonWidget.builder(Text.literal("Cat Form: " + (on ? "ON" : "off")).formatted(on ? Formatting.LIGHT_PURPLE : Formatting.GRAY), b -> { on = !on; init(); })
            .dimensions(x, y, 230, 20).build());
        row(x, y + 30, 0);
        row(x, y + 62, 1);
        row(x, y + 94, 2);
        String[] names = {"Ears", "Tail", "Eyes", "Orbs"};
        for (int i = 0; i < 4; i++) {
            int bit = i == 0 ? 1 : i == 1 ? 2 : i == 2 ? 4 : 8;
            addDrawableChild(ButtonWidget.builder(Text.literal(names[i] + ": " + ((flags & bit) != 0 ? "on" : "off")), b -> { flags ^= bit; init(); })
                .dimensions(x + i * 58, y + 126, 56, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("My OC's colours"), b -> { fur = CatForm.FUR; rim = CatForm.RIM; accent = CatForm.ACCENT; init(); })
            .dimensions(x, y + 150, 112, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Save").formatted(Formatting.GREEN), b -> save()).dimensions(x + 116, y + 150, 56, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), b -> close()).dimensions(x + 176, y + 150, 56, 20).build());
    }

    private void row(int x, int y, int which) {
        for (int i = 0; i < PALETTE.length; i++) {
            int c = PALETTE[i];
            addDrawableChild(ButtonWidget.builder(Text.literal("\u25a0").withColor(c), b -> { set(which, c); init(); }).dimensions(x + i * 15, y + 10, 14, 14).build());
        }
        TextFieldWidget f = new TextFieldWidget(textRenderer, x + 184, y + 9, 50, 16, Text.literal("hex"));
        f.setMaxLength(7);
        f.setText(String.format("%06X", get(which)));
        f.setChangedListener(s -> { try { set(which, Integer.parseInt(s.replace("#", ""), 16) & 0xFFFFFF); } catch (NumberFormatException ignored) {} });
        addDrawableChild(f);
    }

    private int get(int w) { return w == 0 ? fur : w == 1 ? rim : accent; }

    private void set(int w, int c) {
        if (w == 0) fur = c; else if (w == 1) rim = c; else accent = c;
    }

    private void save() {
        ClientConfig.v.catFur = fur;
        ClientConfig.v.catRim = rim;
        ClientConfig.v.catAccent = accent;
        ClientConfig.v.catFlags = flags;
        ClientConfig.save();
        ClientPlayNetworking.send(new CatForm.SetPayload(0, on, fur, rim, accent, flags));
        close();
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        int x = width / 2 - 170, y = height / 2 - 90;
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("CAT FORM").formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD), width / 2, y - 26, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Night vision, land on your feet, pounce (sneak+jump), climb (hold jump at a wall), purr (sneak, keep still), nine lives a day, meow (;)",
            width / 2, y - 14, 0xAAAAAA);
        String[] labels = {"Fur", "Rim light", "Eyes and accents"};
        for (int i = 0; i < 3; i++) {
            ctx.drawTextWithShadow(textRenderer, labels[i], x, y + 30 + i * 32, 0xFFFFFF);
            ctx.fill(x + 238, y + 39 + i * 32, x + 252, y + 53 + i * 32, 0xFF000000 | get(i));
        }
        // you, as you'll look (once saved)
        if (client != null && client.player != null)
            InventoryScreen.drawEntity(ctx, x + 262, y, x + 340, y + 170, 55, 0.0625f, mx, my, client.player);
    }
}
