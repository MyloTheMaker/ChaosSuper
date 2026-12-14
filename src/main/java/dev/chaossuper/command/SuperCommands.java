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
            .then(CommandManager.literal("super").requires(s -> s.hasPermissionLevel(2))
                .executes(c -> form(c, java.util.List.of(c.getSource().getPlayerOrThrow()), SuperForms.SUPER))
                .then(CommandManager.argument("targets", EntityArgumentType.players())
                    .executes(c -> form(c, EntityArgumentType.getPlayers(c, "targets"), SuperForms.SUPER))))
            .then(CommandManager.literal("hyper").requires(s -> s.hasPermissionLevel(2))
                .executes(c -> form(c, java.util.List.of(c.getSource().getPlayerOrThrow()), SuperForms.HYPER))
                .then(CommandManager.argument("targets", EntityArgumentType.players())
                    .executes(c -> form(c, EntityArgumentType.getPlayers(c, "targets"), SuperForms.HYPER))))
            .then(CommandManager.literal("revert").requires(s -> s.hasPermissionLevel(2))
                .executes(c -> form(c, java.util.List.of(c.getSource().getPlayerOrThrow()), SuperForms.NONE))
                .then(CommandManager.argument("targets", EntityArgumentType.players())
                    .executes(c -> form(c, EntityArgumentType.getPlayers(c, "targets"), SuperForms.NONE))))
            .then(CommandManager.literal("emeralds").requires(s -> s.hasPermissionLevel(2))
                .executes(c -> emeralds(c, java.util.List.of(c.getSource().getPlayerOrThrow())))
                .then(CommandManager.argument("targets", EntityArgumentType.players())
                    .executes(c -> emeralds(c, EntityArgumentType.getPlayers(c, "targets")))))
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

    private static int status(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
        ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
        SuperForms.Eligibility e = SuperForms.check(p);
        SuperForms.State s = SuperForms.get(p);
        String form = s == null ? "normal" : switch (s.form) {
            case SuperForms.SUPER -> "Super";
            case SuperForms.HYPER -> "Hyper (" + Math.round(s.power * 100) + "% power)";
            default -> "transforming";
        };
        String can = switch (e.form()) {
            case SuperForms.SUPER -> "Super";
            case SuperForms.HYPER -> "Hyper (" + Math.round(e.power() * 100) + "% power)";
            default -> "nothing yet";
        };
        c.getSource().sendFeedback(() -> Text.literal("Chaos Emeralds: " + e.emeralds() + "/7" + (e.master() ? " + Master Emerald" : "")
            + "  |  Rings: " + SuperForms.countRings(p) + "  |  Form: " + form + "  |  You can go: " + can).formatted(Formatting.YELLOW), false);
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

    private static int emeralds(CommandContext<ServerCommandSource> c, Collection<ServerPlayerEntity> players) {
        for (ServerPlayerEntity p : players) {
            for (EmeraldColor col : EmeraldColor.values()) {
                ItemStack st = new ItemStack(ModItems.EMERALDS.get(col));
                if (!p.giveItemStack(st)) p.dropItem(st, false);
            }
        }
        c.getSource().sendFeedback(() -> Text.literal("Gave the seven Chaos Emeralds to " + players.size() + " player(s)."), true);
        return players.size();
    }

    private static int listConfig(CommandContext<ServerCommandSource> c) {
        StringBuilder sb = new StringBuilder("ChaosSuper settings (use /chaossuper config <key> <value>, or the in-game menu):");
        for (Map.Entry<String, String> e : Config.flatten().entrySet()) sb.append("\n ").append(e.getKey()).append(" = ").append(e.getValue());
        c.getSource().sendFeedback(() -> Text.literal(sb.toString()), false);
        if (c.getSource().getPlayer() != null) Net.sendConfig(c.getSource().getPlayer());
        return 1;
    }
}
