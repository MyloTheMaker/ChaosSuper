package dev.chaossuper.client;

import dev.chaossuper.multiverse.Universes;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** The Universe Forge: your universes (go, get a key, unmake) and making a new one. */
public class UniverseForgeScreen extends Screen {
    private static final int[] COLORS = {0xB050FF, 0x3E8EF7, 0x40E080, 0xF06A1A, 0xE0407A, 0xF0F0F0, 0x1A1C22, 0xE8B030, 0x18B8C8, 0x8A1C2C};
    private static final float[] GRAVITY = {0.25f, 0.5f, 0.75f, 1f, 1.5f, 2f};
    private static final NbtCompound draft = new NbtCompound();
    private TextFieldWidget name;
    private boolean making;

    public UniverseForgeScreen() {
        super(Text.literal("Universe Forge"));
        if (!draft.contains("gravity")) {
            draft.putString("name", "");
            draft.putFloat("gravity", 1f);
            draft.putInt("top", 0x3A1060);
            draft.putInt("bottom", 0xF06A1A);
            draft.putInt("color", COLORS[0]);
        }
    }

    private String nameOf(String[] list, String k) {
        String s = list[Math.floorMod(draft.getInt(k), list.length)];
        return s.equals("keep") ? "as it was" : s.replace('_', ' ');
    }

    private void cycle(String k, int len) {
        draft.putInt(k, (draft.getInt(k) + 1) % len);
        init();
    }

    @Override
    protected void init() {
        clearChildren();
        int cx = width / 2;
        if (!making) {
            int y = 40;
            for (int i = 0; i < Universes.SLOTS; i++) {
                NbtCompound n = UniverseClient.get(i);
                if (n == null) continue;
                int slot = i;
                addDrawableChild(ButtonWidget.builder(Text.literal("Go"), b -> { ClientPlayNetworking.send(new Universes.ActionPayload(1, slot, new NbtCompound())); close(); })
                    .dimensions(cx + 20, y, 40, 20).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Key"), b -> ClientPlayNetworking.send(new Universes.ActionPayload(3, slot, new NbtCompound())))
                    .dimensions(cx + 62, y, 40, 20).tooltip(Tooltip.of(Text.literal("Another key to it."))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Unmake").formatted(Formatting.RED), b -> { ClientPlayNetworking.send(new Universes.ActionPayload(2, slot, new NbtCompound())); close(); })
                    .dimensions(cx + 104, y, 56, 20).tooltip(Tooltip.of(Text.literal("Its maker or an op only. Anyone there is sent home."))).build());
                y += 22;
            }
            addDrawableChild(ButtonWidget.builder(Text.literal("Make a new universe...").formatted(Formatting.LIGHT_PURPLE), b -> { making = true; init(); })
                .dimensions(cx - 100, height - 52, 200, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(cx - 50, height - 28, 100, 20).build());
            if (client.player != null && client.player.hasPermissionLevel(2))
                addDrawableChild(ButtonWidget.builder(Text.literal("Import a world from this computer...").formatted(Formatting.AQUA), b -> client.setScreen(new WorldUploadScreen(this)))
                    .dimensions(cx - 100, height - 76, 200, 20).build());
            return;
        }
        int x = cx - 154, y = 34;
        name = new TextFieldWidget(textRenderer, x, y, 308, 18, Text.literal("Name"));
        name.setMaxLength(32);
        name.setPlaceholder(Text.literal("Name your universe"));
        name.setText(draft.getString("name"));
        name.setChangedListener(s -> draft.putString("name", s));
        addDrawableChild(name);
        y += 24;
        addDrawableChild(ButtonWidget.builder(Text.literal("Ground: " + nameOf(Universes.GROUND, "ground")), b -> cycle("ground", Universes.GROUND.length)).dimensions(x, y, 152, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Stone: " + nameOf(Universes.STONE, "stone")), b -> cycle("stone", Universes.STONE.length)).dimensions(x + 156, y, 152, 20).build());
        y += 22;
        addDrawableChild(ButtonWidget.builder(Text.literal("Water: " + nameOf(Universes.WATER, "water")), b -> cycle("water", Universes.WATER.length)).dimensions(x, y, 152, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Leaves: " + nameOf(Universes.LEAVES, "leaves")), b -> cycle("leaves", Universes.LEAVES.length)).dimensions(x + 156, y, 152, 20).build());
        y += 22;
        addDrawableChild(ButtonWidget.builder(Text.literal("Twist: " + Universes.TWISTS[Math.floorMod(draft.getInt("twist"), Universes.TWISTS.length)]), b -> cycle("twist", Universes.TWISTS.length))
            .dimensions(x, y, 152, 20).build());
        float g = draft.getFloat("gravity");
        addDrawableChild(ButtonWidget.builder(Text.literal("Gravity: " + g + "x"), b -> {
            int i = 0;
            for (int k = 0; k < GRAVITY.length; k++) if (GRAVITY[k] == g) i = k;
            draft.putFloat("gravity", GRAVITY[(i + 1) % GRAVITY.length]);
            init();
        }).dimensions(x + 156, y, 152, 20).build());
        y += 22;
        addDrawableChild(ButtonWidget.builder(Text.literal("Own sky: " + (draft.getBoolean("sky") ? "on" : "off")), b -> { draft.putBoolean("sky", !draft.getBoolean("sky")); init(); })
            .dimensions(x, y, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Top").withColor(draft.getInt("top")), b -> { draft.putInt("top", next(draft.getInt("top"))); init(); }).dimensions(x + 104, y, 50, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Horizon").withColor(draft.getInt("bottom")), b -> { draft.putInt("bottom", next(draft.getInt("bottom"))); init(); }).dimensions(x + 156, y, 70, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Stars: " + (draft.getBoolean("stars") ? "on" : "off")), b -> { draft.putBoolean("stars", !draft.getBoolean("stars")); init(); })
            .dimensions(x + 230, y, 78, 20).build());
        y += 22;
        addDrawableChild(ButtonWidget.builder(Text.literal("Monsters: " + (draft.getBoolean("peaceful") ? "none" : "yes")), b -> { draft.putBoolean("peaceful", !draft.getBoolean("peaceful")); init(); })
            .dimensions(x, y, 152, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Colour").withColor(draft.getInt("color")), b -> { draft.putInt("color", next(draft.getInt("color"))); init(); })
            .dimensions(x + 156, y, 152, 20).tooltip(Tooltip.of(Text.literal("Its colour on keys, title cards and in incursions."))).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Make it (uses a Prism Shard)").formatted(Formatting.LIGHT_PURPLE), b -> {
            ClientPlayNetworking.send(new Universes.ActionPayload(0, 0, draft.copy()));
            close();
        }).dimensions(cx - 154, height - 52, 200, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> { making = false; init(); }).dimensions(cx + 50, height - 52, 104, 20).build());
    }

    private static int next(int c) {
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == c) return COLORS[(i + 1) % COLORS.length];
        return COLORS[0];
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("UNIVERSE FORGE").formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD), width / 2, 12, 0xFFFFFF);
        if (making) {
            ctx.drawCenteredTextWithShadow(textRenderer, "It starts as an alternate take on this Earth, reshaped by your rules as its land is first explored.",
                width / 2, 22, 0xAAAAAA);
            return;
        }
        int y = 46, any = 0;
        for (int i = 0; i < Universes.SLOTS; i++) {
            NbtCompound n = UniverseClient.get(i);
            if (n == null) continue;
            any++;
            int c = n.getInt("color") == 0 ? 0xB050FF : n.getInt("color");
            String line = n.getString("name") + "  by " + n.getString("maker") + (n.getBoolean("imported") ? "  (imported)" : "");
            ctx.drawTextWithShadow(textRenderer, line, width / 2 - 180, y, c);
            y += 22;
        }
        if (any == 0) ctx.drawCenteredTextWithShadow(textRenderer, "No universes yet. Make one!", width / 2, 60, 0xAAAAAA);
        ctx.drawCenteredTextWithShadow(textRenderer, any + " of " + Universes.SLOTS + " universes made", width / 2, 24, 0x888888);
    }
}
