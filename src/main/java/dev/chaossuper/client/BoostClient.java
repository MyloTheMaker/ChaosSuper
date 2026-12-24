package dev.chaossuper.client;

import dev.chaossuper.sonic.BoostMoves;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.InputUtil;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * Boost-era moves from across the series, on your own client. Each is an ability you put in one of your three
 * loadout slots ({@link Loadout}).
 * <ul>
 *   <li><b>Boost</b> (Unleashed / Generations / Forces), hold V: blast forward at top speed, ploughing through
 *   enemies. It drains the <b>boost gauge</b>, which rings, defeats, tricks, parries and Cyloops refill. Super never
 *   runs out.</li>
 *   <li><b>Air Boost</b> (Generations): boost in midair for one dash forward.</li>
 *   <li><b>Quick Step</b> (Unleashed): double-tap left or right while boosting to hop a lane over.</li>
 *   <li><b>Slide</b> (Generations): crouch while boosting to slide low without losing speed.</li>
 *   <li><b>Stomp</b> (Unleashed): crouch in midair to slam down; hold jump as you land to <b>Bounce</b> (Adventure 2)
 *   back up, higher each time (three bounces).</li>
 *   <li><b>Trick combos</b> (Rush): after a spring or launch, tap jump in midair to pull tricks (three a launch).</li>
 *   <li><b>Cyloop</b> (Frontiers), hold U: run a loop and close it round enemies.</li>
 *   <li><b>Parry</b> (Frontiers), X: time it right as you're hit.</li>
 * </ul>
 */
public final class BoostClient {
    private BoostClient() {}

    private static boolean doubleJumped, bouncing;
    private static int lsCharge;
    private static float gauge = 100, shownGauge = 100;
    private static boolean boosting, airBoosted, sentBoost, stomping, wasSneak, wasJump, wasGround = true;
    private static int bounces, tricks, launchedAt = -100, lastRings = -1, boostAge, gaugeFlash;
    private static final int[] lastTap = {-100, -100};
    private static final boolean[] wasSide = new boolean[2];
    private static final List<Vec3d> LOOP = new ArrayList<>();
    private static int loopCd;

    public static void register() {
        Loadout.register();
        ClientPlayNetworking.registerGlobalReceiver(BoostMoves.GaugePayload.ID, (p, ctx) -> {
            gauge = Math.min(100, gauge + p.amount());
            gaugeFlash = 10;
        });
        HudRenderCallback.EVENT.register(BoostClient::hud);
    }

    private static KeyBinding key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chaossuper." + name, InputUtil.Type.KEYSYM, code, "key.categories.chaossuper"));
    }

    /** The three ability slots, above the right of the hotbar: key, ability, cooldown. */
    private static void slots(DrawContext ctx, MinecraftClient mc) {
        if (!ClientConfig.v.boostMoves) return;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        int x0 = w / 2 + 91 + 6, y = h - 22;
        for (int i = 0; i < 3; i++) {
            var a = Loadout.slot(i);
            int x = x0 + i * 24;
            boolean active = Loadout.held(a) || a == Loadout.Ability.BOOST && boosting;
            ctx.fill(x, y, x + 22, y + 20, active ? 0xC03FC8FF : 0xB0000000);
            float cool = Loadout.cooling(a);
            if (cool > 0) ctx.fill(x, y + (int) (20 * (1 - cool)), x + 22, y + 20, 0x90FF5050);
            String k = Loadout.KEYS[i].getBoundKeyLocalizedText().getString();
            ctx.drawTextWithShadow(mc.textRenderer, k.length() > 2 ? k.substring(0, 2) : k, x + 2, y + 2, 0xFFFFD24A);
            String abbr = a.title.replaceAll("[^A-Z]", "");
            ctx.drawTextWithShadow(mc.textRenderer, abbr.length() > 3 ? abbr.substring(0, 3) : abbr, x + 3, y + 11, 0xFFFFFFFF);
        }
    }

    private static boolean superOn() {
        var f = ClientState.local();
        return f != null && f.active();
    }

    private static Vec3d forward(ClientPlayerEntity p) {
        float yaw = p.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        return new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.currentScreen != null && !boosting) return;
        if (gaugeFlash > 0) gaugeFlash--;
        Loadout.poll();
        boolean on = ClientConfig.v.boostMoves && !p.getAbilities().flying && !p.isFallFlying() && !p.hasVehicle() && !p.isSpectator();
        boolean ground = p.isOnGround(), sneak = mc.options.sneakKey.isPressed(), jump = mc.options.jumpKey.isPressed();
        // rings refill the gauge
        int rings = dev.chaossuper.item.GemInventory.of(p).rings;
        if (lastRings >= 0 && rings > lastRings) gauge = Math.min(100, gauge + (rings - lastRings) * 2.5f);
        lastRings = rings;
        if (!boosting) gauge = Math.min(100, gauge + 0.05f);

        // ---- boost
        boolean want = on && Loadout.held(Loadout.Ability.BOOST) && (gauge > 0 || superOn());
        // ---- Air Boost: one dash forward in midair (uses the gauge if you have Boost, a cooldown if not)
        if (on && !ground && !airBoosted && Loadout.pressed(Loadout.Ability.AIR_BOOST) && (gauge >= 12 || superOn() || !hasBoost())) {
            airBoosted = true;
            Vec3d f = forward(p).multiply(superOn() ? 2.2 : 1.6);
            p.setVelocity(f.x, Math.max(0.1, p.getVelocity().y * 0.3), f.z);
            if (!superOn() && hasBoost()) gauge = Math.max(0, gauge - 12);
            boostFx(mc, p, true);
        }
        boolean nowBoost = want && ground;
        if (nowBoost && !boosting) boostFx(mc, p, true);
        boosting = nowBoost || (boosting && want && !ground); // keeps the aura through little hops
        if (boosting) {
            boostAge++;
            double speed = superOn() ? 2.2 : 1.45;
            Vec3d f = forward(p);
            Vec3d v = p.getVelocity();
            if (ground) {
                double sp = Math.max(speed, Math.sqrt(v.x * v.x + v.z * v.z) * 0.98);
                p.setVelocity(f.x * sp, v.y, f.z * sp);
            }
            if (!superOn()) gauge = Math.max(0, gauge - 0.55f);
            if (mc.world.random.nextInt(2) == 0) {
                Vec3d c = p.getPos().add(0, 1, 0).add(f.multiply(1.5));
                int col = superOn() ? SuperAuraFeature.formColor(ClientState.local(), p.age) : 0x7FDBFF;
                mc.world.addParticle(new DustParticleEffect(Vec3d.unpackRgb(col).toVector3f(), 1.4f), c.x, c.y, c.z, f.x * 0.2, 0, f.z * 0.2);
            }
        } else boostAge = 0;

        // ---- Quick Step: hop a lane to the side you're holding (left or right; right if neither)
        if (on && Loadout.pressed(Loadout.Ability.QUICK_STEP) && Loadout.ready(Loadout.Ability.QUICK_STEP)) {
            Loadout.used(Loadout.Ability.QUICK_STEP);
            Vec3d f = forward(p);
            boolean left = mc.options.leftKey.isPressed() && !mc.options.rightKey.isPressed();
            Vec3d s = new Vec3d(f.z, 0, -f.x).multiply(left ? 1.1 : -1.1);
            p.addVelocity(s.x, 0.08, s.z);
            p.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.6f, 1.7f);
            HeroPoses.start(p.getId(), HeroPoses.TRICK_KICK);
        }

        // ---- Slide: hold while moving to slide low without losing speed
        if (on && ground && Loadout.held(Loadout.Ability.SLIDE)) {
            Vec3d v = p.getVelocity();
            double sp = Math.sqrt(v.x * v.x + v.z * v.z);
            if (sp > 0.25) {
                Vec3d dir = new Vec3d(v.x, 0, v.z).normalize().multiply(Math.max(sp * 0.995, Math.min(sp, 0.6)));
                p.setVelocity(dir.x, v.y, dir.z);
                HeroPoses.start(p.getId(), HeroPoses.SLIDE);
                if (p.age % 3 == 0) mc.world.addParticle(net.minecraft.particle.ParticleTypes.CLOUD, p.getX(), p.getY() + 0.05, p.getZ(), -dir.x * 0.1, 0.02, -dir.z * 0.1);
            }
        }
        if (boosting != sentBoost) {
            sentBoost = boosting;
            ClientPlayNetworking.send(new BoostMoves.MovePayload(boosting ? 1 : 0, 0, 0, 0, 0));
        }

        // ---- Bounce (Adventure 2): slam down and spring back up, higher each time (three in a row)
        if (on && !ground && Loadout.pressed(Loadout.Ability.BOUNCE) && !stomping && !p.isClimbing() && !p.isTouchingWater()) {
            stomping = true;
            bouncing = true;
            p.setVelocity(p.getVelocity().x * 0.5, -1.8, p.getVelocity().z * 0.5);
            p.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.6f, 1.1f);
        }

        // ---- Stomp
        if (on && !ground && Loadout.pressed(Loadout.Ability.STOMP) && !stomping && !p.isClimbing() && !p.isTouchingWater() && p.fallDistance >= 0 && mc.world.getBlockState(p.getBlockPos().down(2)).isAir()) {
            stomping = true;
            p.setVelocity(p.getVelocity().x * 0.2, -2.2, p.getVelocity().z * 0.2);
            p.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.7f, 0.6f);
        }
        if (stomping && ground) {
            stomping = false;
            ClientPlayNetworking.send(new BoostMoves.MovePayload(2, 0, 0, 0, 0));
            dev.chaossuper.client.fx.SonicFx.shake(0.7f);
            if (bouncing && bounces < 3) { // bounce: higher each time
                bounces++;
                p.setVelocity(p.getVelocity().x, 0.75 + bounces * 0.18, p.getVelocity().z);
                p.playSound(SoundEvents.BLOCK_SLIME_BLOCK_FALL, 0.8f, 1.2f + bounces * 0.15f);
                stomping = false;
            } else bounces = 0;
            bouncing = false;
            p.fallDistance = 0;
        }
        if (stomping) p.fallDistance = 0;

        // ---- trick combos after a launch
        if (p.getVelocity().y > 0.8) launchedAt = p.age;
        if (ground) {
            tricks = 0;
            airBoosted = false;
            if (!stomping && wasGround) bounces = 0;
        }
        if (on && !ground && Loadout.pressed(Loadout.Ability.TRICKS) && p.age - launchedAt < 40 && tricks < 3) {
            tricks++;
            gauge = Math.min(100, gauge + 12);
            gaugeFlash = 10;
            HeroPoses.start(p.getId(), HeroPoses.TRICK);
            p.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8f, 1.2f + tricks * 0.2f);
            p.sendMessage(Text.literal(new String[]{"TRICK!", "GREAT!", "AMAZING!"}[tricks - 1]).formatted(Formatting.GOLD, Formatting.BOLD), true);
        }

        // ---- cyloop: hold, run a loop, close it
        if (loopCd > 0) loopCd--;
        if (on && Loadout.held(Loadout.Ability.CYLOOP) && loopCd == 0) {
            Vec3d here = p.getPos();
            if (LOOP.isEmpty() || LOOP.get(LOOP.size() - 1).squaredDistanceTo(here) > 0.25) LOOP.add(here);
            if (LOOP.size() > 160) LOOP.remove(0);
            for (int i = 0; i < LOOP.size(); i += 2) {
                Vec3d q = LOOP.get(i);
                mc.world.addParticle(new DustParticleEffect(new org.joml.Vector3f(0.4f, 0.8f, 1f), 1f), q.x, q.y + 0.2, q.z, 0, 0, 0);
            }
            for (int i = 0; i < LOOP.size() - 16; i++) {
                if (LOOP.get(i).squaredDistanceTo(here) < 1.6 * 1.6) {
                    var pts = LOOP.subList(i, LOOP.size());
                    Vec3d c = Vec3d.ZERO;
                    for (Vec3d q : pts) c = c.add(q);
                    c = c.multiply(1.0 / pts.size());
                    double r = 0;
                    for (Vec3d q : pts) r += q.subtract(c).horizontalLength();
                    r /= pts.size();
                    if (r >= 1.5) {
                        ClientPlayNetworking.send(new BoostMoves.MovePayload(3, c.x, c.y, c.z, (float) r));
                        dev.chaossuper.client.fx.Visuals.impact(0x7FDBFF);
                        p.playSound(SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.8f, 1.8f);
                        loopCd = 30;
                    }
                    LOOP.clear();
                    break;
                }
            }
        } else LOOP.clear();

        // ---- parry
        if (on && Loadout.pressed(Loadout.Ability.PARRY) && Loadout.ready(Loadout.Ability.PARRY)) {
            Loadout.used(Loadout.Ability.PARRY);
            ClientPlayNetworking.send(new BoostMoves.MovePayload(4, 0, 0, 0, 0));
            HeroPoses.start(p.getId(), HeroPoses.PARRY);
        }

        // ---- homing attack
        if (on && Loadout.pressed(Loadout.Ability.HOMING)) {
            SuperMovement.lock(22);
            ClientPlayNetworking.send(new dev.chaossuper.net.Net.HomingPayload());
        }

        // ---- Sonic Boom
        if (on && Loadout.pressed(Loadout.Ability.SONIC_BOOM) && Loadout.ready(Loadout.Ability.SONIC_BOOM)) {
            Loadout.used(Loadout.Ability.SONIC_BOOM);
            ClientPlayNetworking.send(new BoostMoves.MovePayload(5, 0, 0, 0, 0));
            HeroPoses.start(p.getId(), HeroPoses.TRICK_KICK);
        }

        // ---- Light Speed Attack: hold to charge, let go
        if (on && Loadout.held(Loadout.Ability.LIGHT_SPEED) && Loadout.ready(Loadout.Ability.LIGHT_SPEED)) {
            lsCharge++;
            if (lsCharge % 2 == 0) for (int k = 0; k < 3; k++) {
                double a = p.age * 0.5 + k * 2.1;
                mc.world.addParticle(net.minecraft.particle.ParticleTypes.END_ROD, p.getX() + Math.cos(a) * 0.8, p.getY() + 0.3 + (lsCharge % 20) * 0.08, p.getZ() + Math.sin(a) * 0.8, 0, 0, 0);
            }
            if (lsCharge == 15) p.playSound(SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.6f, 2f);
        } else {
            if (lsCharge >= 15 && Loadout.ready(Loadout.Ability.LIGHT_SPEED)) {
                Loadout.used(Loadout.Ability.LIGHT_SPEED);
                ClientPlayNetworking.send(new BoostMoves.MovePayload(6, 0, 0, 0, 0));
                dev.chaossuper.client.fx.Visuals.impact(0xBFF4FF);
            }
            lsCharge = 0;
        }

        // ---- Blue Tornado
        if (on && Loadout.pressed(Loadout.Ability.TORNADO) && Loadout.ready(Loadout.Ability.TORNADO)) {
            Loadout.used(Loadout.Ability.TORNADO);
            ClientPlayNetworking.send(new BoostMoves.MovePayload(7, 0, 0, 0, 0));
            HeroPoses.start(p.getId(), HeroPoses.TRICK);
        }

        // ---- Drift: turn hard at speed without losing it
        if (on && ground && Loadout.held(Loadout.Ability.DRIFT)) {
            Vec3d v = p.getVelocity();
            double sp = Math.sqrt(v.x * v.x + v.z * v.z);
            if (sp > 0.4) {
                Vec3d cur = new Vec3d(v.x, 0, v.z).normalize(), want2 = forward(p);
                double ang = Math.acos(MathHelper.clamp(cur.dotProduct(want2), -1, 1));
                double t = ang < 1e-3 ? 1 : Math.min(1, Math.toRadians(16) / ang);
                Vec3d dir = cur.lerp(want2, t).normalize().multiply(sp * 0.997);
                p.setVelocity(dir.x, v.y, dir.z);
                Vec3d feet = p.getPos().subtract(cur.multiply(0.4));
                mc.world.addParticle(net.minecraft.particle.ParticleTypes.ELECTRIC_SPARK, feet.x, feet.y + 0.1, feet.z, -cur.x * 0.1, 0.05, -cur.z * 0.1);
                if (p.age % 6 == 0) p.playSound(SoundEvents.BLOCK_GRINDSTONE_USE, 0.25f, 1.8f);
            }
        }

        // ---- the twenty-five combo abilities
        more(mc, p, on, ground, jump);

        // ---- Double Jump
        if (ground) doubleJumped = false;
        if (on && !ground && !doubleJumped && Loadout.pressed(Loadout.Ability.DOUBLE_JUMP) && !p.isClimbing() && !p.isTouchingWater()) {
            doubleJumped = true;
            p.setVelocity(p.getVelocity().x, 0.62, p.getVelocity().z);
            p.fallDistance = 0;
            for (int k = 0; k < 12; k++) {
                double a = k * Math.PI / 6;
                mc.world.addParticle(net.minecraft.particle.ParticleTypes.CLOUD, p.getX() + Math.cos(a) * 0.5, p.getY(), p.getZ() + Math.sin(a) * 0.5, Math.cos(a) * 0.08, -0.02, Math.sin(a) * 0.08);
            }
            p.playSound(SoundEvents.ENTITY_BREEZE_JUMP, 0.6f, 1.4f);
        }

        wasSneak = sneak;
        wasJump = jump;
        wasGround = ground;
    }

    private static int shieldType;
    private static long shieldUntil;
    private static boolean shieldUsed, grandSlam, bubble;
    private static long spikesUntil;

    private static void more(MinecraftClient mc, ClientPlayerEntity p, boolean on, boolean ground, boolean jump) {
        if (ground) shieldUsed = false;
        if (bubble && ground) { // bubble bounce: land, splash, spring back up
            bubble = false;
            ClientPlayNetworking.send(new BoostMoves.MovePayload(2, 0, 0, 0, 0));
            p.setVelocity(p.getVelocity().x, 1.05, p.getVelocity().z);
            p.playSound(SoundEvents.BLOCK_BUBBLE_COLUMN_BUBBLE_POP, 1f, 0.8f);
        }
        if (grandSlam && ground) {
            grandSlam = false;
            ClientPlayNetworking.send(new BoostMoves.MovePayload(20, 0, 0, 0, 0));
            dev.chaossuper.client.fx.SonicFx.shake(1.1f);
            dev.chaossuper.client.fx.Visuals.impact(0xFFFFFF);
            p.fallDistance = 0;
        }
        if (grandSlam || bubble) p.fallDistance = 0;
        // pink spikes: cling to walls
        if (p.age < spikesUntil && !ground && p.horizontalCollision) {
            Vec3d v = p.getVelocity();
            p.setVelocity(v.x, jump ? 0.3 : Math.max(v.y, -0.04), v.z);
            p.fallDistance = 0;
        }
        if (!on) return;
        double speed = p.getVelocity().horizontalLength();
        for (Loadout.Ability a : Loadout.Ability.values()) {
            if (a.ordinal() < Loadout.Ability.SPIN_ATTACK.ordinal()) continue;
            if (a == Loadout.Ability.PSYCHOKINESIS) {
                if (Loadout.pressed(a) && Loadout.ready(a)) { Loadout.used(a); send(31, 0); }
                if (Loadout.released(a)) send(32, 0);
                continue;
            }
            if (!Loadout.pressed(a)) continue;
            // a shield that's up: its midair action instead
            int sh = a == Loadout.Ability.FLAME_SHIELD ? 1 : a == Loadout.Ability.AQUA_SHIELD ? 2 : a == Loadout.Ability.THUNDER_SHIELD ? 3 : 0;
            if (sh != 0 && shieldType == sh && p.age < shieldUntil) {
                if (ground || shieldUsed) continue;
                shieldUsed = true;
                Vec3d f = forward(p);
                switch (sh) {
                    case 1 -> { p.setVelocity(f.x * 1.9, 0.05, f.z * 1.9); send(40, 0); boostFx(mc, p, true); }
                    case 2 -> { p.setVelocity(p.getVelocity().x * 0.3, -2.0, p.getVelocity().z * 0.3); bubble = true; }
                    case 3 -> { p.setVelocity(p.getVelocity().x, 0.95, p.getVelocity().z); p.playSound(SoundEvents.ITEM_TRIDENT_RIPTIDE_1.value(), 0.8f, 1.6f); }
                }
                continue;
            }
            if (!Loadout.ready(a)) continue;
            Vec3d f = forward(p);
            switch (a) {
                case SPIN_ATTACK -> { p.setVelocity(f.x * Math.max(1.4, speed), p.getVelocity().y, f.z * Math.max(1.4, speed)); HeroPoses.start(p.getId(), HeroPoses.TRICK); }
                case SPRING_JUMP -> { if (!ground) continue; p.setVelocity(p.getVelocity().x, 1.45, p.getVelocity().z); launchedAt = p.age; }
                case GRAND_SLAM -> {
                    if (ground) continue;
                    grandSlam = true;
                    p.setVelocity(p.getVelocity().x * 0.2, -2.4, p.getVelocity().z * 0.2);
                    HeroPoses.start(p.getId(), HeroPoses.TRICK_KICK);
                }
                case WILD_RUSH -> p.setVelocity(f.x * 2.0, 0.1, f.z * 2.0);
                case CYAN_LASER -> { Vec3d d = dev.chaossuper.space.GravityLink.look(p, 1f).multiply(2.6); p.setVelocity(d); }
                case ORANGE_ROCKET -> { p.setVelocity(p.getVelocity().x * 0.3, 2.4, p.getVelocity().z * 0.3); launchedAt = p.age; }
                case FLAME_SHIELD, AQUA_SHIELD, THUNDER_SHIELD -> { shieldType = sh; shieldUntil = p.age + 600; }
                case PINK_SPIKES -> spikesUntil = p.age + 160;
                case NANO_BLADE -> { if (!dev.chaossuper.exo.ExoSuit.suited(p)) break; p.setVelocity(f.x * 1.7, p.getVelocity().y, f.z * 1.7); HeroPoses.start(p.getId(), HeroPoses.TRICK); }
                case LOOP_KICK, TAIL_SWIPE -> HeroPoses.start(p.getId(), HeroPoses.TRICK_KICK);
                case DROP_DASH -> { if (ground || !SonicExtras.armDropDash(p)) continue; }
                case PEEL_OUT -> SonicExtras.peelOut(p, ground);
                case LIGHT_DASH -> { if (!SonicExtras.lightDash(p)) continue; }
                case WALL_JUMP -> { if (ground || !SonicExtras.wallJump(p)) continue; }
                case HAMMER_SPIN, SPIN_SLASH -> HeroPoses.start(p.getId(), HeroPoses.TRICK);
                default -> {}
            }
            Loadout.used(a);
            if (a.kind >= 0) send(a.kind, (float) speed);
        }
    }

    private static void send(int kind, float r) {
        ClientPlayNetworking.send(new BoostMoves.MovePayload(kind, 0, 0, 0, r));
    }

    private static void boostFx(MinecraftClient mc, ClientPlayerEntity p, boolean start) {
        p.playSound(SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.7f, 0.7f);
        p.playSound(SoundEvents.ENTITY_BREEZE_WIND_BURST.value(), 0.6f, 1.2f);
        dev.chaossuper.client.fx.Visuals.impact(superOn() ? SuperAuraFeature.formColor(ClientState.local(), p.age) : 0x7FDBFF);
        dev.chaossuper.client.fx.SonicFx.shake(0.5f);
    }

    private static boolean hasBoost() {
        for (int i = 0; i < 3; i++) if (Loadout.slot(i) == Loadout.Ability.BOOST) return true;
        return false;
    }

    public static boolean boosting() {
        return boosting;
    }

    /** The boost gauge, Rush style, above the hotbar. */
    private static void hud(DrawContext ctx, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden || !ClientConfig.v.boostMoves) return;
        slots(ctx, mc);
        if (!ClientConfig.v.boostGauge || !hasBoost()) return;
        shownGauge += (gauge - shownGauge) * 0.25f;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        int bw = 120, x = w / 2 - 91 - bw - 8, y = h - 14;
        boolean sup = superOn();
        int col = sup ? SuperAuraFeature.formColor(ClientState.local(), mc.player.age) : gaugeFlash > 0 ? 0xFFFFFF : shownGauge < 25 ? 0xFF5050 : 0x3FC8FF;
        ctx.fill(x - 1, y - 1, x + bw + 1, y + 7, 0xC0000000);
        int fill = (int) (bw * (sup ? 1 : shownGauge / 100f));
        ctx.fill(x, y, x + fill, y + 6, 0xFF000000 | col);
        ctx.fill(x, y, x + fill, y + 2, 0x60FFFFFF);
        // the notches, and a shimmer while boosting
        for (int i = 1; i < 4; i++) ctx.fill(x + bw * i / 4, y, x + bw * i / 4 + 1, y + 6, 0x80000000);
        if (boosting) {
            int s = (int) ((mc.player.age * 6) % (bw + 20)) - 10;
            ctx.fill(x + Math.max(0, s), y, x + Math.min(fill, s + 8), y + 6, 0x90FFFFFF);
        }
        ctx.drawTextWithShadow(mc.textRenderer, Text.literal("BOOST").formatted(Formatting.ITALIC, Formatting.BOLD), x, y - 10, 0xFF000000 | col);
    }
}
