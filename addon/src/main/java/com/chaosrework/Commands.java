package com.chaosrework;

import fr.chaostemple.arena.RebuildCommand;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.chaosrework.Fight.GroundAttack;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * /bcg help | phase | test | respawn | reset | status | players | rebuild | abris | reload (administrateurs).
 * Une commande agit toujours tout de suite, quoi que fasse le Gardien ; sinon elle dit pourquoi, et quoi faire.
 */
public final class Commands {
    private static final List<String> PHASES = List.of("cristaux", "vol", "sol", "mort");

    /** Nom français de chaque essai, puis nom interne. Les deux sont acceptés. */
    private static final Map<String, String> TESTS = new LinkedHashMap<>();

    static {
        String[] names = {"eveil", "awaken", "eveil_cristaux", "FORGED", "eveil_sommeil", "SLEEPER", "eveil_ciel", "SKY", "eveil_oeil", "EYE", "fuite", "flee", "charge", "charge", "pique", "dive", "balayage", "sweep", "pluie", "meteors", "salve", "volley", "faille", "rift", "laser", "laser", "laser_verrouille", "lock_laser",
                "reseau", "arcs", "surcharge", "nova", "drakelins", "withers", "ruee", "rush", "bond", "pounce", "onde", "shockwave", "queue", "tail", "souffle", "breath", "etourdi", "stun", "chaines", "anchor",
                "multi_etapes", "multistage", "balise", "beacon", "cible", "target", "coupe_vol", "flight_cut", "butin", "loot"};
        for (int i = 0; i < names.length; i += 2) TESTS.put(names[i], names[i + 1]);
    }

    private Commands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("bcg").requires(src -> src.hasPermission(Config.COMMAND_PERMISSION.get())).executes(Commands::help)
                .then(literal("help").executes(Commands::help))
                .then(literal("aide").executes(Commands::help))
                .then(literal("rebuild").executes(c -> RebuildCommand.start(c.getSource())))
                .then(literal("abris").executes(c -> RebuildCommand.shelters(c.getSource(), Arena.coverCount()))
                        .then(argument("count", IntegerArgumentType.integer(1, 12)).executes(c -> RebuildCommand.shelters(c.getSource(), IntegerArgumentType.getInteger(c, "count"))))
                        .then(literal("enlever").executes(c -> RebuildCommand.shelters(c.getSource(), 0))))
                .then(literal("reload").executes(Commands::reload))
                .then(literal("status").executes(Commands::status))
                .then(literal("reset").executes(Commands::reset))
                .then(literal("respawn").executes(c -> respawn(c, false, false)).then(literal("force").executes(c -> respawn(c, true, false))).then(literal("premiere").executes(c -> respawn(c, true, true))))
                .then(literal("phase").executes(Commands::help)
                        .then(argument("name", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(PHASES, b)).executes(Commands::phase)))
                .then(literal("players").then(argument("count", IntegerArgumentType.integer(0, 1000)).executes(Commands::players)))
                .then(literal("test").executes(Commands::help)
                        .then(argument("name", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(TESTS.keySet(), b)).executes(Commands::test))));
    }

    // ------------------------------------------------------------------ réponses

    /** Texte traduit dans la langue de chaque joueur (assets/betterchaosguardian/lang). */
    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("commands.betterchaosguardian." + key, args);
    }

    private static int done(CommandContext<CommandSourceStack> ctx, Component message) {
        ctx.getSource().sendSuccess(() -> message, false);
        if (ctx.getSource().getLevel().tickRateManager().isFrozen()) ctx.getSource().sendSuccess(() -> text("frozen").withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    private static int refuse(CommandContext<CommandSourceStack> ctx, String key, Object... args) {
        ctx.getSource().sendFailure(text(key, args));
        return 0;
    }

    /** Une commande à cliquer : elle s'écrit dans le chat. */
    private static MutableComponent link(String command) {
        return Component.literal("/bcg " + command).withStyle(s -> s.withColor(ChatFormatting.AQUA).withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/bcg " + command)));
    }

    private static int help(CommandContext<CommandSourceStack> ctx) {
        MutableComponent out = text("help.title").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
        for (String phase : PHASES) line(out, "phase " + phase, "help.phase." + phase);
        line(out, "respawn", "help.respawn");
        line(out, "reset", "help.reset");
        line(out, "status", "help.status");
        line(out, "players", "help.players");
        line(out, "rebuild", "help.rebuild");
        line(out, "abris", "help.abris");
        line(out, "reload", "help.reload");
        out.append("\n").append(text("help.tests").withStyle(ChatFormatting.LIGHT_PURPLE));
        String gap = "\n";
        for (String name : TESTS.keySet()) {
            out.append(gap).append(Component.literal(name).withStyle(s -> s.withBold(false).withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/bcg test " + name))
                    .withHoverEvent(new net.minecraft.network.chat.HoverEvent(net.minecraft.network.chat.HoverEvent.Action.SHOW_TEXT, text("help.test." + name)))));
            gap = "  ";
        }
        ctx.getSource().sendSuccess(() -> out, false);
        return 1;
    }

    private static void line(MutableComponent out, String command, String key) {
        out.append("\n").append(link(command).withStyle(s -> s.withBold(false))).append(text(key).withStyle(s -> s.withBold(false).withColor(ChatFormatting.GRAY)));
    }

    // ------------------------------------------------------------------ commandes

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        ChaosRework.reloadAll();
        return done(ctx, text("reload", LootTable.load()));
    }

    /** Le Gardien le plus proche, prêt à obéir ; sinon null, et le joueur sait pourquoi. */
    private static DraconicGuardianEntity guardian(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
        CommandSourceStack src = ctx.getSource();
        DraconicGuardianEntity g = FightController.nearest(src.getLevel(), src.getPosition());
        if (g == null) {
            boolean dying = FightController.guardians().stream().anyMatch(d -> d.level() == src.getLevel() && !d.isRemoved());
            src.sendFailure(dying ? text("refused.dying") : text("no_guardian").append(" ").append(link("respawn")));
            return null;
        }
        String why = FightController.refusal((ServerLevel) g.level(), g, player);
        if (why == null) return g;
        src.sendFailure(text("refused." + why));
        return null;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        DraconicGuardianEntity g = guardian(ctx, null);
        return g == null ? 0 : done(ctx, FightController.status((ServerLevel) g.level(), g));
    }

    /** /bcg phase cristaux|vol|sol|mort : saute directement à cette partie du combat. */
    private static int phase(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name").toLowerCase(Locale.ROOT);
        if (!PHASES.contains(name)) return refuse(ctx, "phase.unknown");
        ServerPlayer player = ctx.getSource().getPlayer();
        DraconicGuardianEntity g = guardian(ctx, player);
        if (g == null) return 0;
        FightController.jumpTo((ServerLevel) g.level(), g, name, player);
        return done(ctx, text("phase." + name));
    }

    private static int reset(CommandContext<CommandSourceStack> ctx) {
        DraconicGuardianEntity g = guardian(ctx, null);
        if (g == null) return 0;
        FightController.reset(g);
        return done(ctx, text("reset"));
    }

    /** Fait réapparaître le Gardien de l'île la plus proche, même si le combat d'avant s'est mal terminé. */
    private static int respawn(CommandContext<CommandSourceStack> ctx, boolean anyway, boolean first) {
        Respawn.Result result = Respawn.command(ctx.getSource().getLevel(), ctx.getSource().getPosition(), anyway, first);
        if (result.ok()) return done(ctx, result.message());
        ctx.getSource().sendFailure(result.message());
        return 0;
    }

    /** Fait croire au Gardien qu'il y a ce nombre de joueurs (0 = compter les vrais), pour essayer les réglages seul. */
    private static int players(CommandContext<CommandSourceStack> ctx) {
        DraconicGuardianEntity g = guardian(ctx, null);
        if (g == null) return 0;
        int count = IntegerArgumentType.getInteger(ctx, "count");
        FightController.fight(g).simulatedPlayers = count;
        return done(ctx, count == 0 ? text("players.real") : text("players.simulated", count));
    }

    static Component list(List<ItemStack> items) {
        return ComponentUtils.formatList(items, s -> Component.literal(s.getCount() + " × ").append(s.getHoverName()));
    }

    private static int loot(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
        DraconicGuardianEntity g = FightController.nearest(ctx.getSource().getLevel(), player.position());
        LootTable.Duration duration = FightController.durationCategory(g == null ? new Fight() : FightController.fight(g));
        List<ItemStack> items = FightController.rollFor(player, duration, false);
        return done(ctx, text("test.loot", text("duration." + duration), items.isEmpty() ? text("test.loot.nothing") : list(items)));
    }

    private static int test(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String typed = StringArgumentType.getString(ctx, "name").toLowerCase(Locale.ROOT), name = TESTS.getOrDefault(typed, typed);
        if (!TESTS.containsValue(name)) return refuse(ctx, "test.unknown", String.join(", ", TESTS.keySet()));
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (name.equals("loot")) return loot(ctx, player);
        DraconicGuardianEntity g = guardian(ctx, player);
        if (g == null) return 0;
        ServerLevel level = (ServerLevel) g.level();
        Fight fight = FightController.fight(g);
        String shown = TESTS.entrySet().stream().filter(e -> e.getValue().equals(name)).map(Map.Entry::getKey).findFirst().orElse(name);
        switch (name) {
            case "shockwave", "tail", "breath", "rush", "pounce" -> {
                boolean flying = fr.chaostemple.guardian.GuardianMotion.altitude(g) == 0;
                FightController.testGround(level, g, GroundAttack.Kind.valueOf(name), player);
                return done(ctx, text(flying ? "test.landing" : "test.started", shown));
            }
            case "beacon" -> {
                if (!FightController.canPlaceBeacon(level, g)) return refuse(ctx, "refused.beacon");
                FightController.takeOver(level, g, player, true);
                FightController.forceBeaconHere(g, player);
            }
            case "laser" -> {
                FightController.takeOver(level, g, player, true);
                FightController.testLaser(g, player);
            }
            case "target" -> {
                FightController.takeOver(level, g, player, true);
                FightController.switchTarget(level, fight, FightController.countedPlayers(level, g));
                if (fight.target == null) fight.target = player.getUUID();
            }
            case "flight_cut" -> {
                FightController.takeOver(level, g, player, true);
                FightController.startAttack(level, g, fight, GroundAttack.Kind.flight_cut);
            }
            case "anchor" -> {
                FightController.takeOver(level, g, player, false);
                FightController.chainDown(level, g, fight);
            }
            case "multistage" -> {
                FightController.takeOver(level, g, player, false);
                FightController.testMultistage(g);
                return done(ctx, text("test.centre", shown));
            }
            case "stun" -> {
                FightController.takeOver(level, g, player, false);
                FightController.forceStun(g);
            }
            case "charge" -> {
                FightController.takeOver(level, g, player, false);
                FightController.forceCharge(g, player);
            }
            case "awaken" -> {
                FightController.takeOver(level, g, player, false);
                Opening.begin(level, g, fight, Opening.again());
            }
            case "FORGED", "SLEEPER", "SKY", "EYE" -> {
                FightController.takeOver(level, g, player, false);
                Opening.begin(level, g, fight, Opening.Scene.valueOf(name));
            }
            case "flee" -> Opening.sleep(level, g);
            default -> {
                SpecialAttacks.Kind kind = SpecialAttacks.Kind.valueOf(name);
                FightController.takeOver(level, g, player, kind != SpecialAttacks.Kind.dive && kind != SpecialAttacks.Kind.sweep && kind != SpecialAttacks.Kind.meteors);
                if (!SpecialAttacks.force(level, g, fight, kind, player)) return refuse(ctx, "test.impossible");
            }
        }
        return done(ctx, text("test.started", shown));
    }
}
