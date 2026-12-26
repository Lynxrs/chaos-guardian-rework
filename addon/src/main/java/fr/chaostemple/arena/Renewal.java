package fr.chaostemple.arena;

import static fr.chaostemple.arena.TemplePlan.*;

import fr.chaostemple.ChaosLiquidBlock;
import fr.chaostemple.TempleBlocks;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WallSide;

/** Grandes portes, chaussées des quatre sorties, grotte cachée, débris, et la dernière passe : plus rien ne flotte, tout se connecte. */
final class Renewal {
    private static final int[][] DIRS = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
    /** Coffres de l'île : position et table de butin. */
    static final Map<Long, String> CHESTS = new HashMap<>();

    private Renewal() {}

    private static void put(TemplePlan plan, int g, int along, int across, int y, BlockState s) {
        plan.set(DIRS[g][0] * along - DIRS[g][1] * across, y, DIRS[g][1] * along + DIRS[g][0] * across, s);
    }

    private static BlockState get(TemplePlan plan, int g, int along, int across, int y) {
        return plan.get(DIRS[g][0] * along - DIRS[g][1] * across, y, DIRS[g][1] * along + DIRS[g][0] * across);
    }

    // ------------------------------------------------------------------ portes

    /** Arc brisé : demi-largeur du passage à cette hauteur, moins de 0 au-dessus de la pointe. */
    private static double arch(double w, double spring, double y) {
        if (y <= spring) return w;
        double k = 0.75 * w, radius = 1.75 * w, up = y - spring;
        return up >= radius ? -1 : Math.sqrt(radius * radius - up * up) - k;
    }

    /**
     * Portail : deux tours à flèche, trois arcs emboîtés, un pignon à rosace et deux cornes qui se referment au-dessus.
     * @param size 1 pour les portes du sanctuaire, moins pour celles de la cité
     */
    static void gate(TemplePlan plan, int g, int along, int base, double size) {
        int reach = (int) Math.ceil(20 * size), high = (int) Math.ceil(48 * size), deep = (int) Math.ceil(7 * size);
        double w = 6.6, spring = 8.5;
        for (int da = -deep; da <= deep; da++) for (int c = -reach; c <= reach; c++) for (int y = size < 1 ? -5 : 1; y <= high; y++) {
            double u = da / size, v = Math.abs(c) / size, h = y / size;
            double inner = arch(w, spring, h);
            BlockState s = null;
            boolean open = v <= inner && Math.abs(u) <= 7 && y >= 1;
            if (open) { put(plan, g, along + da, c, base + y, AIR); continue; }
            int x = DIRS[g][0] * (along + da) - DIRS[g][1] * c, z = DIRS[g][1] * (along + da) + DIRS[g][0] * c;
            // Corps entre les tours : chaque face recule d'un cran, un arc plus large à chaque fois.
            double face = Math.abs(u), order = face > 3.4 ? 9 : face > 2.4 ? 2.4 : face > 1.4 ? 1.2 : 0;
            if (v <= 9.4 && order < 9 && h <= 24 && h > 0) {
                double hole = arch(w + order, spring, h);
                if (v > hole) {
                    double ring = arch(w + order + 1.3, spring, h);
                    boolean stone = v <= ring;
                    int wedge = (int) Math.floor(Math.atan2(Math.max(0, h - spring + 3), v + 2) * 9 + (h < spring ? h * 0.5 : 0));
                    s = stone ? (order > 2 ? (wedge % 2 == 0 ? CARVED : TRIM) : order > 1 ? BRONZE : (wedge % 2 == 0 ? TRIM : brick(x, y, z)))
                            : h > 22.6 ? TRIM : h > 20.9 && h < 22 && order > 2 ? (Math.floorMod(c, 3) == 0 ? CARVED : brick(x, y, z)) : brick(x, y, z);
                }
            }
            // Pignon et rosace.
            if (s == null && h > 24 && h < 36.5 && face <= 1.5) {
                // Rosace symétrique, dessinée en blocs entiers autour d'un moyeu allumé.
                int up = y - (int) Math.round(28 * size), wing = Math.abs(c), rise = Math.abs(up);
                double edge = (37 - h) * 0.78, rose = Math.hypot(wing, rise) / size;
                boolean spoke = wing == 0 || rise == 0 || wing == rise;
                if (v <= edge) s = rose < 0.8 ? (face < 0.6 ? LIGHT : GLASS) : rose < 1.9 && !(wing == rise && size < 1) ? BRONZE : rose < 3.7 ? (spoke ? CARVED : face < 0.6 ? GLASS : null) : rose < 4.8 ? TRIM : v > edge - 1.4 ? BRONZE : brick(x, y, z);
                else if (v <= edge + 1.2 && Math.floorMod(y, 3) == 0 && face < 0.6) s = CARVED;
            }
            // Tours.
            double tv = Math.abs(v - 13), tu = face;
            if (s == null && h > -8) {
                double half = h <= 1.2 ? 6.4 : h <= 4 ? 5.6 : h <= 21 ? 4.3 : h <= 23 ? 5 : h <= 25 ? 5.7 : -1;
                double m = Math.max(tu, tv), sum = tu + tv;
                if (half > 0 && m <= half && sum <= half * 1.62) {
                    boolean skin = m > half - 1.1 || sum > half * 1.62 - 1.2, axis = Math.min(tu, tv) < 0.55 && m > half - 1.1, pillar = sum > half * 1.62 - 1.3 && Math.min(tu, tv) > 1.4;
                    boolean slit = h > 6.5 && h < 19;
                    s = h > 23.9 && h <= 25 ? (skin && Math.floorMod(x + z, 3) == 0 ? CARVED : TRIM) : h > 11.6 && h < 13 || h > 4 && h < 5.1 && skin || h > 1.2 && h < 2.2 ? TRIM
                            : axis && slit && !(h > 11 && h < 13.5) ? GLASS : !skin && Math.min(tu, tv) < 0.55 && slit ? LIGHT
                            : axis && (h >= 19 && h < 20.2 || h > 5.4 && h <= 6.5) ? CARVED
                            : pillar && h > 4 && h < 23 ? basalt(Direction.Axis.Y) : h > 21 ? (skin && Math.floorMod(x - z, 2) == 0 ? CARVED : brick(x, y, z)) : brick(x, y, z);
                } else if (h > 25 && h <= 27 && m <= 5.7 && m > 4.6 && sum <= 9.3 && Math.floorMod(c + da, 4) < 2) s = brick(x, y, z);
                else if (h > 25) { // flèche à huit pans, striée, et sa pointe de cristal
                    double r = (43.5 - h) * 0.245, round = Math.max(m, sum * 0.74);
                    if (h <= 43.5 && round <= r + 0.35) s = Math.floorMod((int) Math.floor(h), 6) == 0 ? BRONZE : tu < 0.6 || tv < 0.6 ? slate(x, y, z) : brick(x, y, z);
                    else if (h > 41 && h <= 48.5 && tu + tv < Math.min(1.5, (49.5 - h) * 0.22) / size + 0.01) s = GLASS;
                    // Clochetons aux quatre coins.
                    double q = Math.hypot(tu - 4.1, tv - 4.1);
                    if (s == null && h <= 32 && q <= (h < 29 ? 1.05 : 0.55)) s = h < 29 ? basalt(Direction.Axis.Y) : CARVED;
                }
            }
            if (s != null) put(plan, g, along + da, c, base + y, s);
        }
        // Deux cornes partent des tours et se referment au-dessus du pignon.
        for (int side = -1; side <= 1; side += 2) for (double t = 0; t <= 1; t += 0.012) {
            double c = side * (9.6 * (1 - Math.pow(t, 2.2)) + 3.2 * Math.sin(t * Math.PI)) * size, y = base + (25 + 21 * Math.sin(t * Math.PI / 2)) * size, out = along + (2.5 * Math.sin(t * 3)) * size, r = (1.7 * (1 - t) + 0.9) * size + 0.2;
            plan.blob(DIRS[g][0] * out - DIRS[g][1] * c, y, DIRS[g][1] * out + DIRS[g][0] * c, r, TemplePlan::fang);
        }
        // Clé de voûte là où les cornes se rejoignent : un éclat taillé, plus de trou au sommet.
        for (int k = -2; k <= 3; k++) for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) if (Math.abs(a) + Math.abs(b) <= (k == 3 || k == -2 ? 0 : 1)) put(plan, g, along + a + (int) Math.round(2.5 * Math.sin(3) * size), b, base + (int) Math.round(46 * size) + k, k > 0 || k == -2 ? GLASS : CARVED);
        // Trois lanternes au bout de chaînes, sous la pointe de l'arc.
        for (int c = -3; c <= 3; c += 3) {
            int top = base + 1;
            while (top < base + high && (get(plan, g, along, c, top) == null || get(plan, g, along, c, top).isAir())) top++;
            int n = c == 0 ? 5 : 3;
            for (int k = 1; k <= n; k++) put(plan, g, along, c, top - k, k == n ? Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true) : Blocks.CHAIN.defaultBlockState());
        }
    }

    // ------------------------------------------------------------------ sorties

    private static int end(int g) {
        int al = 170;
        while (al < 214 && Terrain.coast(DIRS[g][0] * al, DIRS[g][1] * al) > al + 5) al++;
        return al;
    }

    /** Hauteur de la chaussée : le relief, lissé. */
    private static int way(int g, int al) {
        double sum = 0;
        for (int k = -4; k <= 4; k++) sum += Terrain.at(DIRS[g][0] * (al + k), DIRS[g][1] * (al + k));
        return (int) Math.round(sum / 9);
    }

    /** La route ne s'arrête plus d'un coup : elle s'use peu à peu, passe entre des piliers de plus en plus cassés, et finit sur un belvédère au-dessus du vide. */
    static void causeway(TemplePlan plan, int g) {
        int start = 129, end = end(g);
        for (int al = start; al <= end; al++) {
            double worn = (al - start) / (double) (end - start);
            int y = way(g, al);
            for (int c = -5; c <= 5; c++) {
                int x = DIRS[g][0] * al - DIRS[g][1] * c, z = DIRS[g][1] * al + DIRS[g][0] * c, ground = Terrain.at(x, z);
                double left = noise(x, 540, z, 5) + (hash(x, 541, z) - 0.5) * 0.35 + Math.abs(c) * 0.035;
                if (left > 1.12 - worn * 0.72) continue;                       // pavés perdus, de plus en plus nombreux
                for (int k = ground; k < y; k++) plan.set(x, k, z, brick(x, k, z));
                for (int k = y + 1; k <= y + 4; k++) if (ground >= k) plan.set(x, k, z, AIR);
                boolean border = Math.abs(c) == 5, line = Math.abs(c) == 4;
                plan.set(x, y, z, border ? TRIM : line ? BRONZE : c == 0 && al % 6 == 0 ? CARVED : Math.floorMod(al + Math.abs(c), 4) == 0 ? slate(x, y, z) : brick(x, y, z));
                if (border && al % 7 != 0 && hash(x, 542, z) > 0.25 + worn * 0.9) plan.set(x, y + 1, z, Blocks.TUFF_BRICK_WALL.defaultBlockState());
            }
        }
        for (int al = start + 4, i = 0; al < end - 12; al += 14, i++) for (int side = -1; side <= 1; side += 2) pillar(plan, g, al, side * 8, i, side);
        belvedere(plan, g, end);
        scatter(plan, g, end);
    }

    /** Pilier de bord de route : entier et allumé près de la cité, tronqué puis couché en s'éloignant. */
    private static void pillar(TemplePlan plan, int g, int al, int c, int i, int side) {
        int x = DIRS[g][0] * al - DIRS[g][1] * c, z = DIRS[g][1] * al + DIRS[g][0] * c, y = Terrain.at(x, z) + 1, tall = i == 0 ? 9 : (int) (9 - i * 1.3 - hash(al, side, 543) * 3.5);
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int k = Terrain.at(x + a, z + b); k <= y; k++) plan.set(x + a, k, z + b, k == y ? TRIM : brick(x + a, k, z + b));
        if (tall < 3) { // couché dans l'herbe
            for (int k = 0; k < 6; k++) {
                int px = x + DIRS[g][0] * (k + 2), pz = z + DIRS[g][1] * (k + 2);
                plan.set(px, Terrain.at(px, pz) + 1, pz, k == 5 ? CARVED : basalt(DIRS[g][0] != 0 ? Direction.Axis.X : Direction.Axis.Z));
            }
            plan.set(x, y + 1, z, basalt(Direction.Axis.Y));
            return;
        }
        for (int k = 1; k <= tall; k++) plan.set(x, y + k, z, k == tall && tall > 7 ? CARVED : k == 1 ? CARVED : basalt(Direction.Axis.Y));
        if (tall > 7) {
            for (Direction d : Direction.Plane.HORIZONTAL) plan.set(x + d.getStepX(), y + tall, z + d.getStepZ(), stairs(d.getOpposite(), true));
            plan.set(x, y + tall + 1, z, TRIM);
            int in = -Integer.signum(c), lx = x - DIRS[g][1] * in, lz = z + DIRS[g][0] * in;
            plan.set(lx, y + tall - 1, lz, Blocks.CHAIN.defaultBlockState());
            plan.set(lx, y + tall - 2, lz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        } else {
            plan.rubble(x + DIRS[g][0] * 3, Terrain.at(x + DIRS[g][0] * 3, z + DIRS[g][1] * 3) + 1, z + DIRS[g][1] * 3, 2, al * 7 + side);
        }
    }

    /** Terrasse ronde sur sa console de roche, avec un grand anneau brisé tourné vers le vide. */
    private static void belvedere(TemplePlan plan, int g, int end) {
        int mid = end - 2, y = way(g, end - 8);
        for (int a = -10; a <= 10; a++) for (int c = -10; c <= 10; c++) {
            double r = Math.hypot(a, c);
            if (r > 10.3) continue;
            int x = DIRS[g][0] * (mid + a) - DIRS[g][1] * c, z = DIRS[g][1] * (mid + a) + DIRS[g][0] * c;
            for (int k = y + 1; k < y + 9; k++) if (Terrain.at(x, z) >= k) plan.set(x, k, z, AIR);
            double turn = Math.atan2(c, a) / Math.PI * 8;
            plan.set(x, y, z, r > 9.3 ? TRIM : r > 8.2 ? BRONZE : r < 2.2 ? CARVED : r > 5 && r < 6.2 ? Blocks.OBSIDIAN.defaultBlockState() : Math.floorMod((int) Math.floor(turn), 2) == 0 ? slate(x, y, z) : brick(x, y, z));
            int deep = (int) (2 + (1 - r / 10.5) * 11 + noise(x, 545, z, 3) * 4);   // console : maçonnerie, puis roche
            for (int k = 1; k <= deep; k++) plan.set(x, y - k, z, k < 3 && r > 6 ? brick(x, y - k, z) : Terrain.rock(x, y - k, z));
            if (r > 9.3 && a > -7) {
                boolean post = Math.floorMod((int) Math.round(turn * 1.5), 3) == 0;
                if (hash(x, 546, z) > 0.12) plan.set(x, y + 1, z, post ? CARVED : Blocks.TUFF_BRICK_WALL.defaultBlockState());
                if (post) plan.set(x, y + 2, z, Ornaments.candle(hash(x, 547, z)));
            }
        }
        for (double t = -0.35; t < Math.PI + 0.35; t += 0.03) { // anneau debout, face au vide, brisé d'un côté
            double c = Math.cos(t) * 7.4, up = Math.sin(t) * 7.4 + 3.6;
            if (up < 0.6 || t > 0.62 && t < 0.98 && g != 0) continue;
            for (int q = 0; q <= 1; q++) for (int e = 0; e < 2; e++) {
                double k = 1 + e * 0.13;
                put(plan, g, mid + 4 + q, (int) Math.round(c * k), y + (int) Math.round((up - 3.6) * k + 3.6), e == 1 ? (Math.floorMod((int) (t * 8), 3) == 0 ? CARVED : TRIM) : Math.floorMod((int) (t * 7), 4) == 0 ? GLASS : Blocks.OBSIDIAN.defaultBlockState());
            }
        }
        for (int s = -1; s <= 1; s += 2) for (int a = 3; a <= 6; a++) for (int c = 5; c <= 9; c++) for (int k = 1; k <= 3 - Math.abs(c - 7) / 2; k++) put(plan, g, mid + a, s * c, y + k, k == 3 ? CARVED : brick(mid + a, k, c));
    }

    /** Le long des sorties : rochers à demi enfouis, touffes de chorus, vieux ossements. Plus de grand plat vide. */
    private static void scatter(TemplePlan plan, int g, int end) {
        for (int i = 0; i < 44; i++) {
            int al = 132 + (int) (hash(i, g, 550) * (end - 142)), side = hash(i, g, 551) < 0.5 ? -1 : 1, c = side * (10 + (int) (hash(i, g, 552) * 11));
            double kind = hash(i, g, 553);
            int x = DIRS[g][0] * al - DIRS[g][1] * c, z = DIRS[g][1] * al + DIRS[g][0] * c;
            if (!free(plan, x, z, 2) || Flow.near(x, z, 3)) continue;
            decorate(plan, x, z, kind, i * 13 + g);
        }
    }

    private static boolean free(TemplePlan plan, int x, int z, int r) {
        for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) {
            BlockState s = plan.get(x + a, Terrain.at(x + a, z + b) + 1, z + b);
            if (s != null && !s.isAir()) return false;
        }
        return true;
    }

    private static void decorate(TemplePlan plan, int x, int z, double kind, int seed) {
        int y = Terrain.at(x, z);
        if (kind < 0.42) mound(plan, x, z, 2.2 + hash(seed, 1, 554) * 2.4, 1.2 + hash(seed, 2, 554) * 1.8, seed);
        else if (kind < 0.62) {
            plan.blob(x, y + 0.6, z, 1.2 + hash(seed, 3, 554) * 1.3, Terrain::rock);
            plan.blob(x + 1.6, y, z + 0.8, 1, Terrain::rock);
        } else if (kind < 0.9) for (int k = 0; k < 2 + (int) (hash(seed, 4, 554) * 3); k++) chorus(plan, x + (int) (hash(seed, k, 555) * 5) - 2, z + (int) (hash(seed, k, 556) * 5) - 2, 2 + (int) (hash(seed, k, 557) * 4), seed + k);
        else for (int k = 0; k < 4; k++) { // côte à demi enterrée
            int px = x + k, py = y + 1 + (k == 1 || k == 2 ? 1 : 0);
            for (int q = Terrain.at(px, z) + 1; q <= py; q++) if (q == py || k == 0 || k == 3) plan.set(px, q, z, Blocks.BONE_BLOCK.defaultBlockState());
        }
    }

    /** Bosse de terrain arrondie, avec la pierre du sol. */
    private static void mound(TemplePlan plan, int cx, int cz, double r, double high, int seed) {
        int n = (int) Math.ceil(r);
        for (int a = -n; a <= n; a++) for (int b = -n; b <= n; b++) {
            double d = Math.hypot(a, b) / (r * (0.8 + 0.4 * noise(cx + a, 558, cz + b, 3)));
            if (d >= 1 || Flow.near(cx + a, cz + b, 0)) continue;
            int x = cx + a, z = cz + b, y = Terrain.at(x, z), up = (int) Math.round(high * (1 - d * d));
            for (int k = 1; k <= up; k++) if (plan.get(x, y + k, z) == null || plan.get(x, y + k, z).isAir()) plan.set(x, y + k, z, k == up ? Terrain.ground(x, y + k, z) : Terrain.rock(x, y + k, z));
        }
    }

    private static void chorus(TemplePlan plan, int x, int z, int tall, int seed) {
        int y = Terrain.at(x, z);
        for (int k = 0; k <= tall + 2; k++) if (plan.get(x, y + k, z) != null) return;
        if (!Terrain.ground(x, y, z).is(Blocks.END_STONE)) return;
        BlockState stem = Blocks.CHORUS_PLANT.defaultBlockState(), tip = Blocks.CHORUS_FLOWER.defaultBlockState().setValue(ChorusFlowerBlock.AGE, 5);
        for (int k = 1; k <= tall; k++) plan.set(x, y + k, z, stem);
        plan.set(x, y + tall + 1, z, tip);
        if (tall < 4) return;
        Direction d = Direction.from2DDataValue(seed & 3);
        if (plan.get(x + d.getStepX(), y + tall - 1, z + d.getStepZ()) != null) return;
        plan.set(x + d.getStepX(), y + tall - 1, z + d.getStepZ(), stem);
        plan.set(x + d.getStepX(), y + tall, z + d.getStepZ(), tip);
    }

    /** Sous le grand squelette : le sol n'est plus une dalle plate. */
    static void bonefield(TemplePlan plan) {
        for (int i = 0; i < 120; i++) {
            double[] p = OuterWorks.spine(hash(i, 1, 560) * 1.08);
            double a = hash(i, 2, 560) * 6.283, d = 2 + hash(i, 3, 560) * 15;
            int x = (int) Math.round(p[0] + Math.cos(a) * d), z = (int) Math.round(p[2] + Math.sin(a) * d);
            if (Math.min(Math.abs(x), Math.abs(z)) < 9 || Math.hypot(x, z) < 127 || Math.hypot(x, z) > 200 || Flow.near(x, z, 4)) continue;
            if (i < 70) mound(plan, x, z, 2.5 + hash(i, 4, 560) * 3.5, 1 + hash(i, 5, 560) * 2.4, i);
            else if (free(plan, x, z, 1)) decorate(plan, x, z, 0.42 + hash(i, 6, 560) * 0.58, i + 900);
        }
    }

    // ------------------------------------------------------------------ débris

    /** Quelques pierres tombées au pied des murs cassés, pas plus. */
    static void debris(TemplePlan plan) {
        for (int i = 0; i < 64; i++) {
            double a = (i + hash(i, 1, 570)) * 6.283 / 64, x = Math.cos(a) * 73, z = Math.sin(a) * 73;
            if (Math.min(Math.abs(x), Math.abs(z)) < 21 || noise((int) x, 21, (int) z, 17) > 0.52 && hash(i, 2, 570) > 0.2) continue;
            double r = hash(i, 3, 570) < 0.6 ? 68.5 : 77.6;
            plan.rubble((int) (Math.cos(a) * r), F + 1, (int) (Math.sin(a) * r), 2, i + 1300);
        }
        for (int i = 0; i < 74; i++) {
            double a = (i + hash(i, 1, 571)) * 6.283 / 74, x = Math.cos(a) * OuterWorks.WALL, z = Math.sin(a) * OuterWorks.WALL;
            if (Math.min(Math.abs(x), Math.abs(z)) < 21 || noise((int) x, 31, (int) z, 21) > 0.5) continue;
            int px = (int) (Math.cos(a) * (OuterWorks.WALL + 5)), pz = (int) (Math.sin(a) * (OuterWorks.WALL + 5));
            plan.rubble(px, Terrain.at(px, pz) + 1, pz, 2, i + 1400);
        }
    }

    // ------------------------------------------------------------------ la grotte cachée

    /** Sous l'un des grands sommets : un couloir, une salle de cristaux, un bassin, et le campement abandonné d'un éclaireur. */
    static void cave(TemplePlan plan) {
        Terrain.Peak p = Terrain.PEAKS.get(2);
        double r = Math.hypot(p.x(), p.z()), fx = -p.x() / r, fz = -p.z() / r, cx = p.x() + fx * 6, cz = p.z() + fz * 6;
        int y = PLAIN_Y;
        LongOpenHashSet air = new LongOpenHashSet();
        hollow(air, cx, y + 4, cz, 11, 6.5, 580);
        double px = cx, pz = cz, turn = Math.atan2(fz, fx) + 0.5;
        for (int k = 0; k < 64; k++) { // couloir qui serpente vers le jour
            turn += (Math.atan2(fz, fx) - turn) * 0.05 + Math.sin(k * 0.19) * 0.075;
            px += Math.cos(turn);
            pz += Math.sin(turn);
            hollow(air, px, y + 2.6 + Math.sin(k * 0.13) * 1.1, pz, 2.7 + 0.6 * Math.sin(k * 0.4), 2.7, 581);
            if (k > 14 && Terrain.at(px, pz) < y + 3) break;
        }
        for (long key : air) {
            int x = BlockPos.getX(key), py = BlockPos.getY(key), z = BlockPos.getZ(key);
            if (Terrain.at(x, z) >= py) plan.set(x, py, z, AIR);
        }
        List<Long> pond = new ArrayList<>();
        for (long key : air) {
            int x = BlockPos.getX(key), py = BlockPos.getY(key), z = BlockPos.getZ(key);
            if (Terrain.at(x, z) < py + 2) continue;
            double h = hash(x, py, z), far = Math.hypot(x - cx, z - cz);
            boolean floor = !air.contains(BlockPos.asLong(x, py - 1, z)), roof = !air.contains(BlockPos.asLong(x, py + 1, z));
            if (floor) {
                double pool = Math.hypot(x - cx + fz * 5, z - cz - fx * 5);
                if (pool < 3.4 + noise(x, 582, z, 3) * 1.6) { pond.add(BlockPos.asLong(x, py, z)); continue; }
                plan.set(x, py - 1, z, noise(x, 583, z, 4) > 0.45 ? TempleBlocks.of(TempleBlocks.MOSS) : Terrain.rock(x, py - 1, z));
                if (h < 0.12) plan.set(x, py, z, TempleBlocks.of(h < 0.05 ? TempleBlocks.BLOOM : TempleBlocks.SPROUTS));
                else if (h > 0.965 && far > 5) for (int k = 0; k < 2 + h * 3; k++) if (air.contains(BlockPos.asLong(x, py + k, z))) plan.set(x, py + k, z, TempleBlocks.of(TempleBlocks.VIOLET));
            } else if (roof && h < 0.16) for (int k = 0; k < 1 + h * 26 && air.contains(BlockPos.asLong(x, py - k - 1, z)); k++) plan.set(x, py - k, z, h < 0.03 ? TempleBlocks.of(TempleBlocks.PINK) : TempleBlocks.of(TempleBlocks.VINES));
        }
        // Le bassin : un seul niveau, celui du sol le plus bas, creusé d'un bloc et bordé de roche.
        int level = pond.stream().mapToInt(BlockPos::getY).min().orElse(y) - 1;
        LongOpenHashSet wet = new LongOpenHashSet();
        for (long key : pond) wet.add(BlockPos.asLong(BlockPos.getX(key), 0, BlockPos.getZ(key)));
        for (long key : pond) {
            int x = BlockPos.getX(key), z = BlockPos.getZ(key);
            for (int k = level + 1; k <= BlockPos.getY(key); k++) plan.set(x, k, z, AIR);
            plan.set(x, level, z, Flow.liquid(false, 0, false));
            plan.set(x, level - 1, z, Terrain.rock(x, level - 1, z));
            for (Direction d : Direction.Plane.HORIZONTAL) if (!wet.contains(BlockPos.asLong(x + d.getStepX(), 0, z + d.getStepZ()))) plan.set(x + d.getStepX(), level, z + d.getStepZ(), TempleBlocks.of(TempleBlocks.MOSS));
        }
        // Le campement.
        int bx = (int) Math.round(cx - fz * 5), bz = (int) Math.round(cz + fx * 5), by = floorOf(air, bx, bz, y);
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) for (int k = 0; k < 3; k++) if (air.contains(BlockPos.asLong(bx + a, by + k, bz + b))) plan.set(bx + a, by + k, bz + b, AIR);
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) plan.set(bx + a, by - 1, bz + b, TempleBlocks.of(TempleBlocks.MOSS));
        plan.set(bx, by, bz, Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false));
        plan.set(bx + 2, by, bz, Blocks.PURPLE_CARPET.defaultBlockState());
        plan.set(bx + 2, by, bz + 1, Blocks.PURPLE_CARPET.defaultBlockState());
        plan.set(bx - 1, by, bz + 2, Blocks.LANTERN.defaultBlockState());
        plan.set(bx - 2, by, bz - 1, Blocks.SKELETON_SKULL.defaultBlockState().setValue(net.minecraft.world.level.block.SkullBlock.ROTATION, 5));
        chest(plan, bx, by, bz - 2, Direction.SOUTH, "cave");
    }

    private static final int PLAIN_Y = Terrain.PLAIN + 3;

    private static int floorOf(LongOpenHashSet air, int x, int z, int y) {
        int k = y + 4;
        while (k > y - 8 && air.contains(BlockPos.asLong(x, k - 1, z))) k--;
        return k;
    }

    private static void hollow(LongOpenHashSet air, double x, double y, double z, double r, double high, int seed) {
        for (int a = (int) Math.floor(x - r - 2); a <= x + r + 2; a++) for (int b = (int) Math.floor(z - r - 2); b <= z + r + 2; b++) for (int k = (int) Math.floor(y - high); k <= y + high; k++) {
            double d = Math.hypot(Math.hypot(a - x, b - z) / r, (k - y) / high);
            if (d < 0.78 + 0.4 * noise(a, seed + k, b, 4)) air.add(BlockPos.asLong(a, k, b));
        }
    }

    static void chest(TemplePlan plan, int x, int y, int z, Direction facing, String table) {
        plan.set(x, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
        plan.raw.add(BlockPos.asLong(x, y, z));
        CHESTS.put(BlockPos.asLong(x, y, z), table);
    }

    // ------------------------------------------------------------------ vie

    /** Partout où le terrain est resté nu : une seule petite chose par carré de onze blocs, et un carré sur cinq reste vide. */
    static void life(TemplePlan plan) {
        for (int gx = -21; gx <= 21; gx++) for (int gz = -21; gz <= 21; gz++) {
            int seed = gx * 47 + gz, x = gx * 11 + (int) (hash(gx, 1, gz + 700) * 8), z = gz * 11 + (int) (hash(gx, 2, gz + 700) * 8);
            double r = Math.hypot(x, z), kind = hash(gx, 3, gz + 700);
            if (r < 129 || r > Terrain.coast(x, z) - 9 || Math.min(Math.abs(x), Math.abs(z)) < 9 || hash(gx, 4, gz + 700) < 0.2) continue;
            int y = Terrain.at(x, z);
            if (y < 1 || y > 82 || flat(x, z, 1) > 6 || Flow.near(x, z, 4) || OuterWorks.nearSite(x, z, 4) || !free(plan, x, z, 2)) continue;
            boolean pale = Skin.infection(x, y, z) < Skin.PARTIAL;
            if (flat(x, z, 2) > 3) { // en pente : des touffes sur les corniches, rien de bâti
                glade(plan, x, z, seed);
                if (pale && kind < 0.5) for (int k = 0; k < 2; k++) chorus(plan, x + (int) (hash(seed, k, 710) * 5) - 2, z + (int) (hash(seed, k, 711) * 5) - 2, 1 + (int) (hash(seed, k, 712) * 4), seed + k);
                continue;
            }
            if (kind < 0.24 && pale) for (int k = 0; k < 4; k++) chorus(plan, x + (int) (hash(seed, k, 710) * 7) - 3, z + (int) (hash(seed, k, 711) * 7) - 3, 2 + (int) (hash(seed, k, 712) * 5), seed + k);
            else if (kind < 0.46) glade(plan, x, z, seed);
            else if (kind < 0.60) decorate(plan, x, z, 0.5, seed);
            else if (kind < 0.72) ruin(plan, x, z, seed);
            else if (kind < 0.86) bush(plan, x, z, seed);
            else if (kind < 0.93) cairn(plan, x, z, seed);
            else decorate(plan, x, z, 0.95, seed);
        }
    }

    private static int flat(int x, int z, int r) {
        int low = 999, high = -999;
        for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) { int g = Terrain.at(x + a, z + b); low = Math.min(low, g); high = Math.max(high, g); }
        return high - low;
    }

    /** Clairière : mousse, pousses, une ou deux fleurs qui luisent. */
    private static void glade(TemplePlan plan, int cx, int cz, int seed) {
        for (int a = -4; a <= 4; a++) for (int b = -4; b <= 4; b++) {
            int x = cx + a, z = cz + b, y = Terrain.at(x, z);
            if (Math.hypot(a, b) > 1.6 + 3 * noise(x, 713, z, 3) || !free(plan, x, z, 0) || plan.get(x, y, z) != null) continue;
            plan.set(x, y, z, TempleBlocks.of(TempleBlocks.MOSS));
            double h = hash(x, 714, z);
            if (h < 0.42) plan.set(x, y + 1, z, TempleBlocks.of(h < 0.07 ? TempleBlocks.BLOOM : TempleBlocks.SPROUTS));
        }
    }

    /** Buisson bas : une souche, un petit dôme de feuilles. */
    private static void bush(TemplePlan plan, int cx, int cz, int seed) {
        int y = Terrain.at(cx, cz);
        double r = 1.6 + hash(seed, 1, 715) * 1.1;
        for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) for (int k = 0; k <= 3; k++) {
            int x = cx + a, z = cz + b, py = Terrain.at(x, z) + 1 + k;
            if (Math.abs(Terrain.at(x, z) - y) > 1 || Math.hypot(Math.hypot(a, b), k * 1.3) > r + (hash(x, k + 716, z) - 0.5) * 0.7 || plan.get(x, py, z) != null) continue;
            plan.set(x, py, z, TempleBlocks.of(TempleBlocks.LEAVES));
        }
        plan.set(cx, y + 1, cz, TempleBlocks.of(TempleBlocks.LOG));
        plan.set(cx, y, cz, TempleBlocks.of(TempleBlocks.MOSS));
    }

    /** Un angle de mur écroulé, dernier reste d'une maison. */
    private static void ruin(TemplePlan plan, int cx, int cz, int seed) {
        for (int side = 0; side < 2; side++) for (int k = 0; k < 6; k++) {
            int x = cx + (side == 0 ? k : 0), z = cz + (side == 0 ? 0 : k), y = Terrain.at(x, z), high = (int) (3.6 - k * 0.55 + (hash(x, 717, z) - 0.5) * 1.4);
            if (Math.abs(y - Terrain.at(cx, cz)) > 2) break;
            for (int q = 1; q <= high; q++) plan.set(x, y + q, z, q == 1 && k % 3 == 0 ? CARVED : brick(x, y + q, z));
        }
        plan.rubble(cx + 3, Terrain.at(cx + 3, cz + 3) + 1, cz + 3, 1, seed);
    }

    /** Petit autel de voyageur : trois pierres et des bougies. */
    private static void cairn(TemplePlan plan, int x, int z, int seed) {
        int y = Terrain.at(x, z);
        plan.set(x, y + 1, z, CARVED);
        plan.set(x, y + 2, z, Ornaments.candle(hash(seed, 1, 718)));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int px = x + d.getStepX(), pz = z + d.getStepZ();
            if (Terrain.at(px, pz) == y) plan.set(px, y + 1, pz, slab(false));
        }
    }

    // ------------------------------------------------------------------ dernière passe

    static void finish(TemplePlan plan) {
        nature(plan);
        bare(plan);
        for (int pass = 0; pass < 3; pass++) {
            stubs(plan);
            ground(plan);
            plants(plan);
        }
        connect(plan);
    }

    /** Pierre isolée au bord d'un mur cassé : rien dessous, rien dessus, à peine tenue par un côté. Elle serait tombée depuis longtemps. */
    private static void stubs(TemplePlan plan) {
        for (int turn = 0, gone = 1; gone > 0 && turn < 8; turn++) {
            gone = 0;
            for (long key : plan.positions()) {
                int x = BlockPos.getX(key), y = BlockPos.getY(key), z = BlockPos.getZ(key);
                BlockState s = plan.get(x, y, z);
                if (s.isAir() || !Finish.masonry(s) || Pit.inside(x, y, z) || solid(plan, x, y - 1, z) || solid(plan, x, y + 1, z)) continue;
                int held = 0;
                for (Direction d : Direction.Plane.HORIZONTAL) if (solid(plan, x + d.getStepX(), y, z + d.getStepZ())) held++;
                if (held > 1) continue;
                plan.set(x, y, z, AIR);
                gone++;
            }
        }
    }

    /** Ce que l'habillage rend invisible (lianes en zone saine, tapis…) disparaît tout de suite : rien ne peut plus s'y accrocher. */
    private static void bare(TemplePlan plan) {
        for (long key : plan.positions()) {
            int x = BlockPos.getX(key), y = BlockPos.getY(key), z = BlockPos.getZ(key);
            BlockState s = plan.get(x, y, z);
            if (!s.isAir() && shown(plan, x, y, z).isAir()) plan.set(x, y, z, AIR);
        }
    }

    /** Le bloc tel qu'il sera posé dans le monde, relief compris. */
    private static BlockState shown(TemplePlan plan, int x, int y, int z) {
        BlockState s = plan.get(x, y, z);
        if (s == null) return solid(plan, x, y, z) ? Blocks.END_STONE.defaultBlockState() : AIR;
        return s.isAir() || plan.raw.contains(BlockPos.asLong(x, y, z)) ? s : Skin.dress(s, x, y, z);
    }

    /** Loin des constructions, plus de lampe taillée dans la nature : la lumière vient des cristaux et des plantes. */
    private static void nature(TemplePlan plan) {
        for (long key : plan.positions()) {
            int x = BlockPos.getX(key), y = BlockPos.getY(key), z = BlockPos.getZ(key);
            if (Math.hypot(x, z) < 126 || plan.get(x, y, z) != LIGHT || Math.min(Math.abs(x), Math.abs(z)) < 22 && y < 40) continue;
            int glass = 0, stone = 0;
            for (Direction d : Direction.values()) {
                BlockState s = plan.get(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ());
                if (s != null && isGem(s)) glass++;
                else if (s != null && !s.isAir() && s != LIGHT) stone++;
            }
            if (glass > 0 && stone < 3 || stone == 0) plan.set(x, y, z, GLASS);
        }
    }

    private static boolean solid(TemplePlan plan, int x, int y, int z) {
        BlockState s = plan.get(x, y, z);
        if (s != null) return !s.isAir() && !s.is(Blocks.LIGHT);
        double r = Math.hypot(x, z);
        int f = floorAt(x, z);
        if (f != NO_FLOOR) return y <= f && y > f - 15;
        return r > PIT && r < Terrain.coast(x, z) && y <= Terrain.at(x, z) && y >= Terrain.bottom(x, z);
    }

    /** Une île volante tient toute seule, un caillou non : tout morceau détaché de moins de 260 blocs disparaît, même s'il ne touche que par un coin. */
    private static void ground(TemplePlan plan) {
        LongOpenHashSet seen = new LongOpenHashSet();
        Direction[] all = Direction.values();
        for (long start : plan.positions()) {
            BlockState first = plan.get(BlockPos.getX(start), BlockPos.getY(start), BlockPos.getZ(start));
            if (first.isAir() || first.is(Blocks.LIGHT) || !seen.add(start)) continue;
            LongArrayList part = new LongArrayList();
            part.add(start);
            boolean held = false;
            for (int i = 0; i < part.size(); i++) {
                long at = part.getLong(i);
                int x = BlockPos.getX(at), y = BlockPos.getY(at), z = BlockPos.getZ(at);
                if (Math.hypot(x, z) < 19) held = true;
                for (Direction d : all) {
                    int nx = x + d.getStepX(), ny = y + d.getStepY(), nz = z + d.getStepZ();
                    if (!solid(plan, nx, ny, nz)) continue;
                    if (plan.get(nx, ny, nz) == null) { held = true; continue; }
                    long next = BlockPos.asLong(nx, ny, nz);
                    if (seen.add(next)) part.add(next);
                }
            }
            if (held || part.size() >= 260) continue;
            for (long at : part) if (!CHESTS.containsKey(at)) plan.set(BlockPos.getX(at), BlockPos.getY(at), BlockPos.getZ(at), AIR);
        }
    }

    private static boolean wet(TemplePlan plan, int x, int y, int z) {
        BlockState s = plan.get(x, y, z);
        return s != null && s.getBlock() instanceof ChaosLiquidBlock;
    }

    /** Peut porter quelque chose posé dessus. */
    private static boolean carries(BlockState s) {
        return s.canOcclude() && !(s.getBlock() instanceof StairBlock && s.getValue(StairBlock.HALF) == net.minecraft.world.level.block.state.properties.Half.BOTTOM) && !(s.getBlock() instanceof SlabBlock && s.getValue(SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.BOTTOM) || s.getBlock() instanceof WallBlock;
    }

    /** Peut porter quelque chose qui pend dessous. */
    private static boolean holds(BlockState s) {
        return s.canOcclude() && !(s.getBlock() instanceof SlabBlock && s.getValue(SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.TOP) || s.getBlock() instanceof WallBlock;
    }

    /** Tout ce qui pousse, pend ou se pose doit tenir à un vrai bloc, dans son apparence finale, et rester hors du liquide. */
    private static void plants(TemplePlan plan) {
        boolean again = true;
        for (int turn = 0; again && turn < 24; turn++) {
            again = false;
            for (long key : plan.positions()) {
                int x = BlockPos.getX(key), y = BlockPos.getY(key), z = BlockPos.getZ(key);
                BlockState s = plan.get(x, y, z);
                if (s.isAir() || s.canOcclude() || s.is(Blocks.LIGHT) || s.getBlock() instanceof ChaosLiquidBlock) continue;
                s = shown(plan, x, y, z);
                Block b = s.getBlock();
                String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).getPath();
                BlockState under = shown(plan, x, y - 1, z), over = shown(plan, x, y + 1, z);
                boolean full = under.canOcclude() && !(under.getBlock() instanceof StairBlock) && !(under.getBlock() instanceof SlabBlock), lost = false, hangs = false;
                if (name.endsWith("_spikes") || name.equals("draconium_sprouts") || name.equals("draconium_bloom") || b instanceof BushBlock) lost = !full || under.is(TempleBlocks.LEAVES.get());
                else if (name.equals("draconium_vines")) { hangs = true; lost = !(over.is(b) || over.canOcclude() && !(over.getBlock() instanceof SlabBlock)); }
                else if (b instanceof LanternBlock) { hangs = true; lost = s.getValue(LanternBlock.HANGING) ? !(over.is(Blocks.CHAIN) || holds(over)) : !carries(under); }
                else if (b == Blocks.CHAIN) { hangs = true; lost = !(over.is(b) || holds(over)) && !(under.is(b) && standing(plan, x, y - 1, z) || carries(under) && !under.is(TempleBlocks.LEAVES.get())); }
                else if (name.endsWith("candle")) lost = !carries(under) || under.is(TempleBlocks.LEAVES.get()) || under.is(TempleBlocks.LOG.get()) || !over.isAir() && !over.is(Blocks.LIGHT);
                else if (name.endsWith("_carpet") || name.endsWith("_pressure_plate")) lost = !carries(under) && !name.endsWith("plate");
                else if (name.endsWith("_button")) lost = true;
                else if (b instanceof ChorusFlowerBlock || b == Blocks.CHORUS_PLANT) lost = under.isAir() && !beside(plan, x, y, z);
                if (hangs && !lost) lost = wet(plan, x, y - 1, z) || wet(plan, x + 1, y, z) || wet(plan, x - 1, y, z) || wet(plan, x, y, z + 1) || wet(plan, x, y, z - 1) || wet(plan, x, y + 1, z);
                if (!lost) continue;
                plan.set(x, y, z, AIR);
                again = true;
            }
        }
    }

    /** Une chaîne dressée (l'épée d'une statue) : elle descend jusqu'à un bloc plein. */
    private static boolean standing(TemplePlan plan, int x, int y, int z) {
        while (shown(plan, x, y, z).is(Blocks.CHAIN)) y--;
        return carries(shown(plan, x, y, z));
    }

    private static boolean beside(TemplePlan plan, int x, int y, int z) {
        for (Direction d : Direction.Plane.HORIZONTAL) if (shown(plan, x + d.getStepX(), y, z + d.getStepZ()).is(Blocks.CHORUS_PLANT)) return true;
        return false;
    }

    private static BlockState seen(TemplePlan plan, int x, int y, int z, boolean well) {
        BlockState s = well ? plan.well.get(BlockPos.asLong(x, y, z)) : null;
        return s != null ? s : plan.get(x, y, z);
    }

    private static boolean joins(BlockState s, boolean wall) {
        if (s == null || s.isAir()) return false;
        if (s.getBlock() instanceof WallBlock) return true;
        if (s.getBlock() instanceof CrossCollisionBlock) return true;
        return s.canOcclude() && !(s.getBlock() instanceof StairBlock) && !(s.getBlock() instanceof SlabBlock);
    }

    /** Murets, barreaux et chorus se relient à leurs voisins : le jeu ne le fait pas pour des blocs posés d'un coup. */
    private static void connect(TemplePlan plan) {
        for (long key : plan.positions()) {
            BlockState now = joined(plan, key, false);
            if (now != null) plan.set(BlockPos.getX(key), BlockPos.getY(key), BlockPos.getZ(key), now);
        }
        for (long key : plan.well.keySet().toLongArray()) {
            BlockState now = joined(plan, key, true);
            if (now != null) plan.well.put(key, now);
        }
    }

    private static BlockState joined(TemplePlan plan, long key, boolean well) {
        int x = BlockPos.getX(key), y = BlockPos.getY(key), z = BlockPos.getZ(key);
        BlockState s = seen(plan, x, y, z, well);
        if (s == null) return null;
        // Près du puits, le reste de l'escalier se voit une fois la dalle ouverte.
        boolean open = well || Math.hypot(x, z) <= PIT + 2;
        if (s.getBlock() instanceof WallBlock) {
            BlockState over = seen(plan, x, y + 1, z, open);
            boolean covered = over != null && !over.isAir() && over.canOcclude(), n = joins(seen(plan, x, y, z - 1, open), true), so = joins(seen(plan, x, y, z + 1, open), true), e = joins(seen(plan, x + 1, y, z, open), true), w = joins(seen(plan, x - 1, y, z, open), true);
            WallSide side = covered || over != null && over.getBlock() instanceof WallBlock ? WallSide.TALL : WallSide.LOW;
            boolean straight = n && so && !e && !w || e && w && !n && !so;
            return s.setValue(WallBlock.NORTH_WALL, n ? side : WallSide.NONE).setValue(WallBlock.SOUTH_WALL, so ? side : WallSide.NONE).setValue(WallBlock.EAST_WALL, e ? side : WallSide.NONE).setValue(WallBlock.WEST_WALL, w ? side : WallSide.NONE)
                    .setValue(WallBlock.UP, !straight || over != null && !over.isAir() && !covered && !(over.getBlock() instanceof WallBlock));
        }
        if (s.getBlock() instanceof StairBlock) {
            net.minecraft.world.level.block.state.properties.StairsShape shape = bend(plan, s, x, y, z, open);
            return shape == net.minecraft.world.level.block.state.properties.StairsShape.STRAIGHT ? s : s.setValue(StairBlock.SHAPE, shape);
        }
        if (s.getBlock() instanceof CrossCollisionBlock) {
            boolean n = joins(seen(plan, x, y, z - 1, open), false), so = joins(seen(plan, x, y, z + 1, open), false), e = joins(seen(plan, x + 1, y, z, open), false), w = joins(seen(plan, x - 1, y, z, open), false);
            return !n && !so && !e && !w ? s : s.setValue(CrossCollisionBlock.NORTH, n).setValue(CrossCollisionBlock.SOUTH, so).setValue(CrossCollisionBlock.EAST, e).setValue(CrossCollisionBlock.WEST, w);
        }
        if (s.is(Blocks.CHORUS_PLANT)) for (Direction d : Direction.values()) {
            BlockState q = plan.get(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ());
            s = s.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), q != null ? q.is(Blocks.CHORUS_PLANT) || q.is(Blocks.CHORUS_FLOWER) : d == Direction.DOWN);
        }
        return s;
    }

    /** Forme d'une marche au contact de ses voisines : la règle du jeu, que la pose en bloc n'applique pas. */
    private static net.minecraft.world.level.block.state.properties.StairsShape bend(TemplePlan plan, BlockState s, int x, int y, int z, boolean open) {
        Direction way = s.getValue(StairBlock.FACING);
        for (int side = 0; side < 2; side++) {
            Direction to = side == 0 ? way : way.getOpposite();
            BlockState near = seen(plan, x + to.getStepX(), y, z + to.getStepZ(), open);
            if (near == null || !(near.getBlock() instanceof StairBlock) || near.getValue(StairBlock.HALF) != s.getValue(StairBlock.HALF)) continue;
            Direction turn = near.getValue(StairBlock.FACING), from = side == 0 ? turn.getOpposite() : turn;
            if (turn.getAxis() == way.getAxis()) continue;
            BlockState across = seen(plan, x + from.getStepX(), y, z + from.getStepZ(), open);
            if (across != null && across.getBlock() instanceof StairBlock && across.getValue(StairBlock.FACING) == way && across.getValue(StairBlock.HALF) == s.getValue(StairBlock.HALF)) continue;
            boolean left = turn == way.getCounterClockWise();
            return side == 0 ? left ? net.minecraft.world.level.block.state.properties.StairsShape.OUTER_LEFT : net.minecraft.world.level.block.state.properties.StairsShape.OUTER_RIGHT
                    : left ? net.minecraft.world.level.block.state.properties.StairsShape.INNER_LEFT : net.minecraft.world.level.block.state.properties.StairsShape.INNER_RIGHT;
        }
        return net.minecraft.world.level.block.state.properties.StairsShape.STRAIGHT;
    }
}
