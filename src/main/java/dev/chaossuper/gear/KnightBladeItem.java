package dev.chaossuper.gear;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Knight's Blade: a sword with a Soul gauge. Kills with it fill the gauge (up to 10).
 * Use: Soul Dash, a lunge that cuts through everything in front of you (costs 1 soul, free at 0 but weaker).
 * Crouch + use with a full gauge: Soul Surge, a huge spinning slash all around you.
 */
public class KnightBladeItem extends SwordItem {
    public static final AttachmentType<Integer> SOUL = AttachmentRegistry.<Integer>builder()
        .persistent(com.mojang.serialization.Codec.INT).buildAndRegister(ChaosSuper.id("soul"));

    public KnightBladeItem(Settings s) {
        super(GearMaterials.CHAOS_TOOLS, s.attributeModifiers(SwordItem.createAttributeModifiers(GearMaterials.CHAOS_TOOLS, 4, -2.3f)));
    }

    private static final java.util.Map<java.util.UUID, Long> GUARD = new java.util.HashMap<>();

    public static void init() {
        // Soul Parry: start crouching with the blade drawn just before a hit lands and you turn it back on the attacker
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                if (p.isSneaking() && p.getMainHandStack().getItem() instanceof KnightBladeItem) GUARD.putIfAbsent(p.getUuid(), (long) server.getTicks());
                else GUARD.remove(p.getUuid());
            }
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> {
            if (!(e instanceof ServerPlayerEntity p) || !(source.getAttacker() instanceof LivingEntity att) || att == p) return true;
            Long t = GUARD.get(p.getUuid());
            if (t == null || p.getServer().getTicks() - t > 8) return true;
            GUARD.put(p.getUuid(), -1000L); // one parry per crouch
            att.damage(p.getDamageSources().playerAttack(p), Math.max(6, amount));
            Vec3d k = att.getPos().subtract(p.getPos()).normalize().multiply(1.2);
            att.addVelocity(k.x, 0.4, k.z);
            att.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SLOWNESS, 40, 4));
            p.setAttached(SOUL, Math.min(10, soul(p) + 1));
            ServerWorld w = p.getServerWorld();
            w.spawnParticles(ParticleTypes.CRIT, p.getX(), p.getBodyY(0.6), p.getZ(), 25, 0.4, 0.4, 0.4, 0.4);
            w.playSound(null, p.getBlockPos(), SoundEvents.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1f, 1.7f);
            w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.4f, 2f);
            p.sendMessage(Text.literal("Parry!").formatted(Formatting.GOLD, Formatting.BOLD), true);
            return false;
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
            if (source.getAttacker() instanceof ServerPlayerEntity p && p.getMainHandStack().getItem() instanceof KnightBladeItem) {
                int s = Math.min(10, soul(p) + 1);
                p.setAttached(SOUL, s);
                p.sendMessage(Text.literal("Soul " + s + "/10").formatted(s == 10 ? Formatting.GOLD : Formatting.AQUA), true);
            }
        });
    }

    static int soul(PlayerEntity p) {
        Integer v = p.getAttached(SOUL);
        return v == null ? 0 : v;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity p, Hand hand) {
        ItemStack st = p.getStackInHand(hand);
        if (!(world instanceof ServerWorld sw)) return TypedActionResult.success(st);
        int soul = soul(p);
        if (p.isSneaking() && soul >= 10) {
            p.setAttached(SOUL, 0);
            for (LivingEntity e : sw.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(8), e -> e != p && e.isAlive())) {
                e.damage(p.getDamageSources().playerAttack(p), 22);
                Vec3d k = e.getPos().subtract(p.getPos()).normalize().multiply(1.4);
                e.addVelocity(k.x, 0.5, k.z);
            }
            for (int i = 0; i < 72; i++) {
                double a = i * Math.PI / 36;
                sw.spawnParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + Math.cos(a) * 5, p.getY() + 1, p.getZ() + Math.sin(a) * 5, 1, 0, 0, 0, 0);
                sw.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, p.getX() + Math.cos(a) * 3, p.getY() + 0.5, p.getZ() + Math.sin(a) * 3, 2, 0.2, 0.2, 0.2, 0.05);
            }
            sw.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_WITHER_BREAK_BLOCK, SoundCategory.PLAYERS, 0.8f, 1.6f);
            p.sendMessage(Text.literal("Soul Surge!").formatted(Formatting.GOLD, Formatting.BOLD), true);
            p.getItemCooldownManager().set(this, 40);
            return TypedActionResult.success(st);
        }
        // Soul Dash
        Vec3d look = p.getRotationVec(1f);
        if (dev.chaossuper.power.SuperForms.isActive(p)) {
            // Excalibur: a Super knight's slash flies on as a golden wave, and costs no soul
            java.util.Set<LivingEntity> hit = new java.util.HashSet<>();
            for (int i = 2; i <= 24; i++) {
                Vec3d at = p.getEyePos().add(look.multiply(i));
                sw.spawnParticles(new net.minecraft.particle.DustParticleEffect(new org.joml.Vector3f(1f, 0.85f, 0.3f), 1.8f), at.x, at.y, at.z, 3, 0.4, 0.4, 0.4, 0);
                if (i % 3 == 0) sw.spawnParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
                for (LivingEntity e : sw.getEntitiesByClass(LivingEntity.class, new Box(at, at).expand(1.6), e -> e != p && e.isAlive()))
                    if (hit.add(e)) e.damage(p.getDamageSources().playerAttack(p), 16);
                if (!sw.getBlockState(net.minecraft.util.math.BlockPos.ofFloored(at)).getCollisionShape(sw, net.minecraft.util.math.BlockPos.ofFloored(at)).isEmpty()) break;
            }
            sw.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 0.9f, 1.5f);
            p.getItemCooldownManager().set(this, 14);
            return TypedActionResult.success(st);
        }
        Vec3d flat = new Vec3d(look.x, 0, look.z).normalize();
        p.setVelocity(flat.multiply(soul > 0 ? 1.9 : 1.3).add(0, 0.15, 0));
        p.velocityModified = true;
        float dmg = soul > 0 ? 10 : 6;
        if (soul > 0) p.setAttached(SOUL, soul - 1);
        Box path = p.getBoundingBox().stretch(flat.multiply(6)).expand(1.2, 0.5, 1.2);
        for (LivingEntity e : sw.getEntitiesByClass(LivingEntity.class, path, e -> e != p && e.isAlive()))
            e.damage(p.getDamageSources().playerAttack(p), dmg);
        for (int i = 0; i < 12; i++)
            sw.spawnParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + flat.x * i * 0.5, p.getY() + 1, p.getZ() + flat.z * i * 0.5, 1, 0, 0, 0, 0);
        sw.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 1f, 1.3f);
        p.getItemCooldownManager().set(this, 16);
        st.damage(1, p, hand == Hand.MAIN_HAND ? net.minecraft.entity.EquipmentSlot.MAINHAND : net.minecraft.entity.EquipmentSlot.OFFHAND);
        return TypedActionResult.success(st);
    }
}
