package dev.chaossuper.client;

import dev.chaossuper.item.EmeraldColor;
import dev.chaossuper.item.ModItems;
import java.util.EnumSet;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/** The ring counter, emerald tracker, form badge, cooldowns, and the screen effects for transforming and time stop. */
public final class SuperHud {
    private SuperHud() {}

    private static final String[] COOLDOWN_NAMES = {"Chaos Control", "Chaos Blast", "Homing", "Transform"};
    private static final int[] COOLDOWN_COLORS = {0xFF55FFFF, 0xFFFF5555, 0xFF5599FF, 0xFFFFD23C};

    public static void render(DrawContext ctx, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        float delta = counter.getTickDelta(true);
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        ClientConfig.Values cfg = ClientConfig.v;
        float now = ClientState.ticks + delta;

        // time stop: the world goes grey-blue, with a white snap at the start
        if (cfg.timeStopOverlay && ClientState.timeStopUntil > ClientState.ticks
            && mc.player.getPos().squaredDistanceTo(ClientState.timeStopCenter) <= ClientState.timeStopRadius * ClientState.timeStopRadius * 4) {
            float since = now - ClientState.timeStopStart, left = ClientState.timeStopUntil - now;
            float a = MathHelper.clamp(Math.min(since / 6f, left / 10f), 0f, 1f);
            ctx.fill(0, 0, w, h, ((int) (a * 90) << 24) | 0x3A4A7A);
            if (since < 5) ctx.fill(0, 0, w, h, ((int) ((1 - since / 5f) * 200) << 24) | 0xFFFFFF);
        }
        // transformation flash
        if (cfg.screenFlash && ClientState.flashUntil > ClientState.ticks) {
            float a = (ClientState.flashUntil - now) / 14f;
            ctx.fill(0, 0, w, h, ((int) (MathHelper.clamp(a, 0, 1) * 220) << 24) | 0xFFF6D0);
        }

        if (!cfg.hud || mc.options.hudHidden) return;
        dev.chaossuper.item.GemInventory gems = dev.chaossuper.item.GemInventory.of(mc.player);
        int rings = gems.rings;
        EnumSet<EmeraldColor> have = gems.chaos;
        boolean master = gems.master;
        ClientState.FormInfo f = ClientState.local();
        boolean anyCooldown = false;
        for (int i = 0; i < 4; i++) if (ClientState.cooldownUntil[i] > ClientState.ticks) anyCooldown = true;
        if (rings == 0 && have.isEmpty() && !master && f == null && !anyCooldown
            && ClientState.personality == dev.chaossuper.personality.Personality.NONE) return;

        int panelW = 128, lines = 2 + (cfg.cooldowns ? 4 : 0);
        boolean right = cfg.hudCorner == 1 || cfg.hudCorner == 3, bottom = cfg.hudCorner >= 2;
        int x = right ? w - panelW - 4 : 4;
        int y = bottom ? h - 60 - lines * 2 - 40 : 4;
        // a custom spot and size from the HUD editor
        float sc = MathHelper.clamp(cfg.hudScale, 0.5f, 2.5f);
        ctx.getMatrices().push();
        if (cfg.hudX >= 0) {
            ctx.getMatrices().translate(cfg.hudX * Math.max(1, w - panelW * sc), cfg.hudY * Math.max(1, h - panelHeight() * sc), 0);
            x = 0;
            y = 0;
        } else {
            ctx.getMatrices().translate(x, y, 0);
            x = 0;
            y = 0;
        }
        ctx.getMatrices().scale(sc, sc, 1);
        if (cfg.hudBackdrop > 0.01f) ctx.fill(-3, -3, panelW + 3, panelHeight() + 1, (int) (cfg.hudBackdrop * 200) << 24);
        var tr = mc.textRenderer;

        // rings
        boolean low = f != null && f.active() && rings < 10;
        int ringColor = low && (ClientState.ticks / 5) % 2 == 0 ? 0xFFFF4040 : 0xFFFFE040;
        ctx.drawItem(new ItemStack(ModItems.RING), x, y);
        ctx.drawTextWithShadow(tr, Text.literal("RINGS"), x + 18, y + 4, 0xFFFFE040);
        ctx.drawTextWithShadow(tr, Text.literal(String.valueOf(rings)), x + 54, y + 4, ringColor);
        y += 18;

        // emeralds
        if (cfg.emeraldTracker) {
            for (EmeraldColor c : EmeraldColor.values()) {
                int ix = x + c.ordinal() * 15;
                ctx.getMatrices().push();
                ctx.getMatrices().translate(ix, y, 0);
                ctx.getMatrices().scale(0.85f, 0.85f, 1f);
                ctx.drawItem(new ItemStack(ModItems.EMERALDS.get(c)), 0, 0);
                ctx.getMatrices().pop();
                if (!have.contains(c)) ctx.fill(ix, y, ix + 14, y + 14, 0xB0101010);
                else if (dev.chaossuper.item.Charge.enabled()) {
                    // power left in that emerald
                    float left = gems.chaosCharge.getOrDefault(c, 1f);
                    if (left < 0.999f) {
                        ctx.fill(ix + 1, y + 13, ix + 13, y + 14, 0xFF202020);
                        ctx.fill(ix + 1, y + 13, ix + 1 + Math.max(1, Math.round(12 * left)), y + 14,
                            0xFF000000 | net.minecraft.util.math.MathHelper.hsvToRgb(left / 3f, 0.9f, 1f));
                    }
                }
            }
            int extra = 0;
            if (!gems.fractured.isEmpty()) {
                ctx.drawTextWithShadow(mc.textRenderer, Text.literal("Fractured " + gems.fractured.size() + "/" + dev.chaossuper.item.GemSet.values().length),
                    x, y + 16, 0xFFD58CFF);
                extra = 10;
            }
            if (master) {
                ctx.getMatrices().push();
                ctx.getMatrices().translate(x + 7 * 15 + 2, y, 0);
                ctx.getMatrices().scale(0.85f, 0.85f, 1f);
                ctx.drawItem(new ItemStack(ModItems.MASTER_EMERALD), 0, 0);
                ctx.getMatrices().pop();
            }
            y += 16 + extra;
        }

        // form badge
        if (f != null) {
            String label;
            int col;
            if (f.transforming()) { label = "TRANSFORMING..."; col = 0xFFFFFFFF; }
            else if (f.merged()) {
                label = (FormWheelScreen.label(f.form()) + " + " + FormWheelScreen.label(f.form2())).toUpperCase();
                col = 0xFF000000 | SuperAuraFeature.formColor(f, now);
            } else {
                label = switch (f.form()) {
                    case dev.chaossuper.power.SuperForms.HYPER -> "HYPER  " + Math.round(f.power() * 100) + "%";
                    case dev.chaossuper.power.SuperForms.MASTER -> "MASTER SUPER";
                    case dev.chaossuper.power.SuperForms.BURNING -> "BURNING SUPER";
                    case dev.chaossuper.power.SuperForms.OMEGA -> "OMEGA";
                    case dev.chaossuper.power.SuperForms.DARK -> "DARK SUPER";
                    case dev.chaossuper.power.SuperForms.NEO -> "NEO";
                    case dev.chaossuper.power.SuperForms.MIRROR -> "MIRROR SUPER";
                    case dev.chaossuper.power.SuperForms.CYBER -> "CYBER SUPER";
                    case dev.chaossuper.power.SuperForms.SHARD -> "SHARD SUPER";
                    case dev.chaossuper.power.SuperForms.PARADOX -> "PARADOX SUPER";
                    case dev.chaossuper.power.SuperForms.VOID -> "VOID SUPER";
                    case dev.chaossuper.power.SuperForms.DARKSPINE -> "DARKSPINE";
                    case dev.chaossuper.power.SuperForms.WISP -> "WISP SUPER";
                    case dev.chaossuper.power.SuperForms.CRYSTAL -> "CRYSTAL SUPER";
                    case dev.chaossuper.power.SuperForms.FLEETWAY -> "FLEETWAY";
                    case dev.chaossuper.power.SuperForms.TRUE_SUPER -> "TRUE SUPER";
                    default -> "SUPER";
                };
                col = 0xFF000000 | SuperAuraFeature.formColor(f, now);
            }
            ctx.drawTextWithShadow(tr, Text.literal(label), x, y, col);
            if (f.active()) {
                String spd = String.format("%.0f m/s%s", SuperMovement.speed * 20, SuperMovement.boosting ? "  BOOST" : "");
                ctx.drawTextWithShadow(tr, Text.literal(spd), x + 70, y, 0xFFAAAAAA);
            }
            y += 11;
        }

        // personality (and a Copycat's copy timer, Tails' flight stamina)
        var per = ClientState.personality;
        if (per != dev.chaossuper.personality.Personality.NONE) {
            Text line = Text.translatable(per.key()).formatted(per.color);
            if (ClientState.chosenPersonality == dev.chaossuper.personality.Personality.COPYCAT && per != ClientState.chosenPersonality
                && ClientState.copyUntil > ClientState.ticks) {
                long left = (ClientState.copyUntil - ClientState.ticks) / 20;
                line = Text.translatable("hud.chaossuper.copying", line, String.format("%d:%02d", left / 60, left % 60));
            }
            ctx.drawTextWithShadow(tr, line, x, y, 0xFFFFFFFF);
            y += 10;
            if (per == dev.chaossuper.personality.Personality.CLEVER && !mc.player.isOnGround()
                && SuperMovement.stamina() < SuperMovement.TAILS_STAMINA) {
                int bw = 52;
                ctx.fill(x, y, x + bw, y + 3, 0x80000000);
                ctx.fill(x, y, x + bw * SuperMovement.stamina() / SuperMovement.TAILS_STAMINA, y + 3, 0xFFFFB030);
                y += 6;
            }
        }

        // cooldowns
        if (cfg.cooldowns) {
            for (int i = 0; i < 4; i++) {
                long until = ClientState.cooldownUntil[i];
                if (until <= ClientState.ticks) continue;
                float frac = MathHelper.clamp((until - now) / ClientState.cooldownTotal[i], 0f, 1f);
                ctx.drawTextWithShadow(tr, Text.literal(COOLDOWN_NAMES[i]), x, y, 0xFFCCCCCC);
                int bx = x + 72, bw = 52;
                ctx.fill(bx, y + 2, bx + bw, y + 6, 0x80000000);
                ctx.fill(bx, y + 2, bx + (int) (bw * frac), y + 6, COOLDOWN_COLORS[i]);
                y += 10;
            }
        }
        ctx.getMatrices().pop();
    }

    /** About how tall the panel is (for placing it and its backdrop). */
    public static int panelHeight() {
        return 18 + 18 + 22 + (ClientConfig.v.cooldowns ? 40 : 0);
    }
}
