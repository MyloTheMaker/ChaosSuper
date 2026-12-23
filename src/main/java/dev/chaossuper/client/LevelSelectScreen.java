package dev.chaossuper.client;

import dev.chaossuper.level.Levels;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Level Select: every level on the server, its author, mode and best time. Pick one to play it. */
public class LevelSelectScreen extends Screen {
    private final Screen parent;
    private int page;
    private static final int PER = 7;

    public LevelSelectScreen(Screen parent) {
        super(Text.literal("Level Select"));
        this.parent = parent;
        ClientPlayNetworking.send(new Levels.ListRequest());
    }

    void refresh() {
        clearAndInit();
    }

    @Override
    protected void init() {
        var levels = LevelClient.list.getList("Levels", 10);
        int pages = Math.max(1, (levels.size() + PER - 1) / PER);
        page = Math.min(page, pages - 1);
        int top = 40;
        for (int i = 0; i < PER; i++) {
            int idx = page * PER + i;
            if (idx >= levels.size()) break;
            NbtCompound l = levels.getCompound(idx);
            String name = l.getString("Name");
            addDrawableChild(ButtonWidget.builder(Text.literal("Play"), b -> {
                ClientPlayNetworking.send(new Levels.PlayPayload(name));
                client.setScreen(null);
            }).dimensions(width / 2 + 110, top + i * 24, 50, 20).build());
        }
        int y = height - 28;
        addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> { page = Math.max(0, page - 1); clearAndInit(); }).dimensions(width / 2 - 210, y, 20, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> { page++; clearAndInit(); }).dimensions(width / 2 - 186, y, 20, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("2D Level Editor").formatted(Formatting.AQUA), b -> client.setScreen(new LevelEditorScreen(this)))
            .dimensions(width / 2 - 160, y, 110, 20).build());
        if (!LevelClient.list.getString("Playing").isEmpty())
            addDrawableChild(ButtonWidget.builder(Text.literal("Quit level").formatted(Formatting.RED), b -> {
                ClientPlayNetworking.send(new Levels.PlayPayload(""));
                client.setScreen(null);
            }).dimensions(width / 2 - 46, y, 80, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Refresh"), b -> ClientPlayNetworking.send(new Levels.ListRequest())).dimensions(width / 2 + 38, y, 60, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> close()).dimensions(width / 2 + 102, y, 60, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("LEVEL SELECT").formatted(Formatting.YELLOW, Formatting.BOLD), width / 2, 12, 0xFFFFFF);
        var levels = LevelClient.list.getList("Levels", 10);
        if (levels.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("No levels yet. Build one in the 2D Level Editor, or /chaossuper level create <name>."),
                width / 2, 60, 0xAAAAAA);
            return;
        }
        int top = 40;
        for (int i = 0; i < PER; i++) {
            int idx = page * PER + i;
            if (idx >= levels.size()) break;
            NbtCompound l = levels.getCompound(idx);
            int y = top + i * 24;
            ctx.fill(width / 2 - 210, y - 2, width / 2 + 165, y + 22, 0x66000000);
            ctx.drawTextWithShadow(textRenderer, Text.literal(l.getString("Name")).formatted(Formatting.WHITE, Formatting.BOLD), width / 2 - 204, y + 1, 0xFFFFFF);
            ctx.drawTextWithShadow(textRenderer, Text.literal("by " + l.getString("Author") + "  ·  " + (l.getInt("Axis") != 0 ? "2D" : "3D")),
                width / 2 - 204, y + 11, 0x999999);
            String best = l.contains("Best") ? l.getString("Best") + "  " + l.getString("BestName") : "no record";
            ctx.drawTextWithShadow(textRenderer, Text.literal(best).formatted(Formatting.GOLD), width / 2 + 10, y + 6, 0xFFFFFF);
        }
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
