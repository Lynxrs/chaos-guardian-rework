package com.chaosrework;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.chaosrework.Fight.GroundAttack;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** /chaosrework reload | status | reset | test <mécanique> (administrateurs). */
public final class Commands {
    private static final List<String> TESTS = List.of("laser", "beacon", "anchor", "multistage", "stun", "target",
            "shockwave", "tail", "breath", "flight_cut", "loot");

    private Commands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(net.minecraft.commands.Commands.literal("chaosrework")
                .requires(src -> src.hasPermission(Config.COMMAND_PERMISSION.get()))
                .then(net.minecraft.commands.Commands.literal("reload").executes(Commands::reload))
                .then(net.minecraft.commands.Commands.literal("status").executes(Commands::status))
                .then(net.minecraft.commands.Commands.literal("reset").executes(Commands::reset))
                .then(net.minecraft.commands.Commands.literal("respawn").executes(Commands::respawn))
                .then(net.minecraft.commands.Commands.literal("test")
                        .then(net.minecraft.commands.Commands.argument("name", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(TESTS, builder))
                                .executes(Commands::test))));
    }

    private static void reply(CommandContext<CommandSourceStack> ctx, String message) {
        ctx.getSource().sendSuccess(() -> Component.literal(message), false);
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        ChaosRework.reloadAll();
        reply(ctx, "Chaos Guardian Rework : " + LootTable.load()
                + ". Le fichier TOML est relu automatiquement par NeoForge à chaque enregistrement ; avertissements remis à zéro.");
        return 1;
    }

    private static DraconicGuardianEntity guardian(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        DraconicGuardianEntity g = FightController.nearest(src.getLevel(), src.getPosition());
        if (g == null) ctx.getSource().sendFailure(Component.literal("Aucun Chaos Guardian chargé dans cette dimension."));
        return g;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        DraconicGuardianEntity g = guardian(ctx);
        if (g == null) return 0;
        reply(ctx, FightController.status((ServerLevel) g.level(), g));
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> ctx) {
        DraconicGuardianEntity g = guardian(ctx);
        if (g == null) return 0;
        FightController.reset(g);
        reply(ctx, "Mécaniques de l'addon arrêtées, le Gardien reprend son comportement de base.");
        return 1;
    }

    /** Fait réapparaître le Gardien de l'île la plus proche (s'il a été vaincu), sans attendre. */
    private static int respawn(CommandContext<CommandSourceStack> ctx) {
        Respawn.Result result = Respawn.respawn(ctx.getSource().getLevel(), ctx.getSource().getPosition(), true);
        if (result.ok()) reply(ctx, result.message());
        else ctx.getSource().sendFailure(Component.literal(result.message()));
        return result.ok() ? 1 : 0;
    }

    private static int test(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String name = StringArgumentType.getString(ctx, "name");
        if (!TESTS.contains(name)) {
            ctx.getSource().sendFailure(Component.literal("Mécanique inconnue. Choix : " + String.join(", ", TESTS)));
            return 0;
        }
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (name.equals("loot")) {
            DraconicGuardianEntity g = FightController.nearest(ctx.getSource().getLevel(), player.position());
            Fight fight = g == null ? new Fight() : FightController.fight(g);
            LootTable.Duration duration = FightController.durationCategory(fight);
            List<ItemStack> items = FightController.rollFor(player, duration, false);
            reply(ctx, "Simulation (" + duration + ", rien n'est donné) : " + (items.isEmpty() ? "aucun objet" : items));
            return 1;
        }
        DraconicGuardianEntity g = guardian(ctx);
        if (g == null) return 0;
        ServerLevel level = (ServerLevel) g.level();
        Fight fight = FightController.fight(g);
        switch (name) {
            case "laser" -> FightController.forceLaser(g, player, false);
            case "beacon" -> FightController.forceBeaconHere(g, player);
            case "anchor" -> FightController.forceAnchor(g);
            case "multistage" -> FightController.forceMultistage(g);
            case "stun" -> FightController.forceStun(g);
            case "target" -> FightController.switchTarget(level, fight, FightController.countedPlayers(level, g));
            case "shockwave" -> FightController.startAttack(level, g, fight, GroundAttack.Kind.shockwave);
            case "tail" -> FightController.startAttack(level, g, fight, GroundAttack.Kind.tail);
            case "breath" -> FightController.startAttack(level, g, fight, GroundAttack.Kind.breath);
            case "flight_cut" -> FightController.startAttack(level, g, fight, GroundAttack.Kind.flight_cut);
            default -> {
            }
        }
        reply(ctx, "Test « " + name + " » lancé sur le Gardien le plus proche.");
        return 1;
    }
}
