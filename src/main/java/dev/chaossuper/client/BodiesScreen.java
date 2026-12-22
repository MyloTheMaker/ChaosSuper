package dev.chaossuper.client;

import dev.chaossuper.robot.Bodies;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** The Machine menu: all your bodies, wherever they are; click one to jump into it. */
public class BodiesScreen extends Screen {
    private static final int PER_PAGE = 7;
    private final List<Bodies.Entry> bodies;
    private final String current;
    private int page;

    public BodiesScreen(Bodies.BodyListPayload p) {
        super(Text.translatable("screen.chaossuper.bodies"));
        this.bodies = p.bodies();
        this.current = p.current();
    }

    public static void request() {
        if (ClientPlayNetworking.canSend(Bodies.BodyRequestPayload.ID)) ClientPlayNetworking.send(new Bodies.BodyRequestPayload(""));
    }

    private static String dimName(String dim) {
        return switch (dim) {
            case "minecraft:overworld" -> "Overworld";
            case "minecraft:the_nether" -> "Nether";
            case "minecraft:the_end" -> "End";
            case "chaossuper:past" -> "Past";
            case "chaossuper:future" -> "Ruined Future";
            case "chaossuper:overgrown_future" -> "Overgrown Future";
            case "chaossuper:primordial" -> "Primordial Era";
            case "chaossuper:machine_future" -> "Machine Future";
            case "chaossuper:frozen_future" -> "Frozen Future";
            case "chaossuper:flooded_future" -> "Flooded Future";
            case "chaossuper:crystal_future" -> "Crystal Future";
            case "chaossuper:volcanic_past" -> "Volcanic Past";
            case "chaossuper:golden_age_past" -> "Golden Age Past";
            case "chaossuper:dawn_of_time" -> "Dawn of Time";
            case "chaossuper:shattered_present" -> "Shattered Present";
            case "chaossuper:nightfall_present" -> "Nightfall Present";
            case "chaossuper:metal_future" -> "Metal Future";
            default -> dim.substring(dim.indexOf(':') + 1);
        };
    }

    @Override
    protected void init() {
        int pages = Math.max(1, (bodies.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.min(page, pages - 1);
        int x = width / 2 - 150, y = 44;
        for (int i = page * PER_PAGE; i < Math.min(bodies.size(), (page + 1) * PER_PAGE); i++) {
            Bodies.Entry e = bodies.get(i);
            String name = e.name().isEmpty() ? Text.translatable("entity.chaossuper.comet_bot").getString() : e.name();
            Text label = Text.literal(name).formatted(Formatting.AQUA)
                .append(Text.literal("  " + dimName(e.dim()) + " " + e.pos().getX() + ", " + e.pos().getY() + ", " + e.pos().getZ()).formatted(Formatting.GRAY))
                .append(Text.literal("  " + Math.round(e.health() * 100) + "%").formatted(e.health() > 0.5f ? Formatting.GREEN : e.health() > 0.25f
                    ? Formatting.YELLOW : Formatting.RED))
                .append(e.loaded() ? Text.empty() : Text.literal("  (asleep)").formatted(Formatting.DARK_GRAY));
            addDrawableChild(ButtonWidget.builder(label, b -> {
                ClientPlayNetworking.send(new Bodies.BodyRequestPayload(e.id()));
                close();
            }).dimensions(x, y, 300, 20).build());
            y += 24;
        }
        if (pages > 1) {
            addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> {
                page = (page + pages - 1) % pages;
                clearAndInit();
            }).dimensions(width / 2 - 150, height - 30, 40, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> {
                page = (page + 1) % pages;
                clearAndInit();
            }).dimensions(width / 2 + 110, height - 30, 40, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), b -> close()).dimensions(width / 2 - 50, height - 30, 100, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 14, 0x55FFFF);
        Text sub = current.isEmpty() ? Text.translatable("screen.chaossuper.bodies.projection")
            : Text.translatable("screen.chaossuper.bodies.current", current);
        ctx.drawCenteredTextWithShadow(textRenderer, sub, width / 2, 28, 0xAAAAAA);
        if (bodies.isEmpty()) ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("screen.chaossuper.bodies.none"), width / 2, height / 2, 0xAAAAAA);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
