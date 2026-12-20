package dev.chaossuper.compat;

import com.pixelcite.turnbattle.CharStats;
import dev.chaossuper.config.Config;
import dev.chaossuper.power.SuperForms;
import java.util.UUID;

/** Turnbattle stat boost for transformed players. Only loaded when Turnbattle is (from its mixin). */
public final class TurnbattleBoost {
    private TurnbattleBoost() {}

    /** A boosted copy of the stats, or the same object if this player isn't transformed. */
    public static CharStats boost(UUID actor, CharStats s) {
        Config.Compat c = Config.get().compat;
        if (!c.turnbattleStatBoost) return s;
        float power = SuperForms.powerOf(actor);
        if (power <= 0f) return s;
        CharStats b = s.copy();
        b.offense += Math.round(c.turnbattleOffense * power);
        b.defense += Math.round(c.turnbattleDefense * power);
        b.magic += Math.round(c.turnbattleMagic * power);
        b.vitality += Math.round(c.turnbattleVitality * power);
        b.iq += Math.round(c.turnbattleIq * power);
        b.luck += Math.round(c.turnbattleLuck * power);
        // Turnbattle soft-caps each stat; lift the caps with your power so the boost isn't wasted
        b.pointValue = Math.max(b.pointValue, (int) Math.ceil(1 + power));
        return b;
    }

    /** A hit in a Turnbattle fight: while Super it eats rings first; returns what's left of it for battle HP. */
    public static float battleHit(net.minecraft.server.network.ServerPlayerEntity p, float amount) {
        if (p == null || amount <= 0 || !Config.power().ringHealth || !SuperForms.isActive(p)) return amount;
        return SuperForms.ringHit(p, amount);
    }

    /** Downed in a battle: you fall out of Super. */
    public static void downed(net.minecraft.server.network.ServerPlayerEntity p) {
        if (p != null && SuperForms.isActive(p)) SuperForms.revert(p, "message.chaossuper.downed_out_of_super");
    }
}
