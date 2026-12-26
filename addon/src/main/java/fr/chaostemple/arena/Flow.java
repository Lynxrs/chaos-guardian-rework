package fr.chaostemple.arena;

import static fr.chaostemple.arena.TemplePlan.*;

import fr.chaostemple.ChaosLiquidBlock;
import fr.chaostemple.TempleBlocks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Tout le chaos liquide de l'île. Chaque nappe est d'abord décrite colonne par colonne (niveau, fond, courant), puis posée d'un bloc :
 * les berges montent toujours au niveau du liquide, une marche entre deux niveaux devient une chute, et rien ne s'arrête dans le vide.
 */
final class Flow {
    /** Une nappe : ses colonnes, et sa couleur, la même d'un bout à l'autre. */
    private static final class Body {
        final Map<Long, Cell> cells = new HashMap<>();
        boolean warm;

        void put(int x, int z, Cell c) { cells.put(key(x, z), c); }
        Cell get(int x, int z) { return cells.get(key(x, z)); }
    }

    /** Niveau de la surface, épaisseur, courant (0 à 8), et hauteur d'où tombe une chute sur cette colonne, ou NONE. */
    private record Cell(int level, int depth, int flow, int from, int fall) {}

    /** Un bassin d'île suspendue : centre, direction du déversoir, distance du bord, point d'arrivée. */
    private record Spill(int x, int y, int z, double fx, double fz, int edge, Body below) {}

    private static final int NONE = Integer.MIN_VALUE;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    /** Niveau de la mer de chaos au fond du gouffre, et des lacs de canyon. */
    static final int SEA = -10, LAKE = -2;

    private static List<Body> bodies;
    private static List<Spill> spills;
    private static Set<Long> wet;

    private Flow() {}

    private static long key(int x, int z) { return (long) x << 32 | z & 0xFFFFFFFFL; }
    private static int keyX(long k) { return (int) (k >> 32); }
    private static int keyZ(long k) { return (int) k; }

    private static synchronized void ready() {
        if (bodies != null) return;
        List<Body> all = new ArrayList<>();
        List<Spill> out = new ArrayList<>();
        Set<Long> taken = new HashSet<>();
        for (int i = 0; i < 8; i += 2) add(all, taken, river(Terrain.PEAKS.get(i), i));
        for (double[] s : SkyIslands.springs()) {
            Spill spill = spill(s, taken);
            if (spill == null) continue;
            out.add(spill);
            add(all, taken, spill.below);
        }
        for (Body b : lakes(taken)) add(all, taken, b);
        spills = out;
        wet = taken;
        bodies = all;
    }

    private static void add(List<Body> all, Set<Long> taken, Body b) {
        if (b == null || b.cells.isEmpty()) return;
        all.add(b);
        for (long k : b.cells.keySet()) for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) taken.add(key(keyX(k) + x, keyZ(k) + z));
    }

    /** Vrai s'il y a du liquide à moins de reach blocs : on ne bâtit et on ne plante rien là. */
    static boolean near(double x, double z, int reach) {
        ready();
        int cx = (int) Math.round(x), cz = (int) Math.round(z);
        for (int a = -reach; a <= reach; a += reach > 2 ? 2 : 1) for (int b = -reach; b <= reach; b += reach > 2 ? 2 : 1) if (wet.contains(key(cx + a, cz + b))) return true;
        return false;
    }

    // ------------------------------------------------------------------ rivières

    private static boolean clear(double x, double z, double margin) {
        if (Math.min(Math.abs(x), Math.abs(z)) < 13 + margin || Math.hypot(x, z) < 129 + margin || OuterWorks.nearSite(x, z, 8 + margin) || OuterWorks.nearSkeleton(x, z, 7 + margin)) return false;
        for (int[] g : OuterWorks.graveyards()) if (Math.hypot(g[0] - x, g[2] - z) < 8 + margin) return false;
        return true;
    }

    /** Naît sous le croc d'un sommet, descend par paliers et chutes, et finit dans un lac. */
    private static Body river(Terrain.Peak p, int id) {
        double r = Math.hypot(p.x(), p.z()), inward = Math.atan2(-p.z(), -p.x()), best = -1e9;
        List<double[]> path = List.of();
        for (int k = -14; k <= 14; k++) {
            List<double[]> tried = descend(p.x(), p.z(), inward + k * 0.11, inward, id);
            double score = 0, level = 999;
            int length = 0;
            for (double[] q : tried) {
                int at = Terrain.at(q[0], q[1]);
                level = Math.min(level, at);
                score += 1 - Math.max(0, at - level) * 0.6;
                length++;
            }
            if (length > 10 && score > best) { best = score; path = tried; }
        }
        if (path.size() < 12) return null;
        // Paliers de trois blocs : des bassins calmes et de vraies chutes, pas une pente d'escaliers.
        int n = path.size();
        int[] level = new int[n];
        int low = 999;
        for (int i = 0; i < n; i++) {
            low = Math.min(low, Terrain.at(path.get(i)[0], path.get(i)[1]));
            level[i] = Math.min(i == 0 ? 999 : level[i - 1], Math.floorDiv(low, 3) * 3);
        }
        Body b = new Body();
        b.warm = Skin.warm((int) path.get(n - 1)[0], (int) path.get(n - 1)[1]);
        Map<Long, Double> near = new HashMap<>();
        for (int i = 0; i < n; i++) {
            double[] q = path.get(i), before = path.get(Math.max(0, i - 2)), after = path.get(Math.min(n - 1, i + 2));
            double wide = 1.5 + Math.min(1.3, i * 0.035) + 0.5 * Math.sin(i * 0.45 + id);
            int flow = ChaosLiquidBlock.flow(after[0] - before[0], after[1] - before[1]);
            for (int x = (int) Math.floor(q[0] - 4); x <= q[0] + 4; x++) for (int z = (int) Math.floor(q[1] - 4); z <= q[1] + 4; z++) {
                double d = Math.hypot(x - q[0], z - q[1]);
                if (d > wide || d >= near.getOrDefault(key(x, z), 99.0)) continue;
                near.put(key(x, z), d);
                b.put(x, z, new Cell(level[i], d < wide * 0.55 ? 2 : 1, flow, NONE, 0));
            }
        }
        double[] end = path.get(n - 1);
        pool(b, end[0], end[1], 5.6, level[n - 1], id);
        return b;
    }

    /** Lac au contour irrégulier, plus profond au milieu. Ne relève jamais une colonne déjà plus haute. */
    private static void pool(Body b, double cx, double cz, double size, int level, int id) {
        for (int x = (int) (cx - size - 2); x <= cx + size + 2; x++) for (int z = (int) (cz - size - 2); z <= cz + size + 2; z++) {
            double d = Math.hypot(x - cx, z - cz) / (size * (0.72 + 0.5 * noise(x, 900 + id, z, 4)));
            Cell old = b.get(x, z);
            if (d > 1) continue;
            b.put(x, z, new Cell(level, 1 + (int) (3.4 * (1 - d * d)), old == null || d < 0.6 ? 0 : old.flow, NONE, 0));
        }
    }

    /** Trace d'une descente : à chaque pas, la direction la plus basse trois pas plus loin, sans jamais s'éloigner de l'arène. */
    private static List<double[]> descend(double x, double z, double heading, double inward, int id) {
        List<double[]> out = new ArrayList<>();
        x += Math.cos(heading) * 13;
        z += Math.sin(heading) * 13;
        int sound = 0;
        for (int step = 0; step < 170; step++) {
            if (!clear(x, z, 3) || Terrain.at(x, z) < 4) break;
            out.add(new double[]{x, z});
            if (clear(x, z, 8) && Terrain.at(x, z) < 26) sound = out.size();
            double best = 1e9, turn = heading;
            for (int k = -4; k <= 4; k++) {
                double b = heading + k * 0.2, off = Math.abs(Math.atan2(Math.sin(b - inward), Math.cos(b - inward)));
                if (off > 1.5) continue;
                double bx = x + Math.cos(b) * 4, bz = z + Math.sin(b) * 4;
                boolean back = false;                              // jamais de boucle : elle ne repasse pas près de son propre lit
                for (int i = 0; i < out.size() - 9; i++) back |= Math.hypot(out.get(i)[0] - bx, out.get(i)[1] - bz) < 7;
                if (back) continue;
                double score = Terrain.at(x + Math.cos(b) * 3, z + Math.sin(b) * 3) + Math.abs(k) * 0.35 + off * 0.8 + hash(step / 6, id, k) * 1.2;
                if (score < best) { best = score; turn = b; }
            }
            heading = best > 1e8 ? inward : turn;
            x += Math.cos(heading);
            z += Math.sin(heading);
        }
        return sound > 0 ? new ArrayList<>(out.subList(0, sound)) : List.of();
    }

    // ------------------------------------------------------------------ îles suspendues

    /** Choisit de quel côté l'île déborde : là où la chute arrive sur du terrain libre, le plus possible face à l'arène. */
    private static Spill spill(double[] s, Set<Long> taken) {
        int ox = (int) s[0], oy = (int) s[1], oz = (int) s[2];
        double inward = Math.atan2(-oz, -ox), best = 1e9;
        Spill found = null;
        for (int margin = 5; margin > 0 && found == null; margin -= 2) for (int k = 0; k < 48; k++) {
            double a = inward + (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2) * Math.PI / 24, fx = Math.cos(a), fz = Math.sin(a);
            int edge = SkyIslands.edge(s, fx, fz);
            double lx = ox + fx * (edge + 1), lz = oz + fz * (edge + 1);
            if (!clear(lx, lz, margin) || SkyIslands.under(s, lx, lz, margin)) continue;
            int low = 999, high = -999;
            boolean busy = false;
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) if (Math.hypot(x, z) < 6.3) {
                int g = Terrain.at(lx + x, lz + z);
                low = Math.min(low, g);
                high = Math.max(high, g);
                busy |= taken.contains(key((int) lx + x, (int) lz + z));
            }
            if (busy || low < 3 || low > 44 || Math.hypot(lx, lz) > Terrain.coast((int) lx, (int) lz) - 16) continue;
            double score = (k + 1) / 2 * 0.6 + (high - low);
            if (score >= best) continue;
            best = score;
            Body b = new Body();
            b.warm = Skin.warm(ox, oz);
            pool(b, lx, lz, margin == 5 ? 5.4 : 4.2, low, ox);
            for (int w = -1; w <= 1; w++) {
                int x = (int) Math.round(ox + fx * (edge + 1) - fz * w), z = (int) Math.round(oz + fz * (edge + 1) + fx * w);
                b.put(x, z, new Cell(low, 3, 0, oy, ChaosLiquidBlock.flow(fx, fz)));
            }
            found = new Spill(ox, oy, oz, fx, fz, edge, b);
        }
        if (found != null) return found;
        Body dry = new Body();                                 // aucun endroit libre dessous : un simple bassin, sans déversoir
        dry.warm = Skin.warm(ox, oz);
        return new Spill(ox, oy, oz, 1, 0, 0, dry);
    }

    // ------------------------------------------------------------------ lacs

    /** Au fond des canyons et des creux : un niveau unique, donc de vrais lacs. Une cuvette ouverte sur le vide reste sèche. */
    private static List<Body> lakes(Set<Long> taken) {
        List<Body> out = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (int x = -Terrain.RADIUS + 2; x < Terrain.RADIUS - 1; x++) for (int z = -Terrain.RADIUS + 2; z < Terrain.RADIUS - 1; z++) {
            if (Math.hypot(x, z) < 124 || Terrain.at(x, z) >= LAKE || !seen.add(key(x, z))) continue;
            Body b = new Body();
            ArrayDeque<Long> next = new ArrayDeque<>();
            next.add(key(x, z));
            boolean open = false;
            while (!next.isEmpty()) {
                long k = next.poll();
                int px = keyX(k), pz = keyZ(k);
                double r = Math.hypot(px, pz);
                if (r < 125 || r > Terrain.coast(px, pz) - 5 || Math.min(Math.abs(px), Math.abs(pz)) < 9 || taken.contains(k)) { open = true; continue; }
                b.put(px, pz, new Cell(LAKE, LAKE - Terrain.at(px, pz), 0, NONE, 0));
                for (int[] d : SIDES) if (Terrain.at(px + d[0], pz + d[1]) < LAKE && seen.add(key(px + d[0], pz + d[1]))) next.add(key(px + d[0], pz + d[1]));
            }
            if (b.cells.size() < 14 || open && b.cells.size() < 40) continue;
            b.warm = Skin.warm(x, z);
            out.add(b);
        }
        return out;
    }

    // ------------------------------------------------------------------ pose

    static BlockState liquid(boolean warm, int flow, boolean falling) {
        return TempleBlocks.of(warm ? TempleBlocks.MOLTEN : TempleBlocks.LIQUID).setValue(ChaosLiquidBlock.FLOW, flow).setValue(ChaosLiquidBlock.FALLING, falling);
    }

    static void build(TemplePlan plan) {
        ready();
        for (Spill s : spills) basin(plan, s);
        for (Body b : bodies) lay(plan, b);
        sea(plan);
    }

    private static boolean full(BlockState s) {
        return s != null && s.canOcclude() && !(s.getBlock() instanceof net.minecraft.world.level.block.StairBlock) && !(s.getBlock() instanceof net.minecraft.world.level.block.SlabBlock) && !(s.getBlock() instanceof net.minecraft.world.level.block.WallBlock);
    }

    /** Rend une case de berge pleine, sans toucher à ce qui l'est déjà. */
    private static void bank(TemplePlan plan, int x, int y, int z, int ground) {
        BlockState s = plan.get(x, y, z);
        if (s == null ? y > ground : !full(s)) plan.set(x, y, z, shore(x, y, z));
    }

    /** Pierre de berge : la roche du lieu, tachée là où le liquide la touche. */
    private static BlockState shore(int x, int y, int z) {
        double h = hash(x, y + 60, z);
        return h < 0.22 ? TempleBlocks.of(TempleBlocks.INFECTED) : h < 0.34 ? TempleBlocks.of(TempleBlocks.CORRUPTED) : Terrain.rock(x, y, z);
    }

    private static void lay(TemplePlan plan, Body b) {
        for (Map.Entry<Long, Cell> e : b.cells.entrySet()) {
            int x = keyX(e.getKey()), z = keyZ(e.getKey()), ground = Terrain.at(x, z);
            Cell c = e.getValue();
            int top = c.level, way = c.flow;
            for (int[] d : SIDES) {
                Cell up = b.get(x + d[0], z + d[1]);
                if (up != null && up.level > top) { top = up.level; way = ChaosLiquidBlock.flow(-d[0], -d[1]); }
            }
            if (c.from != NONE) { top = c.from; way = c.fall; }
            for (int y = c.level - c.depth + 1; y <= c.level; y++) plan.set(x, y, z, liquid(b.warm, c.flow, false));
            for (int y = c.level + 1; y <= top; y++) plan.set(x, y, z, liquid(b.warm, way, true));
            for (int y = top + 1; y <= Math.max(top, Math.min(ground, top + 14)) + 3; y++) plan.set(x, y, z, AIR);
            for (int y = c.level - c.depth; y > Math.min(ground, c.level - c.depth - 1); y--) plan.set(x, y, z, Terrain.rock(x, y, z));
            for (int[] d : SIDES) { // le lit d'un palier haut sert de berge au palier du dessous
                Cell low = b.get(x + d[0], z + d[1]);
                if (low != null) for (int y = c.level - c.depth; y > low.level - low.depth; y--) bank(plan, x, y, z, ground);
            }
            for (int a = -1; a <= 1; a++) for (int q = -1; q <= 1; q++) {
                int px = x + a, pz = z + q;
                if (b.get(px, pz) != null) continue;
                int land = Terrain.at(px, pz);
                for (int y = Math.min(land, c.level - c.depth + 1); y <= c.level; y++) bank(plan, px, y, pz, land);
            }
        }
        // Un peu de vie au bord de l'eau.
        for (long k : b.cells.keySet()) for (int[] d : SIDES) {
            int x = keyX(k) + d[0], z = keyZ(k) + d[1], y = b.cells.get(k).level;
            if (b.get(x, z) != null || !full(plan.get(x, y, z)) && !(plan.get(x, y, z) == null && Terrain.at(x, z) == y)) continue;
            double h = hash(x, 62, z);
            BlockState over = plan.get(x, y + 1, z);
            if (over != null && !over.isAir() || over == null && Terrain.at(x, z) > y || h > 0.3) continue;
            plan.set(x, y, z, TempleBlocks.of(TempleBlocks.MOSS));
            plan.set(x, y + 1, z, TempleBlocks.of(h < 0.05 ? TempleBlocks.BLOOM : h < 0.24 ? TempleBlocks.SPROUTS : b.warm ? TempleBlocks.ORANGE_SPIKES : TempleBlocks.SPIKES));
        }
    }

    /** Le bassin d'une île, son déversoir et le départ de la chute. */
    private static void basin(TemplePlan plan, Spill s) {
        boolean warm = s.below.warm;
        Map<Long, Integer> cells = new HashMap<>();
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            double r = Math.hypot(x, z) + (noise(s.x + x, 86, s.z + z, 3) - 0.5) * 1.8;
            if (r < 4.4) cells.put(key(s.x + x, s.z + z), r < 2.6 ? 2 : 1);
        }
        for (double d = 2; d <= s.edge; d += 0.25) for (int w = -1; w <= 1; w++) cells.putIfAbsent(key((int) Math.round(s.x + s.fx * d - s.fz * w), (int) Math.round(s.z + s.fz * d + s.fx * w)), 1);
        int flow = ChaosLiquidBlock.flow(s.fx, s.fz);
        for (Map.Entry<Long, Integer> e : cells.entrySet()) {
            int x = keyX(e.getKey()), z = keyZ(e.getKey()), deep = e.getValue();
            for (int k = 1; k <= 6; k++) plan.set(x, s.y + k, z, AIR);
            for (int k = 0; k < deep; k++) plan.set(x, s.y - k, z, liquid(warm, deep == 2 ? 0 : flow, false));
            for (int k = deep; k < deep + 2; k++) if (!full(plan.get(x, s.y - k, z))) plan.set(x, s.y - k, z, Terrain.rock(x, s.y - k, z));
            for (int[] d : SIDES) {
                int px = x + d[0], pz = z + d[1];
                if (cells.containsKey(key(px, pz)) || s.below.get(px, pz) != null && s.below.get(px, pz).from == s.y) continue;
                for (int k = 0; k <= deep; k++) if (!full(plan.get(px, s.y - k, pz))) plan.set(px, s.y - k, pz, k == 0 && hash(px, 63, pz) < 0.4 ? TempleBlocks.of(TempleBlocks.MOSS) : Terrain.rock(px, s.y - k, pz));
            }
        }
    }

    /** Au fond du gouffre, une mer de chaos qui tourne lentement autour du sanctuaire. */
    private static void sea(TemplePlan plan) {
        for (int x = -126; x <= 126; x++) for (int z = -126; z <= 126; z++) {
            double r = Math.hypot(x, z);
            if (r < 106 || r > 125 || floorAt(x, z) != NO_FLOOR || Terrain.at(x, z) >= SEA) continue;
            int ground = Terrain.at(x, z), flow = ChaosLiquidBlock.flow(-z, x);
            for (int y = ground + 1; y <= SEA; y++) if (!full(plan.get(x, y, z))) plan.set(x, y, z, liquid(false, flow, false));
            for (int[] d : SIDES) {
                int px = x + d[0], pz = z + d[1];
                boolean paved = floorAt(px, pz) != NO_FLOOR;
                if (!paved && Terrain.at(px, pz) < SEA && Math.hypot(px, pz) <= 125) continue;
                for (int y = ground + 1; y <= SEA; y++) if (!full(plan.get(px, y, pz))) plan.set(px, y, pz, Terrain.rock(px, y, pz));
            }
        }
    }
}
