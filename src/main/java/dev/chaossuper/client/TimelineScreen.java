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
    private static final int W = 84, H = 20;
    private static Timeline.StatePayload state;
    private final Screen parent;
    private boolean requested;
    private final int[] nx = new int[TimeTravel.ERAS], ny = new int[TimeTravel.ERAS];

    private static final String[] NAMES = {"Present", "Past", "Ruined Future", "Overgrown Future", "Primordial Era", "Machine Future", "Frozen Future",
        "Flooded Future", "Crystal Future", "Volcanic Past", "Golden Age Past"};
    private static final int[] COLORS = {0xFFE680, 0xFFAE4C, 0x72D8FF, 0x66FF70, 0xFF7A2A, 0xB8BCC8, 0xE0F4FF, 0x3A78FF, 0xC066FF, 0xFF4020, 0xFFD933};
    private static final String[] UNLOCK = {"", "", "", "Grow trees from Past saplings and breed animals in the Past",
        "Let creatures fall in the Past (fossils build the record)", "Build robot bodies", "Seal ice and snow into Present Time Capsules",
        "Visit the Frozen Future: then the ice melts", "Transform into Super forms (Chaos energy builds up)",
        "Pour lava in the Primordial Era or the Past", "Trade with villagers in the Past (bring some along!)"};
    private static final int[] PASTS = {TimeTravel.VOLCANIC_ERA, TimeTravel.PAST_ERA, TimeTravel.KINGDOM_ERA};
    private static final int[] FUTURES = {TimeTravel.FUTURE_ERA, TimeTravel.JUNGLE_ERA, TimeTravel.MACHINE_ERA, TimeTravel.FROZEN_ERA, TimeTravel.CRYSTAL_ERA};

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
        int cx = width / 2, cy = height / 2 + 4;
        nx[TimeTravel.PRIMORDIAL_ERA] = cx - 262; ny[TimeTravel.PRIMORDIAL_ERA] = cy;
        for (int i = 0; i < PASTS.length; i++) {
            nx[PASTS[i]] = cx - 150;
            ny[PASTS[i]] = cy + (i - 1) * 54;
        }
        nx[TimeTravel.PRESENT_ERA] = cx - 40; ny[TimeTravel.PRESENT_ERA] = cy;
        for (int i = 0; i < FUTURES.length; i++) {
            nx[FUTURES[i]] = cx + 96;
            ny[FUTURES[i]] = cy + (i - 2) * 46;
        }
        // the Flooded Future branches off the Frozen one (the ice melts)
        nx[TimeTravel.FLOODED_ERA] = cx + 212; ny[TimeTravel.FLOODED_ERA] = ny[TimeTravel.FROZEN_ERA] + 20;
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
        int pr = TimeTravel.PRIMORDIAL_ERA, now = TimeTravel.PRESENT_ERA;
        // Primordial Era branches into the three Pasts
        int split = nx[pr] + W / 2 + 14;
        hLine(ctx, nx[pr] + W / 2, split, ny[pr], dim(COLORS[pr], open(pr)));
        vLine(ctx, split, ny[PASTS[0]], ny[PASTS[2]], 0xFF888888);
        for (int p : PASTS) hLine(ctx, split, nx[p] - W / 2, ny[p], dim(COLORS[p], open(p)));
        // ...which all lead to the Present
        int merge = nx[now] - W / 2 - 14;
        for (int p : PASTS) hLine(ctx, nx[p] + W / 2, merge, ny[p], dim(COLORS[p], open(p)));
        vLine(ctx, merge, ny[PASTS[0]], ny[PASTS[2]], 0xFF888888);
        hLine(ctx, merge, nx[now] - W / 2, ny[now], dim(COLORS[now], true));
        // the Present branches into the Futures
        int trunk = nx[now] + W / 2 + 26;
        hLine(ctx, nx[now] + W / 2, trunk, ny[now], dim(COLORS[now], true));
        vLine(ctx, trunk, ny[FUTURES[0]], ny[FUTURES[FUTURES.length - 1]], 0xFF888888);
        for (int f : FUTURES) hLine(ctx, trunk, nx[f] - W / 2, ny[f], dim(COLORS[f], open(f)));
        // and the Frozen Future melts into the Flooded one
        int fr = TimeTravel.FROZEN_ERA, fl = TimeTravel.FLOODED_ERA, bend = nx[fr] + W / 2 + 12;
        hLine(ctx, nx[fr] + W / 2, bend, ny[fr], dim(COLORS[fl], open(fl)));
        vLine(ctx, bend, ny[fr], ny[fl], dim(COLORS[fl], open(fl)));
        hLine(ctx, bend, nx[fl] - W / 2, ny[fl], dim(COLORS[fl], open(fl)));
        super.render(ctx, mouseX, mouseY, delta);

        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFFF);
        label(ctx, "Click a time to jump there. Lines show what flows into what; hover a locked time to see what opens it.", width / 2, 19, 0xAAAAAA);
        label(ctx, "capsules", split, ny[PASTS[0]] - 16, 0xAA8866);
        label(ctx, "Past: trees, crops, ruins,", merge, ny[PASTS[2]] + 16, 0xCC9955);
        label(ctx, "ore, herds, fossils", merge, ny[PASTS[2]] + 26, 0xCC9955);
        label(ctx, "builds, trees,", trunk, ny[FUTURES[FUTURES.length - 1]] + 16, 0xCCCC88);
        label(ctx, "graves, capsules", trunk, ny[FUTURES[FUTURES.length - 1]] + 26, 0xCCCC88);
        for (int era = 0; era < TimeTravel.ERAS; era++) {
            if (state == null || era >= state.need().length || state.need()[era] == 0) continue;
            int have = state.have()[era], need = state.need()[era];
            boolean ok = have >= need;
            String s = ok ? "open" : need == 1 ? "locked" : have + "/" + need;
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(s), nx[era], ny[era] + H / 2 + 2, ok ? 0x88FF88 : 0xFFAA55);
        }
    }

    private static String shortWhy(int era) {
        return switch (era) {
            case TimeTravel.JUNGLE_ERA -> "plant & breed in the Past";
            case TimeTravel.MACHINE_ERA -> "build robot bodies";
            case TimeTravel.FROZEN_ERA -> "seal ice in Present capsules";
            case TimeTravel.FLOODED_ERA -> "visit the Frozen Future";
            case TimeTravel.CRYSTAL_ERA -> "go Super";
            case TimeTravel.VOLCANIC_ERA -> "pour lava in the Past";
            case TimeTravel.KINGDOM_ERA -> "trade in the Past";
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
