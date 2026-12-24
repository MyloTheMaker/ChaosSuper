package dev.chaossuper.client;

import dev.chaossuper.exo.ExoSuit;
import dev.chaossuper.item.ModItems;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * Exo Suit, client side: the suit key (I), flight, thrusters, and the helmet HUD.
 * Flight: jump in mid-air to take off. Hold jump to climb, sneak to sink, let go of both to hover. Walk forward to
 * fly where you look; sprint for full thrust. Flying drains suit power, standing (or hovering still) refills it.
 * The Mk I only has jump jets: hold jump in the air for a boost while power lasts.
 */
public final class ExoClient {
    private ExoClient() {}

    public static KeyBinding key;
    private static boolean flying;
    private static float power = 100;
    private static boolean fastAnim;

    public static void register() {
        key = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chaossuper.suit", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_I, "key.categories.chaossuper"));
        ColorProviderRegistry.ITEM.register((st, tint) -> tint == 0 ? 0xFF000000 | DyedColorComponent.getColor(st, 0xB0161E) : -1,
            ModItems.EXO_HELMET, ModItems.EXO_CHESTPLATE, ModItems.EXO_LEGGINGS, ModItems.EXO_BOOTS);
        for (int i = 0; i < ModItems.SUIT_CORES.length; i++) {
            int col = ExoSuit.MARKS[i].trim();
            ColorProviderRegistry.ITEM.register((st, tint) -> tint == 1 ? 0xFF000000 | col : -1, ModItems.SUIT_CORES[i]);
        }
        ClientTickEvents.END_CLIENT_TICK.register(ExoClient::tick);
        HudRenderCallback.EVENT.register((ctx, tc) -> hud(ctx));
    }

    private static void tick(MinecraftClient mc) {
        PlayerEntity p = mc.player;
        if (p == null || mc.world == null) return;
        while (key.wasPressed()) if (mc.currentScreen == null) ClientPlayNetworking.send(new ExoSuit.SuitPayload());
        // everyone's thrusters
        for (PlayerEntity o : mc.world.getPlayers()) if (ExoSuit.suited(o) && !o.isOnGround() && !o.isTouchingWater()
                && (o == p ? flying || (mc.options.jumpKey.isPressed() && power > 0) : o.getVelocity().y > -0.6)) thrusters(mc, o);
        if (!ExoSuit.suited(p) || p.getAbilities().flying) {
            flying = false;
            power = Math.min(100, power + 0.5f);
            anim(false);
            return;
        }
        ExoSuit.Mark m = ExoSuit.MARKS[ExoSuit.markOf(p)];
        boolean jump = mc.options.jumpKey.isPressed(), sneak = mc.options.sneakKey.isPressed(), fwd = mc.player.input.movementForward > 0,
            sprint = mc.options.sprintKey.isPressed() || p.isSprinting();
        if (p.isOnGround() || p.isTouchingWater() || p.isClimbing()) {
            flying = false;
            power = Math.min(100, power + 0.8f);
            anim(false);
            return;
        }
        Vec3d v = p.getVelocity();
        if (!m.flight()) {
            // jump jets
            if (jump && power > 0) { v = new Vec3d(v.x * 1.02, Math.min(v.y + 0.12, 0.5), v.z * 1.02); power -= 1.2f; p.fallDistance = 0; }
            p.setVelocity(v);
            return;
        }
        if (!flying && mc.options.jumpKey.wasPressed() && power > 5) flying = true;
        if (!flying) return;
        if (power <= 0) { flying = false; anim(false); return; }
        double vy = jump ? Math.min(v.y + 0.11, 0.8) : sneak ? Math.max(v.y - 0.09, -0.9) : v.y * 0.7 + 0.02;
        Vec3d h = new Vec3d(v.x, 0, v.z);
        if (fwd) {
            Vec3d look = p.getRotationVec(1f);
            float thrust = sprint ? 0.16f : 0.07f;
            float cap = sprint ? m.cap() : m.cap() * 0.45f;
            Vec3d t = look.multiply(thrust);
            h = h.add(t.x, 0, t.z);
            vy += t.y * 0.8;
            if (h.length() > cap) h = h.normalize().multiply(cap);
            power -= sprint ? 0.32f : 0.14f;
        } else {
            h = h.multiply(0.88);
            power -= jump ? 0.2f : 0.03f;
        }
        p.setVelocity(h.x, vy, h.z);
        p.fallDistance = 0;
        anim(fwd && sprint && h.length() > 0.6);
        if (p.age % 5 == 0) p.playSound(SoundEvents.BLOCK_FURNACE_FIRE_CRACKLE, 0.35f, 0.5f + (float) h.length() * 0.3f);
        if (p.age % 9 == 0) p.playSound(SoundEvents.ENTITY_BLAZE_BURN, 0.12f, 1.6f);
    }

    /** The superhero flight pose while thrusting flat out. */
    private static void anim(boolean on) {
        if (on == fastAnim) return;
        fastAnim = on;
        if (on) { AnimPlayer.ensure("suit_fly"); AnimPlayer.trigger("suit_fly", true); }
        else AnimPlayer.release("suit_fly");
    }

    private static DustParticleEffect dust(int rgb, float s) {
        return new DustParticleEffect(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), s);
    }

    private static void thrusters(MinecraftClient mc, PlayerEntity p) {
        var w = mc.world;
        var r = p.getRandom();
        double yaw = Math.toRadians(p.getBodyYaw());
        double sx = Math.cos(yaw) * 0.13, sz = Math.sin(yaw) * 0.13;
        Vec3d v = p.getVelocity();
        for (int s = -1; s <= 1; s += 2) {
            double x = p.getX() + sx * s, y = p.getY() - 0.05, z = p.getZ() + sz * s;
            w.addParticle(ParticleTypes.FLAME, x, y, z, v.x * 0.5 + r.nextGaussian() * 0.01, -0.25, v.z * 0.5 + r.nextGaussian() * 0.01);
            w.addParticle(dust(0xBFF4FF, 0.7f), x, y + 0.05, z, 0, -0.2, 0);
            if (r.nextInt(3) == 0) w.addParticle(ParticleTypes.SMOKE, x, y - 0.2, z, 0, -0.1, 0);
        }
        // palms too, at speed
        if (v.horizontalLength() > 1.0) {
            double hx = Math.cos(yaw) * 0.45, hz = Math.sin(yaw) * 0.45;
            for (int s = -1; s <= 1; s += 2)
                w.addParticle(dust(0xBFF4FF, 0.6f), p.getX() + hx * s, p.getY() + 0.8, p.getZ() + hz * s, -v.x * 0.3, -v.y * 0.3, -v.z * 0.3);
        }
    }

    // ------------------------------------------------------------------ helmet HUD

    private static void hud(DrawContext ctx) {
        var mc = MinecraftClient.getInstance();
        PlayerEntity p = mc.player;
        if (p == null || mc.options.hudHidden || !ClientConfig.v.exoHud || !ExoSuit.suited(p) || !mc.options.getPerspective().isFirstPerson()) return;
        int mk = ExoSuit.markOf(p);
        int col = ExoSuit.MARKS[mk].trim(), c = 0xC0000000 | (col & 0xFFFFFF), dim = 0x60000000 | (col & 0xFFFFFF);
        var tr = mc.textRenderer;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        ctx.fillGradient(0, 0, w, 24, 0x30000000 | (col & 0xFFFFFF), 0);
        ctx.fillGradient(0, h - 24, w, h, 0, 0x30000000 | (col & 0xFFFFFF));
        // corner brackets
        int m = 14, L = 26;
        ctx.fill(m, m, m + L, m + 2, c); ctx.fill(m, m, m + 2, m + L, c);
        ctx.fill(w - m - L, m, w - m, m + 2, c); ctx.fill(w - m - 2, m, w - m, m + L, c);
        ctx.fill(m, h - m - 2, m + L, h - m, c); ctx.fill(m, h - m - L, m + 2, h - m, c);
        ctx.fill(w - m - L, h - m - 2, w - m, h - m, c); ctx.fill(w - m - 2, h - m - L, w - m, h - m, c);
        // reticle ring
        int cx = w / 2, cy = h / 2;
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12 + p.age * 0.02;
            int x = cx + (int) (Math.cos(a) * 16), y = cy + (int) (Math.sin(a) * 16);
            if (i % 3 != 0) ctx.fill(x, y, x + 1, y + 1, dim);
        }
        // compass
        float yaw = MathHelper.wrapDegrees(p.getYaw() + 180);
        String[] dirs = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        String heading = dirs[Math.floorMod(Math.round(yaw / 45f), 8)] + " " + Math.floorMod(Math.round(yaw), 360) + "\u00b0";
        ctx.drawCenteredTextWithShadow(tr, heading, cx, 6, c);
        // left: altitude and speed
        double sp = p.getVelocity().length() * 20;
        ctx.drawTextWithShadow(tr, "ALT " + Math.round(p.getY()), m + 6, m + 8, c);
        ctx.drawTextWithShadow(tr, "SPD " + Math.round(sp) + " m/s", m + 6, m + 18, c);
        ctx.drawTextWithShadow(tr, flying ? "FLIGHT" : p.isOnGround() ? "GROUNDED" : "AIRBORNE", m + 6, m + 28, flying ? c : dim);
        // right: power and integrity
        String name = "MK " + ExoSuit.ROMAN[mk] + " " + ExoSuit.MARKS[mk].name().toUpperCase();
        ctx.drawTextWithShadow(tr, name, w - m - 6 - tr.getWidth(name), m + 8, c);
        int bw = 60, bx = w - m - 6 - bw, by = m + 20;
        ctx.fill(bx, by, bx + bw, by + 4, 0x80000000);
        ctx.fill(bx, by, bx + (int) (bw * power / 100f), by + 4, power < 20 ? 0xFFFF4040 : c);
        ctx.drawTextWithShadow(tr, "PWR " + Math.round(power) + "%", bx, by + 7, power < 20 ? 0xFFFF4040 : c);
        ctx.drawTextWithShadow(tr, "HP " + Math.round(p.getHealth()) + "/" + Math.round(p.getMaxHealth()), bx, by + 17, c);
        // target lock
        if (mc.targetedEntity instanceof LivingEntity t) {
            int s = 22 + (int) (Math.sin(p.age * 0.3) * 2);
            ctx.fill(cx - s, cy - s, cx - s + 6, cy - s + 1, c); ctx.fill(cx - s, cy - s, cx - s + 1, cy - s + 6, c);
            ctx.fill(cx + s - 6, cy + s, cx + s, cy + s + 1, c); ctx.fill(cx + s, cy + s - 6, cx + s + 1, cy + s, c);
            String info = t.getName().getString() + "  " + Math.round(t.getHealth()) + " HP  " + Math.round(p.distanceTo(t)) + "m";
            ctx.drawCenteredTextWithShadow(tr, info, cx, cy + s + 6, c);
        }
    }
}
