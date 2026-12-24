package dev.chaossuper.client;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * Your ability loadout: three slots, each on its own key (V, B and N by default), each holding any ability you pick
 * in Menu > Abilities > Ability loadout.
 */
public final class Loadout {
    private Loadout() {}

    public enum Ability {
        BOOST("Boost", "Unleashed / Generations / Forces", "Hold: blast forward at top speed, ploughing through enemies (their hits bounce off). "
            + "Drains the boost gauge; rings, defeats, tricks, parries and Cyloops refill it. Super never runs out.", true, 0),
        HOMING("Homing Attack", "Sonic Adventure", "Lock on and slam into the nearest enemy.", false, 0),
        STOMP("Stomp", "Unleashed", "In midair: slam down with a shockwave that knocks enemies up. No fall damage.", false, 10),
        CYLOOP("Cyloop", "Frontiers", "Hold and run a loop round enemies: close it to throw them up and spill rings.", true, 30),
        PARRY("Parry", "Frontiers", "Press right as you're hit to turn it away and stagger the attacker.", false, 20),
        SONIC_BOOM("Sonic Boom", "Frontiers", "Fire a blue crescent that cuts through up to three enemies.", false, 15),
        LIGHT_SPEED("Light Speed Attack", "Adventure 2", "Hold to charge, let go to home through up to five enemies in a row.", true, 60),
        TORNADO("Blue Tornado", "Heroes", "Spin up a cyclone that throws everything round you into the air.", false, 80),
        DRIFT("Drift", "Unleashed", "Hold while running fast to drift: turn hard without losing your speed.", true, 0),
        DOUBLE_JUMP("Double Jump", "Colors / Lost World", "Jump again in midair (once per jump).", false, 0),
        AIR_BOOST("Air Boost", "Generations", "In midair: one dash forward. Uses the boost gauge if you have Boost.", false, 0),
        QUICK_STEP("Quick Step", "Unleashed", "Hop a lane to the side: hold left or right as you press it (right if neither).", false, 8),
        SLIDE("Slide", "Generations", "Hold while moving to slide low along the ground without losing speed.", true, 0),
        BOUNCE("Bounce", "Adventure 2", "In midair: slam down and spring back up, higher each time (three in a row).", false, 0),
        TRICKS("Trick Combos", "Rush", "After a spring or launch, press it in midair to flip: TRICK!, GREAT!, AMAZING! Each refills the boost gauge.", false, 0);

        public final String title, game, desc;
        public final boolean hold;
        public final int cooldown;

        Ability(String title, String game, String desc, boolean hold, int cooldown) {
            this.title = title;
            this.game = game;
            this.desc = desc;
            this.hold = hold;
            this.cooldown = cooldown;
        }
    }

    public static final KeyBinding[] KEYS = new KeyBinding[3];
    private static final boolean[] was = new boolean[3], now = new boolean[3];
    private static final long[] usedAt = new long[Ability.values().length];

    public static void register() {
        int[] codes = {GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_B, GLFW.GLFW_KEY_N};
        for (int i = 0; i < 3; i++)
            KEYS[i] = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chaossuper.ability" + (i + 1), InputUtil.Type.KEYSYM, codes[i], "key.categories.chaossuper"));
    }

    public static Ability slot(int i) {
        int[] a = ClientConfig.v.abilities;
        int id = a != null && a.length == 3 ? a[i] : i;
        Ability[] all = Ability.values();
        return all[Math.floorMod(id, all.length)];
    }

    /** Called once a tick before the moves read the keys. */
    static void poll() {
        for (int i = 0; i < 3; i++) {
            was[i] = now[i];
            now[i] = KEYS[i].isPressed() && MinecraftClient.getInstance().currentScreen == null;
        }
    }

    public static boolean held(Ability a) {
        for (int i = 0; i < 3; i++) if (slot(i) == a && now[i]) return true;
        return false;
    }

    public static boolean pressed(Ability a) {
        for (int i = 0; i < 3; i++) if (slot(i) == a && now[i] && !was[i]) return true;
        return false;
    }

    public static boolean released(Ability a) {
        for (int i = 0; i < 3; i++) if (slot(i) == a && !now[i] && was[i]) return true;
        return false;
    }

    public static void used(Ability a) {
        var p = MinecraftClient.getInstance().player;
        if (p != null) usedAt[a.ordinal()] = p.age;
    }

    public static boolean ready(Ability a) {
        var p = MinecraftClient.getInstance().player;
        return p == null || p.age - usedAt[a.ordinal()] >= a.cooldown || p.age < usedAt[a.ordinal()];
    }

    /** 1 = just used, 0 = ready. */
    public static float cooling(Ability a) {
        var p = MinecraftClient.getInstance().player;
        if (p == null || a.cooldown == 0) return 0;
        long since = p.age - usedAt[a.ordinal()];
        return since < 0 || since >= a.cooldown ? 0 : 1 - since / (float) a.cooldown;
    }
}
