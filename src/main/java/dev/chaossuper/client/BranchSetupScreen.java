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
    private static final String[] SIZES = new String[12];

    static {
        for (int r = 1; r <= 12; r++) SIZES[r - 1] = (r * 2 + 1) + "x" + (r * 2 + 1) + " chunks (" + (r * 2 + 1) * 16 + " blocks)";
    }
    private static final String[] WEATHER = {"As normal", "Always clear", "Always storming"};
    private static final String[] DAYLIGHT = {"Day and night", "Always day", "Always night"};
    private static final String[] TWISTS = {"As it is", "Overgrown", "Frozen", "Ruined (desert)", "Machine", "Crystal", "Flooded", "Volcanic",
        "Floating islands", "Nether-touched", "Mushroom fields", "Cherry grove", "Flat build plot", "Void with a platform"};
    /** Ready-made setups: name, size index, weather, daylight, mobs, twist, machines. */
    private static final Object[][] TEMPLATES = {
        {"Custom", -1, 0, 0, true, 0, false},
        {"Cozy base", 2, 1, 1, false, 0, false},
        {"Build plot", 4, 1, 1, false, 12, false},
        {"Sky island", 3, 1, 0, false, 8, false},
        {"Void studio", 2, 1, 1, false, 13, false},
        {"Spooky hideout", 3, 2, 2, true, 0, false},
        {"Winter lodge", 3, 0, 0, true, 2, false},
        {"Jungle camp", 4, 0, 0, true, 1, false},
        {"Volcano lair", 3, 2, 2, true, 7, false},
        {"Mushroom retreat", 3, 1, 0, false, 10, false},
        {"Cherry garden", 3, 1, 1, false, 11, false},
        {"Nether outpost", 3, 0, 2, true, 9, false},
        {"Robot workshop", 3, 1, 0, false, 4, true},
        {"Crystal sanctum", 2, 1, 2, false, 5, false},
        {"Drowned ruins", 3, 2, 0, true, 6, false},
    };
    private int template;

    private final BlockPos pos;
    private final String suggested;
    private TextFieldWidget name;
    private int size = 2, weather, daylight, twist;
    private boolean mobs = true, machines;

    public BranchSetupScreen(BlockPos pos, String suggested) {
        super(Text.literal("Split the timeline"));
        this.pos = pos;
        this.suggested = suggested;
    }

    @Override
    protected void init() {
        int x = width / 2 - 100, y = height / 2 - 84;
        String typed = name == null ? suggested : name.getText();
        name = new TextFieldWidget(textRenderer, x, y, 200, 18, Text.literal("Name"));
        name.setMaxLength(48);
        name.setText(typed);
        addDrawableChild(name);
        addDrawableChild(ButtonWidget.builder(Text.literal("Template: " + TEMPLATES[template][0]), b -> {
            template = (template + 1) % TEMPLATES.length;
            Object[] t = TEMPLATES[template];
            if ((int) t[1] >= 0) {
                size = (int) t[1];
                weather = (int) t[2];
                daylight = (int) t[3];
                mobs = (boolean) t[4];
                twist = (int) t[5];
                machines = (boolean) t[6];
            }
            clearAndInit();
        }).dimensions(x - 104, y, 100, 20).build());
        cycle(x, y + 26, "Size", SIZES, () -> size, v -> size = v);
        cycle(x, y + 50, "Weather", WEATHER, () -> weather, v -> weather = v);
        cycle(x, y + 74, "Daylight", DAYLIGHT, () -> daylight, v -> daylight = v);
        addDrawableChild(ButtonWidget.builder(Text.literal("Mobs: " + (mobs ? "Spawn" : "Don't spawn")), b -> {
            mobs = !mobs;
            b.setMessage(Text.literal("Mobs: " + (mobs ? "Spawn" : "Don't spawn")));
        }).dimensions(x, y + 98, 200, 20).build());
        cycle(x, y + 122, "Twist", TWISTS, () -> twist, v -> twist = v);
        addDrawableChild(ButtonWidget.builder(Text.literal("Time machines: " + (machines ? "Allowed" : "Blocked")), b -> {
            machines = !machines;
            b.setMessage(Text.literal("Time machines: " + (machines ? "Allowed" : "Blocked")));
        }).dimensions(x, y + 146, 200, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Split"), b -> {
            ClientPlayNetworking.send(new BranchBlock.CreatePayload(pos, name.getText(), size + 1, weather, daylight, mobs, twist, machines));
            close();
        }).dimensions(x, y + 176, 98, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), b -> close()).dimensions(x + 102, y + 176, 98, 20).build());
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
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 108, 0xFF73D9);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("A branch is a private pocket of time, as big as its snapshot."),
            width / 2, height / 2 - 97, 0xAAAAAA);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
