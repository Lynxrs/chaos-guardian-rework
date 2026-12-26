package fr.chaostemple.arena;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

import fr.chaostemple.TempleBlocks;
import java.util.ArrayList;
import java.util.List;

import static fr.chaostemple.arena.TemplePlan.*;

/** Ce qui domine l'arène : îles suspendues, chacune avec son lieu, et parures des grands sommets. Le ciel du combat reste libre. */
final class SkyIslands {
    private enum Kind { TEMPLE, CRYSTAL, TREE, FALL, TOWER, SKULL, GATE }

    private record Isle(int x, int y, int z, double size, Kind kind, int id, double angle) {}

    private static final List<Isle> ISLES = isles();

    private SkyIslands() {}

    private static List<Isle> isles() {
        Kind[] order = {Kind.CRYSTAL, Kind.TEMPLE, Kind.FALL, Kind.TREE, Kind.SKULL, Kind.GATE, Kind.TOWER, Kind.CRYSTAL, Kind.TEMPLE, Kind.FALL, Kind.TREE, Kind.GATE, Kind.CRYSTAL, Kind.TOWER};
        List<Isle> out = new ArrayList<>();
        for (int i = 0; i < order.length; i++) {
            double size = 10 + hash(i, 2, 160) * 5 + (order[i] == Kind.SKULL || order[i] == Kind.TEMPLE ? 2 : 0), a = (i + 0.2 + hash(i, 0, 160) * 0.5) * 2 * Math.PI / order.length, r = 122 + size * 0.6 + hash(i, 1, 160) * 14;
            out.add(new Isle((int) Math.round(Math.cos(a) * r), 47 + (int) (hash(i, 3, 160) * 9) + (i % 2) * 13, (int) Math.round(Math.sin(a) * r), size, order[i], i, a));
        }
        return out;
    }

    /** Foyers d'infection supplémentaires : x, y, z, portée. */
    static List<double[]> sources() {
        List<double[]> out = new ArrayList<>();
        for (Isle s : ISLES) if (s.kind == Kind.CRYSTAL) out.add(new double[]{s.x, s.y, s.z, 7});
        for (int i = 0; i < 8; i += 2) out.add(new double[]{Terrain.PEAKS.get(i).x(), Terrain.at(Terrain.PEAKS.get(i).x(), Terrain.PEAKS.get(i).z()), Terrain.PEAKS.get(i).z(), 13});
        return out;
    }

    static void build(TemplePlan plan) {
        summits(plan);
        belt(plan);
        for (Isle s : ISLES) {
            int[] top = body(plan, s);
            int y = top[0];
            switch (s.kind) {
                case TEMPLE -> temple(plan, s, y);
                case CRYSTAL -> crystal(plan, s, y);
                case TREE -> { Ornaments.tree(plan, s.x, y - 3, s.z, 14 + s.id % 4, s.id + 300); garden(plan, s, y); }
                case FALL -> { for (int k = 0; k < 9; k++) { double a = s.angle + (k - 4) * 0.32; plan.blob(s.x + Math.cos(a) * 7.4, y + 1, s.z + Math.sin(a) * 7.4, 1.1 + hash(s.id, k, 167) * 1.4, Terrain::rock); } }
                case TOWER -> tower(plan, s, y);
                case SKULL -> { skull(plan, s, y); hoard(plan, s, y); }
                case GATE -> gate(plan, s, y);
            }
        }
        for (int i = 0; i < ISLES.size(); i++) footbridge(plan, ISLES.get(i), ISLES.get((i + 1) % ISLES.size()));
    }

    // ------------------------------------------------------------------ îles

    private static double shore(Isle s, int x, int z) {
        return s.size * (0.72 + 0.5 * noise(s.x + x, 80, s.z + z, 8)) + (noise(s.x + x, 81, s.z + z, 3) - 0.5) * 2;
    }

    /**
     * Épaisseur de roche sous la surface : une seule masse qui s'affine en pointe, arrachée de travers, avec deux pointes plus petites
     * sur ses flancs et des arêtes de roche. Au bord, l'île est mince.
     */
    private static double depth(Isle s, int x, int z, double u) {
        double lean = s.id * 2.1, deep = Math.pow(1 - u, 0.6) * s.size * 0.3;
        for (int c = 0; c < 3; c++) {
            double a = lean + c * 2.2, out = c == 0 ? s.size * 0.1 : s.size * (0.36 + 0.14 * hash(s.id, c, 186)), wide = s.size * (c == 0 ? 0.74 : 0.34 + 0.1 * hash(s.id, c, 187)), tall = s.size * (c == 0 ? 1.5 : 0.62 + 0.4 * hash(s.id, c, 188));
            double dx = x - Math.cos(a) * out, dz = z - Math.sin(a) * out, turn = Math.atan2(dz, dx), rib = 0.8 + 0.26 * Math.abs(Math.cos(turn * 2.5 + s.id + c)) + 0.3 * (noise(s.x + x, 189 + c, s.z + z, 3) - 0.5);
            double d = Math.hypot(dx, dz) / (wide * rib);
            if (d < 1) deep = Math.max(deep, tall * Math.pow(1 - d, 1.25) + s.size * 0.12 * (1 - d));
        }
        return Math.max(0, deep + (noise(s.x + x, 84, s.z + z, 3) - 0.5) * 2.2 * (1 - u));
    }

    /** Îles d'où tombe une chute : centre et hauteur, taille, numéro. */
    static List<double[]> springs() {
        List<double[]> out = new ArrayList<>();
        for (Isle s : ISLES) if (s.kind == Kind.FALL) out.add(new double[]{s.x, s.y, s.z, s.id});
        return out;
    }

    /** Distance du centre au bord dans une direction. */
    static int edge(double[] spring, double fx, double fz) {
        Isle s = ISLES.get((int) spring[3]);
        int d = 4;
        while (d < 30 && Math.hypot(fx * d, fz * d) <= shore(s, (int) Math.round(fx * d), (int) Math.round(fz * d))) d++;
        return d;
    }

    /** Vrai si une autre île passe au-dessus de ce point. */
    static boolean under(double[] spring, double x, double z, double margin) {
        for (Isle s : ISLES) if (s.id != (int) spring[3] && Math.hypot(s.x - x, s.z - z) < s.size * 1.25 + margin) return true;
        return false;
    }

    /** Dessus vallonné, dessous en cône inversé hérissé de stalactites. Rend la hauteur du sol au centre. */
    private static int[] body(TemplePlan plan, Isle s) {
        int reach = (int) s.size + 5, middle = s.y;
        for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) {
            double u = Math.hypot(x, z) / shore(s, x, z);
            if (u > 1) continue;
            double flat = smooth((u - 0.35) / 0.3), hill = (noise(s.x + x, 82, s.z + z, 6) - 0.4) * 5 * flat * (1 - u) * 2;
            int top = s.y + (int) Math.round(hill - (u > 0.86 ? 1 : 0));
            int deep = (int) Math.round(depth(s, x, z, u));
            for (int k = 0; k <= 1 + deep; k++) {
                int px = s.x + x, py = top - k, pz = s.z + z;
                plan.set(px, py, pz, k == 0 ? Terrain.ground(px, py, pz) : Terrain.rock(px, py, pz));
            }
            if (x == 0 && z == 0) middle = top;
            // Quelques racines pendent sous la roche, plus longues vers le milieu.
            double h = hash(s.x + x, 85, s.z + z);
            int under = top - 2 - deep;
            if (h < 0.035 && u > 0.2 && deep > 1) {
                int length = 2 + (int) (h / 0.035 * 5);
                boolean root = hash(s.x + x, 88, s.z + z) < 0.4;
                for (int k = 0; k < length; k++) plan.set(s.x + x, under - k, s.z + z, root && k < 2 ? TempleBlocks.of(TempleBlocks.LOG) : TempleBlocks.of(TempleBlocks.VINES));
            }
        }
        return new int[]{middle};
    }

    /** Jardin au pied du grand arbre : mousse, fleurs, un banc et un coffre de graines. */
    private static void garden(TemplePlan plan, Isle s, int y) {
        int n = (int) s.size;
        for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) {
            double r = Math.hypot(x, z) / shore(s, x, z);
            if (r > 0.9) continue;
            int top = y + 9;
            while (top > y - 8 && !(plan.get(s.x + x, top, s.z + z) != null && plan.get(s.x + x, top, s.z + z).canOcclude() && plan.get(s.x + x, top + 1, s.z + z) == null)) top--;
            BlockState on = plan.get(s.x + x, top, s.z + z);
            if (top <= y - 8 || on.is(TempleBlocks.LOG.get()) || on.is(TempleBlocks.LEAVES.get()) || on == GLASS) continue;
            double h = hash(s.x + x, 191, s.z + z);
            if (noise(s.x + x, 192, s.z + z, 4) > 0.38) plan.set(s.x + x, top, s.z + z, TempleBlocks.of(TempleBlocks.MOSS)); else continue;
            if (h < 0.3) plan.set(s.x + x, top + 1, s.z + z, TempleBlocks.of(h < 0.05 ? TempleBlocks.BLOOM : TempleBlocks.SPROUTS));
        }
        int cx = s.x + (int) Math.round(Math.cos(s.angle + 0.8) * s.size * 0.5), cz = s.z + (int) Math.round(Math.sin(s.angle + 0.8) * s.size * 0.5), cy = y + 6;
        while (cy > y - 6 && (plan.get(cx, cy - 1, cz) == null || !plan.get(cx, cy - 1, cz).canOcclude())) cy--;
        Renewal.chest(plan, cx, cy, cz, net.minecraft.core.Direction.getNearest(-Math.cos(s.angle), 0, -Math.sin(s.angle)), "garden");
    }

    private static void temple(TemplePlan plan, Isle s, int y) {
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
            double r = Math.hypot(x, z);
            if (r > 7.2) continue;
            for (int k = 0; k < 3; k++) plan.set(s.x + x, y - k, s.z + z, brick(s.x + x, y - k, s.z + z));
            plan.set(s.x + x, y + 1, s.z + z, r > 6.2 ? slab(false) : r > 5.2 ? TRIM : r < 1.5 ? CARVED : slate(s.x + x, 0, s.z + z));
            for (int k = 0; k <= 7; k++) { // coupole éventrée
                double d = Math.hypot(r, k * 0.95);
                if (d > 6.4 || d <= 5.3 || noise(s.x + x, k + 90, s.z + z, 4) > 0.6) continue;
                plan.set(s.x + x, y + 9 + k, s.z + z, k == 0 ? TRIM : k == 3 ? BRONZE : brick(s.x + x, y + k, s.z + z));
            }
        }
        for (int c = 0; c < 8; c++) {
            double a = c * Math.PI / 4 + 0.39;
            int x = s.x + (int) Math.round(Math.cos(a) * 5.4), z = s.z + (int) Math.round(Math.sin(a) * 5.4), top = hash(s.id, c, 161) < 0.3 ? 3 + c % 3 : 8;
            for (int k = 2; k <= top; k++) plan.set(x, y + k, z, k == 2 || k == 8 ? CARVED : basalt(Direction.Axis.Y));
        }
        plan.set(s.x, y + 2, s.z, CARVED);
        plan.crystal(s.x, y + 3, s.z, 5, 1, s.id + 40);
        Renewal.chest(plan, s.x + 3, y + 2, s.z, net.minecraft.core.Direction.WEST, "temple");
    }

    /** Un cristal géant qui transperce l'île de part en part, taillé en pointe aux deux bouts. */
    private static void crystal(TemplePlan plan, Isle s, int y) {
        spindle(plan, s.x, y, s.z, s.size * 1.75, s.size * 2.05, 3.7, s.id + 50);
        for (int k = 0; k < 7; k++) {
            double a = k * 0.9 + hash(s.id, k, 162), d = 4 + hash(s.id, k, 163) * 3;
            plan.crystal(s.x + Math.cos(a) * d, y - 1, s.z + Math.sin(a) * d, 4 + (int) (hash(s.id, k, 164) * 8), 1 + hash(s.id, k, 165), s.id * 9 + k);
        }
        // Trois éclats percent aussi le dessous, serrés contre le grand.
        for (int k = 0; k < 3; k++) {
            double a = k * 2.1 + s.id, d = 3;
            spindle(plan, s.x + Math.cos(a) * d, y - s.size * 0.5, s.z + Math.sin(a) * d, s.size * (0.62 + 0.3 * hash(s.id, k, 166)), 2, 1.3, s.id * 7 + k);
        }
    }

    /** Fuseau de cristal : pointe en bas, pointe en haut, légèrement penché. */
    private static void spindle(TemplePlan plan, double cx, double cy, double cz, double down, double up, double girth, int seed) {
        double lx = (hash(seed, 1, 70) - 0.5) * 0.3, lz = (hash(seed, 2, 70) - 0.5) * 0.3;
        BlockState gem = gem(cx, cz);
        for (int k = -(int) down; k <= up; k++) {
            double t = k < 0 ? -k / down : k / up, r = girth * (k < 0 ? (1 - t) * 0.72 : t < 0.35 ? 1 : 1 - (t - 0.35) / 0.65) + 0.35, ox = cx + lx * k, oz = cz + lz * k;
            for (int x = (int) Math.floor(ox - r); x <= ox + r; x++) for (int z = (int) Math.floor(oz - r); z <= oz + r; z++)
                if (Math.abs(x - ox) + Math.abs(z - oz) <= r + 0.2) plan.set(x, (int) Math.round(cy + k), z, gem);
        }
    }

    private static void tower(TemplePlan plan, Isle s, int y) {
        double lean = 0.12, lx = Math.cos(s.angle + 1) * lean, lz = Math.sin(s.angle + 1) * lean;
        for (int k = -3; k < 22; k++) for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            double r = Math.hypot(x, z), outer = k < 1 ? 5.6 : k > 15 && k < 18 ? 5.4 : 4.6, turn = Math.atan2(z, x) / (2 * Math.PI) + 1;
            if (r > outer || (r < outer - 1.5 && k > 0 && k % 7 != 0)) continue;
            if (k > 9 + 12 * noise((int) (Math.cos(turn * 6.28) * 6) + s.x, 87, (int) (Math.sin(turn * 6.28) * 6) + s.z, 5)) continue; // sommet brisé
            int px = s.x + x + (int) Math.round(lx * Math.max(0, k)), pz = s.z + z + (int) Math.round(lz * Math.max(0, k));
            double slit = (turn * 6) % 1;
            boolean window = k % 7 > 2 && k % 7 < 6 && Math.abs(slit - 0.5) < 0.1 && k > 0;
            plan.set(px, y + k, pz, window ? (r > outer - 1 ? GLASS : LIGHT) : k == 1 || k == 16 ? TRIM : k % 7 == 0 && r > outer - 1 ? CARVED : brick(px, y + k, pz));
        }
        // Une porte côté arène, une pièce, un coffre.
        for (int d = 0; d <= 6; d++) for (int w = -1; w <= 1; w++) for (int k = 2; k <= 4; k++) {
            int px = s.x - (int) Math.round(Math.cos(s.angle) * d - Math.sin(s.angle) * w), pz = s.z - (int) Math.round(Math.sin(s.angle) * d + Math.cos(s.angle) * w);
            if (k < 4 || w == 0) plan.set(px, y + k, pz, AIR);
        }
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (Math.hypot(x, z) < 3.2) for (int k = 1; k <= 6; k++) plan.set(s.x + x, y + k, s.z + z, k == 1 ? slate(s.x + x, 0, s.z + z) : AIR);
        Renewal.chest(plan, s.x + (int) Math.round(Math.cos(s.angle) * 2), y + 2, s.z + (int) Math.round(Math.sin(s.angle) * 2), net.minecraft.core.Direction.getNearest(-Math.cos(s.angle), 0, -Math.sin(s.angle)), "tower");
        plan.set(s.x + (int) Math.round(-Math.sin(s.angle) * 2), y + 2, s.z + (int) Math.round(Math.cos(s.angle) * 2), Blocks.LANTERN.defaultBlockState());
        plan.rubble(s.x + (int) (Math.cos(s.angle + 1) * 8), y + 1, s.z + (int) (Math.sin(s.angle + 1) * 8), 2, s.id + 400);
    }

    /** Crâne d'un ancien dragon, tourné vers l'arène, les orbites encore allumées. */
    private static void skull(TemplePlan plan, Isle s, int y) {
        double fx = -Math.cos(s.angle), fz = -Math.sin(s.angle);
        for (int a = -11; a <= 17; a++) for (int c = -8; c <= 8; c++) for (int k = -1; k <= 17; k++) {
            int x = s.x + (int) Math.round(fx * a - fz * c), z = s.z + (int) Math.round(fz * a + fx * c), ac = Math.abs(c);
            double brain = Math.hypot(Math.hypot((a + 3) / 7.0, c / 6.2), (k - 9) / 6.2);
            boolean upper = a > 0 && a < 17 && ac < 4.9 - a * 0.16 && k >= 5 && k < 11.5 - a * 0.33, lower = a > -4 && a < 15 && ac < 4.4 - a * 0.14 && ac > 1.2 - (a > 11 ? 2 : 0) && k >= 0 && k < 2;
            boolean cheek = a > -5 && a < 0 && ac > 3.4 && ac < 5.2 && k >= 0 && k < 8;
            boolean socket = Math.hypot(Math.hypot((a - 3.6) * 0.8, (ac - 4.4) * 0.95), k - 9.4) < 2.8, nostril = a > 11 && a < 16 && ac > 0.6 && ac < 2.6 && upper && k > 11 - a * 0.33 - 1.6;
            if (socket) { plan.set(x, y + k, z, ac == 3 && k == 9 && a == 1 ? LIGHT : a == 2 && ac > 2 && ac < 5 && k > 8 && k < 11 ? GLASS : AIR); continue; }
            if (nostril) { plan.set(x, y + k, z, Blocks.OBSIDIAN.defaultBlockState()); continue; }
            if (brain < 1 && k > 3 || upper || lower || cheek) plan.set(x, y + k, z, brain < 0.72 && !upper && !cheek ? Blocks.OBSIDIAN.defaultBlockState() : bone(a, k, c));
        }
        for (int side = -1; side <= 1; side += 2) {
            for (double t = 0; t <= 1; t += 0.02) { // cornes
                double a = -6 - 12 * t, c = side * (4.5 + 8 * Math.sin(t * 2)), k = 13 + 11 * t - 5 * t * t * t;
                plan.blob(s.x + fx * a - fz * c, y + k, s.z + fz * a + fx * c, 2.1 * (1 - t) + 0.4, (px, py, pz) -> basalt(Direction.Axis.Y));
            }
            for (double t = 0; t <= 1; t += 0.05) { // arcade au-dessus de l'orbite
                double a = -2 + 8 * t, c = side * (5.6 - 1.8 * t), k = 12.6 - 1.2 * t;
                plan.blob(s.x + fx * a - fz * c, y + k, s.z + fz * a + fx * c, 1.1, SkyIslands::bone);
            }
            for (int a = 1; a < 17; a += 2) { // crocs, plus longs devant
                double c = side * Math.max(0.8, 4.4 - a * 0.16);
                for (int k = 0; k < (a == 13 || a == 7 ? 3 : 2); k++) plan.set(s.x + (int) Math.round(fx * a - fz * c), y + 4 - k, s.z + (int) Math.round(fz * a + fx * c), Blocks.CALCITE.defaultBlockState());
            }
        }
    }

    /** Au fond de la gueule, derrière les crocs. */
    private static void hoard(TemplePlan plan, Isle s, int y) {
        double fx = -Math.cos(s.angle), fz = -Math.sin(s.angle);
        for (int a = 1; a <= 12; a++) for (int c = -2; c <= 2; c++) for (int k = 1; k <= 4; k++) plan.set(s.x + (int) Math.round(fx * a - fz * c), y + k, s.z + (int) Math.round(fz * a + fx * c), k == 1 ? Blocks.BONE_BLOCK.defaultBlockState() : AIR);
        Renewal.chest(plan, s.x + (int) Math.round(fx * 2), y + 2, s.z + (int) Math.round(fz * 2), net.minecraft.core.Direction.getNearest(fx, 0, fz), "skull");
    }

    private static BlockState bone(int a, int k, int c) {
        return (hash(a, k, c) < 0.12 ? Blocks.CALCITE : Blocks.BONE_BLOCK).defaultBlockState();
    }

    /** Arche circulaire gravée, face à l'arène, un éclat en suspens au milieu. */
    private static void gate(TemplePlan plan, Isle s, int y) {
        double sx = -Math.sin(s.angle), sz = Math.cos(s.angle), fx = Math.cos(s.angle), fz = Math.sin(s.angle);
        for (int c = -10; c <= 10; c++) for (int k = -10; k <= 10; k++) for (int q = -1; q <= 1; q++) {
            double r = Math.hypot(c, k), turn = Math.atan2(k, c) / (2 * Math.PI) + 1;
            if (r > 9.4 || r < 7 || (turn > 1.13 && turn < 1.2) || (Math.abs(q) == 1 && r > 8.8)) continue;
            int x = s.x + (int) Math.round(sx * c + fx * q), z = s.z + (int) Math.round(sz * c + fz * q);
            plan.set(x, y + 8 + k, z, r > 8.6 || r < 7.7 ? TRIM : (turn * 24) % 1 < 0.45 ? GLASS : q == 0 ? LIGHT : Blocks.OBSIDIAN.defaultBlockState());
        }
        plan.crystal(s.x, y - 1, s.z, 9, 1.6, s.id + 60); // l'éclat est planté dans le sol, au milieu de l'arche
        for (int side = -1; side <= 1; side += 2) plan.blob(s.x + sx * side * 7, y, s.z + sz * side * 7, 2.6, TemplePlan::brick);
    }

    /** Passerelle de dalles usées entre deux îles assez proches. */
    private static void footbridge(TemplePlan plan, Isle a, Isle b) {
        double dx = b.x - a.x, dz = b.z - a.z, length = Math.hypot(dx, dz), sx = -dz / length, sz = dx / length;
        if (length > 74 || a.id % 3 == 2) return;
        double from = a.size * 0.8 / length, to = 1 - b.size * 0.8 / length;
        int before = Integer.MIN_VALUE;
        for (double t = from; t <= to; t += 0.4 / length) {
            double u = (t - from) / (to - from), y = a.y + (b.y - a.y) * smooth(u) - Math.sin(u * Math.PI) * 5 + 0.5;
            int level = (int) Math.floor(y), link = before == Integer.MIN_VALUE || before == level ? 99 : Math.min(before, level);
            before = level;
            boolean worn = noise((int) (t * length), 88, a.id * 50, 5) > 0.66; // travées usées : plus étroites, mais on passe
            for (int w = -1; w <= (worn ? 0 : 1); w++) {
                int x = (int) Math.round(a.x + dx * t + sx * w), z = (int) Math.round(a.z + dz * t + sz * w), py = (int) Math.floor(y);
                if (link == 99 && plan.get(x, py + 1, z) != null) continue;
                if (link != 99) { // la marche entre deux niveaux est pleine : tout se touche
                    plan.set(x, link, z, brick(x, link, z));
                    plan.set(x, link + 1, z, slab(false));
                    continue;
                }
                plan.set(x, py, z, Blocks.TUFF_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, y - py > 0.5 ? SlabType.TOP : SlabType.BOTTOM));
            }
        }
    }

    /** Ceinture de rochers entre les îles, comme si tout avait été arraché du même sol. */
    private static void belt(TemplePlan plan) {
        for (int i = 0; i < 130; i++) {
            double a = i * 2 * Math.PI / 130 + hash(i, 0, 170) * 0.06, r = 134 + 11 * Math.sin(a * 5) + (hash(i, 1, 170) - 0.5) * 16, y = 53 + 8 * Math.sin(a * 7 + 1) + (hash(i, 2, 170) - 0.5) * 16, big = hash(i, 3, 170);
            double x = Math.cos(a) * r, z = Math.sin(a) * r, size = 0.7 + big * big * 2.8;
            if (size < 2.5) continue; // les petits cailloux qui volaient tout seuls ont disparu
            boolean crowded = false;
            for (Isle s : ISLES) crowded |= Math.hypot(s.x - x, s.z - z) < s.size + 7 && y > s.y - s.size - 3 && y < s.y + 28;
            if (crowded) continue; // ne masque pas les îles
            plan.blob(x, y, z, size, Terrain::rock);
            if (size > 1.6) { // un vrai petit îlot : dessus plat, dessous en pointe, assez gros pour tenir
                plan.blob(x + size, y - 0.6, z + 0.6, size * 0.9, Terrain::rock);
                plan.blob(x - size * 0.8, y - 0.4, z - size * 0.6, size * 0.85, Terrain::rock);
                plan.blob(x, y - size * 1.1, z, size * 0.75, Terrain::rock);
                plan.blob(x, y - size * 1.9, z, size * 0.45, Terrain::rock);
                if (i % 4 == 0) plan.crystal(x, y + size * 0.5, z, 3 + (int) (size * 1.5), 0.8, i + 500);
            }
        }
    }

    // ------------------------------------------------------------------ sommets

    /** Les grands sommets se penchent vers l'arène (Terrain.bend). Un sur deux est veiné de cristal, et une rivière naît sous son croc (Flow). */
    private static void summits(TemplePlan plan) {
        Terrain.overhang(plan);
        for (int i = 0; i < 8; i++) {
            Terrain.Peak p = Terrain.PEAKS.get(i);
            double r = Math.hypot(p.x(), p.z()), fx = -p.x() / r, fz = -p.z() / r;
            int shards = i % 2 == 0 ? 9 : 4;
            for (int k = 0; k < shards; k++) { // éclats sur l'épaule, côté extérieur et flancs : la face vers l'arène reste au croc
                double turn = Math.atan2(-fz, -fx) + (k - (shards - 1) / 2.0) * 0.36, d = 7 + hash(i, k, 172) * 9, x = p.x() + Math.cos(turn) * d, z = p.z() + Math.sin(turn) * d;
                plan.crystal(x, Terrain.at(x, z) - 3, z, (i % 2 == 0 ? 8 : 5) + (int) (hash(i, k, 173) * 9), 1.2 + hash(i, k, 174) * 1.2, i * 20 + k + 710);
            }
            if (i % 2 == 1) continue;
            // Le bout du croc est mangé par le cristal : la pierre devient violette puis cède la place.
            int[] tip = Terrain.tip(p);
            for (int x = tip[0] - 9; x <= tip[0] + 9; x++) for (int z = tip[2] - 9; z <= tip[2] + 9; z++) for (int y = tip[1] - 13; y <= tip[1]; y++) {
                BlockState s = plan.get(x, y, z);
                if (s != null && !s.isAir() && y > tip[1] - 9 + noise(x, y, z, 3) * 9) plan.set(x, y, z, GLASS);
            }
        }
    }
}
