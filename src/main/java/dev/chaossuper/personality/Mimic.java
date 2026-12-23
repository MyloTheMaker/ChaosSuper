package dev.chaossuper.personality;

import com.mojang.authlib.properties.Property;
import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Vector3f;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Mimic: like Copycat, no Chaos Control. Instead the key scans the player you're looking at and you BECOME them:
 * their skin, their name (over your head, in chat and in the player list), their personality, and their Super form
 * skins and themes, until you press it again. The only tell: now and then you glitch to other skins for a moment.
 * Scanning a disguised Mimic copies their disguise.
 */
public final class Mimic {
    private Mimic() {}

    /** {Target, Name, Tex, Sig, Personality, Themes} while disguised. */
    public static final AttachmentType<NbtCompound> DISGUISE = AttachmentRegistry.<NbtCompound>builder()
        .persistent(NbtCompound.CODEC).buildAndRegister(ChaosSuper.id("mimic_disguise"));

    /** Names to show instead of the real one (both sides fill it: the server from attachments, clients from packets). */
    private static final Map<UUID, String> NAMES = new java.util.concurrent.ConcurrentHashMap<>();
    /** Set by the client: whether this player is glitching right now (their name scrambles). */
    public static Predicate<UUID> glitching = u -> false;

    public record MimicPayload(int entity, UUID owner, String target, String name, String tex, String sig) implements CustomPayload {
        public static final Id<MimicPayload> ID = new Id<>(ChaosSuper.id("mimic"));
        public static final PacketCodec<RegistryByteBuf, MimicPayload> CODEC = PacketCodec.of((m, b) -> {
            b.writeVarInt(m.entity); b.writeUuid(m.owner); b.writeString(m.target); b.writeString(m.name); b.writeString(m.tex, 32767); b.writeString(m.sig, 32767);
        }, b -> new MimicPayload(b.readVarInt(), b.readUuid(), b.readString(), b.readString(), b.readString(32767), b.readString(32767)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Client -> server: become a made-up player (one of MimicSkins, with a name of your choosing). */
    public record FakePayload(int skin, String name) implements CustomPayload {
        public static final Id<FakePayload> ID = new Id<>(ChaosSuper.id("mimic_fake"));
        public static final PacketCodec<RegistryByteBuf, FakePayload> CODEC = PacketCodec.of((m, b) -> { b.writeVarInt(m.skin); b.writeString(m.name, 16); },
            b -> new FakePayload(b.readVarInt(), b.readString(16)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static void init() {
        PayloadTypeRegistry.playS2C().register(MimicPayload.ID, MimicPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(FakePayload.ID, FakePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(FakePayload.ID, (m, ctx) -> fake(ctx.player(), m.skin(), m.name()));
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> {
            NbtCompound d = h.player.getAttached(DISGUISE);
            if (d != null && !isMimic(h.player)) { h.player.removeAttached(DISGUISE); d = null; }
            if (d != null) NAMES.put(h.player.getUuid(), d.getString("Name"));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> NAMES.remove(h.player.getUuid()));
        ServerTickEvents.END_SERVER_TICK.register(Mimic::tick);
    }

    public static boolean isMimic(PlayerEntity p) {
        return dev.chaossuper.config.Config.get().personality.enabled && Personalities.chosen(p) == Personality.MIMIC;
    }

    public static NbtCompound disguise(PlayerEntity p) {
        return p.getAttached(DISGUISE);
    }

    /** The name to show for this player instead of their own, or null. */
    public static String nameOf(UUID player) {
        return NAMES.get(player);
    }

    public static void setClientName(UUID player, String name) {
        if (name == null || name.isEmpty()) NAMES.remove(player); else NAMES.put(player, name);
    }

    /** Whose theme choices a player's Super form uses (their disguise's, if any). */
    public static NbtCompound themePrefs(PlayerEntity p) {
        NbtCompound d = disguise(p);
        return d != null && d.contains("Themes") ? d.getCompound("Themes") : null;
    }

    /** The personality a disguised Mimic has (their target's), or null. */
    public static Personality personality(PlayerEntity p) {
        NbtCompound d = disguise(p);
        return d == null ? null : Personality.byId(d.getString("Personality"));
    }

    // ------------------------------------------------------------------ the key

    public static void use(ServerPlayerEntity p) {
        NbtCompound had = disguise(p);
        if (had != null) {
            drop(p);
            p.sendMessage(Text.translatable("message.chaossuper.mimic.drop").formatted(Formatting.GRAY), true);
            return;
        }
        Vec3d eye = p.getEyePos(), look = dev.chaossuper.space.GravityLink.look(p, 1f);
        double range = dev.chaossuper.config.Config.get().personality.scanRange;
        Vec3d end = eye.add(look.multiply(range));
        var blockHit = p.getWorld().raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        double max = blockHit.getPos().squaredDistanceTo(eye);
        EntityHitResult hit = net.minecraft.entity.projectile.ProjectileUtil.raycast(p, eye, eye.add(look.multiply(Math.sqrt(max))),
            new Box(eye, end).expand(1), e -> (e instanceof ServerPlayerEntity || MOBS.contains(e.getType())) && e != p && !e.isSpectator(), max);
        if (hit == null) {
            p.sendMessage(Text.translatable("message.chaossuper.mimic.nothing").formatted(Formatting.GRAY), true);
            return;
        }
        NbtCompound d;
        if (!(hit.getEntity() instanceof ServerPlayerEntity tp)) {
            // a zombie (mostly for testing): its look and name, and a Tough personality
            Entity mob = hit.getEntity();
            d = new NbtCompound();
            d.putString("Mob", net.minecraft.registry.Registries.ENTITY_TYPE.getId(mob.getType()).toString());
            d.putString("Name", mob.getName().getString());
            d.putString("Tex", "");
            d.putString("Sig", "");
            d.putString("Personality", Personality.TOUGH.id);
            become(p, d, mob);
            return;
        }
        NbtCompound theirs = disguise(tp);
        if (theirs != null) {
            d = theirs.copy(); // a mimic of a mimic copies the disguise
        } else {
            d = new NbtCompound();
            d.putUuid("Target", tp.getUuid());
            d.putString("Name", tp.getGameProfile().getName());
            Property tex = tp.getGameProfile().getProperties().get("textures").stream().findFirst().orElse(null);
            d.putString("Tex", tex == null ? "" : tex.value());
            d.putString("Sig", tex == null || tex.signature() == null ? "" : tex.signature());
            Personality their = Personalities.chosen(tp);
            d.putString("Personality", their.id);
            NbtCompound prefs = dev.chaossuper.sonic.Themes.prefsOf(tp.getUuid());
            if (prefs != null) d.put("Themes", prefs.copy());
        }
        become(p, d, tp);
    }

    /** Mobs a Mimic can turn into (they share the player model's skin layout). */
    private static final java.util.Set<net.minecraft.entity.EntityType<?>> MOBS = java.util.Set.of(
        net.minecraft.entity.EntityType.ZOMBIE, net.minecraft.entity.EntityType.HUSK, net.minecraft.entity.EntityType.DROWNED);

    private static void become(ServerPlayerEntity p, NbtCompound d, Entity tp) {
        p.setAttached(DISGUISE, d);
        NAMES.put(p.getUuid(), d.getString("Name"));
        ServerWorld w = p.getServerWorld();
        Vec3d from = p.getPos().add(0, 1.2, 0), to = tp.getPos().add(0, 1.2, 0);
        for (int i = 0; i <= 20; i++) {
            Vec3d at = from.lerp(to, i / 20.0);
            w.spawnParticles(new DustParticleEffect(new Vector3f(0.6f, 0.2f, 1f), 0.8f), at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        w.spawnParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 60, 0.4, 0.8, 0.4, 0.1);
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, SoundCategory.PLAYERS, 1f, 1f);
        p.sendMessage(Text.translatable("message.chaossuper.mimic.become", d.getString("Name")).formatted(Formatting.LIGHT_PURPLE), true);
        Personalities.refresh(p);
        broadcast(p);
        ChaosSuper.grant(p, "mimic");
    }

    /** Become someone who doesn't exist: a skin from the list and a made-up name. */
    public static void fake(ServerPlayerEntity p, int skin, String name) {
        if (!isMimic(p)) return;
        name = name == null ? "" : name.trim();
        if (skin < 0 || skin >= MimicSkins.COUNT || !name.matches("[A-Za-z0-9_]{3,16}")) {
            p.sendMessage(Text.translatable("message.chaossuper.mimic.bad_name").formatted(Formatting.RED), true);
            return;
        }
        NbtCompound d = new NbtCompound();
        d.putInt("Fake", skin);
        d.putString("Name", name);
        d.putString("Tex", "");
        d.putString("Sig", "");
        d.putString("Personality", Personality.MIMIC.id);
        become(p, d, p);
        ChaosSuper.grant(p, "mimic_fake");
    }

    public static void drop(ServerPlayerEntity p) {
        if (p.getAttached(DISGUISE) == null) return;
        p.removeAttached(DISGUISE);
        NAMES.remove(p.getUuid());
        p.getServerWorld().spawnParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 40, 0.4, 0.8, 0.4, 0.1);
        p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, SoundCategory.PLAYERS, 1f, 0.7f);
        Personalities.refresh(p);
        broadcast(p);
    }

    // ------------------------------------------------------------------ syncing

    private static MimicPayload payload(ServerPlayerEntity p) {
        NbtCompound d = disguise(p);
        if (d == null) return new MimicPayload(p.getId(), p.getUuid(), "", "", "", "");
        String target = d.contains("Mob") ? "mob:" + d.getString("Mob") : d.contains("Fake") ? "fake:" + d.getInt("Fake")
            : d.containsUuid("Target") ? d.getUuid("Target").toString() : "";
        return new MimicPayload(p.getId(), p.getUuid(), target, d.getString("Name"),
            d.getString("Tex"), d.getString("Sig"));
    }

    private static void broadcast(ServerPlayerEntity p) {
        MinecraftServer s = p.getServer();
        MimicPayload m = payload(p);
        for (ServerPlayerEntity o : s.getPlayerManager().getPlayerList()) if (ServerPlayNetworking.canSend(o, MimicPayload.ID)) ServerPlayNetworking.send(o, m);
        s.getPlayerManager().sendToAll(new PlayerListS2CPacket(EnumSet.of(PlayerListS2CPacket.Action.UPDATE_DISPLAY_NAME), java.util.List.of(p)));
    }

    private static void tick(MinecraftServer s) {
        if (s.getTicks() % 40 != 0) return;
        for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
            NbtCompound d = disguise(p);
            if (d == null) continue;
            if (!isMimic(p)) { drop(p); continue; }
            MimicPayload m = payload(p);
            if (ServerPlayNetworking.canSend(p, MimicPayload.ID)) ServerPlayNetworking.send(p, m);
            for (ServerPlayerEntity o : PlayerLookup.tracking(p)) if (ServerPlayNetworking.canSend(o, MimicPayload.ID)) ServerPlayNetworking.send(o, m);
        }
    }
}
