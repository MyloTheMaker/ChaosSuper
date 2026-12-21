package dev.chaossuper.client;

import dev.chaossuper.item.EmeraldColor;
import dev.chaossuper.item.GemSet;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.power.SuperForms;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

/**
 * Reverting: the gems that powered you burst outward, spin, and shoot up into the sky, trailing sparkles, then
 * twinkle out (like the emeralds scattering at the end of a Super form in the games). Visual only: your gems stay in
 * your inventory.
 */
public final class RevertBurst {
    private RevertBurst() {}

    private record Burst(Vec3d origin, long start, List<ItemStack> gems, float phase) {}

    private static final List<Burst> BURSTS = new ArrayList<>();
    private static final float LIFE = 60f;

    public static void start(int entityId) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        Entity e = mc.world.getEntityById(entityId);
        ClientState.FormInfo f = ClientState.form(entityId);
        if (e == null || f == null) return;
        List<ItemStack> gems = new ArrayList<>();
        addGems(gems, f.form(), f);
        if (f.merged()) addGems(gems, f.form2(), f);
        BURSTS.add(new Burst(e.getPos().add(0, 1.1, 0), ClientState.ticks, gems, e.age * 0.37f));
    }

    private static void addGems(List<ItemStack> gems, int form, ClientState.FormInfo f) {
        switch (form) {
            case SuperForms.HYPER -> {
                // the emeralds you actually had, whatever sets they came from
                int added = 0;
                for (EmeraldColor c : EmeraldColor.values()) if (f.gem(c) != null) { gems.add(new ItemStack(f.gem(c))); added++; }
                if (added == 0) for (int i = 0; i < Math.max(1, Math.min(7, f.emeralds())); i++) gems.add(new ItemStack(ModItems.EMERALDS.get(EmeraldColor.values()[i])));
            }
            case SuperForms.DARK -> {
                for (EmeraldColor c : EmeraldColor.values()) gems.add(new ItemStack(ModItems.SETS.get(GemSet.DARK).get(c)));
            }
            case SuperForms.CYBER, SuperForms.SHARD, SuperForms.PARADOX, SuperForms.VOID, SuperForms.DARKSPINE, SuperForms.WISP, SuperForms.CRYSTAL -> {
                for (EmeraldColor c : EmeraldColor.values()) gems.add(new ItemStack(ModItems.SETS.get(SuperForms.setOf(form)).get(c)));
            }
            case SuperForms.MIRROR -> {
                for (EmeraldColor c : EmeraldColor.values()) gems.add(new ItemStack(ModItems.SETS.get(GemSet.INVERTED).get(c)));
            }
            case SuperForms.BURNING -> {
                for (EmeraldColor c : EmeraldColor.values()) gems.add(new ItemStack(ModItems.SOL.get(c)));
            }
            case SuperForms.OMEGA -> {
                for (GemSet s : GemSet.values()) gems.add(new ItemStack(ModItems.FRACTURED.get(s)));
                for (EmeraldColor c : EmeraldColor.values()) gems.add(new ItemStack(ModItems.EMERALDS.get(c)));
            }
            case SuperForms.TRUE_SUPER -> {
                // every gem that made it bursts away
                for (EmeraldColor c : EmeraldColor.values()) gems.add(new ItemStack(ModItems.EMERALDS.get(c)));
                for (EmeraldColor c : EmeraldColor.values()) gems.add(new ItemStack(ModItems.SOL.get(c)));
                for (GemSet s : GemSet.values()) gems.add(new ItemStack(ModItems.FRACTURED.get(s)));
            }
            case SuperForms.MASTER -> {
                gems.add(new ItemStack(ModItems.MASTER_EMERALD));
                for (EmeraldColor c : EmeraldColor.values()) gems.add(new ItemStack(ModItems.EMERALDS.get(c)));
            }
            default -> {
                for (EmeraldColor c : EmeraldColor.values()) gems.add(new ItemStack(f.gem(c) != null ? f.gem(c) : ModItems.EMERALDS.get(c)));
            }
        }
    }

    /** Where gem i of a burst is, t ticks in. The Master Emerald (index 0 of a Master burst) goes straight up. */
    private static Vec3d pos(Burst b, int i, float t) {
        float s = t / 20f;
        boolean master = b.gems().get(i).isOf(ModItems.MASTER_EMERALD);
        int n = b.gems().size();
        double ang = b.phase() + i * (Math.PI * 2 / n) + s * 1.6;
        double r = master ? 0 : 2.4 * (1 - Math.exp(-4.5 * s)) * (1 + 0.15 * (i % 3));
        double h = 0.25 * s + 9.0 * Math.pow(Math.max(0, s - 0.35), 2) * (1 + 0.1 * (i % 4));
        return b.origin().add(Math.cos(ang) * r, h, Math.sin(ang) * r);
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.world == null) {
                BURSTS.clear();
                return;
            }
            BURSTS.removeIf(b -> ClientState.ticks - b.start() > LIFE);
            for (Burst b : BURSTS) {
                float t = ClientState.ticks - b.start();
                for (int i = 0; i < b.gems().size(); i++) {
                    Vec3d p = pos(b, i, t);
                    mc.world.addParticle(t > 12 ? ParticleTypes.END_ROD : ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 0, -0.02, 0);
                    if (t == LIFE - 2) mc.world.addParticle(ParticleTypes.FIREWORK, p.x, p.y, p.z, 0, 0, 0);
                }
            }
        });
        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            if (BURSTS.isEmpty() || ctx.consumers() == null || ctx.matrixStack() == null) return;
            MinecraftClient mc = MinecraftClient.getInstance();
            MatrixStack m = ctx.matrixStack();
            Vec3d cam = ctx.camera().getPos();
            float delta = ctx.tickCounter().getTickDelta(false);
            for (Burst b : BURSTS) {
                float t = (ClientState.ticks - b.start()) + delta;
                float shrink = Math.max(0.05f, 1f - Math.max(0, t - 25) / (LIFE - 25));
                for (int i = 0; i < b.gems().size(); i++) {
                    Vec3d p = pos(b, i, t);
                    m.push();
                    m.translate(p.x - cam.x, p.y - cam.y, p.z - cam.z);
                    m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t * 24 + i * 40));
                    m.scale(1.1f * shrink, 1.1f * shrink, 1.1f * shrink);
                    mc.getItemRenderer().renderItem(b.gems().get(i), ModelTransformationMode.GROUND, LightmapTextureManager.MAX_LIGHT_COORDINATE,
                        OverlayTexture.DEFAULT_UV, m, ctx.consumers(), mc.world, i);
                    m.pop();
                }
            }
        });
    }
}
