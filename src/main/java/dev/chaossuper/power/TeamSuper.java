package dev.chaossuper.power;

import dev.chaossuper.config.Config;
import dev.chaossuper.item.GemInventory;
import dev.chaossuper.net.Net;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

/**
 * Team Super. When you press the Super key and can't go Super alone, but you and the players within
 * {@code forms.teamRange} blocks hold all seven colours between you, everyone there is invited. Anyone who presses
 * the Super key (or clicks [Join]) in time joins, and the whole group transforms together: beams of light link each
 * member to the centre of the group, where the seven emeralds spin. The team stays Super while the members stay near
 * each other and still hold the full set between them.
 */
public final class TeamSuper {
    private TeamSuper() {}

    private static final class Invite {
        final int id;
        final UUID leader;
        final Set<UUID> invited = new LinkedHashSet<>();
        final Set<UUID> joined = new LinkedHashSet<>();
        final long expires;
        final int form, form2;

        Invite(int id, UUID leader, long expires, int form, int form2) {
            this.id = id;
            this.leader = leader;
            this.expires = expires;
            this.form = form;
            this.form2 = form2;
        }
    }

    private static final Map<Integer, Invite> INVITES = new HashMap<>();
    private static int nextId = 1;
    private static long now;
    private static MinecraftServer server;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(TeamSuper::tick);
    }

    private static Invite inviteOf(ServerPlayerEntity p) {
        for (Invite i : INVITES.values()) if (i.invited.contains(p.getUuid()) && !i.joined.contains(p.getUuid())) return i;
        return null;
    }

    public static boolean hasInvite(ServerPlayerEntity p) {
        return inviteOf(p) != null;
    }

    /** The forms a group's combined gems allow (Neo is personal, so never a team form). */
    private static java.util.LinkedHashMap<Integer, Float> forms(List<ServerPlayerEntity> members) {
        GemInventory all = new GemInventory();
        for (ServerPlayerEntity m : members) all.addAll(GemInventory.of(m));
        return SuperForms.forms(all, false);
    }

    private static Float power(List<ServerPlayerEntity> members, int form, int form2) {
        var f = forms(members);
        Float a = f.get(form);
        if (a == null) return null;
        if (form2 == SuperForms.NONE) return a;
        Float b = f.get(form2);
        return b == null ? null : SuperForms.mergedPower(a, b);
    }

    private static List<ServerPlayerEntity> nearby(ServerPlayerEntity leader) {
        double r = Config.forms().teamRange;
        List<ServerPlayerEntity> near = new ArrayList<>();
        for (ServerPlayerEntity o : leader.getServerWorld().getPlayers()) {
            if (o.isSpectator() || !o.isAlive() || o.squaredDistanceTo(leader) > r * r) continue;
            if (o != leader && SuperForms.isTransformingOrActive(o)) continue;
            if (o != leader && inviteOf(o) != null) continue;
            near.add(o);
        }
        return near;
    }

    /** Team forms on offer to this player (empty when nobody's around). */
    public static java.util.Map<Integer, Float> groupForms(ServerPlayerEntity leader) {
        List<ServerPlayerEntity> near = nearby(leader);
        return near.size() < 2 ? java.util.Map.of() : forms(near);
    }

    /** Invite everyone nearby to transform together into a form (or a merged pair) their combined gems allow. */
    public static boolean tryStart(ServerPlayerEntity leader, int form, int form2) {
        server = leader.getServer();
        List<ServerPlayerEntity> near = nearby(leader);
        if (near.size() < 2 || power(near, form, form2) == null) return false;
        Invite inv = new Invite(nextId++, leader.getUuid(), now + Config.forms().teamInviteSeconds * 20L, form, form2);
        for (ServerPlayerEntity o : near) inv.invited.add(o.getUuid());
        inv.joined.add(leader.getUuid());
        INVITES.put(inv.id, inv);
        Text join = Text.literal("[").append(Text.translatable("message.chaossuper.team.join_button")).append("]").styled(st -> st
            .withColor(Formatting.GOLD).withBold(true)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/chaossuper team join"))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Text.translatable("message.chaossuper.team.join_hover"))));
        for (ServerPlayerEntity o : near) {
            if (o == leader) {
                o.sendMessage(Text.translatable("message.chaossuper.team.waiting", near.size() - 1).formatted(Formatting.YELLOW), true);
            } else {
                Text formName = form2 == SuperForms.NONE ? Text.translatable("form.chaossuper." + SuperForms.name(form))
                    : Text.translatable("message.chaossuper.merged", Text.translatable("form.chaossuper." + SuperForms.name(form)),
                        Text.translatable("form.chaossuper." + SuperForms.name(form2)));
                o.sendMessage(Text.translatable("message.chaossuper.team.invite", leader.getDisplayName(), formName, Config.forms().teamInviteSeconds)
                    .formatted(Formatting.YELLOW).append(" ").append(join), false);
                o.getServerWorld().playSound(null, o.getX(), o.getY(), o.getZ(), SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 1f, 1.5f);
            }
        }
        return true;
    }

    public static void accept(ServerPlayerEntity p) {
        Invite inv = inviteOf(p);
        if (inv == null) {
            p.sendMessage(Text.translatable("message.chaossuper.team.none").formatted(Formatting.GRAY), true);
            return;
        }
        inv.joined.add(p.getUuid());
        p.sendMessage(Text.translatable("message.chaossuper.team.joined").formatted(Formatting.GOLD), true);
        if (inv.joined.containsAll(inv.invited)) begin(inv);
    }

    private static void tick(MinecraftServer s) {
        server = s;
        now = s.getTicks();
        if (!INVITES.isEmpty()) {
            for (Invite inv : new ArrayList<>(INVITES.values())) if (now >= inv.expires) begin(inv);
        }
        if (now % 20 == 0) validate(s);
    }

    private static void begin(Invite inv) {
        INVITES.remove(inv.id);
        List<ServerPlayerEntity> members = new ArrayList<>();
        for (UUID id : inv.joined) {
            ServerPlayerEntity m = server.getPlayerManager().getPlayer(id);
            if (m == null || !m.isAlive() || SuperForms.isTransformingOrActive(m)) continue;
            if (!SuperForms.freeRings(m) && SuperForms.countRings(m) < Config.rings().minRingsTeam) {
                m.sendMessage(Text.translatable("message.chaossuper.need_rings", Config.rings().minRingsTeam).formatted(Formatting.GOLD), true);
                continue;
            }
            members.add(m);
        }
        ServerPlayerEntity leader = server.getPlayerManager().getPlayer(inv.leader);
        Float teamPower = power(members, inv.form, inv.form2);
        if (members.size() < 2 || teamPower == null) {
            for (ServerPlayerEntity m : members) m.sendMessage(Text.translatable("message.chaossuper.team.failed").formatted(Formatting.RED), true);
            if (leader != null && !members.contains(leader)) leader.sendMessage(Text.translatable("message.chaossuper.team.failed").formatted(Formatting.RED), true);
            return;
        }
        Vec3d center = Vec3d.ZERO;
        for (ServerPlayerEntity m : members) center = center.add(m.getPos());
        center = center.multiply(1.0 / members.size());
        int ticks = (int) (Config.forms().transformTicks * 1.5);
        ServerPlayerEntity lead = members.contains(leader) ? leader : members.get(0);
        int[] ids = members.stream().mapToInt(ServerPlayerEntity::getId).toArray();
        Net.TeamPayload payload = new Net.TeamPayload(center.x, center.y, center.z, ticks, ids);
        ServerWorld w = lead.getServerWorld();
        for (ServerPlayerEntity v : w.getPlayers()) {
            if (v.squaredDistanceTo(center) < 128 * 128 && ServerPlayNetworking.canSend(v, Net.TeamPayload.ID)) ServerPlayNetworking.send(v, payload);
        }
        w.playSound(null, center.x, center.y, center.z, SoundEvents.BLOCK_CONDUIT_ACTIVATE, SoundCategory.PLAYERS, 2f, 0.7f);
        for (ServerPlayerEntity m : members) SuperForms.startTeam(m, inv.id, center, m == lead, ticks, inv.form, inv.form2, teamPower);
    }

    /** The team stays Super only while it sticks together and still holds the full set. */
    private static void validate(MinecraftServer s) {
        Map<Integer, List<ServerPlayerEntity>> teams = new HashMap<>();
        for (Map.Entry<UUID, SuperForms.State> e : SuperForms.states().entrySet()) {
            if (e.getValue().team < 0 || e.getValue().transforming) continue;
            ServerPlayerEntity p = s.getPlayerManager().getPlayer(e.getKey());
            if (p != null) teams.computeIfAbsent(e.getValue().team, k -> new ArrayList<>()).add(p);
        }
        double keep = Config.forms().teamKeepRange;
        for (List<ServerPlayerEntity> team : teams.values()) {
            Vec3d c = Vec3d.ZERO;
            for (ServerPlayerEntity m : team) c = c.add(m.getPos());
            c = c.multiply(1.0 / team.size());
            List<ServerPlayerEntity> stay = new ArrayList<>();
            for (ServerPlayerEntity m : team) {
                if (m.getPos().squaredDistanceTo(c) > keep * keep || m.getWorld() != team.get(0).getWorld()) {
                    SuperForms.revert(m, "message.chaossuper.team.strayed");
                } else {
                    stay.add(m);
                }
            }
            SuperForms.State st = stay.isEmpty() ? null : SuperForms.get(stay.get(0));
            if (st != null && power(stay, st.form, st.form2) == null) {
                for (ServerPlayerEntity m : stay) SuperForms.revert(m, "message.chaossuper.team.split");
            }
        }
    }

    /** A member reverted on their own; the rest carry on while the set is still complete (checked next second). */
    public static void left(ServerPlayerEntity p, int team) {
    }
}
