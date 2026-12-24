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
    private TextFieldWidget bodyHex, trimHex;

    public SuitStationScreen() {
        super(Text.literal("Suit Station"));
        body = ClientConfig.v.exoBody;
        trim = ClientConfig.v.exoTrim;
    }

    @Override
    protected void init() {
        clearChildren();
        int x = width / 2 - 150, y = height / 2 - 70;
        row(x, y, true);
        row(x, y + 70, false);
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
        ClientConfig.v.exoBody = body;
        ClientConfig.v.exoTrim = trim;
        ClientConfig.save();
        ClientPlayNetworking.send(new ExoSuit.DesignPayload(body, trim));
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
