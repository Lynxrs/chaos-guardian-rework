package com.chaosrework;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * L'espace où le Gardien peut voler sans traverser l'arène. La carte des hauteurs (tours, griffes, remparts, pics, îles, constructions des
 * joueurs) est relue sans arrêt, un peu à chaque tick ; elle est ensuite élargie à la taille du dragon et adoucie en pentes, pour
 * qu'il commence à monter bien avant l'obstacle au lieu de sauter par-dessus au dernier moment.
 */
final class Airspace {
    private static final int CELL = 4, HALF = 220, SIZE = HALF * 2 / CELL + 1, ROWS_PER_TICK = 3;
    private static final Map<Long, Airspace> ALL = new HashMap<>();

    /** En vol : toute son envergure, pente douce. De près (charge, piqué) : son corps seul, pente raide. */
    private static final double WIDE = 14, WIDE_SLOPE = 0.9, WIDE_GAP = 6.5, CLOSE = 7, CLOSE_SLOPE = 1.7, CLOSE_GAP = 5;

    /** Il ne se pose que dans la cour, à cette distance du centre au plus. */
    private static final double COURT = 46;

    private final BlockPos origin;
    private final float[] top = new float[SIZE * SIZE];
    private float[] wide, close;
    private int row;

    private Airspace(ServerLevel level, BlockPos origin) {
        this.origin = origin;
        java.util.Arrays.fill(top, level.getMinBuildHeight());
        for (int r = 0; r < SIZE; r++) read(level, r);
        spread();
    }

    static Airspace of(ServerLevel level, BlockPos origin) {
        return ALL.computeIfAbsent(origin.asLong() ^ level.dimension().location().hashCode(), k -> new Airspace(level, origin));
    }

    static void clear() {
        ALL.clear();
    }

    /** Relit quelques rangées ; une carte complète est refaite en trois secondes environ. */
    void tick(ServerLevel level) {
        for (int i = 0; i < ROWS_PER_TICK; i++) read(level, row++);
        if (row < SIZE) return;
        row = 0;
        spread();
    }

    private void read(ServerLevel level, int r) {
        if (r >= SIZE) return;
        int z0 = origin.getZ() - HALF + r * CELL;
        for (int c = 0; c < SIZE; c++) {
            int x0 = origin.getX() - HALF + c * CELL;
            if (!level.hasChunk(x0 >> 4, z0 >> 4) || !level.hasChunk(x0 + CELL - 1 >> 4, z0 + CELL - 1 >> 4)) continue;
            int high = level.getMinBuildHeight();
            for (int x = 0; x < CELL; x++) for (int z = 0; z < CELL; z++) high = Math.max(high, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0 + x, z0 + z));
            top[r * SIZE + c] = high;
        }
    }

    private void spread() {
        wide = grow(WIDE, WIDE_SLOPE, WIDE_GAP);
        close = grow(CLOSE, CLOSE_SLOPE, CLOSE_GAP);
    }

    /** Élargit chaque sommet de radius blocs, puis prolonge en pente. */
    private float[] grow(double radius, double slope, double gap) {
        int reach = Mth.ceil(radius / CELL);
        float[] out = new float[SIZE * SIZE];
        for (int r = 0; r < SIZE; r++) for (int c = 0; c < SIZE; c++) {
            float best = -9999;
            for (int dr = -reach; dr <= reach; dr++) for (int dc = -reach; dc <= reach; dc++) {
                int y = r + dr, x = c + dc;
                if (y < 0 || x < 0 || y >= SIZE || x >= SIZE) continue;
                double far = Math.max(0, Math.hypot(dr, dc) * CELL - radius);
                best = Math.max(best, (float) (top[y * SIZE + x] + gap - far * slope));
            }
            out[r * SIZE + c] = best;
        }
        float side = (float) (CELL * slope), corner = side * Mth.SQRT_OF_TWO;
        for (int pass = 0; pass < 2; pass++) {
            boolean back = pass == 1;
            for (int i = 0; i < SIZE * SIZE; i++) {
                int at = back ? SIZE * SIZE - 1 - i : i, r = at / SIZE, c = at % SIZE, d = back ? 1 : -1;
                float v = out[at];
                if (r + d >= 0 && r + d < SIZE) {
                    v = Math.max(v, out[at + d * SIZE] - side);
                    if (c > 0) v = Math.max(v, out[at + d * SIZE - 1] - corner);
                    if (c < SIZE - 1) v = Math.max(v, out[at + d * SIZE + 1] - corner);
                }
                if (c + d >= 0 && c + d < SIZE) v = Math.max(v, out[at + d] - side);
                out[at] = v;
            }
        }
        return out;
    }

    private double at(float[] map, double x, double z) {
        double c = Mth.clamp((x - origin.getX() + HALF) / CELL - 0.5, 0, SIZE - 1.001), r = Mth.clamp((z - origin.getZ() + HALF) / CELL - 0.5, 0, SIZE - 1.001);
        int c0 = (int) c, r0 = (int) r, i = r0 * SIZE + c0;
        return Mth.lerp2(c - c0, r - r0, map[i], map[i + 1], map[i + SIZE], map[i + SIZE + 1]);
    }

    /** Altitude minimale pour voler ici sans rien toucher. */
    double cruise(double x, double z) {
        return at(wide, x, z);
    }

    /** Comme cruise, mais pour le corps seul, ailes serrées. */
    double tight(double x, double z) {
        return at(close, x, z);
    }

    /** Sommet le plus haut à moins de radius blocs. */
    double highest(double x, double z, double radius) {
        int reach = Mth.ceil(radius / CELL) + 1, c0 = Mth.floor((x - origin.getX() + HALF) / CELL), r0 = Mth.floor((z - origin.getZ() + HALF) / CELL);
        double best = -9999;
        for (int r = Math.max(0, r0 - reach); r <= Math.min(SIZE - 1, r0 + reach); r++) for (int c = Math.max(0, c0 - reach); c <= Math.min(SIZE - 1, c0 + reach); c++) {
            // Point de la case le plus proche.
            double left = origin.getX() - HALF + c * CELL, up = origin.getZ() - HALF + r * CELL;
            double dx = Math.max(0, Math.max(left - x, x - left - CELL)), dz = Math.max(0, Math.max(up - z, z - up - CELL));
            if (dx * dx + dz * dz <= radius * radius) best = Math.max(best, top[r * SIZE + c]);
        }
        return best;
    }

    /** Vrai si le corps passe en ligne droite de a à b sans rien toucher. */
    boolean clear(Vec3 a, Vec3 b, double radius, double gap) {
        double l = a.distanceTo(b);
        for (double d = 0; d <= l; d += 3) {
            Vec3 p = a.lerp(b, d / Math.max(1e-6, l));
            if (b.subtract(p).horizontalDistance() < radius) return true; // au-dessus du point d'arrivée, déjà vérifié
            if (highest(p.x, p.z, radius) + gap > p.y) return false;
        }
        return true;
    }

    /** Endroit dégagé le plus proche où tout son corps peut se poser, ou null. */
    Vec3 landing(ServerLevel level, double x, double z, double radius, double search) {
        Vec3 best = null;
        double score = Double.POSITIVE_INFINITY;
        for (double r = 0; r <= search; r += 3) {
            int n = r == 0 ? 1 : Mth.ceil(r * 1.6);
            for (int i = 0; i < n; i++) {
                double f = Math.PI * 2 * i / n, px = x + Math.cos(f) * r, pz = z + Math.sin(f) * r;
                if (r >= score || !FightController.solidGround(level, px, pz, origin)) continue;
                double floor = FightController.stand(level, px, pz), high = highest(px, pz, radius);
                int court = origin.getY() + fr.chaostemple.arena.Relief.COURT_HEIGHT;
                if (high > floor + 3 || Math.abs(floor - court) > 1 || Math.hypot(px - origin.getX(), pz - origin.getZ()) > COURT) continue; // dans la cour, pas en haut d'une tour ni contre un mur
                score = r;
                best = new Vec3(px, floor, pz);
            }
            if (best != null) return best;
        }
        return null;
    }

    /** Garde un dragon en vol au-dessus de l'arène : il monte à temps, et sa vitesse ne le tire plus vers le bas. */
    void keepAbove(DraconicGuardianEntity guardian, Fight fight) {
        Vec3 v = guardian.getDeltaMovement();
        double x = guardian.getX(), z = guardian.getZ(), y = guardian.getY();
        // Il regarde loin devant lui : plus l'obstacle est proche, plus il doit déjà être haut.
        double floor = Math.max(Math.max(cruise(x, z), cruise(x + v.x * 5, z + v.z * 5) - 2), Math.max(cruise(x + v.x * 11, z + v.z * 11) - 7, cruise(x + v.x * 18, z + v.z * 18) - 14)), hard = tight(x, z);
        double want = y >= floor ? 0 : Mth.clamp((floor - y) * 0.15, 0.04, 1.9);
        fight.lift += Mth.clamp(want - fight.lift, -0.14, 0.15);
        double up = fight.lift;
        fight.force = y + up < hard ? Math.min(1.4, fight.force + 0.12) : Math.max(0, fight.force - 0.12); // trop près d'un mur : il force de plus en plus
        up = Math.min(Math.max(up, hard - y), up + fight.force);
        if (up < 0.005 && y >= floor) return;
        guardian.setPos(x, y + up, z);
        if (v.y < 0 && y < floor + 3) guardian.setDeltaMovement(v.x, v.y * 0.6, v.z);
    }
}
