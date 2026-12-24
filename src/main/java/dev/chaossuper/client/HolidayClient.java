package dev.chaossuper.client;

import dev.chaossuper.festive.Holidays;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import org.joml.Vector3f;

import java.util.EnumSet;
import java.util.Set;

/** The holidays on the client: something in the air for each one (hearts, confetti, petals, embers...), and April Fools. */
public final class HolidayClient {
    private HolidayClient() {}

    private static Set<Holidays.Holiday> on = EnumSet.noneOf(Holidays.Holiday.class);

    public static boolean aprilFools() {
        return ClientConfig.v.holidayFx && on.contains(Holidays.Holiday.APRIL_FOOLS);
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Holidays.HolidayPayload.ID, (p, ctx) -> {
            Set<Holidays.Holiday> s = EnumSet.noneOf(Holidays.Holiday.class);
            for (String n : p.on()) try { s.add(Holidays.Holiday.valueOf(n)); } catch (IllegalArgumentException ignored) {}
            on = s;
        });
        ClientTickEvents.END_CLIENT_TICK.register(HolidayClient::tick);
    }

    private static DustParticleEffect dust(int rgb, float size) {
        return new DustParticleEffect(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), size);
    }

    private static void tick(MinecraftClient mc) {
        var p = mc.player;
        if (p == null || mc.world == null || on.isEmpty() || !ClientConfig.v.holidayFx || mc.isPaused()) return;
        var w = mc.world;
        var r = w.getRandom();
        double x = p.getX() + r.nextBetween(-12, 12), y = p.getY() + 3 + r.nextInt(8), z = p.getZ() + r.nextBetween(-12, 12);
        for (Holidays.Holiday h : on) {
            switch (h) {
                case NEW_YEAR, SONIC_BIRTHDAY -> { // confetti
                    for (int i = 0; i < 2; i++)
                        w.addParticle(dust(java.awt.Color.HSBtoRGB(r.nextFloat(), 0.8f, 1f) & 0xFFFFFF, 0.8f), x + r.nextGaussian() * 3, y, z + r.nextGaussian() * 3, 0, -0.05, 0);
                }
                case LUNAR_NEW_YEAR -> { if (r.nextInt(2) == 0) w.addParticle(dust(r.nextBoolean() ? 0xE02020 : 0xFFD040, 1f), x, y, z, 0, -0.03, 0); }
                case VALENTINES -> { if (r.nextInt(5) == 0) w.addParticle(ParticleTypes.HEART, x, y - 2, z, 0, 0, 0); }
                case ST_PATRICKS -> { if (r.nextInt(2) == 0) w.addParticle(ParticleTypes.HAPPY_VILLAGER, x, y - 2, z, 0, 0, 0); }
                case EASTER -> w.addParticle(ParticleTypes.CHERRY_LEAVES, x, y, z, 0, 0, 0);
                case SUMMER -> { if (w.isNight() && r.nextInt(2) == 0) w.addParticle(ParticleTypes.WAX_ON, x, p.getY() + r.nextInt(3), z, 0, 0.01, 0); }
                case HALLOWEEN -> {
                    if (r.nextInt(2) == 0) w.addParticle(ParticleTypes.SOUL, x, p.getY() + r.nextInt(3), z, 0, 0.02, 0);
                    if (r.nextInt(3) == 0) w.addParticle(ParticleTypes.ASH, x, y, z, 0, 0, 0);
                    if (p.age % 600 == 0 && w.isNight()) p.playSound(net.minecraft.sound.SoundEvents.AMBIENT_CAVE.value(), 0.6f, 0.8f);
                }
                case HARVEST -> { if (r.nextInt(2) == 0) w.addParticle(dust(r.nextBoolean() ? 0xD06A20 : 0xC0A030, 1.2f), x, y, z, 0.02, -0.06, 0.01); }
                default -> {}
            }
        }
    }
}
