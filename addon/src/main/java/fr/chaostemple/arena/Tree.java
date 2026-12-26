package fr.chaostemple.arena;

import static fr.chaostemple.arena.TemplePlan.hash;
import static fr.chaostemple.arena.TemplePlan.noise;

import fr.chaostemple.TempleBlocks;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** L'arbre de draconium : tronc tordu sur de grosses racines, branches qui montent puis retombent, feuillage en nappes d'où pendent des lianes. */
public final class Tree {
    private final Map<BlockPos, BlockState> out = new HashMap<>();
    private final int seed;
    private final BlockState wood = TempleBlocks.of(TempleBlocks.LOG), leaves = TempleBlocks.of(TempleBlocks.LEAVES), vines = TempleBlocks.of(TempleBlocks.VINES);

    private Tree(int seed) { this.seed = seed; }

    /** Cases de l'arbre, relatives au sol de son pied. height : 9 à 18. */
    static Map<BlockPos, BlockState> build(int height, int seed) {
        Tree t = new Tree(seed);
        t.trunk(height);
        return t.out;
    }

    private double h(int a, int b) { return hash(seed, a, b); }

    private void ball(double x, double y, double z, double r) {
        int n = (int) Math.ceil(r);
        for (int i = -n; i <= n; i++) for (int j = -n; j <= n; j++) for (int k = -n; k <= n; k++) {
            int bx = (int) Math.round(x) + i, by = (int) Math.round(y) + j, bz = (int) Math.round(z) + k;
            if ((bx - x) * (bx - x) + (by - y) * (by - y) + (bz - z) * (bz - z) <= r * r) out.put(new BlockPos(bx, by, bz), wood);
        }
    }

    private void trunk(int height) {
        double way = h(1, 1) * 6.283, lean = 1.2 + h(2, 1) * 2.2, twist = h(3, 1) * 6.283;
        // Racines : elles s'étalent, plongent puis ressortent un peu.
        int roots = 5 + (int) (h(4, 1) * 3);
        for (int i = 0; i < roots; i++) {
            double a = i * 6.283 / roots + h(i, 2) * 0.7, length = 3 + h(i, 3) * 3.5;
            for (double k = 0; k < length; k += 0.4) ball(Math.cos(a + k * 0.12) * k, 2.4 * Math.exp(-k * 0.75) + (k > 2 ? 0.35 * Math.sin(k * 1.7 + i) : 0), Math.sin(a + k * 0.12) * k, 1.05 - k * 0.11);
        }
        double tx = 0, tz = 0;
        for (double k = 0; k <= height; k += 0.4) {
            double t = k / height, sway = Math.sin(t * 3.4 + twist) - Math.sin(twist);
            tx = Math.cos(way) * lean * t * t * 1.6 + Math.cos(way + 1.6) * sway * 0.9;
            tz = Math.sin(way) * lean * t * t * 1.6 + Math.sin(way + 1.6) * sway * 0.9;
            ball(tx, k, tz, 0.72 + 1.15 * Math.pow(1 - t, 1.8));
        }
        crown(tx, height + 0.6, tz, 3.1 + height * 0.09, 90);
        int boughs = 4 + (int) (h(5, 1) * 3);
        for (int b = 0; b < boughs; b++) {
            double t = 0.42 + 0.46 * (b + h(b, 4) * 0.6) / boughs, a = b * 2.4 + h(b, 5), length = (3.6 + h(b, 6) * 3) * (1.25 - t * 0.5), sway = Math.sin(t * 3.4 + twist) - Math.sin(twist);
            double ox = Math.cos(way) * lean * t * t * 1.6 + Math.cos(way + 1.6) * sway * 0.9, oz = Math.sin(way) * lean * t * t * 1.6 + Math.sin(way + 1.6) * sway * 0.9, ex = 0, ey = 0, ez = 0;
            for (double k = 0; k <= length; k += 0.4) {
                double q = k / length;
                ex = ox + Math.cos(a + q * 0.5) * k;
                ez = oz + Math.sin(a + q * 0.5) * k;
                ey = t * height + Math.sin(q * 1.9) * length * 0.5;
                ball(ex, ey, ez, 0.86 - q * 0.22);
            }
            crown(ex, ey + 0.7, ez, 2.3 + h(b, 7) * 1.5, b);
        }
    }

    /** Une nappe de feuilles : bombée dessus, creuse dessous, bord irrégulier, lianes au pourtour. */
    private void crown(double x, double y, double z, double r, int id) {
        int n = (int) Math.ceil(r) + 1, cx = (int) Math.round(x), cy = (int) Math.round(y), cz = (int) Math.round(z);
        for (int i = -n; i <= n; i++) for (int k = -n; k <= n; k++) {
            double edge = r * (0.78 + 0.42 * noise(i + seed * 3 + id * 17, 5, k + id * 5, 3)), d = Math.hypot(i, k) / edge;
            if (d > 1) continue;
            int top = (int) Math.round(r * 0.55 * Math.sqrt(1 - d * d)), low = d > 0.62 ? -1 : 0;
            for (int j = low; j <= top; j++) {
                if (d > 0.8 && hash(i + id * 31, j, k + seed) < 0.18) continue;
                out.putIfAbsent(new BlockPos(cx + i, cy + j, cz + k), leaves);
            }
            if (d > 0.45 && hash(i + id * 31, 77, k + seed) < 0.24) {
                int length = 1 + (int) (hash(i, id, k + seed) * 4.5);
                BlockPos from = new BlockPos(cx + i, cy + low, cz + k);
                if (out.get(from) != leaves) continue;
                for (int j = 1; j <= length; j++) if (out.putIfAbsent(from.below(j), vines) != null) break;
            }
        }
    }

    /** Pousse plantée par un joueur : seulement si tout le tronc a la place. */
    public static void grow(ServerLevel level, BlockPos foot, RandomSource random) {
        Map<BlockPos, BlockState> tree = build(9 + random.nextInt(5), random.nextInt(100000));
        BlockState wood = TempleBlocks.of(TempleBlocks.LOG);
        for (Map.Entry<BlockPos, BlockState> e : tree.entrySet()) {
            BlockPos p = foot.offset(e.getKey());
            BlockState old = level.getBlockState(p);
            if (e.getValue() == wood && e.getKey().getY() > 2 && Math.hypot(e.getKey().getX(), e.getKey().getZ()) < 3 && !p.equals(foot) && !old.canBeReplaced() && !old.is(TempleBlocks.LEAVES.get()) && !old.is(TempleBlocks.VINES.get())) return;
        }
        level.setBlock(foot, wood, 2);
        tree.forEach((at, state) -> {
            BlockPos p = foot.offset(at);
            BlockState old = level.getBlockState(p);
            if (level.isInWorldBounds(p) && (old.canBeReplaced() || old.is(TempleBlocks.SAPLING.get()) || state == wood && old.is(TempleBlocks.LEAVES.get()))) level.setBlock(p, state, 3);
        });
    }
}
