package dev.chaossuper.client;

import dev.chaossuper.sonic.Style;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Style & Super forms: everything about how you look, with a live preview of yourself on the left.
 * Tabs: Look (aura, trail, form name), Animations (alternate moves for each action, previewed on your model),
 * and Super forms (form skins, themes and the form effects). Your choices are seen by everyone once saved.
 */
public class StyleScreen extends Screen {
    private static final String[] TABS = {"Look", "Animations", "Super forms", "Abilities", "Music"};
    private static int tab;
    private static int musicPage;
    private String pageLabel = "";
    private final Screen parent;
    private TextFieldWidget name;

    private static final int[] COLORS = {-1, 0x1E5BFF, 0xFFD21A, 0xE01B1B, 0x5AF0E6, 0xFF6FB5, 0xFF9A2A, 0xC4142F, 0x2BE36B, 0x8E3CFF, 0xFFFFFF, 0x30303C};
    private static final String[] COLOR_NAMES = {"Form's own", "Speed Blue", "Super Gold", "Rival Red", "Psychic Cyan", "Rose Pink", "Fox Orange",
        "Guardian Crimson", "Emerald Green", "Royal Purple", "White", "Shadow Black"};

    public StyleScreen(Screen parent, int openTab) {
        this(parent);
        tab = openTab;
    }

    private final java.util.Map<String, String> picksBefore = new java.util.HashMap<>(CustomAnims.PICKED);
    private boolean savedPicks;

    public StyleScreen(Screen parent) {
        super(Text.literal("Style & Super forms"));
        this.parent = parent;
        CustomAnims.reload();
        if (StyleClient.editing == null) {
            var me = net.minecraft.client.MinecraftClient.getInstance().player;
            StyleClient.editing = me == null ? Style.Data.DEFAULT : StyleClient.STYLES.getOrDefault(me.getId(), Style.Data.DEFAULT);
        }
    }

    private static int colorIndex(int color) {
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == color) return i;
        return 0;
    }

    private int left() { return width / 2 - 40; }

    private static int fieldValue(int field) {
        var d = StyleClient.editing;
        return switch (field) {
            case 0 -> d.aura(); case 1 -> d.trail(); case 2 -> d.trailColor(); case 5 -> d.pose();
            case 6 -> d.transformAnim(); case 7 -> d.homingAnim(); case 8 -> d.flyAnim(); case 9 -> d.runAnim(); default -> d.revertAnim();
        };
    }

    /** The animation slot a field belongs to (null for non-animation fields). */
    private static String slotOf(int field) {
        return switch (field) { case 6 -> "transform"; case 7 -> "homing"; case 8 -> "fly"; case 9 -> "run"; case 10 -> "revert"; case 5 -> "victory"; default -> null; };
    }

    /** A cycling choice; {@code anim} (1..6) also plays that animation on the preview. Animation slots also list your custom animations. */
    private void choice(int row, String label, String[] builtIn, int field, int anim, boolean color, String tip) {
        int x = left(), y = 58 + row * 22;
        String slot = slotOf(field);
        java.util.List<String> names = new java.util.ArrayList<>(java.util.List.of(builtIn));
        java.util.List<CustomAnims.Clip> customs = slot == null ? java.util.List.of() : CustomAnims.LOCAL.getOrDefault(slot, java.util.List.of());
        for (CustomAnims.Clip c : customs) names.add("\u2605 " + c.name);
        java.util.function.IntSupplier get = () -> {
            int v = fieldValue(field);
            if (color) return colorIndex(v);
            if (v == Style.CUSTOM) {
                String picked = CustomAnims.PICKED.get(slot);
                for (int i = 0; i < customs.size(); i++) if (customs.get(i).name.equals(picked)) return builtIn.length + i;
                return 0;
            }
            return Math.min(v, builtIn.length - 1);
        };
        int n = names.size();
        boolean custom = color && fieldValue(field) >= 0 && java.util.Arrays.stream(COLORS).noneMatch(c -> c == fieldValue(field));
        addDrawableChild(ButtonWidget.builder(Text.literal(label + ": " + (custom ? "Custom" : names.get(get.getAsInt()))), b -> {
            int i = (get.getAsInt() + (hasShiftDown() ? n - 1 : 1)) % n;
            if (color) StyleClient.editing = StyleClient.editing.with(field, COLORS[i]);
            else if (i < builtIn.length) { StyleClient.editing = StyleClient.editing.with(field, i); if (slot != null) CustomAnims.PICKED.remove(slot); }
            else { StyleClient.editing = StyleClient.editing.with(field, Style.CUSTOM); CustomAnims.PICKED.put(slot, customs.get(i - builtIn.length).name); }
            b.setMessage(Text.literal(label + ": " + names.get(i)));
            if (anim > 0) { StyleClient.previewAnim = anim; StyleClient.previewStart = StyleClient.ticks(); }
        }).dimensions(x, y, 200, 20).tooltip(Tooltip.of(Text.literal(tip + (customs.isEmpty() ? "" : "\n\u2605 = your own animations.") + "\nShift-click goes back."))).build());
        if (anim > 0) addDrawableChild(ButtonWidget.builder(Text.literal("\u25B6"), b -> {
            StyleClient.previewAnim = anim;
            StyleClient.previewStart = StyleClient.ticks();
        }).dimensions(x + 204, y, 20, 20).tooltip(Tooltip.of(Text.literal("Preview it on yourself"))).build());
    }

    /** Music: Super themes per form, your own .ogg files, and the online theme gallery. */
    private void musicTab() {
        ClientConfig.Values c = ClientConfig.v;
        toggle(0, 0, "Super themes", "Music plays while you're Super.", () -> c.superThemes, b -> { c.superThemes = b; if (!b) ThemeClient.clear(); });
        toggle(0, 1, "Hear others'", "Hear other Super players' themes (from where they are). Their gallery themes download by themselves.",
            () -> c.othersThemes, b -> c.othersThemes = b);
        int y1 = 58 + 22;
        addDrawableChild(ButtonWidget.builder(Text.literal("Folder"), b -> {
            try { java.nio.file.Files.createDirectories(CustomThemes.folder()); } catch (Exception ignored) {}
            net.minecraft.util.Util.getOperatingSystem().open(CustomThemes.folder().toFile());
        }).dimensions(left(), y1, 56, 20).tooltip(Tooltip.of(Text.literal(
            "Your themes folder. Put .ogg music files here (Ogg Vorbis, like Minecraft's own music) and they show up in every form's list with a \u266A."))).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Reload"), b -> clearAndInit()).dimensions(left() + 60, y1, 56, 20)
            .tooltip(Tooltip.of(Text.literal("Re-read your themes folder."))).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Online").formatted(Formatting.AQUA), b -> { keepName(); client.setScreen(new ThemeGalleryScreen(this)); })
            .dimensions(left() + 120, y1, 124, 20).tooltip(Tooltip.of(Text.literal(
                "Browse, listen to and download themes other players have shared, or share your own."))).build());
        int per = 8, pages = (ThemeClient.FORMS.length + per - 1) / per;
        musicPage = Math.min(musicPage, pages - 1);
        for (int i = musicPage * per; i < Math.min(ThemeClient.FORMS.length, (musicPage + 1) * per); i++) {
            int form = ThemeClient.FORMS[i];
            String key = dev.chaossuper.power.SuperForms.name(form);
            String t = c.formThemes.getOrDefault(key, "");
            String shown = t.isEmpty() ? "Default" : t.equals("off") ? "Off" : CustomThemes.shown(t);
            int col = i % 2, row = 2 + (i % per) / 2;
            addDrawableChild(ButtonWidget.builder(Text.literal(key + ": " + shown), b -> { keepName(); client.setScreen(new ThemePickerScreen(this, form)); })
                .dimensions(left() + col * 124, 58 + row * 22, 98, 20).tooltip(Tooltip.of(Text.literal(key + "'s theme: " + shown + " (click to change)"))).build());
            String play = t.isEmpty() ? (dev.chaossuper.sonic.Themes.ALL.isEmpty() ? "" : dev.chaossuper.sonic.Themes.ALL.get(0)) : t.equals("off") ? "" : t;
            boolean on = !play.isEmpty() && play.equals(CustomThemes.previewing);
            addDrawableChild(ButtonWidget.builder(Text.literal(on ? "\u25A0" : "\u25B6"), b -> { CustomThemes.togglePreview(play); clearAndInit(); })
                .dimensions(left() + col * 124 + 100, 58 + row * 22, 20, 20).tooltip(Tooltip.of(Text.literal("Listen"))).build());
        }
        if (pages > 1) {
            int py = 58 + 6 * 22;
            addDrawableChild(ButtonWidget.builder(Text.literal("< Forms"), b -> { musicPage = (musicPage + pages - 1) % pages; clearAndInit(); })
                .dimensions(left(), py, 60, 18).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Forms >"), b -> { musicPage = (musicPage + 1) % pages; clearAndInit(); })
                .dimensions(left() + 184, py, 60, 18).build());
            pageLabel = "Page " + (musicPage + 1) + " of " + pages;
        } else pageLabel = "";
    }

    /** Spin colour: the sparks you throw off while spin dashing (and spin charging), picked with the colour picker. */
    private void spinColor(int x, int y) {
        int c = StyleClient.editing.spinColor();
        addDrawableChild(ButtonWidget.builder(Text.literal("Spin \u25A0").styled(st -> st.withColor(c < 0 ? 0x2B6CFF : c)), b -> {
            keepName();
            client.setScreen(new ColorPickerScreen(this, "Spin sparks", StyleClient.editing.spinColor(), true,
                v -> StyleClient.editing = StyleClient.editing.with(4, v)));
        }).dimensions(x, y, 80, 20).tooltip(Tooltip.of(Text.literal("The colour of the sparks you throw off while spin dashing (click to pick)."))).build());
    }

    /** The colour picker button beside a colour option. */
    private void picker(int row, String what, int field) {
        int c = fieldValue(field);
        addDrawableChild(ButtonWidget.builder(Text.literal("\u25A0").styled(st -> st.withColor(c < 0 ? 0xFFFFFF : c)), b -> {
            keepName();
            client.setScreen(new ColorPickerScreen(this, what, fieldValue(field), true, v -> StyleClient.editing = StyleClient.editing.with(field, v)));
        }).dimensions(left() + 204, 58 + row * 22, 40, 20).tooltip(Tooltip.of(Text.literal("Pick any colour"))).build());
    }

    /** A small cycling option for one of the extras (half width). */
    private void opt(int x, int y, String label, String[] names, int k, String tip) {
        java.util.function.IntSupplier get = () -> Math.min(StyleClient.editing.opt(k), names.length - 1);
        addDrawableChild(ButtonWidget.builder(Text.literal(label + ": " + names[get.getAsInt()]), b -> {
            int i = (get.getAsInt() + (hasShiftDown() ? names.length - 1 : 1)) % names.length;
            StyleClient.editing = StyleClient.editing.withOpt(k, i);
            b.setMessage(Text.literal(label + ": " + names[i]));
        }).dimensions(x, y, 80, 20).tooltip(Tooltip.of(Text.literal(tip + "\nShift-click goes back."))).build());
    }

    private void toggle(int row, int col, String label, String tip, BooleanSupplier get, Consumer<Boolean> set) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label + ": " + (get.getAsBoolean() ? "ON" : "OFF")), b -> {
            set.accept(!get.getAsBoolean());
            ClientConfig.save();
            b.setMessage(Text.literal(label + ": " + (get.getAsBoolean() ? "ON" : "OFF")));
        }).dimensions(left() + col * 124, 58 + row * 22, 120, 20).tooltip(Tooltip.of(Text.literal(tip))).build());
    }

    @Override
    protected void init() {
        addDrawableChild(ButtonWidget.builder(Text.literal("Presets").formatted(Formatting.AQUA), b -> { keepName(); client.setScreen(new PresetScreen(this)); })
            .dimensions(width - 70, 6, 64, 18).tooltip(Tooltip.of(Text.literal("Save looks, swap between them, share them as a code, or get them online."))).build());
        int tabW = 80, tx = width / 2 - (TABS.length * (tabW + 2)) / 2;
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            addDrawableChild(ButtonWidget.builder(Text.literal(TABS[i]).formatted(i == tab ? Formatting.GOLD : Formatting.WHITE), b -> {
                keepName();
                tab = t;
                StyleClient.previewAnim = 0;
                clearAndInit();
            }).dimensions(tx + i * (tabW + 2), 34, tabW, 20).build());
        }
        ClientConfig.Values c = ClientConfig.v;
        switch (tab) {
            case 4 -> musicTab();
            case 0 -> {
                choice(0, "Aura colour", COLOR_NAMES, 0, 0, true, "The colour of your Super aura and glow.");
                choice(1, "Speed trail", Style.TRAILS, 1, 0, false, "What you leave behind when you run fast (previewed below you).");
                choice(2, "Trail colour", COLOR_NAMES, 2, 0, true, "Form's own: blue, or your form's colour while Super.");
                picker(0, "Aura colour", 0);
                addDrawableChild(ButtonWidget.builder(Text.literal("\u270E"), b -> { keepName(); client.setScreen(new TrailEditorScreen(this)); })
                    .dimensions(left() + 204, 58 + 22, 40, 20).tooltip(Tooltip.of(Text.literal(
                        "Trail editor: build your own trail (particle, up to 4 colours, size, spread, shape and more)."))).build());
                picker(2, "Trail colour", 2);
                name = new TextFieldWidget(textRenderer, left(), 58 + 3 * 22, 200, 20, Text.literal("Form name"));
                name.setMaxLength(32);
                name.setText(StyleClient.editing.formName());
                name.setPlaceholder(Text.literal("Name your Super form...").formatted(Formatting.DARK_GRAY));
                name.setTooltip(Tooltip.of(Text.literal("Shown when you transform instead of the form's usual name. Leave empty for the normal name.")));
                name.setChangedListener(s -> StyleClient.editing = StyleClient.editing.named(s));
                addDrawableChild(name);
                int oy = 58 + 4 * 22 + 2;
                opt(left(), oy, "Trail", StyleClient.TRAIL_LENGTHS, Style.Data.TRAIL_LEN, "How long your speed trail is.");
                opt(left() + 82, oy, "Aura", StyleClient.AURA_SIZES, Style.Data.AURA_SIZE, "How big your Super aura is (or off).");
                opt(left() + 164, oy, "Pulse", StyleClient.PULSES, Style.Data.PULSE, "How your aura breathes: calm, normal or wild.");
                opt(left(), oy + 22, "Steps", StyleClient.FOOTSTEPS, Style.Data.FOOTSTEPS, "What your feet leave behind while you're Super.");
                opt(left() + 82, oy + 22, "Sparkle", StyleClient.SPARKLES, Style.Data.SPARKLES, "Sparkles drifting around you while you're Super.");
                opt(left() + 164, oy + 22, "Colour", StyleClient.SPARKLE_COLORS, Style.Data.SPARKLE_COLOR, "The colour of your sparkles.");
                opt(left(), oy + 44, "Burst", StyleClient.BURSTS, Style.Data.BURST, "An extra burst when you transform.");
                opt(left() + 82, oy + 44, "Hover", StyleClient.HOVERS, Style.Data.HOVER, "What swirls under you while you fly Super.");
                spinColor(left() + 164, oy + 44);
            }
            case 1 -> {
                choice(0, "Transform", Style.TRANSFORM_ANIMS, 6, 1, false, "How you power up.");
                choice(1, "Homing attack", Style.HOMING_ANIMS, 7, 2, false, "Spin ball, flying kick or dive punch.");
                choice(2, "Flying", Style.FLY_ANIMS, 8, 3, false, "How you fly while Super.");
                choice(3, "Running", Style.RUN_ANIMS, 9, 4, false, "How you run at speed.");
                choice(4, "Reverting", Style.REVERT_ANIMS, 10, 5, false, "What you do when the form wears off.");
                choice(5, "Victory pose", Style.POSES, 5, 6, false, "Struck right after you transform, or any time with /chaossuper pose.");
                int by = 58 + 6 * 22 + 2;
                addDrawableChild(ButtonWidget.builder(Text.literal("Folder"), b -> {
                    try { java.nio.file.Files.createDirectories(CustomAnims.folder()); } catch (Exception ignored) {}
                    net.minecraft.util.Util.getOperatingSystem().open(CustomAnims.folder().toFile());
                }).dimensions(left(), by, 52, 20).tooltip(Tooltip.of(Text.literal(
                    "Your animations folder. Put Blockbench projects (.bbmodel) or Bedrock animation files (.animation.json) here. Name each animation after its slot, "
                        + "like victory.backflip or fly.cool_glide, and it shows up in that list with a \u2605. Bones: head, body, rightArm, leftArm, rightLeg, leftLeg."))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Template"), b -> {
                    try {
                        var out = CustomAnims.exportTemplate();
                        b.setMessage(Text.literal("Saved!").formatted(Formatting.GREEN));
                        net.minecraft.util.Util.getOperatingSystem().open(out.getParent().toFile());
                    } catch (Exception e) {
                        b.setMessage(Text.literal("Failed").formatted(Formatting.RED));
                        dev.chaossuper.ChaosSuper.LOGGER.warn("Template export failed", e);
                    }
                }).dimensions(left() + 56, by, 52, 20).tooltip(Tooltip.of(Text.literal(
                    "Saves chaossuper_template.bbmodel: the player model with every built-in animation in it, to open in Blockbench and build from."))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Reload"), b -> { CustomAnims.reload(); clearAndInit(); })
                    .dimensions(left() + 112, by, 44, 20).tooltip(Tooltip.of(Text.literal(
                        CustomAnims.lastError.isEmpty() ? "Re-read your animations folder." : "Last problem: " + CustomAnims.lastError))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Online").formatted(Formatting.AQUA), b -> { keepName(); client.setScreen(new GalleryScreen(this)); })
                    .dimensions(left() + 160, by, 64, 20).tooltip(Tooltip.of(Text.literal(
                        "Browse, preview and download animations other players have shared, or share your own."))).build());
            }
            case 3 -> {
                addDrawableChild(ButtonWidget.builder(Text.literal("Chaos: " + chaosMode(c.chaosControlMode)), b -> {
                    int[] order = {0, 1, 3, 4};
                    int idx = 0;
                    for (int i = 0; i < order.length; i++) if (order[i] == c.chaosControlMode) idx = i;
                    c.chaosControlMode = order[(idx + 1) % order.length];
                    ClientConfig.save();
                    b.setMessage(Text.literal("Chaos: " + chaosMode(c.chaosControlMode)));
                }).dimensions(left(), 58, 120, 20).tooltip(Tooltip.of(Text.literal(
                    "What your Chaos Control key does: stop time, Warp where you look, Time Warp back five seconds (all seven Time Stones, or Omega), "
                        + "or Phantom (Phantom Ruby). Sneak + Chaos Control is Chaos Blast."))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Use it now").formatted(Formatting.AQUA),
                    b -> ClientPlayNetworking.send(new dev.chaossuper.net.Net.ChaosControlPayload(c.chaosControlMode))).dimensions(left() + 124, 58, 120, 20).build());
                toggle(1, 0, "Sonic flight", "Fly where you look, build speed, glide, sprint to boost (off: plain creative flight).", () -> c.dynamicFlight, b -> c.dynamicFlight = b);
                toggle(1, 1, "Sonic running", "Speed builds the longer you run and carries through jumps.", () -> c.dynamicRunning, b -> c.dynamicRunning = b);
                toggle(2, 0, "Run on water", "Run across water when you're fast enough.", () -> c.waterRunning, b -> c.waterRunning = b);
                toggle(2, 1, "Momentum for all", "Ordinary running has momentum too: skid to a stop, turn wide at speed.", () -> c.everyoneMomentum, b -> c.everyoneMomentum = b);
                toggle(3, 0, "Wall run & jump", "Outside Super: sprint-jump along a wall to run on it, and jump off walls.", () -> c.wallMoves, b -> c.wallMoves = b);
                toggle(3, 1, "Drop Dash", "Jump, hold jump again in the air, land holding it to rocket off.", () -> c.dropDash, b -> c.dropDash = b);
                toggle(4, 0, "Peel out dash", "Your spin dash revs as a peel out (figure-8 legs) instead of a ball.", () -> c.peelOut, b -> c.peelOut = b);
                toggle(4, 1, "Skydiving", "Long falls become a skydive: WASD to steer, W to dive, S to slow.", () -> c.skydiving, b -> c.skydiving = b);
                toggle(5, 0, "Boost moves", "Boost (V), air boost, quick step, slide, stomp and bounce, trick combos, Cyloop (U) and parry (X).",
                    () -> c.boostMoves, b -> c.boostMoves = b);
            }
            default -> {
                addDrawableChild(ButtonWidget.builder(Text.literal("Form skins...").formatted(Formatting.GOLD), b -> { keepName(); client.setScreen(new FormSkinsScreen(this)); })
                    .dimensions(left(), 58, 120, 20).tooltip(Tooltip.of(Text.literal("Give each Super form its own skin."))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Super themes..."), b -> { keepName(); client.setScreen(new ThemesScreen(this)); })
                    .dimensions(left() + 124, 58, 120, 20).tooltip(Tooltip.of(Text.literal("The music that plays while you're Super."))).build());
                toggle(1, 0, "Energy aura", "The crackling aura around Super players.", () -> c.aura, b -> c.aura = b);
                toggle(1, 1, "Golden skin", "Tint Super players gold (Hyper shimmers).", () -> c.goldTint, b -> c.goldTint = b);
                toggle(2, 0, "Hyper rainbow", "Hyper cycles through the emeralds' colours.", () -> c.hyperRainbow, b -> c.hyperRainbow = b);
                toggle(2, 1, "Emerald orbit", "The emeralds spin round you while you transform.", () -> c.transformOrbit, b -> c.transformOrbit = b);
                toggle(3, 0, "Orbit while Super", "Keep the emeralds circling you the whole time.", () -> c.orbitWhileActive, b -> c.orbitWhileActive = b);
                toggle(3, 1, "Show form skins", "Show players' custom form skins.", () -> c.formSkins, b -> c.formSkins = b);
                toggle(4, 0, "Tint form skins", "Tint custom form skins gold as well.", () -> c.tintCustomSkins, b -> c.tintCustomSkins = b);
                addDrawableChild(new ChaosMenuScreen.FloatSlider(left() + 124, 58 + 4 * 22, 120, "Aura opacity", 0f, 1f, c.auraOpacity, v -> { c.auraOpacity = v; ClientConfig.save(); }));
            }
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Save").formatted(Formatting.GOLD), b -> { save(); close(); })
            .dimensions(width / 2 - 102, height - 28, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(ScreenTexts.CANCEL, b -> { StyleClient.editing = null; close(); })
            .dimensions(width / 2 + 2, height - 28, 100, 20).build());
    }

    private static String chaosMode(int m) {
        return switch (m) { case 1 -> "Warp"; case 3 -> "Time Warp"; case 4 -> "Phantom"; default -> "Time stop"; };
    }

    private void keepName() {
        if (name != null) StyleClient.editing = StyleClient.editing.named(name.getText());
    }

    private void save() {
        keepName();
        ClientPlayNetworking.send(new Style.SetPayload(StyleClient.editing.clean()));
        // send the custom animations you picked (and clear the slots you didn't)
        int[] fields = {6, 7, 8, 9, 10, 5};
        for (int f : fields) {
            String slot = slotOf(f);
            CustomAnims.Clip c = fieldValue(f) == Style.CUSTOM ? CustomAnims.local(slot, CustomAnims.PICKED.getOrDefault(slot, "")) : null;
            String json = c == null ? "" : c.toJson();
            if (json.length() > 24000) json = "";
            ClientPlayNetworking.send(new Style.AnimPayload(0, slot, json));
            var me0 = client.player;
            if (me0 != null) {
                var map = CustomAnims.REMOTE.computeIfAbsent(me0.getId(), k -> new java.util.HashMap<>());
                if (c == null) map.remove(slot); else map.put(slot, c);
            }
        }
        savedPicks = true;
        var me = client.player;
        if (me != null) StyleClient.STYLES.put(me.getId(), StyleClient.editing.clean());
        StyleClient.editing = null;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 16, 0xFFD21A);
        if (tab == 4 && !pageLabel.isEmpty()) ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(pageLabel), left() + 122, 58 + 6 * 22 + 5, 0xAAAAAA);
        // the preview: you, turning slowly, doing whatever's being previewed
        int px = left() - 90, top = 58, bottom = height - 36;
        ctx.fill(px - 60, top, px + 60, bottom, 0x66000000);
        var me = client.player;
        if (me != null) {
            float spin = (StyleClient.ticks() + delta) * 0.04f;
            InventoryScreen.drawEntity(ctx, px - 58, top + 2, px + 58, bottom - 30, Math.max(20, (bottom - top) / 3), 0.0625f,
                px + MathHelper.sin(spin) * 60, top + 40, me);
        }
        trailPreview(ctx, px - 56, bottom - 22, 112, delta);
        var d = StyleClient.editing;
        if (tab == 0) {
            if (d.aura() >= 0) ctx.fill(left() + 204, 62, left() + 216, 74, 0xFF000000 | d.aura());
            if (d.trailColor() >= 0) ctx.fill(left() + 204, 62 + 44, left() + 216, 74 + 44, 0xFF000000 | d.trailColor());

        }
        if (StyleClient.previewAnim != 0)
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("preview").formatted(Formatting.ITALIC), px, top + 4, 0x88FFFFFF);
        ctx.drawTextWithShadow(textRenderer, Text.literal("Others see it once you save").formatted(Formatting.DARK_GRAY),
            width / 2 + 106, height - 22, 0x777777);
    }

    /** A little animated sample of the trail, under the preview. */
    private void trailPreview(DrawContext ctx, int x, int y, int w, float delta) {
        var d = StyleClient.editing;
        if (d.trail() == 0) {
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("no trail").formatted(Formatting.DARK_GRAY), x + w / 2, y + 2, 0x777777);
            return;
        }
        float t = StyleClient.ticks() + delta;
        if (d.trail() == Style.Data.CUSTOM_TRAIL) { TrailEditorScreen.drawPreview(ctx, StyleClient.spec(d.trailSpec()), x, y + 6, w, t); return; }
        int col = d.trailColor() >= 0 ? d.trailColor() : 0x3A7BFF;
        for (int i = 0; i < w; i += 3) {
            float fade = i / (float) w;
            int a = (int) (255 * fade);
            int yy = y + 6 + (int) (MathHelper.sin((i + t * 3) * 0.12f) * 3);
            int c = switch (d.trail()) {
                case 2 -> MathHelper.hsvToRgb(((i + t * 4) % 120) / 120f, 0.8f, 1f);
                case 4 -> ((i + (int) t) / 3) % 2 == 0 ? 0xFF7A1A : 0xFFD21A;
                case 5 -> ((i * 7 + (int) t * 13) % 5 == 0) ? 0xFFFFFF : col;
                case 6 -> 0xFFD21A;
                default -> col;
            };
            if (d.trail() == 3 && ((i * 31 + (int) t * 7) % 9) != 0) continue; // sparkles: scattered points
            if (d.trail() == 6 && (i % 12) > 3) continue; // rings: spaced out
            int h = d.trail() == 7 ? 10 : d.trail() == 5 ? 1 + (i * 13 + (int) t) % 4 : 3;
            ctx.fill(x + i, yy - h / 2, x + i + 2, yy + h / 2 + 1, (a << 24) | c);
        }
    }

    @Override
    public void removed() {
        StyleClient.previewAnim = 0;
        super.removed();
    }

    @Override public void close() {
        if (!savedPicks) { CustomAnims.PICKED.clear(); CustomAnims.PICKED.putAll(picksBefore); }
        StyleClient.previewAnim = 0;
        StyleClient.editing = null;
        CustomThemes.stopPreview();
        client.setScreen(parent);
    }

    /** Test hook: change one choice (used by the CI screenshots via /chaosstyle). */
    public static void set(int field, int value) {
        if (StyleClient.editing != null) StyleClient.editing = StyleClient.editing.with(field, value);
    }
}
