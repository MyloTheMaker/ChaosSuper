package dev.chaossuper.client;

import dev.chaossuper.client.fx.Visuals;
import dev.chaossuper.item.GemItem;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/**
 * Cutscenes, all on your own client: picking up a Chaos Emerald (and all seven), a boss arriving (anything with a
 * boss bar), and arriving somewhere new (a shard, an era, space, the Void). Each one is a camera shot from the
 * director with a title card; "Cinematic camera" in Menu > Effects turns the camera work off.
 */
public final class Cutscenes {
    private Cutscenes() {}

    private static final Set<Integer> EMERALDS_SEEN = new HashSet<>();
    private static final Set<UUID> BARS_SEEN = new HashSet<>();
    private static ClientWorld lastWorld;
    private static boolean primed;
    private static int sevenFx;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(Cutscenes::tick);
    }

    private static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) {
            lastWorld = null;
            primed = false;
            return;
        }
        if (mc.world != lastWorld) {
            boolean first = lastWorld == null;
            lastWorld = mc.world;
            if (!first) arrival(mc);
            if (first) { // don't replay cutscenes for what you already have when you log in
                EMERALDS_SEEN.clear();
                for (ItemStack s : mc.player.getInventory().main) emerald(s, true);
                BARS_SEEN.clear();
                primed = true;
            }
        }
        if (!primed || !ClientConfig.v.cutscenes) return;
        if (mc.player.age % 10 == 0) for (ItemStack s : mc.player.getInventory().main) emerald(s, false);
        if (mc.player.age % 5 == 0) bosses(mc);
        if (sevenFx > 0) { // the seven emeralds circle you during their cutscene
            sevenFx--;
            int[] cols = {0x2ECC40, 0xFF4136, 0x0074D9, 0xFFDC00, 0x7FDBFF, 0xB10DC9, 0xDDDDDD};
            for (int i = 0; i < 7; i++) {
                double a = mc.player.age * 0.15 + i * Math.PI * 2 / 7;
                Vec3d p = mc.player.getPos().add(Math.cos(a) * 1.6, 1.1 + 0.25 * Math.sin(a * 2), Math.sin(a) * 1.6);
                mc.world.addParticle(new DustParticleEffect(Vec3d.unpackRgb(cols[i]).toVector3f(), 1.6f), p.x, p.y, p.z, 0, 0, 0);
            }
        }
    }

    private static void emerald(ItemStack s, boolean quiet) {
        if (!(s.getItem() instanceof GemItem g) || g.kind != GemItem.Kind.CHAOS || g.color == null) return;
        if (!EMERALDS_SEEN.add(g.color.ordinal()) || quiet) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        int n = EMERALDS_SEEN.size();
        if (n >= 7) {
            Cinematics.play(Cinematics.SEVEN, 4.2f, mc.player.getPos(), null, "THE SEVEN CHAOS EMERALDS", "The power is yours.", 0xFFFFFF);
            sevenFx = 84;
            Visuals.impact(0xFFFFFF);
            mc.player.playSound(SoundEvents.BLOCK_BEACON_POWER_SELECT, 1f, 0.6f);
            mc.player.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.2f);
        } else {
            Cinematics.play(Cinematics.EMERALD, 2.2f, mc.player.getPos(), null, "CHAOS EMERALD", n + " / 7", g.color.rgb);
            mc.player.playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1.4f);
        }
    }

    /** A boss bar just appeared: a shot of the boss arriving, with its name. */
    private static void bosses(MinecraftClient mc) {
        var bars = ((dev.chaossuper.mixin.client.BossBarHudAccessor) mc.inGameHud.getBossBarHud()).chaossuper$bars();
        BARS_SEEN.retainAll(bars.keySet());
        for (var e : bars.entrySet()) {
            if (!BARS_SEEN.add(e.getKey())) continue;
            String name = e.getValue().getName().getString();
            LivingEntity boss = null;
            double best = 96 * 96;
            for (var ent : mc.world.getEntities()) {
                if (!(ent instanceof LivingEntity le) || ent == mc.player) continue;
                double d = ent.squaredDistanceTo(mc.player);
                if (d < best && le.getDisplayName().getString().equals(name)) { best = d; boss = le; }
            }
            if (Cinematics.busy()) continue;
            Cinematics.play(Cinematics.BOSS, 2.6f, boss != null ? boss.getPos() : mc.player.getPos(), boss, name.toUpperCase(), "has appeared!", 0xFF4040);
            mc.player.playSound(SoundEvents.ENTITY_WITHER_SPAWN, 0.35f, 1.4f);
        }
    }

    /** Somewhere new: a sweeping establishing shot, with the place's name. */
    private static void arrival(MinecraftClient mc) {
        var id = mc.world.getRegistryKey().getValue();
        if (!id.getNamespace().equals("chaossuper") || !ClientConfig.v.cutscenes) return;
        String[] words = id.getPath().replace("shattered_", "").split("_");
        StringBuilder name = new StringBuilder();
        String when = "";
        for (String w : words) {
            if (w.equals("past") || w.equals("future") || w.equals("present")) { when = w.toUpperCase(); continue; }
            if (name.length() > 0) name.append(' ');
            name.append(w.toUpperCase());
        }
        String title = name.toString().replace("END OF TIME", "THE VOID AT THE END OF TIME");
        if (title.equals("SPACE") || title.isEmpty()) title = title.isEmpty() ? "?" : "OUTER SPACE";
        Cinematics.play(Cinematics.ARRIVAL, 3.0f, mc.player.getPos(), null, title, when, 0x9FE7FF);
    }
}
