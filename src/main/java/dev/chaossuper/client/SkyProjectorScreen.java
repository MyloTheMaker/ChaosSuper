package dev.chaossuper.client;

import dev.chaossuper.level.SkyProjector;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Set up a Sky Projector: preset, colours, a picture, stars and reach. */
public class SkyProjectorScreen extends Screen {
    private final SkyProjector.Entity be;
    private int preset, top, bottom, radius;
    private boolean stars;
    private String picture;

    public SkyProjectorScreen(SkyProjector.Entity be) {
        super(Text.literal("Sky Projector"));
        this.be = be;
        preset = be.preset;
        top = be.top;
        bottom = be.bottom;
        radius = be.radius;
        stars = be.stars;
        picture = be.picture;
    }

    @Override
    protected void init() {
        int cx = width / 2, y = 40;
        addDrawableChild(ButtonWidget.builder(Text.literal("Sky: " + SkyProjector.PRESETS[preset]), b -> {
            preset = (preset + 1) % SkyProjector.PRESETS.length;
            if (preset != 0 && preset != SkyProjector.PICTURE) { top = SkyProjector.COLORS[preset][0]; bottom = SkyProjector.COLORS[preset][1]; }
            clearAndInit();
        }).dimensions(cx - 100, y, 200, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Top colour"), b -> client.setScreen(new ColorPickerScreen(this, "sky top", top, false, c -> { top = c; preset = preset == SkyProjector.PICTURE ? preset : 0; })))
            .dimensions(cx - 100, y + 24, 98, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Horizon colour"), b -> client.setScreen(new ColorPickerScreen(this, "sky horizon", bottom, false, c -> { bottom = c; preset = preset == SkyProjector.PICTURE ? preset : 0; })))
            .dimensions(cx + 2, y + 24, 98, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Stars: " + (stars ? "on" : "off")), b -> { stars = !stars; clearAndInit(); })
            .dimensions(cx - 100, y + 48, 98, 20).build());
        addDrawableChild(new SliderWidget(cx + 2, y + 48, 98, 20, Text.literal("Reach: " + radius), (radius - 4) / 252.0) {
            @Override protected void updateMessage() { setMessage(Text.literal("Reach: " + radius)); }
            @Override protected void applyValue() { radius = 4 + (int) Math.round(value * 252); }
        });
        TextFieldWidget pic = new TextFieldWidget(textRenderer, cx - 100, y + 76, 200, 18, Text.literal("Picture"));
        pic.setMaxLength(64);
        pic.setText(picture);
        pic.setPlaceholder(Text.literal("picture file name (for Sky: Picture)").formatted(Formatting.DARK_GRAY));
        pic.setChangedListener(s -> picture = s);
        pic.setTooltip(Tooltip.of(Text.literal("A PNG in config/chaossuper/skies, wrapped all the way round (equirectangular panoramas work best). "
            + "Everyone who should see it needs the same file; anyone without it sees the colours instead.")));
        addDrawableChild(pic);
        addDrawableChild(ButtonWidget.builder(Text.literal("Open skies folder"), b -> {
            var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("chaossuper/skies");
            try { java.nio.file.Files.createDirectories(dir); } catch (Exception ignored) {}
            net.minecraft.util.Util.getOperatingSystem().open(dir.toFile());
        }).dimensions(cx - 100, y + 98, 200, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Save").formatted(Formatting.GREEN), b -> {
            var n = new net.minecraft.nbt.NbtCompound();
            n.putInt("Preset", preset);
            n.putInt("Top", top);
            n.putInt("Bottom", bottom);
            n.putInt("Radius", radius);
            n.putBoolean("Stars", stars);
            n.putString("Picture", picture.trim());
            ClientPlayNetworking.send(new SkyProjector.SetPayload(be.getPos(), n));
            close();
        }).dimensions(cx - 100, y + 126, 98, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), b -> close()).dimensions(cx + 2, y + 126, 98, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("SKY PROJECTOR").formatted(Formatting.AQUA, Formatting.BOLD), width / 2, 14, 0xFFFFFF);
        // a preview of the gradient
        int x0 = width / 2 + 110, y0 = 40, h = 106;
        for (int i = 0; i < h; i++) {
            float k = (float) Math.pow(Math.min(1, i / (h * 0.5f)), 1.6);
            int r = (int) net.minecraft.util.math.MathHelper.lerp(k, top >> 16 & 255, bottom >> 16 & 255);
            int g = (int) net.minecraft.util.math.MathHelper.lerp(k, top >> 8 & 255, bottom >> 8 & 255);
            int b = (int) net.minecraft.util.math.MathHelper.lerp(k, top & 255, bottom & 255);
            ctx.fill(x0, y0 + i, x0 + 50, y0 + i + 1, 0xFF000000 | r << 16 | g << 8 | b);
        }
    }
}
