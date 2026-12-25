package dev.chaossuper.client;

import dev.chaossuper.magic.IceMagic;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Tells the server whether you have Iceshock equipped (so others can tell you to Proceed). */
public final class MagicClient {
    private MagicClient() {}
    private static Boolean sent;
    private static int t;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null) { sent = null; return; }
            if (++t % 20 != 0) return;
            boolean on = false;
            for (int i = 0; i < 3; i++) if (Loadout.slot(i) == Loadout.Ability.ICESHOCK) on = true;
            if ((sent == null || sent != on || t % 400 == 0) && ClientPlayNetworking.canSend(IceMagic.MagePayload.ID)) {
                ClientPlayNetworking.send(new IceMagic.MagePayload(on));
                sent = on;
            }
        });
    }
}
