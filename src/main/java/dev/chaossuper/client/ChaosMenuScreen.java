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
    private static final String[] TABS = {"Look", "HUD", "Controls", "Abilities", "Effects", "Create", "Server"};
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
                addDrawableChild(ButtonWidget.builder(Text.literal("Style & Super forms...").formatted(Formatting.GOLD, Formatting.BOLD), b -> client.setScreen(new StyleScreen(this)))
                    .dimensions(col(0), y, 304, 24).tooltip(Tooltip.of(Text.literal(
                        "Your look with a live preview: aura and trail colours, animations for transforming, homing, flying, running and reverting, "
                        + "victory pose, form name, form skins, themes and the Super form effects."))).build());
                toggle(0, y + 32, "Screen flash", "The white flash when the transformation finishes.", () -> c.screenFlash, b -> c.screenFlash = b);
                toggle(1, y + 32, "Time-stop tint", "Grey-blue screen while Chaos Control stops time.", () -> c.timeStopOverlay, b -> c.timeStopOverlay = b);
                toggle(0, y + 56, "Super poses", "Flying, boosting, running, homing, Chaos Control and transformation animations.", () -> c.poses, b -> c.poses = b);
                toggle(1, y + 56, "Flight lean", "Lean your whole body into the direction you fly.", () -> c.flightLean, b -> c.flightLean = b);
                toggle(0, y + 80, "Brilliant gems", "Chaos Emeralds always use the brilliant-cut 3D gem; this uses it for Sol Emeralds, Time Stones, Fractured Emeralds and the Phantom Ruby too.",
                    () -> c.brilliantForAll, b -> c.brilliantForAll = b);
                addDrawableChild(ButtonWidget.builder(Text.literal("Animation slots (moves, abilities, emotes)...").formatted(Formatting.AQUA), b -> client.setScreen(new AnimSlotsScreen(this)))
                    .dimensions(col(0), y + 104, 304, 20).tooltip(Tooltip.of(Text.literal("Custom animations for idle, walking, jumping, getting hit, every ability and 8 emotes (key O)."))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Aura farming...").formatted(Formatting.GOLD), b -> client.setScreen(new AuraScreen(this)))
                    .dimensions(col(0), y + 128, 304, 20).tooltip(Tooltip.of(Text.literal("Strike a pose and let the aura roar (key U). Pick the aura, the pose and the camera."))).build());
                toggle(1, y + 80, "3D gems in inventory", "Show gems as their 3D models in inventories and the HUD (off: flat sprites).",
                    () -> c.gems3dInInventory, b -> c.gems3dInInventory = b);
            }
            case 1 -> {
                toggle(0, y, "Show HUD", "Ring counter, emerald tracker, form and cooldowns.", () -> c.hud, b -> c.hud = b);
                toggle(1, y, "Emerald tracker", "Which of the seven emeralds you're carrying.", () -> c.emeraldTracker, b -> c.emeraldTracker = b);
                toggle(1, y + 48, "Boost gauge", "The Rush-style boost gauge next to your hotbar.", () -> c.boostGauge, b -> c.boostGauge = b);
                toggle(0, y + 24, "Cooldown bars", "Cooldowns for Chaos Control, Chaos Blast, homing and transforming.", () -> c.cooldowns, b -> c.cooldowns = b);
                String[] corners = {"Top left", "Top right", "Bottom left", "Bottom right"};
                addDrawableChild(ButtonWidget.builder(Text.literal("HUD corner: " + corners[MathHelper.clamp(c.hudCorner, 0, 3)]), b -> {
                    c.hudCorner = (c.hudCorner + 1) % 4;
                    ClientConfig.save();
                    b.setMessage(Text.literal("HUD corner: " + corners[c.hudCorner]));
                }).dimensions(col(1), y + 24, 150, 20).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Move & resize HUD...").formatted(Formatting.AQUA), b -> client.setScreen(new HudEditorScreen(this)))
                    .dimensions(col(0), y + 48, 150, 20).tooltip(Tooltip.of(Text.literal("Drag your HUD anywhere, scroll to resize it, and give it a backdrop."))).build());
            }
            case 2 -> {
                addDrawableChild(new FloatSlider(col(0), y, 150, "Speed", 0.2f, 1f, c.speedScale, v -> c.speedScale = v));
                addDrawableChild(new FloatSlider(col(1), y, 150, "Turn response", 0.04f, 0.4f, c.flightResponsiveness, v -> c.flightResponsiveness = v));
                addDrawableChild(ButtonWidget.builder(Text.literal("Edit keybinds..."), b -> client.setScreen(new KeybindsScreen(this, client.options)))
                    .dimensions(col(0), y + 24, 150, 20).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Timeline / time jump..."), b -> client.setScreen(new TimelineScreen(this)))
                    .dimensions(col(1), y + 24, 150, 20).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Abilities & moves...").formatted(Formatting.AQUA), b -> client.setScreen(new StyleScreen(this, 3)))
                    .dimensions(col(0), y + 48, 304, 20).tooltip(Tooltip.of(Text.literal("Every ability and move toggle is in the Style menu's Abilities tab now."))).build());
            }
            case 3 -> {
                addDrawableChild(ButtonWidget.builder(Text.literal("Ability loadout (3 slots)...").formatted(Formatting.GOLD, Formatting.BOLD),
                    b -> client.setScreen(new LoadoutScreen(this))).dimensions(col(0), y, 304, 24).tooltip(Tooltip.of(Text.literal(
                    "Pick three abilities for your three ability keys (V, B, N): Boost, Homing Attack, Stomp, Cyloop, Parry, Sonic Boom and more."))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Open Abilities & moves...").formatted(Formatting.AQUA, Formatting.BOLD),
                    b -> client.setScreen(new StyleScreen(this, 3))).dimensions(col(0), y + 30, 304, 24).tooltip(Tooltip.of(Text.literal(
                    "Chaos Control mode, Chaos Blast, and every move: Sonic flight and running, water running, wall runs, drop dash, peel out, skydiving and more."))).build());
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
                toggle(0, y + 96, "Speed FOV", "Your view widens the faster you go.", () -> c.fovKick, b -> c.fovKick = b);
                toggle(1, y + 96, "Super glow", "A pulsing glow round the edge of your screen in your aura colour while Super.",
                    () -> c.superVignette, b -> c.superVignette = b);
                toggle(0, y + 120, "Impact frames", "Big hits (Super, homing attacks, finishers) flash a dark frame with lines bursting out.",
                    () -> c.impactFrames, b -> c.impactFrames = b);
                toggle(0, y + 144, "Cinematic camera", "Big moments (transforming, landings, finishers, the Decree, the Giga Comet, the Wardens) get real camera shots.",
                    () -> c.cinematicCamera, b -> c.cinematicCamera = b);
                toggle(1, y + 144, "Wind streaks", "At speed, streaks of air whip past you (and spiral round you in Super flight).",
                    () -> c.windStreaks, b -> c.windStreaks = b);
                toggle(0, y + 168, "Wind roar", "A rush of wind that rises with your speed.", () -> c.windSound, b -> c.windSound = b);
                toggle(1, y + 168, "Sound barrier", "Breaking the sound barrier: a flash, a shockwave ring and a boom.", () -> c.soundBarrier, b -> c.soundBarrier = b);
                addDrawableChild(ButtonWidget.builder(Text.literal("Fine-tune effects...").formatted(Formatting.AQUA), b -> client.setScreen(new EffectsTuneScreen(this)))
                    .dimensions(col(1), y + 192, 150, 20).build());
                toggle(0, y + 192, "Cutscenes", "Cutscenes for Chaos Emeralds, bosses arriving and new places.", () -> c.cutscenes, b -> c.cutscenes = b);
                toggle(1, y + 120, "Gem beams", "Dropped emeralds and gems shine a beam of light upward so you can spot them.",
                    () -> c.gemBeams, b -> c.gemBeams = b);
            }
            case 5 -> {
                addDrawableChild(ButtonWidget.builder(Text.literal("Level Select").formatted(Formatting.YELLOW, Formatting.BOLD), b -> client.setScreen(new LevelSelectScreen(this)))
                    .dimensions(col(0), y, 150, 24).tooltip(Tooltip.of(Text.literal("Every level on the server: play one, see the records. (Key: L)"))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("2D Level Editor").formatted(Formatting.AQUA, Formatting.BOLD), b -> client.setScreen(new LevelEditorScreen(this)))
                    .dimensions(col(1), y, 150, 24).tooltip(Tooltip.of(Text.literal("Paint a side-on level on a tile grid and build it into the world."))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Trail Editor"), b -> {
                    // the trail editor edits your look, so it goes through the Style screen (which saves it)
                    StyleScreen st = new StyleScreen(this);
                    if (StyleClient.editing.trailSpec().isEmpty())
                        StyleClient.editing = StyleClient.editing.withTrailSpec("t=0;c=ff2a2a,ffd21a,3a7bff;m=1;s=16;w=4;d=2;h=1;p=2;n=0;v=1");
                    client.setScreen(new TrailEditorScreen(st));
                })
                    .dimensions(col(0), y + 30, 150, 20).tooltip(Tooltip.of(Text.literal("Design your own Super trail."))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Presets"), b -> client.setScreen(new PresetScreen(this)))
                    .dimensions(col(1), y + 30, 150, 20).tooltip(Tooltip.of(Text.literal("Save, share and load whole looks."))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Animation slots..."), b -> client.setScreen(new AnimSlotsScreen(this)))
                    .dimensions(col(0), y + 78, 150, 20).tooltip(Tooltip.of(Text.literal("Custom animations for moves, events, abilities and emotes."))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Animations & themes..."), b -> client.setScreen(new StyleScreen(this)))
                    .dimensions(col(0), y + 54, 150, 20).tooltip(Tooltip.of(Text.literal("Custom animations, the animation and theme galleries."))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Guide"), b -> client.setScreen(new GuideScreen()))
                    .dimensions(col(1), y + 54, 150, 20).build());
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

    static final class FloatSlider extends SliderWidget {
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
