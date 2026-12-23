package dev.chaossuper.client;

import dev.chaossuper.sonic.Style;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/** Everyone's Sonic style on this client: aura colours, speed trails and victory poses. */
public final class StyleClient {
    private StyleClient() {}

    public static final Map<Integer, Style.Data> STYLES = new HashMap<>();
    /** entity id -> client tick the victory pose started. */
    public static final Map<Integer, Long> POSING = new HashMap<>();
    private static final Map<Integer, Vec3d> LAST = new HashMap<>();
    private static long ticks;

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(Style.SyncPayload.ID, (p, ctx) -> STYLES.put(p.entityId(), p.data()));
        ClientPlayNetworking.registerGlobalReceiver(Style.PosePayload.ID, (p, ctx) -> POSING.put(p.entityId(), ticks));
        ClientPlayNetworking.registerGlobalReceiver(Style.AnimPayload.ID, (p, ctx) -> {
            var map = CustomAnims.REMOTE.computeIfAbsent(p.entityId(), k -> new HashMap<>());
            if (p.json().isEmpty()) { map.remove(p.slot()); return; }
            try { map.put(p.slot(), CustomAnims.parseOne(p.json())); } catch (Exception ignored) {}
        });
        CustomAnims.reload();
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> { STYLES.clear(); POSING.clear(); CustomAnims.REMOTE.clear(); });
    }

    /** While the Style screen is open: the unsaved choices, shown on your own model so you can preview them. */
    public static Style.Data editing;
    /** Preview: which animation to show on your model (0 none, 1 transform, 2 homing, 3 fly, 4 run, 5 revert, 6 victory) and when it started. */
    public static int previewAnim;
    public static long previewStart;

    public static Style.Data of(PlayerEntity p) {
        if (editing != null && p == MinecraftClient.getInstance().player) return editing;
        return STYLES.getOrDefault(p.getId(), Style.Data.DEFAULT);
    }

    public static long ticks() { return ticks; }

    /** The aura colour for a player: their own pick, or the form's. */
    public static int aura(PlayerEntity p, ClientState.FormInfo f, float time) {
        int c = of(p).aura();
        return c >= 0 ? c : SuperAuraFeature.formColor(f, time);
    }

    /** How far into their victory pose a player is (0..1), or -1 if not posing. */
    public static float posing(PlayerEntity p, float tickDelta) {
        Long t = POSING.get(p.getId());
        if (t == null) return -1;
        float age = (ticks - t + tickDelta) / 50f;
        if (age > 1) { POSING.remove(p.getId()); return -1; }
        return age;
    }

    public static void tick(MinecraftClient mc) {
        ticks++;
        if (mc.world == null || mc.isPaused()) return;
        for (PlayerEntity p : mc.world.getPlayers()) {
            Style.Data s = of(p);
            Vec3d now = p.getPos();
            Vec3d prev = LAST.put(p.getId(), now);
            if (prev == null || p.isInvisible() || p.isSpectator()) continue;
            double speed = now.distanceTo(prev);
            var f = ClientState.form(p.getId());
            boolean sup = f != null && f.active() && !f.transforming();
            if (sup) extras(mc, p, s, f, speed);
            transformBurst(mc, p, s, f);
            spinSparks(mc, p, s);
            if (s.trail() == 0) continue;
            if (s.trail() == Style.Data.CUSTOM_TRAIL) {
                customTrail(mc, p, s, sup, prev, now, speed);
                continue;
            }
            if (speed < (sup ? 0.35 : 0.55) || p.isSpectator()) continue;
            int col = s.trailColor() >= 0 ? s.trailColor() : sup ? SuperAuraFeature.formColor(f, ticks) : 0x3A7BFF;
            double len = switch (s.opt(Style.Data.TRAIL_LEN)) { case 0 -> 0.5; case 2 -> 1.8; default -> 1.0; };
            int steps = (int) Math.min(18, Math.ceil(speed * 3 * len));
            for (int i = 0; i < steps; i++) {
                Vec3d at = prev.lerp(now, i / (double) steps).add(0, 0.9, 0);
                trail(mc, s.trail(), col, at, i);
            }
        }
    }

    public static final String[] TRAIL_LENGTHS = {"Short", "Normal", "Long"};
    public static final String[] AURA_SIZES = {"Off", "Small", "Normal", "Big"};
    public static final String[] FOOTSTEPS = {"None", "Sparks", "Rings", "Petals", "Embers", "Snow", "Bubbles"};
    public static final String[] SPARKLES = {"Off", "Some", "Lots"};
    public static final String[] PULSES = {"Calm", "Normal", "Wild"};
    public static final String[] BURSTS = {"None", "Ring", "Pillar", "Stars", "Petals"};
    public static final String[] HOVERS = {"None", "Rings", "Wind", "Sparks"};
    public static final String[] SPARKLE_COLORS = {"Form's", "White", "Gold", "Rainbow"};
    private static final java.util.Set<Integer> TRANSFORMING = new java.util.HashSet<>();

    /** Footsteps and idle sparkles while Super. */
    private static void extras(MinecraftClient mc, PlayerEntity p, Style.Data s, ClientState.FormInfo f, double speed) {
        var w = mc.world;
        var r = w.random;
        int col = aura(p, f, ticks);
        int steps = s.opt(Style.Data.FOOTSTEPS);
        if (steps > 0 && p.isOnGround() && speed > 0.08 && ticks % 3 == 0) {
            double x = p.getX(), y = p.getY() + 0.05, z = p.getZ();
            switch (steps) {
                case 1 -> { for (int k = 0; k < 2; k++) w.addParticle(ParticleTypes.ELECTRIC_SPARK, x + r.nextGaussian() * 0.2, y, z + r.nextGaussian() * 0.2, 0, 0.05, 0); }
                case 2 -> w.addParticle(new DustParticleEffect(new Vector3f(1f, 0.85f, 0.2f), 1.2f), x, y + 0.1, z, 0, 0, 0);
                case 3 -> w.addParticle(ParticleTypes.CHERRY_LEAVES, x + r.nextGaussian() * 0.2, y + 0.2, z + r.nextGaussian() * 0.2, 0, 0, 0);
                case 4 -> w.addParticle(ParticleTypes.SMALL_FLAME, x + r.nextGaussian() * 0.15, y, z + r.nextGaussian() * 0.15, 0, 0.02, 0);
                case 5 -> w.addParticle(ParticleTypes.SNOWFLAKE, x + r.nextGaussian() * 0.2, y + 0.1, z + r.nextGaussian() * 0.2, 0, 0.03, 0);
                case 6 -> w.addParticle(ParticleTypes.BUBBLE_POP, x + r.nextGaussian() * 0.2, y + 0.1, z + r.nextGaussian() * 0.2, 0, 0.04, 0);
                default -> {}
            }
        }
        int sparkle = s.opt(Style.Data.SPARKLES);
        if (sparkle > 0 && r.nextFloat() < (sparkle == 1 ? 0.15f : 0.55f)) {
            double x = p.getX() + r.nextGaussian() * 0.5, y = p.getY() + r.nextDouble() * 2.0, z = p.getZ() + r.nextGaussian() * 0.5;
            int sc = switch (s.opt(Style.Data.SPARKLE_COLOR)) {
                case 1 -> 0xFFFFFF; case 2 -> 0xFFD21A; case 3 -> java.awt.Color.HSBtoRGB(r.nextFloat(), 0.8f, 1f) & 0xFFFFFF; default -> col;
            };
            if (r.nextBoolean() && s.opt(Style.Data.SPARKLE_COLOR) <= 1) w.addParticle(ParticleTypes.END_ROD, x, y, z, 0, 0.005, 0);
            else w.addParticle(new DustParticleEffect(rgb(sc), 0.7f), x, y, z, 0, 0.02, 0);
        }
        int hover = s.opt(Style.Data.HOVER);
        if (hover > 0 && !p.isOnGround() && ticks % 2 == 0) {
            double a = ticks * 0.35, y = p.getY() - 0.2;
            for (int k = 0; k < 2; k++) {
                double ang = a + k * Math.PI, rad = 0.6;
                double x = p.getX() + Math.cos(ang) * rad, z = p.getZ() + Math.sin(ang) * rad;
                switch (hover) {
                    case 1 -> w.addParticle(new DustParticleEffect(rgb(col), 0.9f), x, y, z, 0, 0, 0);
                    case 2 -> w.addParticle(ParticleTypes.CLOUD, x, y, z, 0, -0.03, 0);
                    default -> w.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, 0, -0.05, 0);
                }
            }
        }
    }

    private static final java.util.Map<String, dev.chaossuper.sonic.TrailSpec> SPECS = new java.util.HashMap<>();
    private static final java.util.Random TRAIL_RANDOM = new java.util.Random();

    public static dev.chaossuper.sonic.TrailSpec spec(String s) {
        if (SPECS.size() > 64) SPECS.clear();
        return SPECS.computeIfAbsent(s == null ? "" : s, dev.chaossuper.sonic.TrailSpec::parse);
    }

    /** A trail made in the trail editor. */
    private static void customTrail(MinecraftClient mc, PlayerEntity p, Style.Data s, boolean sup, Vec3d prev, Vec3d now, double speed) {
        var t = spec(s.trailSpec());
        double min = t.when == 1 ? 0.06 : sup ? 0.35 : 0.55;
        if (speed < min || t.when == 2 && !sup) return;
        double len = switch (s.opt(Style.Data.TRAIL_LEN)) { case 0 -> 0.5; case 2 -> 1.8; default -> 1.0; };
        int steps = (int) Math.min(18, Math.ceil(Math.max(1, speed * 3) * len));
        Vec3d dir = now.subtract(prev);
        Vec3d side = dir.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : new Vec3d(-dir.z, 0, dir.x).normalize();
        double baseY = switch (t.height) { case 0 -> 0.15; case 2 -> 1.6; default -> 0.9; };
        var w = mc.world;
        var r = w.random;
        double spread = t.spread * 0.05;
        for (int i = 0; i < steps; i++) {
            Vec3d at = prev.lerp(now, i / (double) steps);
            double phase = (ticks + i / (double) steps) * 0.9;
            for (int k = 0; k < t.density; k++) {
                double y = t.height == 3 ? r.nextDouble() * 1.8 : baseY;
                Vec3d off = switch (t.shape) {
                    case 1 -> side.multiply(Math.cos(phase) * (0.3 + spread)).add(0, Math.sin(phase) * (0.3 + spread), 0);
                    case 2 -> side.multiply(Math.cos(phase + k * Math.PI) * (0.3 + spread)).add(0, Math.sin(phase + k * Math.PI) * (0.3 + spread), 0);
                    case 3 -> side.multiply(((ticks + i) % 4 < 2 ? 1 : -1) * (0.2 + spread));
                    case 4 -> new Vec3d(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).multiply(0.25 + spread);
                    default -> new Vec3d(r.nextGaussian() * spread, r.nextGaussian() * spread, r.nextGaussian() * spread);
                };
                double x = at.x + off.x, py = at.y + y + off.y, z = at.z + off.z, vy = t.drift * 0.02;
                int col = t.color(i * t.density + k, ticks, TRAIL_RANDOM);
                float size = t.size / 10f;
                net.minecraft.particle.ParticleEffect fx = switch (t.type) {
                    case 0 -> new DustParticleEffect(rgb(col), size);
                    case 1 -> new net.minecraft.particle.DustColorTransitionParticleEffect(rgb(col), rgb(t.colors.get(t.colors.size() - 1) == col
                        ? 0xFFFFFF : t.colors.get(t.colors.size() - 1)), size);
                    case 2 -> ParticleTypes.ELECTRIC_SPARK;
                    case 3 -> ParticleTypes.END_ROD;
                    case 4 -> ParticleTypes.FLAME;
                    case 5 -> ParticleTypes.SOUL_FIRE_FLAME;
                    case 6 -> ParticleTypes.SNOWFLAKE;
                    case 7 -> ParticleTypes.BUBBLE_POP;
                    case 8 -> ParticleTypes.CHERRY_LEAVES;
                    case 9 -> ParticleTypes.HEART;
                    case 10 -> ParticleTypes.NOTE;
                    case 11 -> ParticleTypes.GLOW;
                    case 12 -> ParticleTypes.PORTAL;
                    case 13 -> ParticleTypes.WHITE_ASH;
                    case 14 -> ParticleTypes.SMOKE;
                    case 15 -> ParticleTypes.TOTEM_OF_UNDYING;
                    case 16 -> ParticleTypes.WITCH;
                    case 17 -> ParticleTypes.CRIT;
                    case 18 -> ParticleTypes.ENCHANT;
                    default -> ParticleTypes.CLOUD;
                };
                w.addParticle(fx, x, py, z, 0, vy, 0);
            }
        }
    }

    /** The extra burst picked under Look > Burst, once as someone starts transforming. */
    private static void transformBurst(MinecraftClient mc, PlayerEntity p, Style.Data s, ClientState.FormInfo f) {
        boolean now = f != null && f.transforming();
        if (!now) { TRANSFORMING.remove(p.getId()); return; }
        if (!TRANSFORMING.add(p.getId())) return;
        int kind = s.opt(Style.Data.BURST);
        if (kind == 0) return;
        var w = mc.world;
        var r = w.random;
        int col = aura(p, f, ticks);
        double x = p.getX(), y = p.getY(), z = p.getZ();
        for (int k = 0; k < 48; k++) {
            double ang = k * Math.PI * 2 / 48;
            switch (kind) {
                case 1 -> w.addParticle(new DustParticleEffect(rgb(col), 1.4f), x + Math.cos(ang) * 0.4, y + 0.9, z + Math.sin(ang) * 0.4,
                    Math.cos(ang) * 0.5, 0, Math.sin(ang) * 0.5);
                case 2 -> w.addParticle(ParticleTypes.END_ROD, x + r.nextGaussian() * 0.3, y + k * 0.12, z + r.nextGaussian() * 0.3, 0, 0.1, 0);
                case 3 -> w.addParticle(ParticleTypes.FIREWORK, x, y + 1, z, r.nextGaussian() * 0.25, r.nextGaussian() * 0.25, r.nextGaussian() * 0.25);
                default -> w.addParticle(ParticleTypes.CHERRY_LEAVES, x + r.nextGaussian() * 0.8, y + 1 + r.nextDouble(), z + r.nextGaussian() * 0.8, 0, 0, 0);
            }
        }
    }

    /** Coloured sparks while spin dashing or charging, in your Spin colour (blue if unset). */
    private static void spinSparks(MinecraftClient mc, PlayerEntity p, Style.Data s) {
        var a = ClientState.action(p.getId());
        if (a == null || (a.action() != dev.chaossuper.net.Net.ACTION_SPIN_CHARGE && a.action() != dev.chaossuper.net.Net.ACTION_SPIN_DASH)) return;
        if (mc.world.random.nextFloat() > 0.6f) return;
        int c = s.spinColor() < 0 ? 0x2B6CFF : s.spinColor();
        var r = mc.world.random;
        mc.world.addParticle(new DustParticleEffect(rgb(c), 1f), p.getX() + r.nextGaussian() * 0.3, p.getY() + 0.3 + r.nextDouble() * 0.4,
            p.getZ() + r.nextGaussian() * 0.3, 0, 0.02, 0);
    }

    private static Vector3f rgb(int c) {
        return new Vector3f(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f);
    }

    private static void trail(MinecraftClient mc, int style, int col, Vec3d at, int i) {
        var w = mc.world;
        var r = w.random;
        switch (style) {
            case 1 -> { // classic streak
                w.addParticle(new DustParticleEffect(rgb(col), 1.4f), at.x, at.y - 0.3 + r.nextGaussian() * 0.15, at.z, 0, 0, 0);
                w.addParticle(new DustParticleEffect(rgb(col), 1.1f), at.x, at.y + 0.2 + r.nextGaussian() * 0.15, at.z, 0, 0, 0);
            }
            case 2 -> { // rainbow
                for (int k = 0; k < 3; k++) {
                    int c = MathHelper.hsvToRgb(((ticks + i * 3 + k * 20) % 120) / 120f, 0.8f, 1f);
                    w.addParticle(new DustParticleEffect(rgb(c), 1.2f), at.x, at.y - 0.5 + k * 0.45, at.z, 0, 0, 0);
                }
            }
            case 3 -> { // sparkles
                w.addParticle(ParticleTypes.END_ROD, at.x + r.nextGaussian() * 0.25, at.y + r.nextGaussian() * 0.3, at.z + r.nextGaussian() * 0.25, 0, 0.01, 0);
                w.addParticle(new DustParticleEffect(rgb(col), 0.8f), at.x, at.y, at.z, 0, 0, 0);
            }
            case 4 -> { // flames
                w.addParticle(ParticleTypes.FLAME, at.x + r.nextGaussian() * 0.2, at.y - 0.6 + r.nextDouble() * 0.9, at.z + r.nextGaussian() * 0.2, 0, 0.02, 0);
                if (i % 2 == 0) w.addParticle(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 0, 0.01, 0);
            }
            case 5 -> { // lightning
                w.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x + r.nextGaussian() * 0.3, at.y + r.nextGaussian() * 0.4, at.z + r.nextGaussian() * 0.3, 0, 0, 0);
                w.addParticle(new DustParticleEffect(rgb(col), 1f), at.x, at.y, at.z, 0, 0, 0);
            }
            case 6 -> { // rings
                if (i % 3 == 0) w.addParticle(ParticleTypes.WAX_ON, at.x, at.y, at.z, 0, 0, 0);
                w.addParticle(new DustParticleEffect(new Vector3f(1f, 0.85f, 0.2f), 0.9f), at.x, at.y + 0.3, at.z, 0, 0, 0);
            }
            case 7 -> { // afterimages: a column of faded colour the height of a body
                for (int k = 0; k < 5; k++)
                    w.addParticle(new DustParticleEffect(rgb(col), 0.7f), at.x, at.y - 0.85 + k * 0.42, at.z, 0, 0, 0);
            }
            default -> {}
        }
    }
}
