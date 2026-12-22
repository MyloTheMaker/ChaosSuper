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
    private static final String[] TABS = {"Look", "HUD", "Controls", "Abilities", "Effects", "Server"};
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
                toggle(0, y + 96, "Super poses", "Flying, boosting, running, homing, Chaos Control and transformation animations.", () -> c.poses, b -> c.poses = b);
                toggle(1, y + 96, "Flight lean", "Lean your whole body into the direction you fly.", () -> c.flightLean, b -> c.flightLean = b);
                toggle(0, y + 120, "Brilliant gems", "Chaos Emeralds always use the brilliant-cut 3D gem; this uses it for Sol Emeralds, Time Stones, Fractured Emeralds and the Phantom Ruby too.",
                    () -> c.brilliantForAll, b -> c.brilliantForAll = b);
                addDrawableChild(ButtonWidget.builder(Text.literal("Your style...").formatted(Formatting.AQUA), b -> client.setScreen(new StyleScreen(this)))
                    .dimensions(col(0), y + 168, 150, 20).tooltip(Tooltip.of(Text.literal(
                        "Aura colour, speed trail, victory pose and a name for your Super form. Everyone sees it."))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Form skins...").formatted(Formatting.GOLD), b -> client.setScreen(new FormSkinsScreen(this)))
                    .dimensions(col(1), y + 120, 150, 20).tooltip(Tooltip.of(Text.literal(
                        "Give each Super form its own skin: Super, Hyper, Master, Burning, Omega, Dark and Neo."))).build());
                toggle(0, y + 144, "Show form skins", "Show players' custom form skins.", () -> c.formSkins, b -> c.formSkins = b);
                toggle(1, y + 144, "Tint form skins", "Tint custom form skins gold as well (off: they show exactly as drawn).",
                    () -> c.tintCustomSkins, b -> c.tintCustomSkins = b);
                toggle(0, y + 168, "3D gems in inventory", "Show gems as their 3D models in inventories and the HUD (off: flat sprites).",
                    () -> c.gems3dInInventory, b -> c.gems3dInInventory = b);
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
                toggle(0, y + 120, "Wall run & jump", "Outside Super: sprint-jump along a wall to run on it, and jump off walls in mid-air.",
                    () -> c.wallMoves, b -> c.wallMoves = b);
                toggle(0, y + 96, "Peel out dash", "Your spin dash revs up as a peel out (figure-8 legs) instead of a ball. Others see it too.",
                    () -> c.peelOut, b -> c.peelOut = b);
                toggle(1, y + 96, "Skydiving", "Long falls become a skydive: steer with WASD, W to dive, S to slow down.",
                    () -> c.skydiving, b -> c.skydiving = b);
                toggle(1, y + 48, "Momentum for all", "Ordinary running has momentum too: you skid to a stop and turn wide at speed.",
                    () -> c.everyoneMomentum, b -> c.everyoneMomentum = b);
                addDrawableChild(new FloatSlider(col(0), y + 48, 150, "Turn response", 0.04f, 0.4f, c.flightResponsiveness, v -> c.flightResponsiveness = v));
                addDrawableChild(ButtonWidget.builder(Text.literal("Super themes..."), b -> client.setScreen(new ThemesScreen(this)))
                    .dimensions(col(1), y + 72, 150, 20).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Edit keybinds..."), b -> client.setScreen(new KeybindsScreen(this, client.options)))
                    .dimensions(col(0), y + 72, 150, 20).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Timeline / time jump..."), b -> client.setScreen(new TimelineScreen(this)))
                    .dimensions(col(1), y + 120, 150, 20).build());
            }
            case 3 -> {
                addDrawableChild(ButtonWidget.builder(Text.literal("Chaos Control: " + modeName(c.chaosControlMode)), b -> {
                    int[] order = {0, 1, 3, 4};
                    int idx = 0;
                    for (int i = 0; i < order.length; i++) if (order[i] == c.chaosControlMode) idx = i;
                    c.chaosControlMode = order[(idx + 1) % order.length];
                    ClientConfig.save();
                    b.setMessage(Text.literal("Chaos Control: " + modeName(c.chaosControlMode)));
                }).dimensions(col(0), y, 150, 20).tooltip(Tooltip.of(Text.literal(
                    "What your Chaos Control key does. Time stop freezes everything nearby; Warp teleports you where you look; "
                        + "Time Warp rewinds you five seconds (all seven Time Stones, or Omega); Phantom turns monsters on each other "
                        + "and hides you (Phantom Ruby)."))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Use it now").formatted(Formatting.AQUA),
                    b -> ClientPlayNetworking.send(new Net.ChaosControlPayload(c.chaosControlMode))).dimensions(col(1), y, 150, 20).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Chaos Blast").formatted(Formatting.RED),
                    b -> ClientPlayNetworking.send(new Net.ChaosControlPayload(2))).dimensions(col(0), y + 24, 150, 20)
                    .tooltip(Tooltip.of(Text.literal("Sneak + Chaos Control. A burst that hits everything around you. Super/Hyper only, costs rings."))).build());
            }
            case 4 -> {
                toggle(0, y, "Wind", "Streaks of wind and kicked-up dust around fast players, and the rush of wind when you're fast.",
                    () -> c.windFx, b -> c.windFx = b);
                toggle(1, y, "Speed lines", "Anime speed lines at the edge of your screen at top speed (first person).", () -> c.speedLines, b -> c.speedLines = b);
                toggle(0, y + 24, "Sonic boom", "A shockwave ring and a boom when someone breaks into top speed.", () -> c.sonicBoom, b -> c.sonicBoom = b);
                toggle(1, y + 24, "Landing impacts", "Hard landings: a shockwave, flung dirt and a splash column on water.", () -> c.impacts, b -> c.impacts = b);
                toggle(0, y + 48, "Water blast", "Racing over water blows it aside: walls of spray, a rooster tail, mist and wakes.",
                    () -> c.waterFx, b -> c.waterFx = b);
                toggle(1, y + 48, "Camera shake", "Shake the view on hard landings and sonic booms.", () -> c.cameraShake, b -> c.cameraShake = b);
                toggle(0, y + 72, "Effect sounds", "Wind, splashes, booms and impact sounds.", () -> c.effectSounds, b -> c.effectSounds = b);
                toggle(1, y + 72, "Sonic camera", "A low chase camera that swings after you and pulls back with speed (key N).",
                    () -> c.sonicCamera, b -> { if (b != c.sonicCamera) SonicCam.toggle(); });
            }
            default -> {
                addDrawableChild(ButtonWidget.builder(Text.literal("Personality Quiz..."), b -> client.setScreen(new QuizScreen()))
                    .dimensions(cx - 100, y + 24, 200, 20).build());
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

    private static String modeName(int m) {
        return switch (m) {
            case 1 -> "Warp";
            case 3 -> "Time Warp";
            case 4 -> "Phantom";
            default -> "Time stop";
        };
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
        dev.chaossuper.item.GemInventory gems = dev.chaossuper.item.GemInventory.of(client.player);
        EnumSet<EmeraldColor> have = gems.chaos;
        int rings = gems.rings;
        boolean master = gems.master;
        int x0 = cx - (8 * 20) / 2;
        for (EmeraldColor c : EmeraldColor.values()) {
            int x = x0 + c.ordinal() * 20;
            ctx.drawItem(new ItemStack(ModItems.EMERALDS.get(c)), x, 22);
            if (!have.contains(c)) ctx.fill(x, 22, x + 16, 38, 0xC0101010);
        }
        ctx.drawItem(new ItemStack(ModItems.MASTER_EMERALD), x0 + 7 * 20, 22);
        if (!master) ctx.fill(x0 + 140, 22, x0 + 156, 38, 0xC0101010);
        ClientState.FormInfo f = ClientState.local();
        String form = f == null ? "Normal" : (f.transforming() ? "Transforming: " : "")
            + switch (f.form()) {
                case dev.chaossuper.power.SuperForms.HYPER -> "Hyper (" + Math.round(f.power() * 100) + "%)";
                case dev.chaossuper.power.SuperForms.MASTER -> "Master Super";
                case dev.chaossuper.power.SuperForms.BURNING -> "Burning Super";
                case dev.chaossuper.power.SuperForms.OMEGA -> "OMEGA";
                case dev.chaossuper.power.SuperForms.DARK -> "Dark Super";
                case dev.chaossuper.power.SuperForms.NEO -> "Neo";
                case dev.chaossuper.power.SuperForms.MIRROR -> "Mirror Super";
                case dev.chaossuper.power.SuperForms.CYBER -> "Cyber Super";
                case dev.chaossuper.power.SuperForms.SHARD -> "Shard Super";
                case dev.chaossuper.power.SuperForms.PARADOX -> "Paradox Super";
                case dev.chaossuper.power.SuperForms.VOID -> "Void Super";
                case dev.chaossuper.power.SuperForms.DARKSPINE -> "Darkspine";
                case dev.chaossuper.power.SuperForms.WISP -> "Wisp Super";
                case dev.chaossuper.power.SuperForms.CRYSTAL -> "Crystal Super";
                case dev.chaossuper.power.SuperForms.FLEETWAY -> "Fleetway";
                case dev.chaossuper.power.SuperForms.TRUE_SUPER -> "TRUE Super";
                default -> "Super";
            };
        int sets = dev.chaossuper.item.GemSet.values().length;
        String ready = dev.chaossuper.power.SuperForms.forms(gems, false).containsKey(dev.chaossuper.power.SuperForms.TRUE_SUPER) ? "TRUE Super ready"
            : gems.fractured.size() >= sets ? "Omega ready" : master ? "Master Super ready" : gems.sol.size() >= 7 ? "Burning Super ready"
            : have.size() == 7 ? "Super ready" : have.isEmpty() ? "Find a Chaos Emerald" : "Hyper ready (" + have.size() + "/7)";
        var per = ClientState.personality;
        if (per != dev.chaossuper.personality.Personality.NONE) {
            ctx.drawTextWithShadow(textRenderer, Text.translatable(per.key()).formatted(per.color), 6, 6, 0xFFFFFFFF);
        }
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Fractured " + gems.fractured.size() + "/" + sets + "   Sol " + gems.sol.size()
            + "/7   Time Stones " + gems.time.size() + "/7" + (gems.ruby ? "   Phantom Ruby" : "")), cx, 54, 0xFFBBBBBB);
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
