package dev.chaossuper.client;

import dev.chaossuper.personality.Mimic;
import dev.chaossuper.personality.MimicSkins;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.Random;

/** A Mimic's identity picker: choose a made-up player (a skin from the list and a name) to become. */
public class MimicScreen extends Screen {
    private static final int COLS = 12, ROWS = 5, CELL = 22, PER_PAGE = COLS * ROWS;
    private static final Random RNG = new Random();

    private int page, chosen = -1;
    private TextFieldWidget name;

    public MimicScreen() {
        super(Text.translatable("gui.chaossuper.mimic.title"));
    }

    public static Identifier skin(int i) {
        return Identifier.of("chaossuper", String.format("textures/mimic/skin_%03d.png", i));
    }

    private int pages() {
        return (MimicSkins.COUNT + PER_PAGE - 1) / PER_PAGE;
    }

    private int gridX() { return width / 2 - COLS * CELL / 2; }
    private int gridY() { return 40; }

    @Override
    protected void init() {
        int by = gridY() + ROWS * CELL + 8, cx = width / 2;
        String old = name == null ? MimicSkins.NAMES[RNG.nextInt(MimicSkins.NAMES.length)] : name.getText();
        name = new TextFieldWidget(textRenderer, cx - 100, by, 130, 20, Text.translatable("gui.chaossuper.mimic.name"));
        name.setMaxLength(16);
        name.setText(old);
        addDrawableChild(name);
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.chaossuper.mimic.random_name"),
            b -> name.setText(MimicSkins.NAMES[RNG.nextInt(MimicSkins.NAMES.length)])).dimensions(cx + 34, by, 70, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> { page = (page + pages() - 1) % pages(); }).dimensions(cx - 100, by + 24, 20, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> { page = (page + 1) % pages(); }).dimensions(cx - 76, by + 24, 20, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.chaossuper.mimic.random_skin"), b -> {
            chosen = RNG.nextInt(MimicSkins.COUNT);
            page = chosen / PER_PAGE;
        }).dimensions(cx - 52, by + 24, 76, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.chaossuper.mimic.become").formatted(Formatting.LIGHT_PURPLE), b -> {
            if (chosen < 0) chosen = RNG.nextInt(MimicSkins.COUNT);
            if (ClientPlayNetworking.canSend(Mimic.FakePayload.ID)) ClientPlayNetworking.send(new Mimic.FakePayload(chosen, name.getText().trim()));
            close();
        }).dimensions(cx + 28, by + 24, 76, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 14, 0xFFE070FF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("gui.chaossuper.mimic.page", page + 1, pages()), width / 2, 26, 0xFF909090);
        int gx = gridX(), gy = gridY();
        for (int k = 0; k < PER_PAGE; k++) {
            int i = page * PER_PAGE + k;
            if (i >= MimicSkins.COUNT) break;
            int x = gx + (k % COLS) * CELL, y = gy + (k / COLS) * CELL;
            boolean hover = mouseX >= x && mouseX < x + CELL - 2 && mouseY >= y && mouseY < y + CELL - 2;
            ctx.fill(x - 1, y - 1, x + CELL - 1, y + CELL - 1, i == chosen ? 0xFFE070FF : hover ? 0xFF8080A0 : 0xFF303040);
            // the face, and the hat layer over it
            ctx.drawTexture(skin(i), x + 1, y + 1, 18, 18, 8, 8, 8, 8, 64, 64);
            ctx.drawTexture(skin(i), x + 1, y + 1, 18, 18, 40, 8, 8, 8, 64, 64);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int gx = gridX(), gy = gridY();
        if (mx >= gx && my >= gy && mx < gx + COLS * CELL && my < gy + ROWS * CELL) {
            int k = (int) ((my - gy) / CELL) * COLS + (int) ((mx - gx) / CELL);
            int i = page * PER_PAGE + k;
            if (i < MimicSkins.COUNT) chosen = i;
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
