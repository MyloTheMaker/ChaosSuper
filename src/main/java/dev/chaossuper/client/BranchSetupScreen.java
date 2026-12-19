package dev.chaossuper.client;

import dev.chaossuper.time.BranchBlock;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/** Setting up a new branch of time before it splits off: its name, how much is copied, and how it differs. */
public class BranchSetupScreen extends Screen {
    private static final String[] SIZES = {"Small (3x3 chunks)", "Medium (7x7 chunks)", "Large (11x11 chunks)"};
    private static final String[] WEATHER = {"As normal", "Always clear", "Always storming"};
    private static final String[] DAYLIGHT = {"Day and night", "Always day", "Always night"};
    private static final String[] TWISTS = {"As it is", "Overgrown", "Frozen", "Ruined (desert)", "Machine", "Crystal", "Flooded", "Volcanic"};

    private final BlockPos pos;
    private final String suggested;
    private TextFieldWidget name;
    private int size = 1, weather, daylight, twist;
    private boolean mobs = true;

    public BranchSetupScreen(BlockPos pos, String suggested) {
        super(Text.literal("Split the timeline"));
        this.pos = pos;
        this.suggested = suggested;
    }

    @Override
    protected void init() {
        int x = width / 2 - 100, y = height / 2 - 76;
        String typed = name == null ? suggested : name.getText();
        name = new TextFieldWidget(textRenderer, x, y, 200, 18, Text.literal("Name"));
        name.setMaxLength(48);
        name.setText(typed);
        addDrawableChild(name);
        cycle(x, y + 26, "Snapshot", SIZES, () -> size, v -> size = v);
        cycle(x, y + 50, "Weather", WEATHER, () -> weather, v -> weather = v);
        cycle(x, y + 74, "Daylight", DAYLIGHT, () -> daylight, v -> daylight = v);
        addDrawableChild(ButtonWidget.builder(Text.literal("Mobs: " + (mobs ? "Spawn" : "Don't spawn")), b -> {
            mobs = !mobs;
            b.setMessage(Text.literal("Mobs: " + (mobs ? "Spawn" : "Don't spawn")));
        }).dimensions(x, y + 98, 200, 20).build());
        cycle(x, y + 122, "Twist", TWISTS, () -> twist, v -> twist = v);
        addDrawableChild(ButtonWidget.builder(Text.literal("Split"), b -> {
            ClientPlayNetworking.send(new BranchBlock.CreatePayload(pos, name.getText(), size, weather, daylight, mobs, twist));
            close();
        }).dimensions(x, y + 152, 98, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), b -> close()).dimensions(x + 102, y + 152, 98, 20).build());
    }

    private void cycle(int x, int y, String label, String[] options, java.util.function.IntSupplier get, java.util.function.IntConsumer set) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label + ": " + options[get.getAsInt()]), b -> {
            set.accept((get.getAsInt() + 1) % options.length);
            b.setMessage(Text.literal(label + ": " + options[get.getAsInt()]));
        }).dimensions(x, y, 200, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 100, 0xFF73D9);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("The snapshot is copied exactly now; the rest copies as you explore."),
            width / 2, height / 2 - 89, 0xAAAAAA);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
