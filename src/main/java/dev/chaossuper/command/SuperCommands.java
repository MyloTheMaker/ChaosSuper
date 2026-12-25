package dev.chaossuper.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.chaossuper.config.Config;
import dev.chaossuper.item.EmeraldColor;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.net.Net;
import dev.chaossuper.power.SuperForms;
import java.util.Collection;
import java.util.Map;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * /chaossuper super|hyper|revert [players] — force a form (op).
 * /chaossuper emeralds [players] — hand out all seven Chaos Emeralds (op).
 * /chaossuper config [key] [value] | reload — read and change the server settings (op).
 * /chaossuper status — your emeralds, rings and form.
 */
public final class SuperCommands {
    private SuperCommands() {}

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> dispatcher.register(CommandManager.literal("chaossuper")
            .then(CommandManager.literal("status").executes(SuperCommands::status))
            .then(CommandManager.literal("pose").executes(c -> {
                var pl = c.getSource().getPlayerOrThrow();
                if (dev.chaossuper.sonic.Style.of(pl).pose() == 0) {
                    c.getSource().sendError(net.minecraft.text.Text.literal("Pick a victory pose first: Chaos menu > Your style."));
                    return 0;
                }
                dev.chaossuper.sonic.Style.victory(pl);
                return 1;
            }))
            .then(CommandManager.literal("help").executes(c -> {
                dev.chaossuper.sonic.Comfort.help(c.getSource().getPlayerOrThrow(), c.getSource().hasPermissionLevel(2));
                return 1;
            }))
            .then(CommandManager.literal("lives").executes(c -> {
                var pl = c.getSource().getPlayerOrThrow();
                c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal("Extra lives: " + dev.chaossuper.sonic.Showcase.lives(pl)), false);
                return 1;
            }))
            .then(CommandManager.literal("space").requires(s -> s.hasPermissionLevel(2)).executes(c -> {
                var pl = c.getSource().getPlayerOrThrow();
                var sp = c.getSource().getServer().getWorld(dev.chaossuper.space.Space.SPACE);
                if (sp == null) return 0;
                pl.teleportTo(new net.minecraft.world.TeleportTarget(sp, new net.minecraft.util.math.Vec3d(pl.getX(), 300, pl.getZ()),
                    net.minecraft.util.math.Vec3d.ZERO, pl.getYaw(), pl.getPitch(), net.minecraft.world.TeleportTarget.NO_OP));
                return 1;
            }))
            .then(CommandManager.literal("frost").requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.argument("level", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 10)).executes(c -> {
                    var p = c.getSource().getPlayerOrThrow();
                    dev.chaossuper.magic.IceMagic.setFrost(p, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "level"));
                    c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal("Frost level: " + dev.chaossuper.magic.IceMagic.frost(p)), false);
                    return 1;
                })))
            .then(CommandManager.literal("blizzard").requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.literal("start").executes(c -> { dev.chaossuper.winter.Winter.start(c.getSource().getWorld(), 6000); return 1; }))
                .then(CommandManager.literal("stop").executes(c -> { dev.chaossuper.winter.Winter.stop(c.getSource().getWorld()); return 1; })))
            .then(CommandManager.literal("selfproceed").requires(s -> s.hasPermissionLevel(2)).executes(c -> {
                dev.chaossuper.magic.IceMagic.selfProceed(c.getSource().getPlayerOrThrow());
                return 1;
            }))
            .then(CommandManager.literal("incursion").requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.literal("start").executes(c -> {
                    var p = c.getSource().getPlayerOrThrow();
                    String msg = dev.chaossuper.multiverse.Incursion.start(p, null, 900);
                    c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal(msg), true);
                    return 1;
                }).then(CommandManager.argument("seconds", com.mojang.brigadier.arguments.IntegerArgumentType.integer(60, 7200)).executes(c -> {
                    var p = c.getSource().getPlayerOrThrow();
                    String msg = dev.chaossuper.multiverse.Incursion.start(p, null, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "seconds"));
                    c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal(msg), true);
                    return 1;
                })))
                .then(CommandManager.literal("stop").executes(c -> {
                    dev.chaossuper.multiverse.Incursion.stop(c.getSource().getServer(), true, true);
                    c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal("Incursion stopped."), true);
                    return 1;
                })))
            .then(CommandManager.literal("holiday").requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.argument("which", com.mojang.brigadier.arguments.StringArgumentType.word())
                    .suggests((c, b) -> {
                        java.util.List<String> l = new java.util.ArrayList<>(java.util.List.of("auto", "none"));
                        for (var h : dev.chaossuper.festive.Holidays.Holiday.values()) l.add(h.name().toLowerCase());
                        return net.minecraft.command.CommandSource.suggestMatching(l, b);
                    })
                    .executes(c -> {
                        String w = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "which");
                        dev.chaossuper.festive.Holidays.forcedNone = w.equals("none");
                        dev.chaossuper.festive.Holidays.forced = null;
                        if (!w.equals("auto") && !w.equals("none")) {
                            try { dev.chaossuper.festive.Holidays.forced = dev.chaossuper.festive.Holidays.Holiday.valueOf(w.toUpperCase()); }
                            catch (IllegalArgumentException e) { c.getSource().sendError(net.minecraft.text.Text.literal("No holiday called " + w)); return 0; }
                        }
                        dev.chaossuper.festive.Holidays.refresh(c.getSource().getServer());
                        c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal("Holiday: " + w), true);
                        return 1;
                    })))
            .then(CommandManager.literal("bluespheres").requires(s -> s.hasPermissionLevel(2)).executes(c -> {
                String msg = dev.chaossuper.sonic.BlueSpheres.start(c.getSource().getPlayerOrThrow());
                c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal(msg), false);
                return 1;
            }))
            .then(CommandManager.literal("universe").requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.literal("list").executes(c -> {
                    for (String line : dev.chaossuper.multiverse.Universes.describe(c.getSource().getServer()))
                        c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal(line), false);
                    return 1;
                }))
                .then(CommandManager.literal("import")
                    .then(CommandManager.argument("folder", com.mojang.brigadier.arguments.StringArgumentType.string())
                        .executes(c -> imp(c, "overworld", null))
                        .then(CommandManager.argument("dimension", com.mojang.brigadier.arguments.StringArgumentType.word())
                            .suggests((c, b) -> net.minecraft.command.CommandSource.suggestMatching(java.util.List.of("overworld", "nether", "end"), b))
                            .executes(c -> imp(c, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "dimension"), null))
                            .then(CommandManager.argument("name", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                .executes(c -> imp(c, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "dimension"),
                                    com.mojang.brigadier.arguments.StringArgumentType.getString(c, "name"))))))))
            .then(CommandManager.literal("rift").requires(s -> s.hasPermissionLevel(2))
                .executes(c -> { dev.chaossuper.sonic.Showcase.openRift(c.getSource().getPlayerOrThrow()); return 1; }))
            .then(CommandManager.literal("storm").requires(s -> s.hasPermissionLevel(2))
                .executes(c -> { dev.chaossuper.sonic.Showcase.startStorm(c.getSource().getPlayerOrThrow()); return 1; }))
            .then(CommandManager.literal("zone").executes(c -> {
                var src = c.getSource();
                var f = dev.chaossuper.sonic.ZoneFinder.nearest(src.getWorld(), net.minecraft.util.math.BlockPos.ofFloored(src.getPosition()), null, 14);
                if (f == null) {
                    src.sendFeedback(() -> net.minecraft.text.Text.translatable("message.chaossuper.zone.none"), false);
                    return 0;
                }
                src.sendFeedback(() -> net.minecraft.text.Text.literal("Nearest unlooted ").append(net.minecraft.text.Text.translatable("zone.chaossuper." + f.zone()))
                    .append(" at " + f.pos().getX() + ", " + f.pos().getZ()), false);
                return 1;
            }))
            .then(CommandManager.literal("human").requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.argument("targets", EntityArgumentType.players()).executes(c -> {
                    int n = 0;
                    for (var t : EntityArgumentType.getPlayers(c, "targets")) if (dev.chaossuper.robot.MachineForm.makeHuman(t)) n++;
                    int done = n;
                    c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal("Made " + done + " machine(s) human again."), true);
                    return done;
                })))
            .then(CommandManager.literal("skin").requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.literal("clear").then(CommandManager.argument("targets", EntityArgumentType.players())
                    .executes(c -> {
                        var ps = EntityArgumentType.getPlayers(c, "targets");
                        for (var t : ps) for (int f : dev.chaossuper.skin.FormSkins.FORMS) {
                            dev.chaossuper.skin.FormSkins.store(c.getSource().getServer(), t.getUuid(), f, null);
                        }
                        c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal("Cleared the form skins of " + ps.size() + " player(s)."), true);
                        return ps.size();
                    }))))
            .then(formCmd("super", SuperForms.SUPER))
            .then(formCmd("hyper", SuperForms.HYPER))
            .then(formCmd("master", SuperForms.MASTER))
            .then(formCmd("burning", SuperForms.BURNING))
            .then(formCmd("omega", SuperForms.OMEGA))
            .then(formCmd("dark", SuperForms.DARK))
            .then(formCmd("neo", SuperForms.NEO))
            .then(formCmd("mirror", SuperForms.MIRROR))
            .then(formCmd("cyber", SuperForms.CYBER))
            .then(formCmd("shard", SuperForms.SHARD))
            .then(formCmd("paradox", SuperForms.PARADOX))
            .then(formCmd("void", SuperForms.VOID))
            .then(formCmd("darkspine", SuperForms.DARKSPINE))
            .then(formCmd("wisp", SuperForms.WISP))
            .then(formCmd("crystal", SuperForms.CRYSTAL))
            .then(formCmd("fleetway", SuperForms.FLEETWAY))
            .then(formCmd("true", SuperForms.TRUE_SUPER))
            .then(formCmd("revert", SuperForms.NONE))
            .then(CommandManager.literal("team").then(CommandManager.literal("join").executes(c -> {
                dev.chaossuper.power.TeamSuper.accept(c.getSource().getPlayerOrThrow());
                return 1;
            })))
            .then(CommandManager.literal("personality")
                .executes(c -> personality(c, c.getSource().getPlayerOrThrow()))
                .then(CommandManager.literal("set").requires(s -> s.hasPermissionLevel(2))
                    .then(CommandManager.argument("targets", EntityArgumentType.players())
                        .then(CommandManager.argument("personality", StringArgumentType.word())
                            .suggests((c, b) -> CommandSource.suggestMatching(java.util.Arrays.stream(dev.chaossuper.personality.Personality.choosable())
                                .map(x -> x.id).toList(), b))
                            .executes(c -> {
                                var per = dev.chaossuper.personality.Personality.byId(StringArgumentType.getString(c, "personality"));
                                var ps = EntityArgumentType.getPlayers(c, "targets");
                                for (ServerPlayerEntity p : ps) dev.chaossuper.personality.Personalities.set(p, per);
                                c.getSource().sendFeedback(() -> Text.literal("Personality set to " + per.id + " for " + ps.size() + " player(s)."), true);
                                return ps.size();
                            }))))
                .then(CommandManager.literal("clear").requires(s -> s.hasPermissionLevel(2))
                    .then(CommandManager.argument("targets", EntityArgumentType.players()).executes(c -> {
                        var ps = EntityArgumentType.getPlayers(c, "targets");
                        for (ServerPlayerEntity p : ps) dev.chaossuper.personality.Personalities.set(p, dev.chaossuper.personality.Personality.NONE);
                        c.getSource().sendFeedback(() -> Text.literal("Personality cleared for " + ps.size() + " player(s)."), true);
                        return ps.size();
                    })))
                .then(CommandManager.argument("target", EntityArgumentType.player()).requires(s -> s.hasPermissionLevel(2))
                    .executes(c -> personality(c, EntityArgumentType.getPlayer(c, "target")))))
            .then(CommandManager.literal("trust")
                .then(CommandManager.literal("add").then(CommandManager.argument("player", EntityArgumentType.player()).executes(c -> {
                    ServerPlayerEntity me = c.getSource().getPlayerOrThrow(), other = EntityArgumentType.getPlayer(c, "player");
                    dev.chaossuper.robot.Mods.trust(me, other, true);
                    c.getSource().sendFeedback(() -> Text.literal(other.getName().getString() + " can now shut you down and fit or remove your mods."), false);
                    return 1;
                })))
                .then(CommandManager.literal("remove").then(CommandManager.argument("player", EntityArgumentType.player()).executes(c -> {
                    ServerPlayerEntity me = c.getSource().getPlayerOrThrow(), other = EntityArgumentType.getPlayer(c, "player");
                    dev.chaossuper.robot.Mods.trust(me, other, false);
                    c.getSource().sendFeedback(() -> Text.literal(other.getName().getString() + " is no longer trusted."), false);
                    return 1;
                }))))
            .then(CommandManager.literal("mods")
                .executes(c -> {
                    var l = dev.chaossuper.robot.Mods.installed(c.getSource().getPlayerOrThrow());
                    c.getSource().sendFeedback(() -> Text.literal(l.isEmpty() ? "No mods installed." : "Mods (" + l.size() + "/" + dev.chaossuper.robot.Mods.SLOTS + "): "
                        + String.join(", ", l)), false);
                    return l.size();
                })
                .then(CommandManager.literal("remove").then(CommandManager.argument("mod", StringArgumentType.word())
                    .suggests((c, b) -> CommandSource.suggestMatching(dev.chaossuper.robot.Mods.installed(c.getSource().getPlayerOrThrow()), b))
                    .executes(c -> {
                        ServerPlayerEntity me = c.getSource().getPlayerOrThrow();
                        ItemStack out = dev.chaossuper.robot.Mods.remove(me, StringArgumentType.getString(c, "mod"));
                        if (out.isEmpty()) {
                            c.getSource().sendError(Text.literal("You don't have that mod installed."));
                            return 0;
                        }
                        me.giveItemStack(out);
                        c.getSource().sendFeedback(() -> Text.literal("Removed the " + out.getName().getString() + "."), false);
                        return 1;
                    }))))
            .then(CommandManager.literal("virus").requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.literal("status").executes(c -> {
                    c.getSource().sendFeedback(dev.chaossuper.artifact.VirusEvolution::status, false);
                    return 1;
                }))
                .then(CommandManager.literal("reset").executes(c -> {
                    dev.chaossuper.artifact.VirusEvolution.reset();
                    c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal("The Metal Virus is back to generation 1"), true);
                    return 1;
                })))
            .then(CommandManager.literal("stonetheft").requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.literal("enable").then(CommandManager.argument("player", net.minecraft.command.argument.GameProfileArgumentType.gameProfile())
                    .executes(c -> theft(c, true))))
                .then(CommandManager.literal("disable").then(CommandManager.argument("player", net.minecraft.command.argument.GameProfileArgumentType.gameProfile())
                    .executes(c -> theft(c, false))))
                .then(CommandManager.literal("list").executes(c -> {
                    var ids = dev.chaossuper.power.StoneTheft.list(c.getSource().getServer());
                    var cache = c.getSource().getServer().getUserCache();
                    StringBuilder b = new StringBuilder();
                    for (var id : ids) {
                        String n = cache == null ? id.toString() : cache.getByUuid(id).map(com.mojang.authlib.GameProfile::getName).orElse(id.toString());
                        b.append(b.length() == 0 ? "" : ", ").append(n);
                    }
                    c.getSource().sendFeedback(() -> Text.literal(ids.isEmpty() ? "Nobody can steal stones." : "Can steal stones: " + b), false);
                    return ids.size();
                })))
            .then(CommandManager.literal("branch")
                .then(CommandManager.literal("list").executes(c -> {
                    var l = dev.chaossuper.time.Branches.all(c.getSource().getServer());
                    StringBuilder b = new StringBuilder(l.isEmpty() ? "No branches yet." : "Branches:");
                    for (var br : l) {
                        int chunks = br.size() * 2 + 1;
                        b.append("\n #").append(br.id()).append(" ").append(br.name()).append(" (").append(chunks).append("x").append(chunks).append(" chunks")
                            .append(br.extra().isEmpty() ? "" : ", +" + br.extra().size() + " merged").append(")");
                    }
                    c.getSource().sendFeedback(() -> Text.literal(b.toString()), false);
                    return l.size();
                }))
                .then(CommandManager.literal("merge")
                    .then(CommandManager.argument("into", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0))
                        .then(CommandManager.argument("from", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0)).executes(c -> {
                            var s = c.getSource().getServer();
                            int into = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "into"),
                                from = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "from");
                            var a = dev.chaossuper.time.Branches.get(s, into);
                            var b = dev.chaossuper.time.Branches.get(s, from);
                            String me = c.getSource().getPlayer() == null ? "" : c.getSource().getPlayer().getUuidAsString();
                            if (a != null && b != null && !c.getSource().hasPermissionLevel(2) && (!a.owner().equals(me) || !b.owner().equals(me))) {
                                c.getSource().sendError(Text.literal("You can only merge branches you made yourself."));
                                return 0;
                            }
                            String problem = dev.chaossuper.time.Branches.merge(s, into, from);
                            if (problem != null) {
                                c.getSource().sendError(Text.translatable(problem));
                                return 0;
                            }
                            c.getSource().sendFeedback(() -> Text.literal("Merging " + b.name() + " into " + a.name() + "... (it takes a few seconds)"), true);
                            return 1;
                        })))))
            .then(CommandManager.literal("level")
                .then(CommandManager.literal("create").then(CommandManager.argument("name", com.mojang.brigadier.arguments.StringArgumentType.string())
                    .executes(c -> lvl(c, dev.chaossuper.level.Levels.create(c.getSource().getPlayerOrThrow(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "name"))))))
                .then(CommandManager.literal("goal").then(levelArg().executes(c -> lvl(c, dev.chaossuper.level.Levels.edit(c.getSource().getPlayerOrThrow(), lvlName(c), "goal", true)))))
                .then(CommandManager.literal("2d").then(levelArg()
                    .then(CommandManager.literal("on").executes(c -> lvl(c, dev.chaossuper.level.Levels.edit(c.getSource().getPlayerOrThrow(), lvlName(c), "2d", true))))
                    .then(CommandManager.literal("off").executes(c -> lvl(c, dev.chaossuper.level.Levels.edit(c.getSource().getPlayerOrThrow(), lvlName(c), "2d", false))))))
                .then(CommandManager.literal("delete").then(levelArg().executes(c -> lvl(c, dev.chaossuper.level.Levels.edit(c.getSource().getPlayerOrThrow(), lvlName(c), "delete", true)))))
                .then(CommandManager.literal("play").then(levelArg().executes(c -> dev.chaossuper.level.Levels.play(c.getSource().getPlayerOrThrow(), lvlName(c)) ? 1 : 0)))
                .then(CommandManager.literal("quit").executes(c -> { dev.chaossuper.level.Levels.quit(c.getSource().getPlayerOrThrow(), true); return 1; })))
            .then(CommandManager.literal("shatter").requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.literal("home").executes(c -> {
                    dev.chaossuper.multiverse.Shatterverse.home(c.getSource().getPlayerOrThrow());
                    return 1;
                }))
                .then(CommandManager.argument("shard", com.mojang.brigadier.arguments.StringArgumentType.word())
                    .suggests((c, b) -> net.minecraft.command.CommandSource.suggestMatching(dev.chaossuper.multiverse.Shatterverse.names(), b))
                    .executes(c -> {
                        String n = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "shard");
                        for (var sh : dev.chaossuper.multiverse.Shatterverse.Shard.values())
                            if (sh.id.equals(n + "_shard")) {
                                dev.chaossuper.multiverse.Shatterverse.travel(c.getSource().getPlayerOrThrow(), sh);
                                return 1;
                            }
                        c.getSource().sendError(Text.literal("No such shard: " + n));
                        return 0;
                    })))
            .then(CommandManager.literal("era").executes(c -> {
                Text status = dev.chaossuper.time.TimeTravel.status(c.getSource().getPlayerOrThrow());
                c.getSource().sendFeedback(() -> status, false);
                return 1;
            }))
            .then(CommandManager.literal("timeline")
                .executes(c -> {
                    var s = c.getSource().getServer();
                    c.getSource().sendFeedback(() -> Text.literal(dev.chaossuper.time.Timeline.summary(s)), false);
                    return 1;
                })
                .then(CommandManager.literal("unlock").requires(s -> s.hasPermissionLevel(2))
                    .then(CommandManager.argument("era", StringArgumentType.word())
                        .suggests((c, b) -> CommandSource.suggestMatching(java.util.List.of("jungle", "primordial", "machine", "frozen", "flooded", "crystal", "volcanic", "kingdom", "dawn", "shattered", "nightfall", "metal"), b))
                        .executes(c -> {
                            String e = StringArgumentType.getString(c, "era");
                            int era = java.util.List.of("present", "past", "future", "jungle", "primordial", "machine", "frozen", "flooded", "crystal", "volcanic", "kingdom", "dawn", "shattered", "nightfall", "metal").indexOf(e);
                            if (era < 3) {
                                c.getSource().sendError(Text.literal("Unknown or always-open era: " + e));
                                return 0;
                            }
                            dev.chaossuper.time.Timeline.unlock(c.getSource().getServer(), era);
                            c.getSource().sendFeedback(() -> Text.literal("Unlocked the " + e + " era."), true);
                            return 1;
                        })))
                .then(CommandManager.literal("set").requires(s -> s.hasPermissionLevel(2))
                    .then(CommandManager.argument("points", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0))
                        .executes(c -> {
                            int v = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "points");
                            dev.chaossuper.time.Timeline.set(c.getSource().getServer(), v);
                            c.getSource().sendFeedback(() -> Text.literal("Timeline set to " + v + "/" + dev.chaossuper.time.Timeline.GOAL), true);
                            return v;
                        }))))
            .then(CommandManager.literal("emeralds").requires(s -> s.hasPermissionLevel(2))
                .executes(c -> emeralds(c, java.util.List.of(c.getSource().getPlayerOrThrow()), "chaos"))
                .then(CommandManager.argument("targets", EntityArgumentType.players())
                    .executes(c -> emeralds(c, EntityArgumentType.getPlayers(c, "targets"), "chaos"))
                    .then(CommandManager.argument("kind", StringArgumentType.word())
                        .suggests((c, b) -> CommandSource.suggestMatching(KINDS, b))
                        .executes(c -> emeralds(c, EntityArgumentType.getPlayers(c, "targets"), StringArgumentType.getString(c, "kind"))))))
            .then(CommandManager.literal("parts")
                .then(CommandManager.literal("list").executes(c -> {
                    var ids = dev.chaossuper.robot.CustomParts.ids();
                    c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal(ids.isEmpty() ? "No custom robot parts" : String.join(", ", ids)), false);
                    return ids.size();
                }))
                .then(CommandManager.literal("reload").requires(s -> s.hasPermissionLevel(2)).executes(c -> {
                    dev.chaossuper.robot.CustomParts.reload();
                    dev.chaossuper.robot.CustomParts.broadcastIndex();
                    c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal("Reloaded custom robot parts"), true);
                    return 1;
                }))
                .then(CommandManager.literal("delete")
                    .then(CommandManager.argument("id", com.mojang.brigadier.arguments.StringArgumentType.string())
                        .suggests((c, b) -> net.minecraft.command.CommandSource.suggestMatching(dev.chaossuper.robot.CustomParts.ids(), b))
                        .executes(c -> {
                            String id = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "id");
                            boolean ok = dev.chaossuper.robot.CustomParts.delete(id, c.getSource().getPlayer());
                            c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal(ok ? "Deleted " + id : "Can't delete " + id), true);
                            return ok ? 1 : 0;
                        }))))
            .then(CommandManager.literal("charge").requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.argument("targets", EntityArgumentType.players())
                    .then(CommandManager.argument("percent", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 100))
                        .executes(c -> {
                            int pct = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "percent");
                            var ps = EntityArgumentType.getPlayers(c, "targets");
                            for (var p : ps) dev.chaossuper.power.EmeraldPower.setAll(p, pct);
                            c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal("Set the emerald power of " + ps.size() + " player(s) to " + pct + "%"), true);
                            return ps.size();
                        }))))
            .then(CommandManager.literal("rings").requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.argument("targets", EntityArgumentType.players())
                    .then(CommandManager.argument("amount", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
                        .executes(c -> {
                            int n = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "amount");
                            var ps = EntityArgumentType.getPlayers(c, "targets");
                            for (var p : ps) {
                                // straight into their Ring Bag (a new one if they have none)
                                net.minecraft.item.ItemStack bag = null;
                                for (int i = 0; i < p.getInventory().size(); i++) {
                                    if (p.getInventory().getStack(i).isOf(dev.chaossuper.item.ModItems.RING_BAG)) { bag = p.getInventory().getStack(i); break; }
                                }
                                if (bag == null) {
                                    bag = new net.minecraft.item.ItemStack(dev.chaossuper.item.ModItems.RING_BAG);
                                    dev.chaossuper.movie.RingBagItem.add(bag, n);
                                    if (!p.giveItemStack(bag)) p.dropItem(bag, false);
                                } else {
                                    dev.chaossuper.movie.RingBagItem.add(bag, n);
                                }
                            }
                            c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal("Bagged " + n + " rings for " + ps.size() + " player(s)"), true);
                            return ps.size();
                        }))))
            .then(CommandManager.literal("config").requires(s -> s.hasPermissionLevel(2))
                .executes(SuperCommands::listConfig)
                .then(CommandManager.literal("reload").executes(c -> {
                    Config.load();
                    c.getSource().sendFeedback(() -> Text.literal("ChaosSuper config reloaded.").formatted(Formatting.GREEN), true);
                    return 1;
                }))
                .then(CommandManager.argument("key", StringArgumentType.word())
                    .suggests((c, b) -> CommandSource.suggestMatching(Config.flatten().keySet(), b))
                    .executes(c -> {
                        String k = StringArgumentType.getString(c, "key");
                        String v = Config.flatten().get(k);
                        c.getSource().sendFeedback(() -> Text.literal(v == null ? "No such setting: " + k : k + " = " + v), false);
                        return v == null ? 0 : 1;
                    })
                    .then(CommandManager.argument("value", StringArgumentType.greedyString()).executes(c -> {
                        String k = StringArgumentType.getString(c, "key");
                        String err = Config.set(k, StringArgumentType.getString(c, "value"));
                        if (err != null) {
                            c.getSource().sendError(Text.literal(err));
                            return 0;
                        }
                        c.getSource().sendFeedback(() -> Text.literal(k + " = " + Config.flatten().get(k)).formatted(Formatting.GREEN), true);
                        return 1;
                    }))))));
    }

    private static final java.util.List<String> KINDS = new java.util.ArrayList<>();
    static {
        for (dev.chaossuper.item.GemSet g : dev.chaossuper.item.GemSet.values()) KINDS.add(g.id);
        KINDS.addAll(java.util.List.of("fractured", "sol", "time", "true", "artifacts", "everything"));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<ServerCommandSource> formCmd(String name, int form) {
        return CommandManager.literal(name).requires(s -> s.hasPermissionLevel(2))
            .executes(c -> form(c, java.util.List.of(c.getSource().getPlayerOrThrow()), form))
            .then(CommandManager.argument("targets", EntityArgumentType.players())
                .executes(c -> form(c, EntityArgumentType.getPlayers(c, "targets"), form)));
    }

    private static int personality(CommandContext<ServerCommandSource> c, ServerPlayerEntity p) {
        var chosen = dev.chaossuper.personality.Personalities.chosen(p);
        var eff = dev.chaossuper.personality.Personalities.effective(p);
        c.getSource().sendFeedback(() -> Text.literal(p.getName().getString() + ": ").append(Text.translatable(chosen.key()).formatted(chosen.color))
            .append(eff != chosen ? Text.literal(" (copying ").append(Text.translatable(eff.key()).formatted(eff.color)).append(")") : Text.empty()), false);
        return 1;
    }

    private static int status(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
        ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
        SuperForms.Eligibility e = SuperForms.check(p);
        SuperForms.State s = SuperForms.get(p);
        String form = s == null ? "normal" : (s.transforming ? "transforming into " : "") + SuperForms.name(s.form) + " (" + Math.round(s.power * 100) + "% power)";
        String can = e.form() == SuperForms.NONE ? "nothing yet" : SuperForms.name(e.form()) + " (" + Math.round(e.power() * 100) + "% power)";
        var g = e.gems();
        c.getSource().sendFeedback(() -> Text.literal("Chaos Emeralds: " + e.emeralds() + "/7" + (g.master ? " + Master Emerald" : "")
            + "  |  Fractured: " + g.fractured.size() + "/" + dev.chaossuper.item.GemSet.values().length
            + "  |  Sol: " + g.sol.size() + "/7  |  Time Stones: " + g.time.size() + "/7" + (g.ruby ? "  |  Phantom Ruby" : "")
            + "\nRings: " + g.rings + "  |  Form: " + form + "  |  You can go: " + can).formatted(Formatting.YELLOW), false);
        return 1;
    }

    private static int form(CommandContext<ServerCommandSource> c, Collection<ServerPlayerEntity> players, int form) {
        int n = 0;
        for (ServerPlayerEntity p : players) {
            SuperForms.revert(p, null);
            if (form == SuperForms.NONE || SuperForms.tryTransform(p, true, form)) n++;
        }
        int done = n;
        c.getSource().sendFeedback(() -> Text.literal("ChaosSuper: changed " + done + " player(s)."), true);
        return n;
    }

    private static int theft(CommandContext<ServerCommandSource> c, boolean on) throws CommandSyntaxException {
        var profiles = net.minecraft.command.argument.GameProfileArgumentType.getProfileArgument(c, "player");
        int n = 0;
        for (var gp : profiles) {
            dev.chaossuper.power.StoneTheft.set(c.getSource().getServer(), gp.getId(), on);
            n++;
            String name = gp.getName();
            c.getSource().sendFeedback(() -> Text.literal((on ? "Stone theft enabled for " : "Stone theft disabled for ") + name
                + (on ? ": they can steal gems from players they hit." : ".")), true);
            ServerPlayerEntity p = c.getSource().getServer().getPlayerManager().getPlayer(gp.getId());
            if (p != null) p.sendMessage(Text.translatable(on ? "message.chaossuper.theft.granted" : "message.chaossuper.theft.revoked")
                .formatted(on ? Formatting.GOLD : Formatting.GRAY), false);
        }
        return n;
    }

    private static int emeralds(CommandContext<ServerCommandSource> c, Collection<ServerPlayerEntity> players, String kind) {
        java.util.List<net.minecraft.item.Item> items = new java.util.ArrayList<>();
        for (dev.chaossuper.item.GemSet g : dev.chaossuper.item.GemSet.values()) {
            if (kind.equals(g.id) || kind.equals("everything")) items.addAll(ModItems.SETS.get(g).values());
        }
        if (kind.equals("fractured") || kind.equals("everything")) items.addAll(ModItems.FRACTURED.values());
        if (kind.equals("sol") || kind.equals("everything")) items.addAll(ModItems.SOL.values());
        if (kind.equals("time") || kind.equals("everything")) items.addAll(ModItems.TIME_STONES.values());
        if (kind.equals("true")) items.addAll(ModItems.TRUE_EMERALDS.values());
        if (kind.equals("artifacts") || kind.equals("everything")) { items.add(ModItems.PHANTOM_RUBY); items.add(ModItems.MASTER_EMERALD); }
        if (items.isEmpty()) {
            c.getSource().sendError(Text.literal("Unknown kind: " + kind + " (try " + String.join(", ", KINDS) + ")"));
            return 0;
        }
        for (ServerPlayerEntity p : players) {
            for (net.minecraft.item.Item it : items) {
                ItemStack st = new ItemStack(it);
                if (!p.giveItemStack(st)) p.dropItem(st, false);
            }
        }
        c.getSource().sendFeedback(() -> Text.literal("Gave " + items.size() + " gems (" + kind + ") to " + players.size() + " player(s)."), true);
        return players.size();
    }

    private static int listConfig(CommandContext<ServerCommandSource> c) {
        StringBuilder sb = new StringBuilder("ChaosSuper settings (use /chaossuper config <key> <value>, or the in-game menu):");
        for (Map.Entry<String, String> e : Config.flatten().entrySet()) sb.append("\n ").append(e.getKey()).append(" = ").append(e.getValue());
        c.getSource().sendFeedback(() -> Text.literal(sb.toString()), false);
        if (c.getSource().getPlayer() != null) Net.sendConfig(c.getSource().getPlayer());
        return 1;
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<net.minecraft.server.command.ServerCommandSource, String> levelArg() {
        return CommandManager.argument("level", com.mojang.brigadier.arguments.StringArgumentType.string())
            .suggests((c, b) -> net.minecraft.command.CommandSource.suggestMatching(dev.chaossuper.level.Levels.names(c.getSource().getServer()).stream()
                .map(n -> n.contains(" ") ? "\"" + n + "\"" : n), b));
    }

    private static String lvlName(com.mojang.brigadier.context.CommandContext<net.minecraft.server.command.ServerCommandSource> c) {
        return com.mojang.brigadier.arguments.StringArgumentType.getString(c, "level");
    }

    private static int lvl(com.mojang.brigadier.context.CommandContext<net.minecraft.server.command.ServerCommandSource> c, Text t) {
        c.getSource().sendFeedback(() -> t, false);
        return 1;
    }

    private static int imp(com.mojang.brigadier.context.CommandContext<net.minecraft.server.command.ServerCommandSource> c, String dim, String name)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = c.getSource().getPlayerOrThrow();
        String msg = dev.chaossuper.multiverse.Universes.importWorld(p, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "folder"), dim, name);
        c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal(msg), true);
        return 1;
    }
}
