package dev.chaossuper;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;

/**
 * Status effects that mirror your form, so other mods and avatar scripts (Figura) can see it without any ChaosSuper
 * API: {@code chaossuper:super_form} while transformed, its amplifier telling which form (see {@link #amplifierName}),
 * and {@code chaossuper:transforming} during the transformation animation.
 */
public final class ModEffects {
    private ModEffects() {}

    public static RegistryEntry<StatusEffect> SUPER_FORM;
    public static RegistryEntry<StatusEffect> TRANSFORMING;
    /** From a 1-Up monitor: your next death is cancelled. */
    public static RegistryEntry<StatusEffect> EXTRA_LIFE;
    /** Hidden: when two forms are merged, the second one (same amplifiers as super_form). */
    public static RegistryEntry<StatusEffect> MERGED_FORM;
    /** Hidden: amplifier = personality (0 speedy, 1 clever, 2 tough, 3 edgy, 4 kind, 5 fiery, 6 psychic, 7 sly,
     * 8 easygoing, 9 mechanical, 10 copycat). A Copycat shows what it's copying. */
    public static RegistryEntry<StatusEffect> PERSONALITY;
    /** Elemental shields from monitors: each blocks one hit and gives an air move (press jump in mid-air). */
    public static RegistryEntry<StatusEffect> FLAME_SHIELD, BUBBLE_SHIELD, LIGHTNING_SHIELD;

    /** Amplifier of super_form for each form id (SuperForms constants). */
    public static final String[] AMPLIFIERS = {"super", "hyper", "master", "burning", "omega", "dark", "neo", "true"};

    public static String amplifierName(int amp) {
        return amp >= 0 && amp < AMPLIFIERS.length ? AMPLIFIERS[amp] : "unknown";
    }

    private static final class FormEffect extends StatusEffect {
        FormEffect(int color) {
            super(StatusEffectCategory.BENEFICIAL, color);
        }
    }

    public static void init() {
        SUPER_FORM = Registry.registerReference(Registries.STATUS_EFFECT, ChaosSuper.id("super_form"), new FormEffect(0xFFD23C));
        TRANSFORMING = Registry.registerReference(Registries.STATUS_EFFECT, ChaosSuper.id("transforming"), new FormEffect(0xFFFFFF));
        EXTRA_LIFE = Registry.registerReference(Registries.STATUS_EFFECT, ChaosSuper.id("extra_life"), new FormEffect(0x40E040));
        MERGED_FORM = Registry.registerReference(Registries.STATUS_EFFECT, ChaosSuper.id("merged_form"), new FormEffect(0xFF66CC));
        PERSONALITY = Registry.registerReference(Registries.STATUS_EFFECT, ChaosSuper.id("personality"), new FormEffect(0x55CCFF));
        FLAME_SHIELD = Registry.registerReference(Registries.STATUS_EFFECT, ChaosSuper.id("flame_shield"), new FormEffect(0xFF7A1A));
        BUBBLE_SHIELD = Registry.registerReference(Registries.STATUS_EFFECT, ChaosSuper.id("bubble_shield"), new FormEffect(0x55B8FF));
        LIGHTNING_SHIELD = Registry.registerReference(Registries.STATUS_EFFECT, ChaosSuper.id("lightning_shield"), new FormEffect(0xFFE040));
    }
}
