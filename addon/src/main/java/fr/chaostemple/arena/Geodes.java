package fr.chaostemple.arena;

import fr.chaostemple.TempleBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.ArrayList;
import java.util.List;

import static fr.chaostemple.arena.TemplePlan.*;

/**
 * Gerbes de cristaux dans les collines et sur les montagnes, loin de la cour. Chaque quartier a sa couleur, les prismes penchent
 * dans le sens de la pente, et des fissures de cristal courent dans la pierre autour du pied.
 */
final class Geodes {
    /** Une couleur : prisme, pointe plus claire, seconde teinte pour un prisme sur quatre, petites pointes au sol. */
    private record Tint(DeferredBlock<Block> body, DeferredBlock<Block> tip, DeferredBlock<Block> other, DeferredBlock<Block> spikes) {}

    private static final Tint[] TINTS = {
            new Tint(TempleBlocks.VIOLET, TempleBlocks.PINK, TempleBlocks.PINK, TempleBlocks.SPIKES),
            new Tint(TempleBlocks.ORANGE, TempleBlocks.YELLOW, TempleBlocks.RED, TempleBlocks.ORANGE_SPIKES),
            new Tint(TempleBlocks.PINK, TempleBlocks.PINK, TempleBlocks.VIOLET, TempleBlocks.PINK_SPIKES),
            new Tint(TempleBlocks.VIOLET, TempleBlocks.PINK, TempleBlocks.VIOLET, TempleBlocks.SPIKES),
            new Tint(TempleBlocks.RED, TempleBlocks.ORANGE, TempleBlocks.ORANGE, TempleBlocks.RED_SPIKES),
            new Tint(TempleBlocks.YELLOW, TempleBlocks.YELLOW, TempleBlocks.ORANGE, TempleBlocks.YELLOW_SPIKES)};
    /** Couleur des douze quartiers, dans le sens des aiguilles d'une montre. */
    private static final int[] QUARTERS = {0, 1, 3, 2, 0, 1, 3, 4, 0, 2, 1, 5};

    private record Spot(int x, int z, double size) {}

    private final TemplePlan plan;
    private final List<Spot> spots = new ArrayList<>();

    private Geodes(TemplePlan plan) { this.plan = plan; }

    static void build(TemplePlan plan) {
        Geodes g = new Geodes(plan);
        // Les géants d'abord, un pour deux quartiers ; puis des gerbes moyennes et petites là où il reste de la place.
        for (int i = 0; i < 6; i++) for (int k = 0; k < 30; k++) {
            double a = (i + 0.5 + (hash(i, k, 801) - 0.5) * 0.7) * Math.PI / 3;
            if (g.grow(a, 192 + hash(i, k, 802) * 42, 1, i * 31 + k)) break;
        }
        for (int i = 0; i < 210; i++) {
            double big = hash(i, 3, 811);
            g.grow(hash(i, 1, 811) * 2 * Math.PI, 126 + Math.sqrt(hash(i, 2, 811)) * 116, big > 0.78 ? 0.6 : big > 0.35 ? 0.4 : 0.24, i + 1000);
        }
    }

    /** @return faux si l'endroit est pris, trop près d'une allée, du bord ou d'une construction */
    private boolean grow(double a, double r, double size, int seed) {
        int cx = (int) Math.round(Math.sin(a) * r), cz = (int) Math.round(Math.cos(a) * r), y = Terrain.at(cx, cz), wide = 3 + (int) (size * 5);
        if (Math.min(Math.abs(cx), Math.abs(cz)) < 13 + wide || r > Terrain.coast(cx, cz) - 5 - wide || y < 3 || y > 88) return false;
        if (OuterWorks.nearSkeleton(cx, cz, 10 + wide) || OuterWorks.nearSite(cx, cz, 9 + wide) || Flow.near(cx, cz, wide + 2)) return false;
        for (Spot s : spots) if (Math.hypot(s.x - cx, s.z - cz) < 13 + 20 * (s.size + size) / 1.4) return false;
        for (int x = -wide; x <= wide; x++) for (int z = -wide; z <= wide; z++) for (int k = 1; k < 5 + size * 9; k += 2)
            if (!free(cx + x, Math.max(y, Terrain.at(cx + x, cz + z)) + k, cz + z)) return false;
        spots.add(new Spot(cx, cz, size));

        int quarter = Math.floorMod((int) (a / (Math.PI / 6)), 12);
        Tint tint = TINTS[hash(seed, 4, 812) < 0.82 ? QUARTERS[quarter] : (int) (hash(seed, 5, 812) * TINTS.length)];
        // Pente : le grand prisme s'écarte de la montagne.
        double sx = Terrain.at(cx - 4, cz) - Terrain.at(cx + 4, cz), sz = Terrain.at(cx, cz - 4) - Terrain.at(cx, cz + 4), steep = Math.hypot(sx, sz);
        double lean = steep < 1 ? hash(seed, 6, 812) * 2 * Math.PI : Math.atan2(sz, sx), tall = 5 + size * 17 + hash(seed, 7, 812) * size * 5, girth = 0.9 + size * 1.9;
        ground(cx, cz, 3 + size * 6, tint, seed);
        prism(cx, y - 3, cz, lean, 0.12 + Math.min(0.22, steep * 0.015), tall + 3, girth, tint.body, tint.tip, seed);
        int around = 4 + (int) (size * 4);
        for (int k = 0; k < around; k++) {
            double turn = lean + (k + 0.5 + (hash(seed, k, 813) - 0.5) * 0.7) * 2 * Math.PI / around, d = girth * (0.8 + hash(seed, k, 814) * 0.9);
            double x = cx + Math.cos(turn) * d, z = cz + Math.sin(turn) * d, length = tall * (0.28 + hash(seed, k, 815) * 0.42);
            boolean odd = k % 4 == 1;
            prism(x, Terrain.at(x, z) - 2, z, turn, 0.28 + hash(seed, k, 816) * 0.42, length + 2, girth * (0.42 + hash(seed, k, 817) * 0.24), odd ? tint.other : tint.body, odd ? tint.other : tint.tip, seed * 7 + k);
        }
        return true;
    }

    private boolean free(int x, int y, int z) {
        BlockState s = plan.get(x, y, z);
        return s == null || s.isAir() || s.getBlock() instanceof LightBlock || !s.canOcclude() && s.getBlock().defaultBlockState().is(TempleBlocks.SPIKES.get());
    }

    private void put(int x, int y, int z, DeferredBlock<Block> block) { put(x, y, z, TempleBlocks.of(block)); }

    private void put(int x, int y, int z, BlockState s) {
        plan.set(x, y, z, s);
        plan.raw.add(BlockPos.asLong(x, y, z));
    }

    /** Prisme à six pans, penché, droit sur les deux tiers puis taillé en pointe. */
    private void prism(double x0, double y0, double z0, double turn, double tilt, double length, double girth, DeferredBlock<Block> body, DeferredBlock<Block> tip, int seed) {
        double dx = Math.cos(turn) * Math.sin(tilt), dy = Math.cos(tilt), dz = Math.sin(turn) * Math.sin(tilt);
        // Deux axes en travers du prisme.
        double ux = -Math.sin(turn), uz = Math.cos(turn), vx = Math.cos(turn) * Math.cos(tilt), vy = -Math.sin(tilt), vz = Math.sin(turn) * Math.cos(tilt), roll = hash(seed, 1, 818) * Math.PI / 3;
        double reach = length * Math.sin(tilt) + girth + 1;
        for (int x = (int) Math.floor(x0 - reach); x <= x0 + reach; x++) for (int z = (int) Math.floor(z0 - reach); z <= z0 + reach; z++) for (int y = (int) Math.floor(y0 - girth); y <= y0 + length + 1; y++) {
            double px = x - x0, py = y - y0, pz = z - z0, k = px * dx + py * dy + pz * dz;
            if (k < 0 || k > length || y > 128) continue;
            double u = px * ux + pz * uz, v = px * vx + py * vy + pz * vz, far = Math.hypot(u, v), angle = Math.atan2(v, u) + roll;
            double facet = far * Math.cos(Math.IEEEremainder(angle, Math.PI / 3)), t = k / length;
            if (facet > girth * (t < 0.74 ? 1 : (1 - t) / 0.26) + 0.32) continue;
            if (!free(x, y, z) && !ours(x, y, z)) continue;
            // Le pied sort de la roche sombre ; la pointe est plus claire.
            double grain = hash(x, y, z);
            if (t < 0.2 && grain < 0.75 - t * 3.6) put(x, y, z, TempleBlocks.VIOLET_ROCK);
            else put(x, y, z, t > 0.88 || t > 0.76 && grain < (t - 0.76) * 6 ? tip : body);
        }
    }

    private boolean ours(int x, int y, int z) { return plan.raw.contains(BlockPos.asLong(x, y, z)); }

    /** Sol rongé autour du pied, fissures de cristal qui s'en éloignent, et petites pointes. */
    private void ground(int cx, int cz, double reach, Tint tint, int seed) {
        int span = (int) Math.ceil(reach * 1.7), arms = 5 + (int) (reach / 4);
        for (int x = -span; x <= span; x++) for (int z = -span; z <= span; z++) {
            double d = Math.hypot(x, z), edge = reach * (0.55 + noise(cx + x, 820, cz + z, 4) * 0.75);
            int px = cx + x, pz = cz + z, y = Terrain.at(px, pz);
            if (plan.get(px, y, pz) != null || Math.hypot(px, pz) > Terrain.coast(px, pz) - 2) continue;
            double crack = 9, turn = Math.atan2(z, x);
            for (int k = 0; k < arms; k++) {
                double dir = (k + hash(seed, k, 821) * 0.7) * 2 * Math.PI / arms + Math.sin(d * 0.55 + k * 1.9) * 0.22, gap = Math.abs(Math.IEEEremainder(turn - dir, 2 * Math.PI));
                if (gap < 1.2 && d < reach * (0.9 + hash(seed, k, 822) * 0.8)) crack = Math.min(crack, gap * d);
            }
            double grain = hash(px, 823, pz);
            BlockState now = crack < 0.6 && d > 1.5 ? TempleBlocks.of(tint.body) : d < edge * 0.62 ? TempleBlocks.of(TempleBlocks.VIOLET_ROCK) : d < edge * 0.9 ? TempleBlocks.of(TempleBlocks.CORRUPTED) : d < edge * 1.15 || crack < 1.6 && grain < 0.6 ? TempleBlocks.of(TempleBlocks.INFECTED) : null;
            if (now == null) continue;
            // Sur une pente raide, le flanc de la marche prend aussi la couleur.
            int down = Math.min(Math.min(Terrain.at(px + 1, pz), Terrain.at(px - 1, pz)), Math.min(Terrain.at(px, pz + 1), Terrain.at(px, pz - 1)));
            for (int k = 0; k <= Math.min(1, Math.max(0, y - down - 1)); k++) if (plan.get(px, y - k, pz) == null) put(px, y - k, pz, now);
            if (d > reach * 0.3 && d < reach * 1.3 && grain > 0.9 && free(px, y + 1, pz)) put(px, y + 1, pz, tint.spikes);
        }
    }
}
