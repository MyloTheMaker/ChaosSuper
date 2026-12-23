package dev.chaossuper.personality;

import com.mojang.serialization.Codec;
import dev.chaossuper.ChaosSuper;
import dev.chaossuper.ModEffects;
import dev.chaossuper.config.Config;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.net.Net;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Vector3f;

/**
 * Who has which personality, the perks it gives, and Copycat's biodata scans.
 *
 * <p>Your chosen personality is saved on you (it survives death and relogging). A Copycat's borrowed personality is
 * temporary and only kept in memory.
 */
public final class Personalities {
    private Personalities() {}

    public static final AttachmentType<String> CHOSEN = AttachmentRegistry.<String>builder()
        .persistent(Codec.STRING).copyOnDeath().buildAndRegister(ChaosSuper.id("personality"));
    public static final AttachmentType<Boolean> GOT_QUIZ = AttachmentRegistry.<Boolean>builder()
        .persistent(Codec.BOOL).copyOnDeath().buildAndRegister(ChaosSuper.id("got_quiz"));

    /** A Copycat who has biocopied someone in a Super form can go Neo. */
    public static final AttachmentType<Boolean> NEO_UNLOCKED = AttachmentRegistry.<Boolean>builder()
        .persistent(Codec.BOOL).copyOnDeath().buildAndRegister(ChaosSuper.id("neo_unlocked"));

    public static boolean neoUnlocked(PlayerEntity p) {
        return Boolean.TRUE.equals(p.getAttached(NEO_UNLOCKED));
    }

    private record Copy(Personality personality, long until) {}
    private static final Map<String, Long> ALERTED = new HashMap<>();

    private static final Map<UUID, Copy> COPIES = new HashMap<>();
    private static final Map<UUID, Long> SCAN_COOLDOWN = new HashMap<>();
    private static final Map<UUID, Personality> APPLIED = new HashMap<>();
    private static final Map<UUID, Double> LAST_Y = new HashMap<>();
    private static final Map<UUID, Integer> STILL = new HashMap<>();
    private static long now;

    // ------------------------------------------------------------------ queries

    public static Personality chosen(PlayerEntity p) {
        String s = p.getAttached(CHOSEN);
        return s == null ? Personality.NONE : Personality.byId(s);
    }

    /** The personality whose perks you have right now (a Copycat's borrowed one while it lasts). */
    public static Personality effective(PlayerEntity p) {
        Personality base = chosen(p);
        if (base == Personality.COPYCAT) {
            Copy c = COPIES.get(p.getUuid());
            if (c != null && c.until() > now) return c.personality();
        }
        if (base == Personality.MIMIC) {
            Personality as = Mimic.personality(p);
            if (as != null && as != Personality.MIMIC) return as;
        }
        return base;
    }

    public static boolean is(PlayerEntity p, Personality which) {
        return Config.get().personality.enabled && effective(p) == which;
    }

    public static boolean isCopycat(PlayerEntity p) {
        return Config.get().personality.enabled && chosen(p) == Personality.COPYCAT;
    }

    // ------------------------------------------------------------------ choosing

    /** From the quiz screen (direct = picked from the list instead of answering). */
    public static void choose(ServerPlayerEntity p, Personality choice, boolean direct) {
        Config.Personality cfg = Config.get().personality;
        if (!cfg.enabled || choice == Personality.NONE) return;
        if (direct && !cfg.anyoneCanPickDirectly && !p.hasPermissionLevel(2)) {
            p.sendMessage(Text.translatable("message.chaossuper.personality.ops_pick").formatted(Formatting.RED), false);
            return;
        }
        if (!cfg.allowRetake && chosen(p) != Personality.NONE && !p.hasPermissionLevel(2)) {
            p.sendMessage(Text.translatable("message.chaossuper.personality.locked").formatted(Formatting.RED), false);
            return;
        }
        set(p, choice);
        p.sendMessage(Text.translatable("message.chaossuper.personality.chosen", Text.translatable(choice.key()).formatted(choice.color, Formatting.BOLD)), false);
        p.sendMessage(Text.translatable(choice.key() + ".perk").formatted(Formatting.GRAY), false);
        p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.7f, 1.4f);
        ChaosSuper.grant(p, "personality");
    }

    public static void set(ServerPlayerEntity p, Personality choice) {
        if (choice == Personality.NONE) p.removeAttached(CHOSEN);
        else p.setAttached(CHOSEN, choice.id);
        COPIES.remove(p.getUuid());
        if (choice != Personality.MIMIC) Mimic.drop(p);
        refresh(p);
    }

    // ------------------------------------------------------------------ Copycat

    /** Mobs a Copycat can scan when the server allows it. */
    private static Personality ofMob(Entity e) {
        EntityType<?> t = e.getType();
        if (t == EntityType.HORSE || t == EntityType.RABBIT || t == EntityType.OCELOT) return Personality.SPEEDY;
        if (t == EntityType.PARROT || t == EntityType.BEE || t == EntityType.BAT || t == EntityType.ALLAY) return Personality.CLEVER;
        if (t == EntityType.IRON_GOLEM || t == EntityType.RAVAGER || t == EntityType.ZOMBIE || t == EntityType.HOGLIN) return Personality.TOUGH;
        if (t == EntityType.ENDERMAN || t == EntityType.WITHER_SKELETON || t == EntityType.SHULKER) return Personality.EDGY;
        if (t == EntityType.WOLF || t == EntityType.SNIFFER || t == EntityType.VILLAGER) return Personality.KIND;
        if (t == EntityType.BLAZE || t == EntityType.MAGMA_CUBE || t == EntityType.STRIDER || t == EntityType.GHAST) return Personality.FIERY;
        if (t == EntityType.EVOKER || t == EntityType.VEX || t == EntityType.ILLUSIONER || t == EntityType.WITCH) return Personality.PSYCHIC;
        if (t == EntityType.FOX || t == EntityType.CAT || t == EntityType.SPIDER || t == EntityType.CAVE_SPIDER) return Personality.SLY;
        if (t == EntityType.PANDA || t == EntityType.TURTLE || t == EntityType.AXOLOTL || t == EntityType.COW || t == EntityType.FROG) return Personality.EASYGOING;
        if (t == EntityType.SNOW_GOLEM || t == EntityType.GUARDIAN || t == EntityType.ELDER_GUARDIAN || t == EntityType.WARDEN) return Personality.MECHANICAL;
        if (t == EntityType.GOAT || t == EntityType.BREEZE || t == EntityType.SQUID) return Personality.ACROBATIC;
        if (t == EntityType.LLAMA || t == EntityType.TRADER_LLAMA || t == EntityType.POLAR_BEAR || t == EntityType.WANDERING_TRADER) return Personality.NOBLE;
        if (t == EntityType.CREEPER || t == EntityType.PIGLIN_BRUTE || t == EntityType.VINDICATOR || t == EntityType.PILLAGER) return Personality.RECKLESS;
        if (t == EntityType.DOLPHIN || t == EntityType.GLOW_SQUID || t == EntityType.ARMADILLO || t == EntityType.CHICKEN) return Personality.CHEERFUL;
        return Personality.NONE;
    }

    /** The Copycat's Chaos Control key: scan what you're looking at and borrow its personality. */
    public static void scan(ServerPlayerEntity p) {
        Config.Personality cfg = Config.get().personality;
        Long cd = SCAN_COOLDOWN.get(p.getUuid());
        if (cd != null && cd > now) {
            p.sendMessage(Text.translatable("message.chaossuper.ability_cooldown", (cd - now + 19) / 20).formatted(Formatting.GRAY), true);
            return;
        }
        Vec3d eye = p.getEyePos(), look = dev.chaossuper.space.GravityLink.look(p, 1f);
        double range = cfg.scanRange;
        Vec3d end = eye.add(look.multiply(range));
        var blockHit = p.getWorld().raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        double max = blockHit.getPos().squaredDistanceTo(eye);
        EntityHitResult hit = net.minecraft.entity.projectile.ProjectileUtil.raycast(p, eye, eye.add(look.multiply(Math.sqrt(max))),
            new Box(eye, end).expand(1), e -> e instanceof LivingEntity && e != p && !e.isSpectator(), max);
        if (hit == null) {
            p.sendMessage(Text.translatable("message.chaossuper.scan.nothing").formatted(Formatting.GRAY), true);
            return;
        }
        Entity target = hit.getEntity();
        Personality found;
        if (target instanceof ServerPlayerEntity tp) {
            dev.chaossuper.sonic.FakeEmeralds.onScan(p, tp);
            found = chosen(tp);
            if (dev.chaossuper.power.SuperForms.isActive(tp) && !neoUnlocked(p) && Config.forms().neoEnabled) {
                p.setAttached(NEO_UNLOCKED, true);
                p.sendMessage(Text.translatable("message.chaossuper.neo.unlocked", tp.getDisplayName()).formatted(Formatting.AQUA, Formatting.BOLD), false);
                p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1f, 1.2f);
                ChaosSuper.grant(p, "neo_unlocked");
            }
            if (found == Personality.COPYCAT) {
                p.sendMessage(Text.translatable("message.chaossuper.scan.copycat").formatted(Formatting.YELLOW), true);
                return;
            }
        } else {
            found = cfg.copycatCanScanMobs ? ofMob(target) : Personality.NONE;
        }
        ServerWorld w = p.getServerWorld();
        // the scan beam
        Vec3d from = p.getPos().add(0, 1.2, 0), to = target.getPos().add(0, target.getHeight() * 0.6, 0);
        for (int i = 0; i <= 20; i++) {
            Vec3d at = from.lerp(to, i / 20.0);
            w.spawnParticles(new DustParticleEffect(new Vector3f(1f, 0.9f, 0.2f), 0.8f), at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        w.spawnParticles(ParticleTypes.SCRAPE, to.x, to.y, to.z, 20, 0.3, 0.5, 0.3, 0.2);
        Net.sendAction(p, Net.ACTION_SCAN, 16);
        SCAN_COOLDOWN.put(p.getUuid(), now + cfg.scanCooldown);
        Net.sendCooldown(p, 0, cfg.scanCooldown);
        if (found == Personality.NONE) {
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), SoundCategory.PLAYERS, 1f, 0.6f);
            p.sendMessage(Text.translatable("message.chaossuper.scan.no_biodata", target.getDisplayName()).formatted(Formatting.GRAY), true);
            return;
        }
        COPIES.put(p.getUuid(), new Copy(found, now + cfg.copyTicks));
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 1f, 1.8f);
        p.sendMessage(Text.translatable("message.chaossuper.scan.copied", Text.translatable(found.key()).formatted(found.color, Formatting.BOLD),
            target.getDisplayName(), cfg.copyTicks / 20).formatted(Formatting.YELLOW), true);
        ChaosSuper.grant(p, "copycat");
        refresh(p);
    }

    // ------------------------------------------------------------------ perks

    private static final Identifier MOD = ChaosSuper.id("personality");

    private static void attrs(ServerPlayerEntity p, Personality per) {
        un(p, EntityAttributes.GENERIC_MOVEMENT_SPEED);
        un(p, EntityAttributes.GENERIC_ATTACK_DAMAGE);
        un(p, EntityAttributes.PLAYER_BLOCK_BREAK_SPEED);
        un(p, EntityAttributes.GENERIC_FALL_DAMAGE_MULTIPLIER);
        un(p, EntityAttributes.GENERIC_ATTACK_KNOCKBACK);
        un(p, EntityAttributes.GENERIC_LUCK);
        un(p, EntityAttributes.GENERIC_ARMOR);
        un(p, EntityAttributes.GENERIC_MAX_HEALTH);
        switch (per) {
            case ACROBATIC -> mod(p, EntityAttributes.GENERIC_FALL_DAMAGE_MULTIPLIER, -0.5, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            case NOBLE -> mod(p, EntityAttributes.GENERIC_MAX_HEALTH, 4, EntityAttributeModifier.Operation.ADD_VALUE);
            case RECKLESS -> mod(p, EntityAttributes.GENERIC_ATTACK_KNOCKBACK, 0.4, EntityAttributeModifier.Operation.ADD_VALUE);
            case CHEERFUL -> mod(p, EntityAttributes.GENERIC_LUCK, 1, EntityAttributeModifier.Operation.ADD_VALUE);
            case SPEEDY -> mod(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.1, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            case CLEVER -> mod(p, EntityAttributes.GENERIC_FALL_DAMAGE_MULTIPLIER, -0.5, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            case TOUGH -> {
                mod(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, 2, EntityAttributeModifier.Operation.ADD_VALUE);
                mod(p, EntityAttributes.PLAYER_BLOCK_BREAK_SPEED, 0.4, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            }
            case KIND -> mod(p, EntityAttributes.GENERIC_ATTACK_KNOCKBACK, 0.6, EntityAttributeModifier.Operation.ADD_VALUE);
            case SLY, EASYGOING -> mod(p, EntityAttributes.GENERIC_LUCK, 1, EntityAttributeModifier.Operation.ADD_VALUE);
            case MECHANICAL -> mod(p, EntityAttributes.GENERIC_ARMOR, 2, EntityAttributeModifier.Operation.ADD_VALUE);
            case TREASURE -> mod(p, EntityAttributes.GENERIC_LUCK, 2, EntityAttributeModifier.Operation.ADD_VALUE);
            case WINDY -> mod(p, EntityAttributes.GENERIC_FALL_DAMAGE_MULTIPLIER, -0.3, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            case GUARDIAN -> mod(p, EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.5, EntityAttributeModifier.Operation.ADD_VALUE);
            default -> {
            }
        }
    }

    private static void mod(ServerPlayerEntity p, RegistryEntry<EntityAttribute> a, double v, EntityAttributeModifier.Operation op) {
        EntityAttributeInstance i = p.getAttributeInstance(a);
        if (i != null) i.addTemporaryModifier(new EntityAttributeModifier(MOD, v, op));
    }

    private static void un(ServerPlayerEntity p, RegistryEntry<EntityAttribute> a) {
        EntityAttributeInstance i = p.getAttributeInstance(a);
        if (i != null) i.removeModifier(MOD);
    }

    /** Re-applies attribute perks and tells the client (and the Figura effect) what you are now. */
    public static void refresh(ServerPlayerEntity p) {
        Personality eff = Config.get().personality.enabled ? effective(p) : Personality.NONE;
        APPLIED.put(p.getUuid(), eff);
        attrs(p, eff);
        p.removeStatusEffect(ModEffects.PERSONALITY);
        if (eff != Personality.NONE) {
            p.addStatusEffect(new StatusEffectInstance(ModEffects.PERSONALITY, StatusEffectInstance.INFINITE, eff.ordinal() - 1, true, false, false));
        }
        sync(p);
    }

    public static void sync(ServerPlayerEntity p) {
        if (!ServerPlayNetworking.canSend(p, Net.PersonalityPayload.ID)) return;
        Copy c = COPIES.get(p.getUuid());
        int left = c != null && c.until() > now ? (int) (c.until() - now) : 0;
        ServerPlayNetworking.send(p, new Net.PersonalityPayload(chosen(p).id, effective(p).id, left, Config.get().personality.speedyStrength,
            Config.get().personality.anyoneCanPickDirectly));
        broadcast(p);
    }

    /** Tells everyone who can see this player which personality they have (for the Speedy run animation). */
    public static void broadcast(ServerPlayerEntity p) {
        Net.PersonalityOfPayload msg = new Net.PersonalityOfPayload(p.getId(), Config.get().personality.enabled ? effective(p).id : "none");
        if (ServerPlayNetworking.canSend(p, Net.PersonalityOfPayload.ID)) ServerPlayNetworking.send(p, msg);
        for (ServerPlayerEntity o : net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(p)) {
            if (o != p && ServerPlayNetworking.canSend(o, Net.PersonalityOfPayload.ID)) ServerPlayNetworking.send(o, msg);
        }
    }

    private static void tick(MinecraftServer server) {
        now = server.getTicks();
        Config.Personality cfg = Config.get().personality;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            Personality eff = cfg.enabled ? effective(p) : Personality.NONE;
            if (APPLIED.get(p.getUuid()) != eff) {
                if (chosen(p) == Personality.COPYCAT && eff == Personality.COPYCAT && APPLIED.get(p.getUuid()) != null
                    && APPLIED.get(p.getUuid()) != Personality.COPYCAT) {
                    p.sendMessage(Text.translatable("message.chaossuper.scan.expired").formatted(Formatting.GRAY), true);
                }
                refresh(p);
            }
            if (p.age % 20 == 0 && eff != Personality.NONE && !p.hasStatusEffect(ModEffects.PERSONALITY)) refresh(p);
            if (cfg.enabled && cfg.copycatAlerts && chosen(p) == Personality.COPYCAT && p.age % 40 == 0) alerts(p, cfg);
            if (eff == Personality.NONE || p.isSpectator()) continue;
            perks(p, eff, cfg);
        }
    }

    /** Copycats sense transformed players and emerald carriers nearby. */
    private static void alerts(ServerPlayerEntity p, Config.Personality cfg) {
        double r = cfg.copycatAlertRange;
        for (ServerPlayerEntity o : p.getServerWorld().getPlayers()) {
            if (o == p || o.isSpectator() || o.squaredDistanceTo(p) > r * r) continue;
            String key = p.getUuidAsString() + o.getUuidAsString();
            Long last = ALERTED.get(key);
            if (last != null && now - last < cfg.copycatAlertCooldown) continue;
            int dist = (int) Math.round(o.distanceTo(p));
            Text msg = null;
            if (dev.chaossuper.power.SuperForms.isTransformingOrActive(o)) {
                var st = dev.chaossuper.power.SuperForms.get(o);
                msg = Text.translatable("message.chaossuper.copycat.alert_super", o.getDisplayName(),
                    Text.translatable("form.chaossuper." + dev.chaossuper.power.SuperForms.name(st.form)), dist);
            } else {
                int n = dev.chaossuper.item.GemInventory.of(o).chaos.size();
                if (n > 0) msg = Text.translatable("message.chaossuper.copycat.alert_emeralds", o.getDisplayName(), n, dist);
            }
            if (msg == null) continue;
            ALERTED.put(key, now);
            p.sendMessage(Text.literal("\u25C9 ").formatted(Formatting.YELLOW).append(msg.copy().formatted(Formatting.YELLOW, Formatting.ITALIC)), false);
        }
    }

    private static void perks(ServerPlayerEntity p, Personality eff, Config.Personality cfg) {
        ServerWorld w = p.getServerWorld();
        double y = p.getY();
        double dy = y - LAST_Y.getOrDefault(p.getUuid(), y);
        LAST_Y.put(p.getUuid(), y);
        switch (eff) {
            case CLEVER, TOUGH -> {
                // Tails flight and Knuckles' glide are gentle: no fall damage from them
                if (!p.isOnGround() && dy > -0.3) p.fallDistance = 0;
            }
            case KIND -> {
                if (p.age % 100 == 0) {
                    for (ServerPlayerEntity o : w.getPlayers(o -> o.squaredDistanceTo(p) < 64 && o.isAlive())) {
                        if (o.getHealth() < o.getMaxHealth()) {
                            o.heal(1f);
                            w.spawnParticles(ParticleTypes.HEART, o.getX(), o.getY() + 2, o.getZ(), 1, 0.2, 0.1, 0.2, 0);
                        }
                    }
                }
            }
            case FIERY -> {
                if (p.isOnFire()) p.extinguish();
                if (p.age % 8 == 0 && p.isSprinting()) w.spawnParticles(ParticleTypes.SMALL_FLAME, p.getX(), p.getY() + 0.1, p.getZ(), 2, 0.2, 0, 0.2, 0.01);
            }
            case PSYCHIC -> {
                for (ItemEntity it : w.getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(7), e -> !e.cannotPickup())) {
                    Vec3d to = p.getPos().add(0, 0.5, 0).subtract(it.getPos());
                    if (to.lengthSquared() > 1) it.setVelocity(it.getVelocity().multiply(0.6).add(to.normalize().multiply(0.18)));
                    if (p.age % 4 == 0) w.spawnParticles(new DustParticleEffect(new Vector3f(0.3f, 1f, 0.9f), 0.6f), it.getX(), it.getY() + 0.2, it.getZ(), 1, 0, 0, 0, 0);
                }
                if (p.isSneaking() && !p.isOnGround() && dy < -0.1) {
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 6, 0, true, false, false));
                }
            }
            case SLY -> {
                boolean still = p.isSneaking() && Math.abs(dy) < 0.01 && p.getVelocity().horizontalLengthSquared() < 1e-4;
                int s = still ? STILL.getOrDefault(p.getUuid(), 0) + 1 : 0;
                STILL.put(p.getUuid(), s);
                if (s >= 40) p.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 12, 0, true, false, true));
            }
            case EASYGOING -> {
                if (p.age % 120 == 0) {
                    var h = p.getHungerManager();
                    h.setSaturationLevel(Math.min(h.getFoodLevel(), h.getSaturationLevel() + 1f));
                }
                if (p.isSubmergedInWater() && p.age % 2 == 0) p.setAir(Math.min(p.getMaxAir(), p.getAir() + 1));
            }
            case MECHANICAL -> {
                if (p.isSubmergedInWater()) p.setAir(p.getMaxAir());
                if (p.age % 10 == 0) {
                    p.removeStatusEffect(StatusEffects.POISON);
                    p.removeStatusEffect(StatusEffects.WITHER);
                }
            }
            case NOBLE -> {
                // you inspire the people around you: they take less damage
                if (p.age % 40 == 0) {
                    for (ServerPlayerEntity o : w.getPlayers(o -> o != p && o.squaredDistanceTo(p) < 64 && o.isAlive())) {
                        o.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 60, 0, true, false, true));
                    }
                }
            }
            case RECKLESS -> {
                // the closer to defeat, the harder you push
                if (p.age % 20 == 0 && p.getHealth() <= p.getMaxHealth() / 2) {
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 40, 0, true, false, true));
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 40, 0, true, false, true));
                }
            }
            case CHEERFUL -> {
                if (p.age % 40 == 0) p.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 60, 0, true, false, true));
                if (!p.isOnGround() && dy > 0.3 && p.age % 3 == 0) {
                    w.spawnParticles(ParticleTypes.NOTE, p.getX(), p.getY() + 2.1, p.getZ(), 1, 0.3, 0.1, 0.3, 1);
                }
            }
            case ACROBATIC -> {
                if (!p.isOnGround() && dy > -0.3) p.fallDistance = Math.min(p.fallDistance, 3f);
            }
            case TREASURE -> {
                // a nose for treasure: dig faster underground, and nearby ores sparkle
                if (p.age % 40 == 0 && p.getY() < 50) p.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 60, 0, true, false, true));
                if (p.age % 40 == 20) {
                    var at = p.getBlockPos();
                    for (var bp : net.minecraft.util.math.BlockPos.iterate(at.add(-5, -4, -5), at.add(5, 4, 5))) {
                        var st = w.getBlockState(bp);
                        if (st.isIn(net.minecraft.registry.tag.BlockTags.DIAMOND_ORES) || st.isIn(net.minecraft.registry.tag.BlockTags.EMERALD_ORES)
                            || st.isIn(net.minecraft.registry.tag.BlockTags.GOLD_ORES)) {
                            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.ParticleS2CPacket(ParticleTypes.WAX_OFF, true,
                                bp.getX() + 0.5, bp.getY() + 0.5, bp.getZ() + 0.5, 0.3f, 0.3f, 0.3f, 0f, 3));
                        }
                    }
                }
            }
            case WINDY -> {
                // ride the wind: sprinting builds speed, and sprint-jumps carry you further
                if (p.isSprinting() && p.age % 20 == 0) p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 30, 0, true, false, true));
                if (p.isSprinting() && !p.isOnGround() && dy > 0.25) {
                    Vec3d look = dev.chaossuper.space.GravityLink.look(p, 1f).multiply(1, 0, 1).normalize();
                    p.addVelocity(look.x * 0.08, 0, look.z * 0.08);
                    p.velocityModified = true;
                    if (p.age % 2 == 0) w.spawnParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.2, p.getZ(), 1, 0.2, 0, 0.2, 0.01);
                }
            }
            case GUARDIAN -> {
                // stand your ground: holding still makes you a wall
                boolean still = Math.abs(dy) < 0.01 && p.getVelocity().horizontalLengthSquared() < 1e-4;
                int s = still ? STILL.getOrDefault(p.getUuid(), 0) + 1 : 0;
                STILL.put(p.getUuid(), s);
                if (s >= 20) p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 12, 1, true, false, true));
            }
            default -> {
            }
        }
    }

    /** First join: hand out a Personality Quiz (once). */
    private static void onJoin(ServerPlayerEntity p) {
        if (!Config.get().personality.enabled) return;
        if (Config.get().personality.giveQuizOnJoin && !Boolean.TRUE.equals(p.getAttached(GOT_QUIZ))) {
            p.setAttached(GOT_QUIZ, true);
            ItemStack book = new ItemStack(ModItems.QUIZ_BOOK);
            if (!p.giveItemStack(book)) p.dropItem(book, false);
        }
        refresh(p);
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Personalities::tick);
        net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents.START_TRACKING.register((tracked, watcher) -> {
            if (tracked instanceof ServerPlayerEntity tp && ServerPlayNetworking.canSend(watcher, Net.PersonalityOfPayload.ID)) {
                ServerPlayNetworking.send(watcher, new Net.PersonalityOfPayload(tp.getId(), Config.get().personality.enabled ? effective(tp).id : "none"));
            }
        });
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> onJoin(h.player));
        ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
            UUID id = h.player.getUuid();
            APPLIED.remove(id);
            LAST_Y.remove(id);
            STILL.remove(id);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((o, n, alive) -> {
            APPLIED.remove(n.getUuid());
            refresh(n);
        });
    }
}
