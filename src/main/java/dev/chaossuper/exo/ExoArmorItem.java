package dev.chaossuper.exo;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/** A piece of an Exo Suit. Only exists while worn: take it off (or find a stray one) and it's gone. */
public class ExoArmorItem extends ArmorItem {
    public ExoArmorItem(Type type, Settings s) {
        super(dev.chaossuper.gear.GearMaterials.EXO, type, s);
    }

    @Override
    public void inventoryTick(ItemStack st, World world, Entity e, int slot, boolean selected) {
        if (world.isClient || !(e instanceof PlayerEntity p)) return;
        if (p.getEquippedStack(getSlotType()) != st || p.getAttached(ExoSuit.SUIT) == null) st.setCount(0);
    }
}
