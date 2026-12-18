package dev.chaossuper.power;

import dev.chaossuper.item.GemItem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.world.PersistentState;

/**
 * Stone theft, for admins to hand out: a player given it (/chaossuper stonetheft enable NAME) snatches a Chaos Emerald,
 * Time Stone or other gem from anyone they hit. Nobody else can.
 */
public final class StoneTheft extends PersistentState {
    final Set<UUID> thieves = new HashSet<>();
    private static final Type<StoneTheft> TYPE = new Type<>(StoneTheft::new, StoneTheft::read, DataFixTypes.LEVEL);
    private static final Map<UUID, Integer> COOLDOWN = new HashMap<>();
    private static final int COOLDOWN_TICKS = 60;

    public static StoneTheft of(MinecraftServer s) {
        return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "chaossuper_stone_theft");
    }

    private static StoneTheft read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        StoneTheft t = new StoneTheft();
        for (NbtElement e : nbt.getList("Thieves", NbtElement.INT_ARRAY_TYPE)) t.thieves.add(NbtHelper.toUuid(e));
        return t;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        NbtList l = new NbtList();
        for (UUID id : thieves) l.add(NbtHelper.fromUuid(id));
        nbt.put("Thieves", l);
        return nbt;
    }

    public static boolean set(MinecraftServer s, UUID id, boolean on) {
        StoneTheft t = of(s);
        boolean changed = on ? t.thieves.add(id) : t.thieves.remove(id);
        if (changed) t.markDirty();
        return changed;
    }

    public static boolean allowed(MinecraftServer s, UUID id) {
        return of(s).thieves.contains(id);
    }

    public static List<UUID> list(MinecraftServer s) {
        return new ArrayList<>(of(s).thieves);
    }

    private static void steal(ServerPlayerEntity thief, ServerPlayerEntity victim) {
        int now = thief.getServer().getTicks();
        Integer ready = COOLDOWN.get(thief.getUuid());
        if (ready != null && now < ready) return;
        var inv = victim.getInventory();
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inv.size(); i++) if (inv.getStack(i).getItem() instanceof GemItem) slots.add(i);
        if (slots.isEmpty()) return;
        COOLDOWN.put(thief.getUuid(), now + COOLDOWN_TICKS);
        ItemStack taken = inv.getStack(slots.get(victim.getRandom().nextInt(slots.size()))).split(1);
        Text name = taken.getName();
        if (!thief.getInventory().insertStack(taken)) thief.dropItem(taken, false);
        victim.getServerWorld().spawnParticles(ParticleTypes.ENCHANTED_HIT, victim.getX(), victim.getBodyY(0.6), victim.getZ(), 20, 0.3, 0.4, 0.3, 0.2);
        victim.getServerWorld().playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 1f, 0.6f);
        thief.sendMessage(Text.translatable("message.chaossuper.theft.stole", name, victim.getDisplayName()).formatted(Formatting.GOLD), true);
        victim.sendMessage(Text.translatable("message.chaossuper.theft.lost", thief.getDisplayName(), name).formatted(Formatting.RED), false);
    }

    public static void init() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (player instanceof ServerPlayerEntity thief && entity instanceof ServerPlayerEntity victim && victim != thief
                && !victim.isCreative() && !victim.isSpectator() && allowed(thief.getServer(), thief.getUuid())) {
                steal(thief, victim);
            }
            return ActionResult.PASS;
        });
    }
}
