package dev.chaossuper.client;

import dev.chaossuper.item.EmeraldColor;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.net.Net;
import java.util.EnumSet;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

/** The ChaosSuper menu (J): your emeralds and rings at a glance, your own settings, keybinds, and the op-only server settings. */
public class ChaosMenuScreen extends Screen {
    private static final String[] TABS = {"Look", "HUD", "Controls", "Abilities", "Server"};
    private static int tab = 0;
    private final Screen parent;

    public ChaosMenuScreen(Screen parent) {
        super(Text.literal("ChaosSuper"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int tabW = 62, tx = cx - (TABS.length * (tabW + 2)) / 2;
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            Text label = Text.literal(TABS[i]).formatted(i == tab ? Formatting.GOLD : Formatting.WHITE);
            addDrawableChild(ButtonWidget.builder(label, b -> { tab = t; clearAndInit(); }).dimensions(tx + i * (tabW + 2), 64, tabW, 20).build());
        }
        ClientConfig.Values c = ClientConfig.v;
        int y = 92;
        switch (tab) {
            case 0 -> {
                toggle(0, y, "Energy aura", "The crackling aura around Super players.", () -> c.aura, b -> c.aura = b);
                toggle(1, y, "Golden skin", "Tint Super players gold (Hyper shimmers).", () -> c.goldTint, b -> c.goldTint = b);
                toggle(0, y + 24, "Hyper rainbow", "Hyper cycles through the emeralds' colours instead of shining white.", () -> c.hyperRainbow, b -> c.hyperRainbow = b);
                toggle(1, y + 24, "Emerald orbit", "The Chaos Emeralds spin around you while you transform.", () -> c.transformOrbit, b -> c.transformOrbit = b);
                toggle(0, y + 48, "Orbit while Super", "Keep the emeralds circling you the whole time.", () -> c.orbitWhileActive, b -> c.orbitWhileActive = b);
                toggle(1, y + 48, "Screen flash", "The white flash when the transformation finishes.", () -> c.screenFlash, b -> c.screenFlash = b);
                toggle(0, y + 72, "Time-stop tint", "Grey-blue screen while Chaos Control stops time.", () -> c.timeStopOverlay, b -> c.timeStopOverlay = b);
                addDrawableChild(new FloatSlider(col(1), y + 72, 150, "Aura opacity", 0f, 1f, c.auraOpacity, v -> c.auraOpacity = v));
            }
            case 1 -> {
                toggle(0, y, "Show HUD", "Ring counter, emerald tracker, form and cooldowns.", () -> c.hud, b -> c.hud = b);
                toggle(1, y, "Emerald tracker", "Which of the seven emeralds you're carrying.", () -> c.emeraldTracker, b -> c.emeraldTracker = b);
                toggle(0, y + 24, "Cooldown bars", "Cooldowns for Chaos Control, Chaos Blast, homing and transforming.", () -> c.cooldowns, b -> c.cooldowns = b);
                String[] corners = {"Top left", "Top right", "Bottom left", "Bottom right"};
                addDrawableChild(ButtonWidget.builder(Text.literal("HUD corner: " + corners[MathHelper.clamp(c.hudCorner, 0, 3)]), b -> {
                    c.hudCorner = (c.hudCorner + 1) % 4;
                    ClientConfig.save();
                    b.setMessage(Text.literal("HUD corner: " + corners[c.hudCorner]));
                }).dimensions(col(1), y + 24, 150, 20).build());
            }
            case 2 -> {
                toggle(0, y, "Sonic flight", "ON: fly where you look, build speed, glide, sprint to boost. OFF: plain creative flight.",
                    () -> c.dynamicFlight, b -> c.dynamicFlight = b);
                toggle(1, y, "Sonic running", "Speed builds up the longer you run and carries through jumps.", () -> c.dynamicRunning, b -> c.dynamicRunning = b);
                toggle(0, y + 24, "Run on water", "Run across water when you're going fast enough.", () -> c.waterRunning, b -> c.waterRunning = b);
                addDrawableChild(new FloatSlider(col(1), y + 24, 150, "Speed", 0.2f, 1f, c.speedScale, v -> c.speedScale = v));
                addDrawableChild(new FloatSlider(col(0), y + 48, 150, "Turn response", 0.04f, 0.4f, c.flightResponsiveness, v -> c.flightResponsiveness = v));
                addDrawableChild(ButtonWidget.builder(Text.literal("Edit keybinds..."), b -> client.setScreen(new KeybindsScreen(this, client.options)))
                    .dimensions(col(1), y + 48, 150, 20).build());
            }
            case 3 -> {
                String[] modes = {"Time stop", "Warp"};
                addDrawableChild(ButtonWidget.builder(Text.literal("Chaos Control: " + modes[MathHelper.clamp(c.chaosControlMode, 0, 1)]), b -> {
                    c.chaosControlMode = (c.chaosControlMode + 1) % 2;
                    ClientConfig.save();
                    b.setMessage(Text.literal("Chaos Control: " + modes[c.chaosControlMode]));
                }).dimensions(col(0), y, 150, 20).tooltip(Tooltip.of(Text.literal(
                    "What your Chaos Control key does. Time stop freezes everything nearby; Warp teleports you where you look. "
                        + "Works while Super, or (if the server allows) holding one Chaos Emerald."))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Use it now").formatted(Formatting.AQUA),
                    b -> ClientPlayNetworking.send(new Net.ChaosControlPayload(c.chaosControlMode))).dimensions(col(1), y, 150, 20).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Chaos Blast").formatted(Formatting.RED),
                    b -> ClientPlayNetworking.send(new Net.ChaosControlPayload(2))).dimensions(col(0), y + 24, 150, 20)
                    .tooltip(Tooltip.of(Text.literal("Sneak + Chaos Control. A burst that hits everything around you. Super/Hyper only, costs rings."))).build());
            }
            default -> {
                addDrawableChild(ButtonWidget.builder(Text.literal("Open server settings (op)"), b -> client.setScreen(new ServerConfigScreen(this)))
                    .dimensions(cx - 100, y, 200, 20).tooltip(Tooltip.of(Text.literal(
                        "Every gameplay number: ring drain, power, speeds, Chaos Control, ore... Only server operators can change these."))).build());
            }
        }
        ClientState.FormInfo f = ClientState.local();
        Text tf = f == null ? Text.literal("TRANSFORM").formatted(Formatting.GOLD, Formatting.BOLD) : Text.literal("Revert").formatted(Formatting.GRAY);
        addDrawableChild(ButtonWidget.builder(tf, b -> { ClientPlayNetworking.send(new Net.TogglePayload()); close(); })
            .dimensions(cx - 154, height - 28, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> close()).dimensions(cx + 4, height - 28, 150, 20).build());
    }

    private int col(int c) {
        return width / 2 - 154 + c * 158;
    }

    private void toggle(int c, int y, String label, String tip, BooleanSupplier get, Consumer<Boolean> set) {
        addDrawableChild(ButtonWidget.builder(label(label, get.getAsBoolean()), b -> {
            set.accept(!get.getAsBoolean());
            ClientConfig.save();
            b.setMessage(label(label, get.getAsBoolean()));
        }).dimensions(col(c), y, 150, 20).tooltip(Tooltip.of(Text.literal(tip))).build());
    }

    private static Text label(String name, boolean on) {
        return Text.literal(name + ": ").append(on ? Text.literal("ON").formatted(Formatting.GREEN) : Text.literal("OFF").formatted(Formatting.RED));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = width / 2;
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("ChaosSuper").formatted(Formatting.BOLD), cx, 8, 0xFFFFD23C);
        if (client == null || client.player == null) return;
        PlayerInventory inv = client.player.getInventory();
        EnumSet<EmeraldColor> have = EnumSet.noneOf(EmeraldColor.class);
        int rings = 0;
        boolean master = false;
        for (int i = 0; i < inv.size(); i++) {
            ItemStack st = inv.getStack(i);
            EmeraldColor c = ModItems.colorOf(st);
            if (c != null) have.add(c);
            if (st.isOf(ModItems.RING)) rings += st.getCount();
            if (st.isOf(ModItems.MASTER_EMERALD)) master = true;
        }
        int x0 = cx - (8 * 20) / 2;
        for (EmeraldColor c : EmeraldColor.values()) {
            int x = x0 + c.ordinal() * 20;
            ctx.drawItem(new ItemStack(ModItems.EMERALDS.get(c)), x, 22);
            if (!have.contains(c)) ctx.fill(x, 22, x + 16, 38, 0xC0101010);
        }
        ctx.drawItem(new ItemStack(ModItems.MASTER_EMERALD), x0 + 7 * 20, 22);
        if (!master) ctx.fill(x0 + 140, 22, x0 + 156, 38, 0xC0101010);
        ClientState.FormInfo f = ClientState.local();
        String form = f == null ? "Normal" : f.transforming() ? "Transforming" : f.hyper() ? "Hyper (" + Math.round(f.power() * 100) + "%)" : "Super";
        String ready = master || have.size() == 7 ? "Super ready" : have.isEmpty() ? "Find a Chaos Emerald" : "Hyper ready (" + have.size() + "/7)";
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Rings: " + rings + "   |   Form: " + form + "   |   " + ready), cx, 44, 0xFFFFFFFF);
        if (tab == 2) {
            int y = 170;
            for (var k : ChaosSuperClient.keys()) {
                ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable(k.getTranslationKey()).append(": ")
                    .append(k.getBoundKeyLocalizedText().copy().formatted(Formatting.YELLOW)), cx, y, 0xFFCCCCCC);
                y += 11;
            }
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Sneak + Chaos Control = Chaos Blast   |   Sprint while flying = Boost"), cx, y + 4, 0xFF999999);
        }
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(parent);
    }

    private static final class FloatSlider extends SliderWidget {
        private final String name;
        private final float min, max;
        private final Consumer<Float> set;

        FloatSlider(int x, int y, int w, String name, float min, float max, float cur, Consumer<Float> set) {
            super(x, y, w, 20, Text.empty(), MathHelper.clamp((cur - min) / (max - min), 0, 1));
            this.name = name;
            this.min = min;
            this.max = max;
            this.set = set;
            updateMessage();
        }

        private float val() {
            return min + (float) value * (max - min);
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.literal(name + ": " + Math.round(val() * 100) + "%"));
        }

        @Override
        protected void applyValue() {
            set.accept(val());
            ClientConfig.save();
        }
    }
}
