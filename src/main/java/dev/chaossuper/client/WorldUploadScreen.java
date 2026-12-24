package dev.chaossuper.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/** Pick a world from this computer's saves and send it to the server as a universe (admins). */
public class WorldUploadScreen extends Screen {
    private static final String[] DIMS = {"overworld", "nether", "end"};
    private final Screen parent;
    private final List<String> worlds = WorldUploadClient.worlds();
    private int world, dim;
    private TextFieldWidget name;
    private String error = "";

    public WorldUploadScreen(Screen parent) {
        super(Text.literal("Import a world from this computer"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        clearChildren();
        int x = width / 2 - 150, y = height / 2 - 50;
        if (worlds.isEmpty()) {
            addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> close()).dimensions(width / 2 - 50, y + 80, 100, 20).build());
            return;
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("World: " + worlds.get(world)), b -> { world = (world + 1) % worlds.size(); init(); }).dimensions(x, y, 300, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Land: " + DIMS[dim]), b -> { dim = (dim + 1) % DIMS.length; init(); }).dimensions(x, y + 24, 300, 20).build());
        String keep = name == null ? "" : name.getText();
        name = new TextFieldWidget(textRenderer, x, y + 48, 300, 18, Text.literal("Name"));
        name.setPlaceholder(Text.literal("Universe name (default: the world's)"));
        name.setMaxLength(32);
        name.setText(keep);
        addDrawableChild(name);
        if (WorldUploadClient.busy())
            addDrawableChild(ButtonWidget.builder(Text.literal("Cancel upload").formatted(Formatting.RED), b -> { WorldUploadClient.cancel(); init(); }).dimensions(x, y + 80, 148, 20).build());
        else
            addDrawableChild(ButtonWidget.builder(Text.literal("Upload").formatted(Formatting.AQUA), b -> {
                String err = WorldUploadClient.start(worlds.get(world), DIMS[dim], name.getText());
                error = err == null ? "" : err;
                init();
            }).dimensions(x, y + 80, 148, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> close()).dimensions(x + 152, y + 80, 148, 20).build());
    }

    @Override
    public void tick() {
        super.tick();
        if (!WorldUploadClient.busy() && children().stream().anyMatch(c -> c instanceof ButtonWidget bw && bw.getMessage().getString().equals("Cancel upload"))) init();
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        int y = height / 2 - 50;
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("IMPORT A WORLD").formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD), width / 2, y - 30, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "From this computer's saves folder, sent to the server as a universe (you get its key).", width / 2, y - 18, 0xAAAAAA);
        if (worlds.isEmpty()) ctx.drawCenteredTextWithShadow(textRenderer, "No worlds found in " + WorldUploadClient.saves(), width / 2, y + 30, 0xFF8080);
        if (WorldUploadClient.busy()) {
            int bw = 300, bx = width / 2 - 150, by = y + 108;
            ctx.fill(bx, by, bx + bw, by + 6, 0x80000000);
            ctx.fill(bx, by, bx + (int) (bw * WorldUploadClient.progress()), by + 6, 0xFF80E0FF);
        }
        String s = !error.isEmpty() ? error : WorldUploadClient.status;
        if (!s.isEmpty()) ctx.drawCenteredTextWithShadow(textRenderer, s, width / 2, y + 120, error.isEmpty() ? 0x80E0FF : 0xFF6060);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
