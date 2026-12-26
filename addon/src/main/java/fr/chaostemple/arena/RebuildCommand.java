package fr.chaostemple.arena;

import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.world.ChaosIslandFeature;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayDeque;

/** /bcg rebuild : pose le temple sur une île du chaos déjà générée (niveau opérateur 2). */
public final class RebuildCommand {
    private static final SimpleCommandExceptionType NOT_END = new SimpleCommandExceptionType(Component.translatable("commands.betterchaosguardian.rebuild.not_end"));
    private static final SimpleCommandExceptionType NO_ISLAND = new SimpleCommandExceptionType(Component.translatable("commands.betterchaosguardian.rebuild.no_island"));
    private static final SimpleCommandExceptionType BUSY = new SimpleCommandExceptionType(Component.translatable("commands.betterchaosguardian.rebuild.busy"));

    private static final ArrayDeque<ChunkPos> QUEUE = new ArrayDeque<>();
    private static CommandSourceStack source;
    private static ServerLevel level;
    private static BlockPos arena;

    private RebuildCommand() {}

    /** /bcg abris [nombre|enlever] : fait sortir de nouveaux abris dans la cour, sans combat ni Gardien. */
    public static int shelters(CommandSourceStack src, int wanted) throws CommandSyntaxException {
        BlockPos origin = island(src);
        if (wanted == 0) {
            com.chaosrework.Arena.removeRuins(src.getLevel(), origin);
            src.sendSuccess(() -> Component.translatable("commands.betterchaosguardian.rebuild.shelters_removed"), true);
            return 1;
        }
        int count = com.chaosrework.Arena.raise(src.getLevel(), origin, src.getLevel().random, wanted);
        src.sendSuccess(() -> Component.translatable("commands.betterchaosguardian.rebuild.shelters", count), true);
        return count;
    }

    private static BlockPos island(CommandSourceStack src) throws CommandSyntaxException {
        if (src.getLevel().dimension() != Level.END) throw NOT_END.create();
        BlockPos at = BlockPos.containing(src.getPosition());
        ChunkPos spawn = ChaosIslandFeature.getClosestSpawn(new ChunkPos(at));
        BlockPos origin = spawn.getBlockAt(0, DEConfig.chaosIslandYPosition, 0);
        if ((spawn.x == 0 && spawn.z == 0) || Math.hypot(at.getX() - origin.getX(), at.getZ() - origin.getZ()) > 300) throw NO_ISLAND.create();
        return origin;
    }

    public static int start(CommandSourceStack src) throws CommandSyntaxException {
        if (src.getLevel().dimension() != Level.END) throw NOT_END.create();
        if (!QUEUE.isEmpty()) throw BUSY.create();
        BlockPos at = BlockPos.containing(src.getPosition());
        ChunkPos spawn = ChaosIslandFeature.getClosestSpawn(new ChunkPos(at));
        BlockPos origin = spawn.getBlockAt(0, DEConfig.chaosIslandYPosition, 0);
        if ((spawn.x == 0 && spawn.z == 0) || Math.hypot(at.getX() - origin.getX(), at.getZ() - origin.getZ()) > 300) throw NO_ISLAND.create();

        com.chaosrework.Arena.removeCovers(src.getLevel(), origin);
        source = src;
        level = src.getLevel();
        arena = origin;
        int r = Terrain.REPAINT / 16 + 1;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (Math.hypot(x, z) * 16 < Terrain.REPAINT + 24) QUEUE.add(new ChunkPos(spawn.x + x, spawn.z + z));
        src.sendSuccess(() -> Component.translatable("commands.betterchaosguardian.rebuild.started"), true);
        return 1;
    }

    /** Quelques chunks par tick, pour ne pas figer le serveur. */
    public static void tick(ServerTickEvent.Post event) {
        if (QUEUE.isEmpty()) return;
        for (int i = 0; i < 2 && !QUEUE.isEmpty(); i++) {
            ChunkPos chunk = QUEUE.poll();
            level.getChunk(chunk.x, chunk.z);
            TempleBuilder.apply(level, chunk, arena, true);
        }
        if (QUEUE.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("commands.betterchaosguardian.rebuild.done"), true);
            clear();
        }
    }

    public static void stopped(ServerStoppedEvent event) {
        clear();
    }

    private static void clear() {
        QUEUE.clear();
        source = null;
        level = null;
        arena = null;
    }
}
