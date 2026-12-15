package dev.chaossuper.client;

import dev.chaossuper.movie.Movie;
import dev.chaossuper.robot.CometBotEntity;
import dev.chaossuper.robot.RobotDesign;
import dev.chaossuper.robot.RobotWorkshop;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CheckboxWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

/**
 * The Robot Workshop: a live 3D preview (drag to turn it), a part picker for each slot, a colour for each part group
 * (click a swatch to cycle the palette, or type any hex colour), and an optional Minecraft skin.
 */
public class RobotWorkshopScreen extends Screen {
    private static final int[] PALETTE = {0xE8742A, 0x3A3F4A, 0xF2C230, 0xA8ACB4, 0x3FE6FF, 0xC9CED6, 0x23252B, 0xE02020,
        0x2E6BE6, 0x35B34A, 0x8A3FD1, 0xF5F5F5, 0x111114, 0xFF6FB5, 0x7A4A2A, 0x16C7A0};

    private final BlockPos pos;
    private final boolean editing;
    private final RobotDesign design;
    private CometBotEntity preview;
    private final TextFieldWidget[] hex = new TextFieldWidget[8];
    private TextFieldWidget skinField;
    private float spin = 200f;
    private boolean dragging;
    private double lastMouseX;
    private int left, top;

    public RobotWorkshopScreen(BlockPos pos, NbtCompound held) {
        super(Text.translatable("gui.chaossuper.workshop"));
        this.pos = pos;
        this.editing = held != null;
        this.design = held != null ? RobotDesign.fromNbt(held) : new RobotDesign();
    }

    @Override
    protected void init() {
        int w = 360, h = 226;
        left = (width - w) / 2;
        top = Math.max(4, (height - h) / 2);
        if (client != null && client.world != null && preview == null) preview = Movie.COMET_BOT.create(client.world);
        // parts
        int px = left + 122, py = top + 22;
        for (int s = 0; s < RobotDesign.SLOTS.length; s++) {
            final int slot = s;
            int y = py + s * 20;
            addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> cycle(slot, -1)).dimensions(px + 44, y, 14, 16).build());
            addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> cycle(slot, 1)).dimensions(px + 116, y, 14, 16).build());
        }
        // skin
        int sy = py + 5 * 20 + 6;
        skinField = new TextFieldWidget(textRenderer, px, sy + 12, 130, 16, Text.translatable("gui.chaossuper.workshop.skin"));
        skinField.setMaxLength(16);
        skinField.setText(design.skin);
        skinField.setPlaceholder(Text.translatable("gui.chaossuper.workshop.skin_hint").formatted(Formatting.DARK_GRAY));
        skinField.setChangedListener(t -> {
            design.skin = t.replaceAll("[^A-Za-z0-9_]", "");
            refresh();
        });
        addDrawableChild(skinField);
        addDrawableChild(CheckboxWidget.builder(Text.translatable("gui.chaossuper.workshop.use_skin"), textRenderer).pos(px, sy + 32)
            .checked(design.useSkin).callback((c, on) -> {
                design.useSkin = on;
                refresh();
            }).build());
        // colours
        int cx = left + 262, cy = top + 22;
        for (int c = 0; c < 8; c++) {
            final int ch = c;
            int y = cy + c * 20;
            addDrawableChild(ButtonWidget.builder(Text.empty(), b -> cycleColor(ch)).dimensions(cx + 44, y, 16, 16).build());
            TextFieldWidget f = new TextFieldWidget(textRenderer, cx + 63, y, 34, 16, Text.empty());
            f.setMaxLength(6);
            f.setText(String.format("%06X", design.colors[c]));
            f.setChangedListener(t -> {
                if (t.matches("[0-9A-Fa-f]{6}")) {
                    design.colors[ch] = Integer.parseInt(t, 16);
                    refresh();
                }
            });
            hex[c] = f;
            addDrawableChild(f);
        }
        // actions
        int by = top + h - 24;
        addDrawableChild(ButtonWidget.builder(Text.translatable(editing ? "gui.chaossuper.workshop.save" : "gui.chaossuper.workshop.build"), b -> send())
            .dimensions(left + 122, by, 130, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.chaossuper.workshop.random"), b -> randomize())
            .dimensions(left + 262, by, 46, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.chaossuper.workshop.reset"), b -> reset())
            .dimensions(left + 312, by, 46, 20).build());
        refresh();
    }

    private void cycle(int slot, int dir) {
        int n = RobotDesign.PARTS[slot].length;
        design.parts[slot] = Math.floorMod(design.parts[slot] + dir, n);
        refresh();
    }

    private void cycleColor(int ch) {
        int idx = 0;
        for (int i = 0; i < PALETTE.length; i++) if (PALETTE[i] == design.colors[ch]) idx = i + 1;
        design.colors[ch] = PALETTE[idx % PALETTE.length];
        hex[ch].setText(String.format("%06X", design.colors[ch]));
        refresh();
    }

    private void randomize() {
        java.util.Random r = new java.util.Random();
        for (int s = 0; s < design.parts.length; s++) design.parts[s] = r.nextInt(RobotDesign.PARTS[s].length);
        for (int c = 0; c < 8; c++) {
            design.colors[c] = PALETTE[r.nextInt(PALETTE.length)];
            hex[c].setText(String.format("%06X", design.colors[c]));
        }
        refresh();
    }

    private void reset() {
        RobotDesign d = new RobotDesign();
        System.arraycopy(d.parts, 0, design.parts, 0, d.parts.length);
        System.arraycopy(d.colors, 0, design.colors, 0, d.colors.length);
        for (int c = 0; c < 8; c++) hex[c].setText(String.format("%06X", design.colors[c]));
        refresh();
    }

    private void refresh() {
        if (preview != null) preview.setDesign(design.copy());
    }

    private void send() {
        ClientPlayNetworking.send(new RobotWorkshop.WorkshopPayload(pos, design.toNbt(), editing ? RobotWorkshop.SAVE : RobotWorkshop.BUILD));
        close();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int w = 360, h = 226;
        ctx.drawCenteredTextWithShadow(textRenderer, title, left + w / 2, top + 6, 0xFFFFFF);
        // preview
        ctx.fill(left, top + 20, left + 116, top + h - 4, 0xC0101018);
        ctx.drawBorder(left, top + 20, 116, h - 24, 0xFF4A4A60);
        if (preview != null) {
            if (!dragging) spin += delta * 0.6f;
            preview.age = (int) (System.currentTimeMillis() / 50);
            preview.bodyYaw = preview.prevBodyYaw = spin;
            preview.setYaw(spin);
            preview.headYaw = preview.prevHeadYaw = spin;
            preview.setPitch(0);
            InventoryScreen.drawEntity(ctx, left + 4, top + 26, left + 112, top + h - 30, 44, 0.0625f, left + 58, top + 80, preview);
        }
        ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("gui.chaossuper.workshop.drag").formatted(Formatting.DARK_GRAY),
            left + 58, top + h - 16, 0x808080);
        // part names
        int px = left + 122, py = top + 22;
        for (int s = 0; s < RobotDesign.SLOTS.length; s++) {
            int y = py + s * 20;
            ctx.drawTextWithShadow(textRenderer, Text.translatable("slot.chaossuper." + RobotDesign.SLOTS[s]), px, y + 4, 0xB0B0C0);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("part.chaossuper." + RobotDesign.SLOTS[s] + "." + design.partName(s)),
                px + 87, y + 4, 0xFFFFFF);
        }
        ctx.drawTextWithShadow(textRenderer, Text.translatable("gui.chaossuper.workshop.skin"), px, py + 5 * 20 + 6, 0xB0B0C0);
        // colour channels and swatches
        int cx = left + 262, cy = top + 22;
        for (int c = 0; c < 8; c++) {
            int y = cy + c * 20;
            ctx.drawTextWithShadow(textRenderer, Text.translatable("channel.chaossuper." + RobotDesign.CHANNELS[c]), cx, y + 4, 0xB0B0C0);
            ctx.fill(cx + 47, y + 3, cx + 57, y + 13, 0xFF000000 | design.colors[c]);
        }
        if (!editing) {
            var cfg = dev.chaossuper.config.Config.get().robots;
            ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("gui.chaossuper.workshop.cost_line", cfg.costIronIngots, cfg.costRedstone,
                cfg.costChaosShards).formatted(Formatting.GRAY), left + 187, top + h - 36, 0xA0A0A0);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mouseX >= left && mouseX < left + 116 && mouseY >= top + 20 && mouseY < top + 222) {
            dragging = true;
            lastMouseX = mouseX;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (dragging) {
            spin += (float) (mouseX - lastMouseX) * 2.5f;
            lastMouseX = mouseX;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
