package fr.chaostemple.arena;

import fr.chaostemple.TempleBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

import static fr.chaostemple.arena.TemplePlan.*;

/**
 * Les quatre griffes géantes. Une seule est calculée, dans la diagonale x = z, puis tournée par quarts de tour.
 * Dos en arête avec piquants, plaques de corne qui se recouvrent, face intérieure creusée d'une veine de crying obsidian,
 * fissures sur les flancs, et une pointe qui plonge vers l'oeil.
 */
final class Claws {
    private static final int STEPS = 240, PLATES = 9;
    /** Courbe de la griffe : distance au centre, hauteur au-dessus du dallage. */
    private static final double[][] CURVE = {{64, -6}, {69, 21}, {52, 45}, {28, 17}};
    /** Colliers horizontaux : hauteur de leur rang du milieu. */
    private static final int[] RINGS = {5, 14};
    /** Collier du haut, juste avant la pointe : somme x + z de son milieu. */
    private static final int CUFF = 66;
    private static final double S = Math.sqrt(0.5);

    private final Map<Long, BlockState> out = new HashMap<>();
    private final double[] r = new double[STEPS + 1], h = new double[STEPS + 1], tr = new double[STEPS + 1], th = new double[STEPS + 1];

    private Claws() {
        for (int i = 0; i <= STEPS; i++) {
            double t = (double) i / STEPS, u = 1 - t;
            double[] c = {u * u * u, 3 * u * u * t, 3 * u * t * t, t * t * t}, d = {-3 * u * u, 3 * u * u - 6 * u * t, 6 * u * t - 3 * t * t, 3 * t * t};
            for (int k = 0; k < 4; k++) { r[i] += c[k] * CURVE[k][0]; h[i] += c[k] * CURVE[k][1]; tr[i] += d[k] * CURVE[k][0]; th[i] += d[k] * CURVE[k][1]; }
            double len = Math.hypot(tr[i], th[i]);
            tr[i] /= len; th[i] /= len;
        }
    }

    static void build(TemplePlan plan) {
        Claws c = new Claws();
        c.roots();
        c.horn();
        c.barbs();
        c.loose();
        c.chains();
        c.out.forEach((key, s) -> {
            int x = BlockPos.getX(key), y = BlockPos.getY(key), z = BlockPos.getZ(key);
            for (int q = 0; q < 4; q++) {
                BlockState there = plan.get(x, y, z);
                boolean ground = y <= F, loose = s.is(Blocks.CHAIN) || y == F + 1 && s.canOcclude() == false;
                if (!(ground && there == null && y > F - 1) && !(loose && there != null && !there.isAir() && !(there.getBlock() instanceof LightBlock))) {
                    plan.set(x, y, z, s);
                    plan.raw.add(BlockPos.asLong(x, y, z));
                }
                int t = x; x = -z; z = t;
            }
        });
    }

    private void put(int x, int y, int z, BlockState s) { out.put(BlockPos.asLong(x, y, z), s); }

    /** Demi-largeur : épaisse à la base, effilée au bout. Chaque plaque s'évase puis se resserre avant la suivante. */
    private static double width(double t) {
        double plate = t * PLATES % 1;
        return (5.2 * Math.pow(1 - t, 0.68) + 0.75) * (1 + (t > 0.92 ? 0 : 0.2 * (0.5 - plate)));
    }

    private void horn() {
        for (int x = 8; x <= 58; x++) for (int z = 8; z <= 58; z++) {
            double along = (x + z) * S, side = (x - z) * S;
            if (Math.abs(side) > 7.5) continue;
            for (int y = F - 5; y <= F + 34; y++) {
                int best = 0;
                double near = 1e9;
                for (int i = 0; i <= STEPS; i++) {
                    double a = along - r[i], b = y - F - h[i], d = a * a + b * b;
                    if (d < near) { near = d; best = i; }
                }
                double t = (double) best / STEPS, a = along - r[best], b = y - F - h[best];
                if (best == STEPS && a * tr[best] + b * th[best] > 0.6) continue;
                // n : vers le dos de la griffe (dehors, puis dessus) ; side : en travers.
                double n = a * th[best] - b * tr[best], w = width(t);
                int row = 9;
                for (int q : RINGS) if (Math.abs(y - F - q) <= 1 && t < 0.5) row = y - F - q;
                if (t > 0.5 && Math.abs(x + z - CUFF) <= 2) row = Math.abs(x + z - CUFF) == 2 ? 1 : 0; // là-haut la griffe est couchée : collier vertical
                double skin = 5.2 * Math.pow(1 - t, 0.68) + 0.75;
                if (row != 9) {                       // collier : deux bords orange qui débordent, un rang gravé au milieu
                    double grow = skin * 1.08 + (row == 0 ? 0.2 : t > 0.5 ? 0.8 : 0.95);
                    if (shape(n, side, grow) > 1) continue;
                    int turn = (int) Math.round(Math.abs(side) + Math.max(0, n) * 0.8);
                    put(x, y, z, TempleBlocks.of(row != 0 ? TempleBlocks.AWAKENED : turn % 3 == 0 ? TempleBlocks.VIOLET : TempleBlocks.CHISELED));
                    continue;
                }
                double shell = shape(n, side, w);
                if (shell <= 1) put(x, y, z, matter(x, y, z, t, n, side, w, shell, best));
            }
        }
    }

    /** Coupe : ventre arrondi et court, dos en arête. Vaut 1 sur la peau. */
    private static double shape(double n, double side, double w) {
        double s = Math.abs(side) / w;
        return n < 0 ? Math.hypot(n / (0.8 * w), s) : s + Math.pow(n / (1.3 * w), 1.55);
    }

    private static BlockState matter(int x, int y, int z, double t, double n, double side, double w, double shell, int step) {
        double grain = hash(x, y, z), len = step * 0.29;
        // La pointe : crying obsidian presque pure.
        if (t > 0.86 || t > 0.8 && grain < (t - 0.8) * 9) return CRY;
        // Réseau de fissures : le bord entre des écailles allongées. Large au creux de la face intérieure et vers la pointe, fin sur le dos.
        double inner = Math.max(0, -n / w), wide = 0.5 + 0.5 * inner;
        double crack = crack(side, n, len);
        if (crack < wide && !(n > 0.72 * w)) return CRY;
        // Lèvre de chaque plaque de corne, plus claire, pour qu'on lise le relief.
        double plate = t * PLATES % 1;
        if (plate < 0.2 && shell > 0.5 || n > 0.72 * w) return TempleBlocks.of(TempleBlocks.VIOLET_ROCK);
        return noise(x, y, z, 4) + (grain - 0.5) * 0.12 > 0.56 ? TempleBlocks.of(TempleBlocks.ROCK) : obsidian();
    }

    /** Distance à la limite la plus proche entre deux écailles (cellules de 4 blocs de large, 7 de long). */
    private static double crack(double side, double n, double len) {
        double u = side / 4.2, v = n / 4.2, k = len / 7;
        int a = (int) Math.floor(u), b = (int) Math.floor(v), c = (int) Math.floor(k);
        double one = 99, two = 99;
        for (int i = a - 1; i <= a + 1; i++) for (int j = b - 1; j <= b + 1; j++) for (int l = c - 1; l <= c + 1; l++) {
            double du = i + hash(i, j, l + 60) - u, dv = j + hash(i, j, l + 160) - v, dk = l + hash(i, j, l + 260) - k, d = Math.sqrt(du * du + dv * dv + dk * dk);
            if (d < one) { two = one; one = d; } else if (d < two) two = d;
        }
        return (two - one) * 4.2;
    }

    private static BlockState obsidian() { return Blocks.OBSIDIAN.defaultBlockState(); }

    /** Un piquant recourbé sur l'arête du dos, au départ de chaque plaque. */
    private void barbs() {
        for (int k = 3; k < PLATES - 1; k++) {
            double t = (k + 0.1) / PLATES;
            int i = (int) (t * STEPS);
            double w = width(t), size = 6.6 * (1 - t) + 1.8;
            for (double s = -1; s <= size; s += 0.2) {
                double up = 1.05 * w + s * 0.86, back = -s * s / size * 0.8;
                double a = r[i] + th[i] * up + tr[i] * back, b = h[i] - tr[i] * up + th[i] * back, fat = Math.max(0.95, 1.7 * (1 - s / size) * (0.5 + 0.5 * (1 - t)) + 0.3);
                double cx = a * S, cz = a * S, cy = F + b;
                for (int x = (int) Math.floor(cx - 2); x <= cx + 2; x++) for (int z = (int) Math.floor(cz - 2); z <= cz + 2; z++) for (int y = (int) Math.floor(cy - 2); y <= cy + 2; y++)
                    if ((x - cx) * (x - cx) + (y - cy) * (y - cy) + (z - cz) * (z - cz) <= fat * fat) {
                        boolean tip = s > size * 0.6;
                        if (tip || !out.containsKey(BlockPos.asLong(x, y, z))) put(x, y, z, tip ? CRY : TempleBlocks.of(TempleBlocks.VIOLET_ROCK));
                    }
            }
        }
    }

    /** Retire ce qui ne touche pas la griffe : rien ne doit flotter. */
    private void loose() {
        java.util.ArrayDeque<Long> next = new java.util.ArrayDeque<>();
        java.util.HashSet<Long> held = new java.util.HashSet<>();
        for (long key : out.keySet()) if (BlockPos.getY(key) <= F && held.add(key)) next.add(key);
        while (!next.isEmpty()) {
            long key = next.poll();
            for (int i = 0; i < 27; i++) {
                long to = BlockPos.offset(key, i % 3 - 1, i / 3 % 3 - 1, i / 9 - 1);
                if (out.containsKey(to) && held.add(to)) next.add(to);
            }
        }
        out.keySet().retainAll(held);
    }

    /** Des chaînes brisées pendent du collier du haut. */
    private void chains() {
        int ring = F + RINGS[1] - 2, i = 0;
        while (h[i] < RINGS[1]) i++;
        for (int k = 0; k < 4; k++) {
            double side = (k < 2 ? -1 : 1) * 5.0, a = r[i] + (k % 2 == 0 ? -2.2 : 1.6);
            int x = (int) Math.round((a + side) * S), z = (int) Math.round((a - side) * S);
            if (!out.containsKey(BlockPos.asLong(x, ring + 1, z)) || out.containsKey(BlockPos.asLong(x, ring, z))) continue;
            for (int q = 0; q < 3 + (k * 5) % 4 && !out.containsKey(BlockPos.asLong(x, ring - q, z)); q++) put(x, ring - q, z, Blocks.CHAIN.defaultBlockState());
        }
    }

    /** Le dallage éclate autour de la base : fissures lumineuses à ras du sol, éclats d'obsidienne et pointes de cristal. */
    private void roots() {
        double base = r[(int) (0.12 * STEPS)];
        for (int x = 28; x <= 62; x++) for (int z = 28; z <= 62; z++) {
            double a = (x + z) * S - base, b = (x - z) * S, d = Math.hypot(a, b), turn = Math.atan2(b, a), grain = hash(x, 21, z);
            if (d > 12 || Math.hypot(x, z) < 55.6) continue;
            double crack = 9;
            for (int k = 0; k < 9; k++) {
                double dir = k * 2 * Math.PI / 9 + 0.35 + Math.sin(d * 0.9 + k * 2.1) * 0.16, gap = Math.abs(Math.IEEEremainder(turn - dir, 2 * Math.PI));
                if (d < 7.5 + hash(k, 5, 9) * 4.5 && gap < 1) crack = Math.min(crack, gap * d);
            }
            if (crack < 0.62) put(x, F, z, CRY);
            else if (d < 6.2 + noise(x, 8, z, 3) * 1.4) put(x, F, z, grain < 0.55 ? obsidian() : TempleBlocks.of(TempleBlocks.ROCK));
            else if (crack < 1.5 && grain < 0.75) put(x, F, z, TempleBlocks.of(TempleBlocks.CRACKED));
            if (d > 6.6 && d < 9.6 && grain > 0.93) put(x, F + 1, z, TempleBlocks.of(hash(x, 22, z) < 0.65 ? TempleBlocks.SPIKES : TempleBlocks.PINK_SPIKES));
        }
        for (int k = 0; k < 5; k++) { // éclats qui sortent du sol, inclinés vers l'extérieur
            double turn = k * 2 * Math.PI / 5 + 0.6, tall = 2 + hash(k, 3, 3) * 2.4;
            for (double s = -1; s <= tall; s += 0.25) {
                double d = 6.4 + s * 0.42, a = base + Math.cos(turn) * d, b = Math.sin(turn) * d;
                int x = (int) Math.round((a + b) * S), z = (int) Math.round((a - b) * S), y = (int) Math.round(F + s);
                put(x, y, z, s > tall - 1.1 ? CRY : obsidian());
                if (s < tall * 0.45) { put(x + 1, y, z, obsidian()); put(x, y, z + 1, TempleBlocks.of(TempleBlocks.ROCK)); }
            }
        }
    }
}
