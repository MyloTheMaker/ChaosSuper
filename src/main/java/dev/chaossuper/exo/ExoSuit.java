package dev.chaossuper.exo;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.item.ModItems;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Exo Suits: carry a Suit Core and press the suit key (or use the core) and the suit assembles onto you piece by
 * piece, boots first; your own armor is kept safe and comes back when you suit down. Suited, you fly (hold jump to
 * climb, sprint to thrust; see ExoClient), see in the dark, take no fall damage, and can use the Exo Suit abilities.
 * Six marks, each with its own colours and perks.
 */
public final class ExoSuit {
    private ExoSuit() {}

    /** stepTicks: ticks between pieces while assembling (the Nano suit is near-instant). resist/strength: effect amp, -1 = none. */
    /**
     * stepTicks: how long each piece takes to fold on (for Nano: how long the whole suit takes to spread over you).
     * resist/strength: effect amp, -1 = none. nano: spreads pixel by pixel instead of folding on.
     */
    public record Mark(String name, int color, int trim, float cap, boolean flight, int resist, int strength, boolean regen, boolean stealth, int stepTicks, boolean nano) {}

    public static final Mark[] MARKS = {
        new Mark("Forge", 0x707378, 0x9A9EA4, 0.9f, false, 0, -1, false, false, 11, false),
        new Mark("Argent", 0xC8CCD4, 0x7E8DA6, 1.8f, true, -1, -1, false, false, 9, false),
        new Mark("Crimson", 0xB0161E, 0xE8B030, 2.4f, true, -1, -1, false, false, 9, false),
        new Mark("Phantom", 0x1A1C22, 0x3A5CFF, 2.2f, true, -1, -1, false, true, 8, false),
        new Mark("Bastion", 0x3E4A3A, 0xA8A060, 1.4f, true, 1, 0, false, false, 12, false),
        new Mark("Nano", 0xC81A24, 0xF0C040, 2.8f, true, -1, -1, true, false, 24, true),
    };

    /** Your own colours from the Suit Station: {body, trim}, -1 = the mark's own. */
    public static final AttachmentType<int[]> DESIGN = AttachmentRegistry.<int[]>builder()
        .persistent(com.mojang.serialization.Codec.INT_STREAM.xmap(java.util.stream.IntStream::toArray, java.util.Arrays::stream))
        .copyOnDeath().buildAndRegister(ChaosSuper.id("exo_design"));

    public static int[] colors(PlayerEntity p, int mark) {
        int[] d = p.getAttached(DESIGN);
        Mark m = MARKS[mark];
        return new int[]{d != null && d.length > 0 && d[0] >= 0 ? d[0] : m.color(), d != null && d.length > 1 && d[1] >= 0 ? d[1] : m.trim()};
    }

    /** Server to everyone near: someone's suit is folding on (dir 1) or off (-1); clients draw it. */
    public record AssemblyPayload(int entityId, int mark, int dir, int body, int trim) implements CustomPayload {
        public static final Id<AssemblyPayload> ID = new Id<>(ChaosSuper.id("exo_assembly"));
        public static final PacketCodec<RegistryByteBuf, AssemblyPayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeVarInt(v.entityId); b.writeVarInt(v.mark); b.writeVarInt(v.dir); b.writeInt(v.body); b.writeInt(v.trim); },
            b -> new AssemblyPayload(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readInt(), b.readInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Client to server: save your Suit Station colours (-1 = the mark's own). */
    public record DesignPayload(int body, int trim) implements CustomPayload {
        public static final Id<DesignPayload> ID = new Id<>(ChaosSuper.id("exo_design"));
        public static final PacketCodec<RegistryByteBuf, DesignPayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeInt(v.body); b.writeInt(v.trim); }, b -> new DesignPayload(b.readInt(), b.readInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static void announce(ServerPlayerEntity p, int mark, int dir) {
        int[] c = colors(p, mark);
        AssemblyPayload out = new AssemblyPayload(p.getId(), mark, dir, c[0], c[1]);
        for (ServerPlayerEntity o : p.getServerWorld().getPlayers(o -> o.squaredDistanceTo(p) < 96 * 96))
            if (ServerPlayNetworking.canSend(o, AssemblyPayload.ID)) ServerPlayNetworking.send(o, out);
        // hold still while it goes on (or comes off)
        Mark m = MARKS[mark];
        int dur = m.nano() ? m.stepTicks() : m.stepTicks() * 4;
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, dur, 4, true, false, false));
    }

    /** Suit flight is Super flight: the suit grants flying (and takes it back, unless something else gave it). */
    private static final java.util.Set<UUID> GAVE_FLIGHT = new java.util.HashSet<>();

    private static void flight(ServerPlayerEntity p, boolean on) {
        var a = p.getAbilities();
        if (on && !a.allowFlying) {
            a.allowFlying = true;
            GAVE_FLIGHT.add(p.getUuid());
            p.sendAbilitiesUpdate();
        } else if (!on && GAVE_FLIGHT.remove(p.getUuid()) && !p.isCreative() && !p.isSpectator() && !dev.chaossuper.power.SuperForms.isActive(p)) {
            a.allowFlying = false;
            a.flying = false;
            p.sendAbilitiesUpdate();
        }
    }
    public static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI"};

    public static final ArmorItem.Type[] TYPES = {ArmorItem.Type.BOOTS, ArmorItem.Type.LEGGINGS, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.HELMET};

    public static Item piece(int i) {
        return switch (i) { case 0 -> ModItems.EXO_BOOTS; case 1 -> ModItems.EXO_LEGGINGS; case 2 -> ModItems.EXO_CHESTPLATE; default -> ModItems.EXO_HELMET; };
    }

    /** {mark, s0..s3 (your own armor, stored)} while suited. */
    public static final AttachmentType<NbtCompound> SUIT = AttachmentRegistry.<NbtCompound>builder()
        .persistent(NbtCompound.CODEC).buildAndRegister(ChaosSuper.id("exo_suit"));

    public record SuitPayload() implements CustomPayload {
        public static final Id<SuitPayload> ID = new Id<>(ChaosSuper.id("exo_suit"));
        public static final PacketCodec<RegistryByteBuf, SuitPayload> CODEC = PacketCodec.unit(new SuitPayload());
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static final Map<UUID, int[]> ASSEMBLY = new HashMap<>(); // mark, step, timer, dir

    public static boolean suited(PlayerEntity p) {
        return p != null && p.getEquippedStack(EquipmentSlot.CHEST).getItem() instanceof ExoArmorItem;
    }

    /** The mark a suit piece belongs to. */
    public static int mark(ItemStack st) {
        NbtComponent c = st.get(DataComponentTypes.CUSTOM_DATA);
        return c == null ? 2 : Math.floorMod(c.copyNbt().getInt("exo_mark"), MARKS.length);
    }

    public static int markOf(PlayerEntity p) {
        return mark(p.getEquippedStack(EquipmentSlot.CHEST));
    }

    /** Suit up (with this core's mark) or, if suited, suit down. */
    public static void toggle(ServerPlayerEntity p, int mark) {
        if (ASSEMBLY.containsKey(p.getUuid())) return;
        if (p.getAttached(SUIT) != null) {
            int mk = markOf(p);
            announce(p, mk, -1);
            flight(p, false);
            if (MARKS[mk].nano()) {
                // the nanites pour back into the core all at once (the client draws them retreating)
                for (int i = 3; i >= 0; i--) unequip(p, i);
                p.removeAttached(SUIT);
                sound(p, SoundEvents.BLOCK_SCULK_SPREAD, 1.6f);
                return;
            }
            ASSEMBLY.put(p.getUuid(), new int[]{mk, 3, 0, -1});
            sound(p, SoundEvents.BLOCK_PISTON_CONTRACT, 1.3f);
            return;
        }
        NbtCompound n = new NbtCompound();
        n.putInt("mark", mark);
        p.setAttached(SUIT, n);
        ASSEMBLY.put(p.getUuid(), new int[]{mark, 0, 0, 1});
        announce(p, mark, 1);
        sound(p, MARKS[mark].nano() ? SoundEvents.BLOCK_SCULK_SPREAD : SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.6f);
    }

    private static void sound(ServerPlayerEntity p, net.minecraft.sound.SoundEvent s, float pitch) {
        p.getServerWorld().playSound(null, p.getBlockPos(), s, SoundCategory.PLAYERS, 1f, pitch);
    }

    private static void equip(ServerPlayerEntity p, int mark, int i) {
        Mark m = MARKS[mark];
        EquipmentSlot slot = TYPES[i].getEquipmentSlot();
        NbtCompound n = p.getAttached(SUIT).copy();
        ItemStack old = p.getEquippedStack(slot);
        if (!old.isEmpty() && !(old.getItem() instanceof ExoArmorItem)) n.put("s" + i, old.copy().encodeAllowEmpty(p.getRegistryManager()));
        p.setAttached(SUIT, n);
        ItemStack piece = new ItemStack(piece(i));
        int[] cols = colors(p, mark);
        piece.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(i == 3 ? cols[1] : cols[0], false));
        NbtCompound tag = new NbtCompound();
        tag.putInt("exo_mark", mark);
        piece.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(tag));
        p.equipStack(slot, piece);
        // the piece flies in
        ServerWorld w = p.getServerWorld();
        double y = p.getY() + new double[]{0.1, 0.7, 1.2, 1.7}[i];
        DustParticleEffect dust = new DustParticleEffect(new Vector3f((m.color() >> 16 & 255) / 255f, (m.color() >> 8 & 255) / 255f, (m.color() & 255) / 255f), 1.4f);
        for (int k = 0; k < 24; k++) {
            double a = k * Math.PI * 2 / 24;
            Vec3d from = new Vec3d(p.getX() + Math.cos(a) * 2.2, y + (k % 3 - 1) * 0.3, p.getZ() + Math.sin(a) * 2.2);
            w.spawnParticles(dust, from.x, from.y, from.z, 1, 0, 0, 0, 0);
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, from.x, from.y, from.z, 0, p.getX() - from.x, y - from.y, p.getZ() - from.z, 0.25);
        }
        sound(p, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE.value(), 1.2f);
        sound(p, SoundEvents.BLOCK_PISTON_EXTEND, 1.5f + i * 0.1f);
    }

    private static void unequip(ServerPlayerEntity p, int i) {
        EquipmentSlot slot = TYPES[i].getEquipmentSlot();
        NbtCompound n = p.getAttached(SUIT);
        ItemStack back = n == null || !n.contains("s" + i) ? ItemStack.EMPTY : ItemStack.fromNbtOrEmpty(p.getRegistryManager(), n.getCompound("s" + i));
        ItemStack cur = p.getEquippedStack(slot);
        if (cur.isEmpty() || cur.getItem() instanceof ExoArmorItem) p.equipStack(slot, back);
        else if (!back.isEmpty()) p.getInventory().offerOrDrop(back);
        if (n != null) { NbtCompound c = n.copy(); c.remove("s" + i); p.setAttached(SUIT, c); }
        p.getServerWorld().spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 0.4 * i + 0.2, p.getZ(), 12, 0.4, 0.2, 0.4, 0.2);
        sound(p, SoundEvents.ITEM_ARMOR_EQUIP_IRON.value(), 0.8f);
    }

    /** Takes the whole suit off at once and gives your armor back (death, a missing piece). */
    private static void forceDown(ServerPlayerEntity p) {
        flight(p, false);
        for (int i = 3; i >= 0; i--) unequip(p, i);
        p.removeAttached(SUIT);
        ASSEMBLY.remove(p.getUuid());
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(SuitPayload.ID, SuitPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(AssemblyPayload.ID, AssemblyPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(DesignPayload.ID, DesignPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(DesignPayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            ServerPlayerEntity p = ctx.player();
            p.setAttached(DESIGN, new int[]{pl.body() < 0 ? -1 : pl.body() & 0xFFFFFF, pl.trim() < 0 ? -1 : pl.trim() & 0xFFFFFF});
            // repaint a suit you're wearing
            if (p.getAttached(SUIT) != null) {
                int[] c = colors(p, markOf(p));
                for (int i = 0; i < 4; i++) {
                    ItemStack st = p.getEquippedStack(TYPES[i].getEquipmentSlot());
                    if (st.getItem() instanceof ExoArmorItem) st.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(i == 3 ? c[1] : c[0], false));
                }
            }
            sound(p, SoundEvents.BLOCK_SMITHING_TABLE_USE, 1.2f);
        }));
        ServerPlayNetworking.registerGlobalReceiver(SuitPayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            ServerPlayerEntity p = ctx.player();
            if (p.getAttached(SUIT) != null) { toggle(p, 0); return; }
            var inv = p.getInventory();
            for (int i = 0; i < inv.size(); i++)
                if (inv.getStack(i).getItem() instanceof SuitCoreItem c) { toggle(p, c.mark); return; }
            p.sendMessage(Text.literal("You need a Suit Core to suit up."), true);
        }));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amt) ->
            !(e instanceof ServerPlayerEntity p && src.isOf(DamageTypes.FALL) && p.getAttached(SUIT) != null));
        // dying in the suit: your own armor goes back on first, so it drops (or stays, with keepInventory) like normal
        ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amt) -> {
            if (e instanceof ServerPlayerEntity p && p.getAttached(SUIT) != null) forceDown(p);
            else if (e instanceof ServerPlayerEntity p) GAVE_FLIGHT.remove(p.getUuid());
            return true;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                int[] a = ASSEMBLY.get(p.getUuid());
                if (a != null) {
                    Mark m = MARKS[a[0]];
                    if (++a[2] < m.stepTicks()) continue;
                    a[2] = 0;
                    if (a[3] > 0) {
                        if (m.nano()) { while (a[1] < 4) equip(p, a[0], a[1]++); }
                        else equip(p, a[0], a[1]++);
                        if (a[1] >= 4) {
                            flight(p, m.flight());
                            ASSEMBLY.remove(p.getUuid());
                            sound(p, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.3f);
                            dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD,
                                "MK " + ROMAN[a[0]] + " " + m.name().toUpperCase(), "online", m.trim());
                        }
                    } else {
                        unequip(p, a[1]--);
                        if (a[1] < 0) { ASSEMBLY.remove(p.getUuid()); p.removeAttached(SUIT); }
                    }
                    continue;
                }
                if (p.getAttached(SUIT) == null) continue;
                boolean whole = true;
                for (int i = 0; i < 4; i++) if (!(p.getEquippedStack(TYPES[i].getEquipmentSlot()).getItem() instanceof ExoArmorItem)) whole = false;
                if (!whole) { forceDown(p); continue; }
                p.fallDistance = 0;
                if (MARKS[markOf(p)].flight() && !p.getAbilities().allowFlying) flight(p, true);
                if (p.age % 40 != 0) continue;
                Mark m = MARKS[markOf(p)];
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, true, false, false));
                if (m.resist() >= 0) p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 60, m.resist(), true, false, true));
                if (m.strength() >= 0) p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 60, m.strength(), true, false, true));
                if (m.regen()) p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 60, 0, true, false, true));
                if (m.stealth() && p.isSneaking()) {
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 60, 0, true, false, true));
                    for (var mob : p.getServerWorld().getEntitiesByClass(net.minecraft.entity.mob.MobEntity.class, p.getBoundingBox().expand(24), mob -> mob.getTarget() == p))
                        mob.setTarget(null);
                }
            }
        });
    }
}
