package dev.chaossuper.client;

import dev.chaossuper.time.TimeTravel;
import dev.chaossuper.time.Timeline;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * The time-jump page: the timeline drawn as a map. Primordial Era, Past and Present run left to right, then the line
 * branches into the four Futures. Lines show what flows into what; locked times show what opens them.
 */
public class TimelineScreen extends Screen {
    private static final int W = 92, H = 20;
    private static Timeline.StatePayload state;
    private final Screen parent;
    private boolean requested;
    private final int[] nx = new int[TimeTravel.ERAS], ny = new int[TimeTravel.ERAS];

    private static final String[] NAMES = {"Present", "Past", "Ruined Future", "Overgrown Future", "Primordial Era", "Machine Future", "Frozen Future"};
    private static final int[] COLORS = {0xFFE680, 0xFFAE4C, 0x72D8FF, 0x66FF70, 0xFF7A2A, 0xB8BCC8, 0xE0F4FF};
    private static final String[] UNLOCK = {"", "", "", "Grow trees from Past saplings and breed animals in the Past",
        "Let creatures fall in the Past (fossils build the record)", "Build robot bodies", "Seal ice and snow into Present Time Capsules"};

    public TimelineScreen(Screen parent) {
        super(Text.literal("Timeline"));
        this.parent = parent;
    }

    public static void receive(Timeline.StatePayload p) {
        state = p;
        if (MinecraftClient.getInstance().currentScreen instanceof TimelineScreen s) s.clearAndInit();
    }

    private static boolean open(int era) {
        return state == null || state.need()[era] == 0 || state.have()[era] >= state.need()[era];
    }

    private int here() {
        return client == null || client.world == null ? -1 : TimeTravel.eraOf(client.world.getRegistryKey());
    }

    private void layout() {
        int cx = width / 2, cy = height / 2 + 6;
        nx[TimeTravel.PRIMORDIAL_ERA] = cx - 250; ny[TimeTravel.PRIMORDIAL_ERA] = cy;
        nx[TimeTravel.PAST_ERA] = cx - 140; ny[TimeTravel.PAST_ERA] = cy;
        nx[TimeTravel.PRESENT_ERA] = cx - 30; ny[TimeTravel.PRESENT_ERA] = cy;
        int[] futures = {TimeTravel.FUTURE_ERA, TimeTravel.JUNGLE_ERA, TimeTravel.MACHINE_ERA, TimeTravel.FROZEN_ERA};
        for (int i = 0; i < futures.length; i++) {
            nx[futures[i]] = cx + 120;
            ny[futures[i]] = cy - 81 + i * 54;
        }
    }

    @Override
    protected void init() {
        layout();
        int here = here();
        for (int era = 0; era < TimeTravel.ERAS; era++) {
            int e = era;
            boolean ok = open(era);
            Text label = Text.literal(NAMES[era]).formatted(era == here ? Formatting.YELLOW : ok ? Formatting.WHITE : Formatting.DARK_GRAY);
            ButtonWidget b = ButtonWidget.builder(label, btn -> {
                ClientPlayNetworking.send(new TimeTravel.TimeJumpPayload(e));
                client.setScreen(null);
            }).dimensions(nx[era] - W / 2, ny[era] - H / 2, W, H).build();
            b.active = ok && era != here;
            if (!ok) b.setTooltip(Tooltip.of(Text.literal("Locked: " + UNLOCK[era])));
            else if (era == here) b.setTooltip(Tooltip.of(Text.literal("You are here")));
            addDrawableChild(b);
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> close()).dimensions(width / 2 - 50, height - 26, 100, 20).build());
        if (!requested && ClientPlayNetworking.canSend(Timeline.RequestPayload.ID)) {
            requested = true;
            ClientPlayNetworking.send(new Timeline.RequestPayload(false));
        }
    }

    private static int dim(int rgb, boolean lit) {
        if (lit) return 0xFF000000 | rgb;
        return 0xFF555555;
    }

    private void hLine(DrawContext ctx, int x1, int x2, int y, int c) {
        ctx.fill(Math.min(x1, x2), y - 1, Math.max(x1, x2), y + 1, c);
    }

    private void vLine(DrawContext ctx, int x, int y1, int y2, int c) {
        ctx.fill(x - 1, Math.min(y1, y2), x + 1, Math.max(y1, y2) + 1, c);
    }

    private void label(DrawContext ctx, String s, int x, int y, int c) {
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(s), x, y, c);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        layout();
        // the lines first, under the buttons
        int pr = TimeTravel.PRIMORDIAL_ERA, pa = TimeTravel.PAST_ERA, now = TimeTravel.PRESENT_ERA;
        hLine(ctx, nx[pr] + W / 2, nx[pa] - W / 2, ny[pr], dim(COLORS[pr], open(pr)));
        hLine(ctx, nx[pa] + W / 2, nx[now] - W / 2, ny[pa], dim(COLORS[pa], true));
        int trunk = nx[now] + W / 2 + 40;
        hLine(ctx, nx[now] + W / 2, trunk, ny[now], dim(COLORS[now], true));
        int[] futures = {TimeTravel.FUTURE_ERA, TimeTravel.JUNGLE_ERA, TimeTravel.MACHINE_ERA, TimeTravel.FROZEN_ERA};
        vLine(ctx, trunk, ny[futures[0]], ny[futures[3]], 0xFF888888);
        for (int f : futures) hLine(ctx, trunk, nx[f] - W / 2, ny[f], dim(COLORS[f], open(f)));
        super.render(ctx, mouseX, mouseY, delta);

        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 10, 0xFFFFFF);
        label(ctx, "Click a time to jump there. The line shows what flows into what.", width / 2, 22, 0xAAAAAA);
        // what each link carries
        label(ctx, "capsules", (nx[pr] + nx[pa]) / 2, ny[pr] - 14, 0xAA8866);
        label(ctx, "trees, crops, ruins,", (nx[pa] + nx[now]) / 2, ny[pa] + 14, 0xCC9955);
        label(ctx, "ore, herds, fossils", (nx[pa] + nx[now]) / 2, ny[pa] + 24, 0xCC9955);
        label(ctx, "builds, trees,", trunk - 2, ny[now] + 14, 0xCCCC88);
        label(ctx, "graves, capsules", trunk - 2, ny[now] + 24, 0xCCCC88);
        // what decides (or opens) each branch
        for (int era = 0; era < TimeTravel.ERAS; era++) {
            if (state == null || state.need()[era] == 0) continue;
            int have = state.have()[era], need = state.need()[era];
            boolean ok = have >= need;
            String s = ok ? "unlocked" : have + "/" + need;
            int x = nx[era], y = ny[era] + H / 2 + 3;
            if (era == TimeTravel.PRIMORDIAL_ERA) label(ctx, s, x, y, ok ? 0x88FF88 : 0xFFAA55);
            else ctx.drawTextWithShadow(textRenderer, Text.literal(s), x + W / 2 + 4, ny[era] - 4, ok ? 0x88FF88 : 0xFFAA55);
            if (!ok) {
                if (era == TimeTravel.PRIMORDIAL_ERA) label(ctx, "fossils in the Past", x, y + 10, 0x888888);
                else ctx.drawTextWithShadow(textRenderer, Text.literal(shortWhy(era)), x - W / 2, ny[era] + H / 2 + 2, 0x888888);
            }
        }
        ctx.drawTextWithShadow(textRenderer, Text.literal("default"), nx[TimeTravel.FUTURE_ERA] + W / 2 + 4, ny[TimeTravel.FUTURE_ERA] - 4, 0x888888);
    }

    private static String shortWhy(int era) {
        return switch (era) {
            case TimeTravel.JUNGLE_ERA -> "plant & breed in the Past";
            case TimeTravel.MACHINE_ERA -> "build robot bodies";
            case TimeTravel.FROZEN_ERA -> "seal ice in Present capsules";
            default -> "";
        };
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
