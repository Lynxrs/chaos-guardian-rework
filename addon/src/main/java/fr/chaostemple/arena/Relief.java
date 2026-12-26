package fr.chaostemple.arena;

import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.world.ChaosIslandFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/** Le sol de la cour pour les attaques : sous une griffe, c'est le dallage qui compte, pas le dessus de la griffe. */
public final class Relief {
    /** Du cristal du Chaos au premier bloc d'air au-dessus du dallage. */
    public static final int COURT_HEIGHT = TemplePlan.F + 1;
    private static final int COURT = 62, STEP = 3, NONE = Integer.MIN_VALUE;

    private Relief() {}

    /** Hauteur du sol de la cour à cet endroit, ou NONE hors d'une cour. */
    private static int court(double x, double z) {
        ChunkPos spawn = ChaosIslandFeature.getClosestSpawn(new ChunkPos(Mth.floor(x) >> 4, Mth.floor(z) >> 4));
        if (spawn.x == 0 && spawn.z == 0 || Math.hypot(x - spawn.getMinBlockX(), z - spawn.getMinBlockZ()) > COURT) return NONE;
        return DEConfig.chaosIslandYPosition + TemplePlan.F + 1;
    }

    /** Ce que le temple prévoit à cet endroit : une lumière invisible, un décor, ou de l'air. */
    public static net.minecraft.world.level.block.state.BlockState planned(BlockPos crystal, BlockPos pos) {
        int x = pos.getX() - crystal.getX(), y = pos.getY() - crystal.getY(), z = pos.getZ() - crystal.getZ();
        net.minecraft.world.level.block.state.BlockState s = TemplePlan.get().get(x, y, z);
        return s == null ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : Skin.of(s, x, y, z);
    }

    private static boolean solid(Level level, BlockPos.MutableBlockPos at, int y) {
        at.setY(y);
        return !level.getBlockState(at).getCollisionShape(level, at).isEmpty();
    }

    /** @param top hauteur vue du ciel ; ramenée au dallage si on peut s'y tenir debout (dessous de griffe) */
    public static int surface(Level level, double x, double z, int top) {
        return find(level, x, z, top, false);
    }

    /** Pour les dessins au sol : ils passent aussi au pied des griffes et des abris au lieu de grimper dessus. */
    public static int flat(Level level, double x, double z, int top) {
        return find(level, x, z, top, true);
    }

    private static int find(Level level, double x, double z, int top, boolean through) {
        int floor = court(x, z);
        if (floor == NONE || top <= floor + (through ? STEP : 1)) return top;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(Mth.floor(x), floor, Mth.floor(z));
        if (!solid(level, at, floor - 1)) return top; // cratère, ou île sans temple
        return through || !solid(level, at, floor) && !solid(level, at, floor + 1) ? floor : top;
    }
}
