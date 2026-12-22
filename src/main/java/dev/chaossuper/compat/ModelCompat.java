package dev.chaossuper.compat;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Getting along with mods that change player models and animations, all optional and by reflection:
 * - Player Animator (Emotecraft, Better Combat and others): while one of its animations plays, it wins and our
 *   Super poses step aside, so emotes and attack swings look right.
 * - Entity Model Features (Fresh Animations and other model packs): while we're posing someone (transforming,
 *   homing, flying, victory...), EMF's own animations pause for that player so the pose shows through.
 * - Figura, 3D Skin Layers, First-person Model and Not Enough Animations need nothing special: our poses go on the
 *   vanilla model parts they all read from.
 */
public final class ModelCompat {
    private ModelCompat() {}

    public static final boolean PLAYER_ANIMATOR = loaded("player-animator", "playeranimator");
    public static final boolean EMF = loaded("entity_model_features");
    private static final Map<Integer, Long> POSED = new HashMap<>();
    private static Method stackGetter, isActive;
    private static boolean animatorBroken;

    private static boolean loaded(String... ids) {
        for (String id : ids) if (FabricLoader.getInstance().isModLoaded(id)) return true;
        return false;
    }

    public static void init() {
        if (EMF) {
            try {
                Class<?> api = Class.forName("traben.entity_model_features.EMFAnimationApi");
                Function<Object, Boolean> pause = e -> e instanceof PlayerEntity p && posing(p);
                api.getMethod("registerPauseCondition", Function.class).invoke(null, pause);
            } catch (Throwable t) {
                dev.chaossuper.ChaosSuper.LOGGER.info("[ChaosSuper] Entity Model Features found but its pause API isn't; poses may be covered by EMF animations.");
            }
        }
    }

    /** Is another mod (Emotecraft, Better Combat...) playing an animation on this player right now? */
    public static boolean emoting(Entity e) {
        if (!PLAYER_ANIMATOR || animatorBroken || !(e instanceof PlayerEntity)) return false;
        try {
            if (stackGetter == null) {
                stackGetter = Class.forName("dev.kosmx.playerAnim.impl.IAnimatedPlayer").getMethod("getAnimationStack");
                isActive = stackGetter.getReturnType().getMethod("isActive");
            }
            if (!stackGetter.getDeclaringClass().isInstance(e)) return false;
            Object stack = stackGetter.invoke(e);
            return stack != null && (Boolean) isActive.invoke(stack);
        } catch (Throwable t) {
            animatorBroken = true;
            return false;
        }
    }

    /** Called when we pose a player this frame. */
    public static void posed(Entity e) {
        if (EMF) POSED.put(e.getId(), MinecraftClient.getInstance().world == null ? 0 : MinecraftClient.getInstance().world.getTime());
    }

    public static boolean posing(PlayerEntity p) {
        Long t = POSED.get(p.getId());
        return t != null && p.getWorld().getTime() - t <= 2;
    }
}
