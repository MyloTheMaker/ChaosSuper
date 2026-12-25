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
        TRICKS("Trick Combos", "Rush", "After a spring or launch, press it in midair to flip: TRICK!, GREAT!, AMAZING! Each refills the boost gauge.", false, 0),
        SPIN_ATTACK("Spin Attack", "Sonic 1", "A rolling dash forward; hits harder the faster you're going.", false, 12, 10),
        INSTA_SHIELD("Insta-Shield", "Sonic 3 & Knuckles", "A split-second flash: you can't be hurt, and it hits everything right round you.", false, 20, 11),
        FLAME_SHIELD("Flame Shield", "Sonic 3 & Knuckles", "30s: absorbs a hit, fire-proof, your ability hits set enemies alight. Press again in midair: Fire Dash.", false, 900, 12),
        AQUA_SHIELD("Aqua Shield", "Sonic 3 & Knuckles", "30s: absorbs a hit, breathe underwater, Stomp/Bounce splash wider. Press again in midair: Bubble Bounce.", false, 900, 13),
        THUNDER_SHIELD("Thunder Shield", "Sonic 3 & Knuckles", "30s: absorbs a hit (and zaps the attacker), pulls rings to you. Press again in midair: Thunder Jump.", false, 900, 14),
        RING_TOSS("Ring Toss", "Sonic Battle", "Throw 3 rings that seek out and MARK the nearest enemies (costs rings).", false, 15, 15),
        CHAOS_SPEAR("Chaos Spear", "Adventure 2", "Spears at up to 4 enemies, MARKED ones first: double damage to them, and the mark bursts.", false, 30, 16),
        CHAOS_SNAP("Chaos Snap", "Shadow the Hedgehog", "Warp behind the nearest enemy (MARKED first) and strike; bursts the mark.", false, 40, 17),
        SPRING_JUMP("Spring Jump", "Colors", "Launch straight up off the ground: counts as a launch for Trick Combos and air moves.", false, 30, 18),
        PHANTOM_RUSH("Phantom Rush", "Frontiers", "Every ability hits 40% harder for 8 seconds.", false, 600, 19),
        GRAND_SLAM("Grand Slam", "Frontiers", "In midair: a huge slam. Double damage to LAUNCHED enemies, and it launches the rest.", false, 30, -1),
        LOOP_KICK("Loop Kick", "Frontiers", "Kick one enemy high into the air: LAUNCHED (takes more from everything). The combo starter.", false, 20, 21),
        SPIN_SLASH("Spin Slash", "Frontiers", "A circle of cuts that MARKS; double to LAUNCHED enemies, and holds them in the air.", false, 15, 22),
        WILD_RUSH("Wild Rush", "Frontiers", "Dash through everything ahead and LAUNCH it; harder the faster you're going.", false, 50, 23),
        SONIC_WIND("Sonic Wind", "Sonic Battle", "A whirlwind ahead that drags enemies together and MARKS them.", false, 30, 24),
        RING_BURST("Ring Burst", "Sonic Heroes", "Spend up to 30 rings on a blast that grows with what you spend.", false, 60, 25),
        CYAN_LASER("Cyan Laser", "Colors", "Become a beam: dash where you look, blasting everything in a long line.", false, 80, 26),
        ORANGE_ROCKET("Orange Rocket", "Colors", "Blast straight up, very high: a launch for Trick Combos and Grand Slam.", false, 60, 27),
        YELLOW_DRILL("Yellow Drill", "Colors", "Bore a tunnel ahead, hitting whatever's in it.", false, 40, 28),
        PURPLE_FRENZY("Purple Frenzy", "Colors", "6s: devour everything you touch. Every kill makes it last longer.", false, 700, 29),
        TIME_BREAK("Time Break", "Sonic '06", "Everything near you slows to a crawl for 5s and is SLOWED (takes 30% more).", false, 500, 30),
        PSYCHOKINESIS("Psychokinesis", "Sonic '06", "Hold to lift everything in front of you (LAUNCHED), let go to hurl it where you look.", true, 60, -1),
        HAMMER_SPIN("Hammer Spin", "Sonic Heroes", "Amy's whirling hammer: knocks everything far away and LAUNCHES it.", false, 40, 33),
        TAIL_SWIPE("Tail Swipe", "Adventure", "Tails' quick spin: knocks enemies back and swats arrows and other projectiles back.", false, 12, 34),
        PINK_SPIKES("Pink Spikes", "Colors", "8s: spikes hurt whatever touches you, and you cling to walls (hold jump to climb).", false, 500, 35),
        REPULSOR("Repulsor", "Exo Suit", "A palm blast that hits hard and knocks back. Needs an Exo Suit on.", false, 8, 41),
        UNIBEAM("Unibeam", "Exo Suit", "A huge chest beam through everything in a line; LAUNCHES. Needs an Exo Suit on.", false, 220, 42),
        MICRO_MISSILES("Micro Missiles", "Exo Suit", "4-8 homing missiles at the nearest enemies in front. Needs an Exo Suit on.", false, 200, 43),
        NANO_BLADE("Nano Blade", "Exo Suit", "Dash forward and slash with a nano-forged blade. Needs an Exo Suit on.", false, 20, 44),
        STORM_CALL("Storm Call", "Powers", "Lightning strikes up to 4 enemies in front of you and sets them alight.", false, 110, 45),
        GRAVITY_WELL("Gravity Well", "Powers", "A vortex where you look drags enemies in for 3s, then implodes and LAUNCHES them.", false, 300, 46),
        ICE_PRISON("Ice Prison", "Powers", "Freeze the enemy you look at solid for 5s (SLOWED: takes 30% more).", false, 110, 47),
        SHADOW_STEP("Shadow Step", "Powers", "Teleport behind the enemy you look at and strike.", false, 70, 48),
        FORCE_DOME("Force Dome", "Powers", "6s: a dome that shoves enemies away and turns projectiles back; you take much less damage.", false, 500, 49),
        DROP_DASH("Drop Dash", "Sonic Mania", "In the air: curl up and charge, and the moment you land you blast off (longer fall, more speed).", false, 30),
        PEEL_OUT("Peel Out", "Sonic CD", "Feet a blur: burst straight to top speed.", false, 80),
        LIGHT_DASH("Light Dash", "Sonic Adventure", "Zip along a trail of rings near you, collecting them as you go.", false, 40),
        WALL_JUMP("Wall Jump", "Sonic Colors", "In the air against a wall: kick off it, up and away.", false, 8),
        ICESHOCK("Iceshock", "Ice Magic", "Freeze the enemy you look at with a burst of frost. With the Thorn Ring: Snowgrave, a storm of ice around them (costs you health). "
            + "Someone without ice magic can look at you and press Proceed (X).", false, 50, 50),
        SNOWGRAVE_PLUS("SNOWGRAVE+", "Frostmancer", "Only for Frostmancers (max Proceed level), and locked to slot 2: the storm swallows everything around the target and freezes it to death.", false, 400, 51),
        FROST_BARRAGE("Frost Barrage", "Ice Magic", "Shards of ice at up to 5 enemies in front of you. Stronger the colder your ice (Proceed level).", false, 70, 52),
        GLACIER_WALL("Glacier Wall", "Ice Magic", "Raise a wall of packed ice in front of you. It shatters after 10 seconds.", false, 240, 53);

        public final String title, game, desc;
        public final boolean hold;
        public final int cooldown;
        /** The server move it sends when pressed (-1: handled specially). */
        public final int kind;

        Ability(String title, String game, String desc, boolean hold, int cooldown) {
            this(title, game, desc, hold, cooldown, -1);
        }

        Ability(String title, String game, String desc, boolean hold, int cooldown, int kind) {
            this.title = title;
            this.game = game;
            this.desc = desc;
            this.hold = hold;
            this.cooldown = cooldown;
            this.kind = kind;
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
        if (MagicClient.frostmancer()) { if (i == 0) return Ability.ICESHOCK; if (i == 1) return Ability.SNOWGRAVE_PLUS; }
        int[] a = ClientConfig.v.abilities;
        int id = a != null && a.length == 3 ? a[i] : i;
        Ability[] all = Ability.values();
        return all[Math.floorMod(id, all.length)];
    }

    /** Called once a tick before the moves read the keys. Also plays each ability's custom animation slot. */
    static void poll() {
        for (int i = 0; i < 3; i++) {
            was[i] = now[i];
            now[i] = KEYS[i].isPressed() && MinecraftClient.getInstance().currentScreen == null;
            Ability a = slot(i);
            if (now[i] && !was[i] && ready(a)) AnimPlayer.trigger(AnimPlayer.abilitySlot(a), a.hold);
            if (!now[i] && was[i] && a.hold) AnimPlayer.release(AnimPlayer.abilitySlot(a));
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
