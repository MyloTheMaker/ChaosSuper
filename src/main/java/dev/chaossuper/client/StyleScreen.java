package dev.chaossuper.client;

import dev.chaossuper.sonic.Style;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Your Sonic style: aura colour, speed trail, a name for your Super form, and a victory pose. Everyone sees it. */
public class StyleScreen extends Screen {
    private final Screen parent;
    private int aura, trail, trailColor, pose;
    private TextFieldWidget name;
    private final String startName;

    private static final int[] COLORS = {-1, 0x1E5BFF, 0xFFD21A, 0xE01B1B, 0x5AF0E6, 0xFF6FB5, 0xFF9A2A, 0xC4142F, 0x2BE36B, 0x8E3CFF, 0xFFFFFF, 0x30303C};
    private static final String[] COLOR_NAMES = {"Form's own", "Speed Blue", "Super Gold", "Rival Red", "Psychic Cyan", "Rose Pink", "Fox Orange",
        "Guardian Crimson", "Emerald Green", "Royal Purple", "White", "Shadow Black"};

    public StyleScreen(Screen parent) {
        super(Text.literal("Your Style"));
        this.parent = parent;
        var me = net.minecraft.client.MinecraftClient.getInstance().player;
        Style.Data d = me == null ? Style.Data.DEFAULT : StyleClient.of(me);
        aura = index(d.aura());
        trail = d.trail();
        trailColor = index(d.trailColor());
        pose = d.pose();
        startName = d.formName();
    }

    private static int index(int color) {
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == color) return i;
        return 0;
    }

    private ButtonWidget cycle(int y, String label, String[] names, java.util.function.IntSupplier get, java.util.function.IntConsumer set, String tip) {
        return ButtonWidget.builder(Text.literal(label + ": " + names[get.getAsInt()]), b -> {
            set.accept((get.getAsInt() + (hasShiftDown() ? names.length - 1 : 1)) % names.length);
            b.setMessage(Text.literal(label + ": " + names[get.getAsInt()]));
        }).dimensions(width / 2 - 100, y, 200, 20).tooltip(Tooltip.of(Text.literal(tip + " (Shift-click to go back.)"))).build();
    }

    @Override
    protected void init() {
        int y = height / 2 - 80;
        addDrawableChild(cycle(y, "Aura colour", COLOR_NAMES, () -> aura, v -> aura = v, "The colour of your Super aura and glow."));
        addDrawableChild(cycle(y + 24, "Speed trail", Style.TRAILS, () -> trail, v -> trail = v, "What you leave behind when you run fast."));
        addDrawableChild(cycle(y + 48, "Trail colour", COLOR_NAMES, () -> trailColor, v -> trailColor = v, "The colour of your trail (Form's own: blue, or your form's colour while Super)."));
        addDrawableChild(cycle(y + 72, "Victory pose", Style.POSES, () -> pose, v -> pose = v, "Struck after you transform, or any time with /chaossuper pose."));
        name = new TextFieldWidget(textRenderer, width / 2 - 100, y + 108, 200, 20, Text.literal("Form name"));
        name.setMaxLength(32);
        name.setText(startName);
        name.setPlaceholder(Text.literal("Name your Super form...").formatted(Formatting.DARK_GRAY));
        name.setTooltip(Tooltip.of(Text.literal("Shown when you transform instead of the form's usual name (e.g. \"Ultra Instinct\"). Leave empty for the normal name.")));
        addDrawableChild(name);
        addDrawableChild(ButtonWidget.builder(Text.literal("Save").formatted(Formatting.GOLD), b -> { save(); close(); })
            .dimensions(width / 2 - 100, y + 140, 98, 20).build());
        addDrawableChild(ButtonWidget.builder(ScreenTexts.CANCEL, b -> close()).dimensions(width / 2 + 2, y + 140, 98, 20).build());
    }

    private void save() {
        ClientPlayNetworking.send(new Style.SetPayload(new Style.Data(COLORS[aura], trail, COLORS[trailColor], name.getText(), -1, pose).clean()));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 104, 0xFFD21A);
        int y = height / 2 - 80;
        if (COLORS[aura] >= 0) ctx.fill(width / 2 + 104, y + 4, width / 2 + 116, y + 16, 0xFF000000 | COLORS[aura]);
        if (COLORS[trailColor] >= 0) ctx.fill(width / 2 + 104, y + 52, width / 2 + 116, y + 64, 0xFF000000 | COLORS[trailColor]);
        ctx.drawTextWithShadow(textRenderer, Text.literal("Super form name").formatted(Formatting.GRAY), width / 2 - 100, y + 97, 0xAAAAAA);
    }

    @Override public void close() { client.setScreen(parent); }
}
