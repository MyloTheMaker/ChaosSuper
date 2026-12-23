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
    private static final int W = 80, H = 20;
    static Timeline.StatePayload state;
    private final Screen parent;
    private boolean requested;
    /** Branch buttons: centre x, top y, parent era (for drawing their lines). */
    private final java.util.List<int[]> branchButtons = new java.util.ArrayList<>();
    private final int[] nx = new int[TimeTravel.ERAS], ny = new int[TimeTravel.ERAS];

    static final String[] NAMES = {"Present", "Past", "Ruined Future", "Overgrown Future", "Primordial Era", "Machine Future", "Frozen Future",
        "Flooded Future", "Crystal Future", "Volcanic Past", "Golden Age Past", "Dawn of Time", "Shattered Present", "Nightfall Present", "Metal Future"};
    static final int[] COLORS = {0xFFE680, 0xFFAE4C, 0x72D8FF, 0x66FF70, 0xFF7A2A, 0xB8BCC8, 0xE0F4FF, 0x3A78FF, 0xC066FF, 0xFF4020, 0xFFD933, 0x8C26E6, 0xF2F299, 0x404D99, 0x8C99B3};
    private static final String[] UNLOCK = {"", "", "", "Grow trees from Past saplings and breed animals in the Past",
        "Let creatures fall in the Past (fossils build the record)", "Build robot bodies", "Seal ice and snow into Present Time Capsules",
        "Visit the Frozen Future: then the ice melts", "Transform into Super forms (Chaos energy builds up)",
        "Pour lava in the Primordial Era or the Past", "Trade with villagers in the Past (bring some along!)",
        "Visit the Primordial Era three times", "Visit the Crystal Future: then Chaos energy shatters the Present", "Let ten nights pass in the Present",
        "Time-travel while infected with the Metal Virus (the warp burns it out of you, but a trace gets through)"};
    private static final int[] PASTS = {TimeTravel.VOLCANIC_ERA, TimeTravel.PAST_ERA, TimeTravel.KINGDOM_ERA};
    private static final int[] FUTURES = {TimeTravel.FUTURE_ERA, TimeTravel.JUNGLE_ERA, TimeTravel.MACHINE_ERA, TimeTravel.FROZEN_ERA, TimeTravel.CRYSTAL_ERA, TimeTravel.METAL_ERA};

    public TimelineScreen(Screen parent) {
        super(Text.literal("Timeline"));
        this.parent = parent;
    }

    public static void receive(Timeline.StatePayload p) {
        state = p;
        if (MinecraftClient.getInstance().currentScreen instanceof TimelineScreen s) s.clearAndInit();
    }

    private final java.util.Map<Integer, Integer> bx = new java.util.HashMap<>(), by = new java.util.HashMap<>();

    /** A branch's parent era (client side, from the last timeline state). */
    private static int parentOf(int era) {
        if (state == null) return -1;
        for (int i = 0; i < state.branchIds().length; i++) if (TimeTravel.BRANCH_BASE + state.branchIds()[i] == era) return state.branchParents()[i];
        return -1;
    }

    private static int rootOf(int era) {
        for (int i = 0; i < 64 && era >= TimeTravel.BRANCH_BASE; i++) era = parentOf(era);
        return era;
    }

    /** Which column a fixed time sits in (0 Dawn, 1 Primordial, 2 pasts, 3 presents, 4 futures, 5 Flooded). */
    private static int column(int era) {
        if (era == TimeTravel.DAWN_ERA) return 0;
        if (era == TimeTravel.PRIMORDIAL_ERA) return 1;
        if (era == TimeTravel.PRESENT_ERA || era == TimeTravel.SHATTERED_ERA || era == TimeTravel.NIGHTFALL_ERA) return 3;
        if (era == TimeTravel.FLOODED_ERA) return 5;
        for (int p : PASTS) if (p == era) return 2;
        return 4;
    }

    private int columnBottom(int col) {
        return switch (col) {
            case 0 -> ny[TimeTravel.DAWN_ERA] + H / 2 + 10;
            case 1 -> ny[TimeTravel.PRIMORDIAL_ERA] + H / 2 + 10;
            case 2 -> ny[PASTS[PASTS.length - 1]] + H / 2 + 10;
            case 3 -> ny[TimeTravel.NIGHTFALL_ERA] + H / 2 + 10;
            case 5 -> ny[TimeTravel.FLOODED_ERA] + H / 2 + 10;
            default -> ny[FUTURES[FUTURES.length - 1]] + H / 2 + 30;
        };
    }

    private static boolean open(int era) {
        return state == null || state.need()[era] == 0 || state.have()[era] >= state.need()[era];
    }

    private int here() {
        return client == null || client.world == null ? -1 : TimeTravel.eraOf(client.world.getRegistryKey());
    }

    /** Six columns spread over the screen: Dawn, Primordial, the Pasts, the Presents, the Futures, the Flooded Future. */
    private int colX(int col) {
        int margin = 6, step = Math.max(W + 10, (width - 2 * margin - W) / 5);
        return margin + W / 2 + col * step + Math.max(0, (width - 2 * margin - W - 5 * step) / 2);
    }

    private void layout() {
        int cy = height / 2 + 4;
        nx[TimeTravel.DAWN_ERA] = colX(0); ny[TimeTravel.DAWN_ERA] = cy;
        nx[TimeTravel.PRIMORDIAL_ERA] = colX(1); ny[TimeTravel.PRIMORDIAL_ERA] = cy;
        for (int i = 0; i < PASTS.length; i++) {
            nx[PASTS[i]] = colX(2);
            ny[PASTS[i]] = cy + (i - 1) * 54;
        }
        nx[TimeTravel.PRESENT_ERA] = colX(3); ny[TimeTravel.PRESENT_ERA] = cy;
        nx[TimeTravel.SHATTERED_ERA] = colX(3); ny[TimeTravel.SHATTERED_ERA] = cy - 62;
        nx[TimeTravel.NIGHTFALL_ERA] = colX(3); ny[TimeTravel.NIGHTFALL_ERA] = cy + 62;
        for (int i = 0; i < FUTURES.length; i++) {
            nx[FUTURES[i]] = colX(4);
            ny[FUTURES[i]] = cy + (int) Math.round((i - (FUTURES.length - 1) / 2.0) * 40);
        }
        // the Flooded Future branches off the Frozen one (the ice melts)
        nx[TimeTravel.FLOODED_ERA] = colX(5); ny[TimeTravel.FLOODED_ERA] = ny[TimeTravel.FROZEN_ERA] + 20;
    }

    /** In a shard, the timeline is that shard's own: its Past, Present and Future. */
    private int shard = -1;

    private void initShard(int here) {
        shard = (here - dev.chaossuper.multiverse.Shatterverse.ERA_BASE) / 3;
        var sh = dev.chaossuper.multiverse.Shatterverse.Shard.values()[shard];
        String[] names = {"Past", "Present", "Future"};
        for (int t = 0; t < 3; t++) {
            int era = sh.era(t);
            boolean near = TimeTravel.adjacent(here, era, e -> -1);
            ButtonWidget b = ButtonWidget.builder(Text.literal(names[t]).formatted(era == here ? Formatting.YELLOW : sh.color), btn -> {
                ClientPlayNetworking.send(new TimeTravel.TimeJumpPayload(era));
                client.setScreen(null);
            }).dimensions(width / 2 + (t - 1) * (W + 40) - W / 2, height / 2 - H / 2, W, H).build();
            b.active = near;
            b.setTooltip(Tooltip.of(Text.literal(era == here ? "You are here" : near ? "This shard's " + names[t].toLowerCase()
                : "Too far: you can only jump one step along the timeline")));
            addDrawableChild(b);
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> close()).dimensions(width / 2 - 50, height - 26, 100, 20).build());
    }

    @Override
    protected void init() {
        int hereEra = here();
        shard = -1;
        if (dev.chaossuper.multiverse.Shatterverse.isShardEra(hereEra)) {
            initShard(hereEra);
            return;
        }
        branchButtons.clear();
        bx.clear();
        by.clear();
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
            boolean near = here >= 0 && TimeTravel.adjacent(here, era, TimelineScreen::parentOf);
            b.active = ok && near;
            if (!ok) b.setTooltip(Tooltip.of(Text.literal("Locked: " + UNLOCK[era])));
            else if (era == here) b.setTooltip(Tooltip.of(Text.literal("You are here")));
            else if (!near) b.setTooltip(Tooltip.of(Text.literal("Too far: you can only jump one step along the timeline")));
            addDrawableChild(b);
        }
        // player-made branches sit in the timeline where they belong: in the same column as the time they split
        // from, stacked under it, each tied back to its parent
        if (state != null) {
            java.util.Map<Integer, Integer> stacked = new java.util.HashMap<>();
            for (int i = 0; i < state.branchIds().length; i++) {
                int era = TimeTravel.BRANCH_BASE + state.branchIds()[i];
                int root = rootOf(era);
                if (root < 0 || root >= TimeTravel.ERAS) continue;
                int col = column(root), k = stacked.merge(col, 1, Integer::sum) - 1;
                int top = columnBottom(col) + 12, perCol = Math.max(1, (height - 34 - top) / (H + 4));
                int x = nx[root] + (k / perCol) * (W + 6), y = top + (k % perCol) * (H + 4);
                bx.put(era, x);
                by.put(era, y + H / 2);
                String name = state.branchNames().get(i);
                boolean near = here >= 0 && TimeTravel.adjacent(here, era, TimelineScreen::parentOf);
                ButtonWidget b = ButtonWidget.builder(Text.literal(textRenderer.trimToWidth(name, W - 8)).formatted(era == here ? Formatting.YELLOW
                    : Formatting.LIGHT_PURPLE), btn -> {
                    ClientPlayNetworking.send(new TimeTravel.TimeJumpPayload(era));
                    client.setScreen(null);
                }).dimensions(x - W / 2, y, W, H).build();
                b.active = near;
                b.setTooltip(Tooltip.of(Text.literal(name + (era == here ? "\nYou are here" : near ? "" : "\nToo far: jump one step at a time"))));
                addDrawableChild(b);
                branchButtons.add(new int[]{x, y + H / 2, state.branchParents()[i], era});
            }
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

    private void dashH(DrawContext ctx, int x1, int x2, int y) {
        for (int x = Math.min(x1, x2); x < Math.max(x1, x2); x += 4) ctx.fill(x, y - 1, x + 2, y + 1, 0xFFFF73D9);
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
        if (shard >= 0) {
            var sh = dev.chaossuper.multiverse.Shatterverse.Shard.values()[shard];
            Integer c = sh.color.getColorValue();
            hLine(ctx, width / 2 - (W + 40) - W / 2, width / 2 + (W + 40) + W / 2, height / 2, 0xFF000000 | (c == null ? 0xAAAAAA : c));
            super.render(ctx, mouseX, mouseY, delta);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Timeline of the ").append(sh.title()), width / 2, 8, 0xFFFFFF);
            label(ctx, "Every shard has a timeline of its own. Jump one step at a time; a Prism Shard takes you to the next shard.",
                width / 2, 19, 0xAAAAAA);
            return;
        }
        layout();
        int pr = TimeTravel.PRIMORDIAL_ERA, now = TimeTravel.PRESENT_ERA, dawn = TimeTravel.DAWN_ERA;
        hLine(ctx, nx[dawn] + W / 2, nx[pr] - W / 2, ny[dawn], dim(COLORS[dawn], open(dawn)));
        // the alternate Presents sit beside the Present, a step sideways
        for (int alt : new int[]{TimeTravel.SHATTERED_ERA, TimeTravel.NIGHTFALL_ERA}) {
            vLine(ctx, nx[now], ny[alt] + (ny[alt] < ny[now] ? H / 2 : -H / 2), ny[now] + (ny[alt] < ny[now] ? -H / 2 : H / 2), dim(COLORS[alt], open(alt)));
        }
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
        // dotted lines from each branch back to the time it split from, running down the left of the column
        for (int[] b : branchButtons) {
            int pe = b[2], px, py;
            if (pe >= TimeTravel.BRANCH_BASE) {
                if (!bx.containsKey(pe)) continue;
                px = bx.get(pe);
                py = by.get(pe);
            } else if (pe >= 0 && pe < TimeTravel.ERAS) {
                px = nx[pe];
                py = ny[pe];
            } else continue;
            int lane = Math.min(px, b[0]) - W / 2 - 5;
            dashH(ctx, lane, px - W / 2, py);
            for (int y = Math.min(py, b[1]); y < Math.max(py, b[1]); y += 4) ctx.fill(lane - 1, y, lane + 1, y + 2, 0xFFFF73D9);
            dashH(ctx, lane, b[0] - W / 2, b[1]);
        }
        super.render(ctx, mouseX, mouseY, delta);

        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFFF);
        label(ctx, "Jump one step at a time along the lines. Hover a time to see what opens it.", width / 2, 19, 0xAAAAAA);
        if (client != null && client.player != null) {
            int stones = 0;
            for (int i = 0; i < client.player.getInventory().size(); i++) {
                var st = client.player.getInventory().getStack(i);
                if (st.getItem() instanceof dev.chaossuper.item.GemItem g && g.kind == dev.chaossuper.item.GemItem.Kind.TIME) stones += st.getCount();
            }
            label(ctx, "Time Stones carried: " + stones + (stones >= 7 ? " (no time limit)" : stones == 0 ? " (you can't jump)" : " (" + stones * 3 + " min per trip)"),
                width / 2, 29, stones == 0 ? 0xFF6666 : 0x88DDFF);
        }
        label(ctx, "capsules", split, ny[PASTS[0]] - 16, 0xAA8866);
        label(ctx, "Past: trees, crops, ruins,", merge, ny[PASTS[0]] - 40, 0xCC9955);
        label(ctx, "ore, herds, fossils", merge, ny[PASTS[0]] - 30, 0xCC9955);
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
            case TimeTravel.METAL_ERA -> "travel while infected";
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
