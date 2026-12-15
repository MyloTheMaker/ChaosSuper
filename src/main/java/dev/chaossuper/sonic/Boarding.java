package dev.chaossuper.sonic;

import dev.chaossuper.item.ModItems;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

/** Holding the snowboard in your main hand puts you on it. */
public final class Boarding {
    private Boarding() {}

    public static boolean isBoarding(LivingEntity e) {
        if (!(e instanceof PlayerEntity p) || !p.getMainHandStack().isOf(ModItems.SNOWBOARD)) return false;
        return !p.hasVehicle() && !p.isSpectator() && !p.getAbilities().flying && !p.isTouchingWater() && !p.isFallFlying()
            && !p.isSwimming() && !p.isClimbing();
    }
}
