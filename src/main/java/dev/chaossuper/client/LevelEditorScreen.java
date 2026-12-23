package dev.chaossuper.client;

import dev.chaossuper.level.Levels;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * The 2D Level Editor: paint a side-on level on a tile grid, then Build it. It's built into the world in front of
 * you, running off to your right (three blocks deep), and saved as a 2D level for the Level Select screen.
 * Left-click paints, right-click erases, scroll moves along the level.
 */
public class LevelEditorScreen extends Screen {
    private record Tile(char c, String name, int color) {}

    private static final Tile[] TILES = {
        new Tile('G', "Ground", 0xFF4CAF50), new Tile('B', "Block", 0xFF8D6E63), new Tile('S', "Spikes", 0xFFB0BEC5),
        new Tile('y', "Yellow spring", 0xFFFFEB3B), new Tile('r', "Red spring", 0xFFF44336), new Tile('d', "Dash panel (right)", 0xFF29B6F6),
        new Tile('l', "Dash panel (left)", 0xFF0288D1), new Tile('u', "Updraft fan", 0xFF80DEEA), new Tile('o', "Ring", 0xFFFFC107),
        new Tile('M', "Ring monitor", 0xFF9E9E9E), new Tile('m', "Motobug", 0xFFE53935), new Tile('P', "Start", 0xFF2196F3),
        new Tile('F', "Goal", 0xFFFFD54F),
    };
    private static final String[] THEMES = {"Green Hill", "Chemical", "Casino", "Ice Cap", "Desert"};

    static final int W = 128, H = 18;
    private static char[][] grid;
    private static String name = "My Level";
    private static int theme, tool, scroll;

    private final Screen parent;
    private TextFieldWidget nameField;
    private static final int CELL = 10;

    public LevelEditorScreen(Screen parent) {
        super(Text.literal("2D Level Editor"));
        this.parent = parent;
        if (grid == null) reset();
    }

    private static void reset() {
        grid = new char[H][W];
        for (char[] row : grid) java.util.Arrays.fill(row, '.');
        for (int c = 0; c < W; c++) { grid[H - 1][c] = 'G'; grid[H - 2][c] = 'G'; }
        grid[H - 3][2] = 'P';
        grid[H - 3][W - 4] = 'F';
        scroll = 0;
    }

    private int gridLeft() { return 8; }
    private int gridTop() { return 52; }
    private int visibleCols() { return Math.max(8, (width - 16) / CELL); }

    @Override
    protected void init() {
        int x = 8;
        for (int i = 0; i < TILES.length; i++) {
            int idx = i;
            Tile t = TILES[i];
            ButtonWidget b = ButtonWidget.builder(Text.literal(String.valueOf(t.c())).withColor(t.color() & 0xFFFFFF),
                bb -> { tool = idx; clearAndInit(); }).dimensions(x, 4, 20, 20).tooltip(Tooltip.of(Text.literal(t.name()))).build();
            b.active = tool != i;
            addDrawableChild(b);
            x += 22;
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Erase"), b -> { tool = -1; clearAndInit(); }).dimensions(x, 4, 40, 20).build()).active = tool != -1;
        nameField = new TextFieldWidget(textRenderer, 8, 28, 120, 18, Text.literal("Name"));
        nameField.setMaxLength(32);
        nameField.setText(name);
        nameField.setChangedListener(s -> name = s);
        addDrawableChild(nameField);
        addDrawableChild(ButtonWidget.builder(Text.literal("Theme: " + THEMES[theme]), b -> { theme = (theme + 1) % THEMES.length; clearAndInit(); })
            .dimensions(132, 27, 110, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Build here").formatted(Formatting.GREEN), b -> build())
            .dimensions(246, 27, 80, 20).tooltip(Tooltip.of(Text.literal("Builds the level in front of you, running to your right. "
                + "Creative mode (or op) only. Clears the space it's built in!"))).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Clear"), b -> { reset(); clearAndInit(); }).dimensions(330, 27, 50, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> close()).dimensions(384, 27, 50, 20).build());
    }

    private void build() {
        if (!Levels.validName(name)) {
            client.player.sendMessage(Text.literal("Level names: letters, numbers, spaces, _ ' ! - (1 to 32)").formatted(Formatting.RED), false);
            return;
        }
        // trim empty columns off the end
        int last = 8;
        for (int c = 0; c < W; c++) for (int r = 0; r < H; r++) if (grid[r][c] != '.') last = Math.max(last, c + 1);
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < H; r++) for (int c = 0; c < last; c++) sb.append(grid[r][c]);
        ClientPlayNetworking.send(new Levels.BuildPayload(name, theme, last, H, sb.toString()));
        client.setScreen(null);
    }

    private boolean paint(double mx, double my, boolean erase) {
        int c = (int) ((mx - gridLeft()) / CELL) + scroll, r = (int) ((my - gridTop()) / CELL);
        if (mx < gridLeft() || my < gridTop() || r < 0 || r >= H || c < 0 || c >= W || c - scroll >= visibleCols()) return false;
        char t = erase || tool < 0 ? '.' : TILES[tool].c();
        if (t == 'P' || t == 'F') for (char[] row : grid) for (int i = 0; i < W; i++) if (row[i] == t) row[i] = '.';
        grid[r][c] = t;
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        return paint(mx, my, button == 1);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (paint(mx, my, button == 1)) return true;
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll = Math.max(0, Math.min(W - visibleCols(), scroll - (int) Math.signum(v + h) * 4));
        return true;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        int gl = gridLeft(), gt = gridTop(), cols = Math.min(visibleCols(), W - scroll);
        ctx.fill(gl - 1, gt - 1, gl + cols * CELL + 1, gt + H * CELL + 1, 0xFF203048);
        for (int r = 0; r < H; r++) for (int c = 0; c < cols; c++) {
            char ch = grid[r][c + scroll];
            int x = gl + c * CELL, y = gt + r * CELL;
            ctx.fill(x, y, x + CELL - 1, y + CELL - 1, (c + scroll) % 16 == 0 ? 0xFF2E4466 : 0xFF263A57);
            if (ch == '.') continue;
            int col = 0xFFFFFFFF;
            for (Tile t : TILES) if (t.c() == ch) col = t.color();
            boolean small = "oymMrdlu".indexOf(ch) >= 0;
            if (small) ctx.fill(x + 2, y + 2, x + CELL - 3, y + CELL - 3, col);
            else ctx.fill(x, y, x + CELL - 1, y + CELL - 1, col);
            if (ch == 'P' || ch == 'F' || ch == 'm') ctx.drawText(textRenderer, String.valueOf(ch == 'm' ? 'M' : ch), x + 2, y + 1, 0xFF000000, false);
        }
        int y = gt + H * CELL + 6;
        ctx.drawTextWithShadow(textRenderer, Text.literal("Tool: " + (tool < 0 ? "Erase" : TILES[tool].name()) + "   ·   Columns "
            + scroll + "-" + (scroll + cols) + " of " + W + "   ·   Left-click paint, right-click erase, scroll to move along").formatted(Formatting.GRAY), gl, y, 0xFFFFFF);
        ctx.drawTextWithShadow(textRenderer, Text.literal("Built in front of you, running to your right. Play it from Level Select (2D: A/D to run, Space to jump).")
            .formatted(Formatting.DARK_GRAY), gl, y + 11, 0xFFFFFF);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
