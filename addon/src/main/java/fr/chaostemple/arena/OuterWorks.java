package fr.chaostemple.arena;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

import static fr.chaostemple.arena.TemplePlan.*;

/** Tout ce qui entoure le sanctuaire : statues, seconde enceinte, cité basse, squelette, cristaux, îlots. */
final class OuterWorks {
    static final double WALL = 121;

    private OuterWorks() {}

    static void build(TemplePlan plan) {
        city(plan);
        wall(plan);
        bastions(plan);
        outerGates(plan);
        statues(plan);
        skeleton(plan);
        crystals(plan);
        SkyIslands.build(plan);
        bridges(plan);
        spires(plan);
    }

    /** Une maison ou un petit temple de la cité basse. */
    private record Site(int x, int z, int w, int d, int y, boolean shrine, int id) {}

    private static List<Site> sites() {
        List<Site> out = new ArrayList<>();
        for (int i = 0; i < 48; i++) {
            boolean near = i % 2 == 0;
            double r = near ? 135 : 152 + hash(i, 1, 90) * 6, a = (i / 2 + (near ? 0.5 : 0.1)) * 2 * Math.PI / 24 + (hash(i, 2, 90) - 0.5) * 0.08;
            int cx = (int) Math.round(Math.cos(a) * r), cz = (int) Math.round(Math.sin(a) * r);
            if (Math.min(Math.abs(cx), Math.abs(cz)) < 14 || nearSkeleton(cx, cz, 19) || fissure(cx, cz, r) < 10) continue;
            out.add(new Site(cx, cz, 4 + (int) (hash(i, 3, 90) * 3), 4 + (int) (hash(i, 4, 90) * 4), height(cx, cz), hash(i, 5, 90) < 0.22, i));
        }
        return out;
    }

    /** Quatre réacteurs suspendus au-dessus du gouffre : cœur de plasma, deux anneaux, quatre stabilisateurs. */
    static void reactors(TemplePlan plan) {
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + i * Math.PI / 2;
            int cx = (int) Math.round(Math.cos(a) * 140), cy = 57, cz = (int) Math.round(Math.sin(a) * 140);
            plan.blob(cx, cy, cz, 8.4, (x, y, z) -> {
                double r = Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy) + (z - cz) * (z - cz));
                return r < 6 ? null : noise(x, y, z, 4) > 0.6 ? fr.chaostemple.TempleBlocks.of(fr.chaostemple.TempleBlocks.AWAKENED) : fr.chaostemple.TempleBlocks.of(fr.chaostemple.TempleBlocks.PLASMA);
            });
            double ca = Math.cos(a), sa = Math.sin(a);
            for (int k = 0; k < 360; k++) {
                double t = Math.toRadians(k), u = Math.cos(t) * 13.5, v = Math.sin(t) * 13.5;
                for (int w = 0; w < 2; w++) { // anneau vertical face à l'arène, anneau incliné
                    double s = w == 0 ? 1 : 0.86, up = w == 0 ? v : v * 0.45, side = u, depth = w == 0 ? 0 : v * 0.9;
                    if (w == 1 && k % 60 < 14) continue;
                    for (int e = 0; e < 2; e++) {
                        double q = s * (1 + e * 0.07);
                        plan.set((int) Math.round(cx - sa * side * q + ca * depth * q), (int) Math.round(cy + up * q), (int) Math.round(cz + ca * side * q + sa * depth * q), k % 30 < 5 ? GILDED : e == 0 ? TRIM : Blocks.OBSIDIAN.defaultBlockState());
                    }
                }
            }
            for (int s = 0; s < 4; s++) { // stabilisateurs et leurs faisceaux
                int du = s == 0 ? 1 : s == 1 ? -1 : 0, dv = s == 2 ? 1 : s == 3 ? -1 : 0;
                for (int d = 9; d <= 17; d++) for (int p = -2; p <= 2; p++) for (int q = -2; q <= 2; q++) {
                    int m = Math.max(Math.abs(p), Math.abs(q));
                    if (d < 12 ? m > 0 : d < 13 ? m > 1 : Math.abs(p) + Math.abs(q) == 4) continue;
                    double side = du * d + (du == 0 ? p : 0), up = dv * d + (dv == 0 ? (du == 0 ? 0 : p) : 0), depth = q;
                    plan.set((int) Math.round(cx - sa * side + ca * depth), (int) Math.round(cy + up), (int) Math.round(cz + ca * side + sa * depth), d < 12 ? GLASS : d == 13 || d == 17 ? BRONZE : m == 0 || d == 15 ? GILDED : TRIM);
                }
            }
        }
    }

    static int height(int x, int z) {
        return (int) Math.round(Math.max(3, Math.min(24, Terrain.natural(x, z))));
    }

    /** Centres des carrés de tombes. */
    static List<int[]> graveyards() {
        List<int[]> out = new ArrayList<>();
        for (int c = 0; c < 9; c++) {
            double a = (c + 0.37) * 2 * Math.PI / 9;
            int cx = (int) Math.round(Math.cos(a) * 144), cz = (int) Math.round(Math.sin(a) * 144);
            if (Math.min(Math.abs(cx), Math.abs(cz)) < 18 || nearSkeleton(cx, cz, 18) || fissure(cx, cz, 144) < 11) continue;
            out.add(new int[]{cx, height(cx, cz), cz});
        }
        return out;
    }

    /** Tout ce que le relief doit aplanir pour porter une construction. */
    static List<Terrain.Pad> pads() {
        List<Terrain.Pad> out = new ArrayList<>();
        for (double t = 0; t <= 1.12; t += 0.08) { double[] p = spine(Math.min(t, 1.08)); out.add(new Terrain.Pad(p[0], p[2], 11, BONE_GROUND)); }
        for (int[] g : graveyards()) out.add(new Terrain.Pad(g[0], g[2], 9, g[1]));
        for (Site s : sites()) out.add(new Terrain.Pad(s.x, s.z, s.shrine ? 7 : Math.hypot(s.w, s.d) * 0.85 + 1, s.y));
        for (int i = 0; i < 4; i++) { double a = Math.PI / 4 + i * Math.PI / 2; out.add(new Terrain.Pad(Math.cos(a) * 110, Math.sin(a) * 110, 10.5, TOWER_BASE)); }
        return out;
    }

    /** Prolonge une construction jusqu'à la roche quand elle surplombe le gouffre. */
    private static void foundation(TemplePlan plan, int x, int y, int z) {
        for (int k = y - 1, low = Terrain.at(x, z); k > low; k--) plan.set(x, k, z, brick(x, k, z));
    }

    // ------------------------------------------------------------------ seconde enceinte

    private static void wall(TemplePlan plan) {
        for (int x = -126; x <= 126; x++) for (int z = -126; z <= 126; z++) {
            double r = Math.hypot(x, z);
            if (Math.abs(r - WALL) > 2.4 || Math.min(Math.abs(x), Math.abs(z)) < 8) continue;
            double t = Math.atan2(z, x) / (2 * Math.PI) + 1, whole = smooth((noise(x, 31, z, 21) - 0.28) / 0.3);
            double height = 1 + 13 * whole + noise(x, 5, z, 3) * 4 * (1 - whole * 0.6);
            boolean core = Math.abs(r - WALL) < 1.5;
            double bay = Math.abs((t * 64) % 1 - 0.5);
            int base = Terrain.PLAIN;
            foundation(plan, x, base - 6, z);
            for (int y = -6; y <= height && y <= 14; y++) {
                boolean pier = bay > 0.36, course = y == 2 || y == 10;
                if (!core && !pier && !course && y > 2) continue;
                if (core && y >= 5 && y <= 7 && bay < 0.07) continue; // meurtrière
                if (whole <= 0.95 && y > height - 2 && hash(x, y, z) < 0.35) continue; // mur cassé : dents irrégulières ; mur entier : plein jusqu'au parapet
                plan.set(x, base + y, z, y == 10 ? (hash(x, y, z) < 0.18 ? GILDED : TRIM) : pier ? slate(x, y, z) : y < 2 ? pick(hash(x, y, z), Blocks.BLACKSTONE, Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE_BRICKS) : brick(x, y, z));
            }
            if (whole > 0.95 && !core && (int) ((t * 256) % 2) == 0) for (int y = 15; y < 17; y++) plan.set(x, base + y, z, brick(x, y, z));
            else if (whole > 0.95 && core) plan.set(x, base + 15, z, slab(false));
        }
        for (int i = 0; i < 40; i++) {
            double a = i * 2 * Math.PI / 40;
            if (noise((int) (Math.cos(a) * WALL), 31, (int) (Math.sin(a) * WALL), 21) < 0.42)
                plan.rubble((int) (Math.cos(a) * (WALL + 6)), Terrain.PLAIN - 1, (int) (Math.sin(a) * (WALL + 6)), 7, i + 200);
        }
    }

    private static void bastions(TemplePlan plan) {
        for (int i = 0; i < 12; i++) {
            double a = (i + 0.5) * Math.PI / 6;
            int cx = (int) Math.round(Math.cos(a) * WALL), cz = (int) Math.round(Math.sin(a) * WALL), base = Terrain.PLAIN;
            boolean whole = hash(i, 1, 80) < 0.5;
            int top = whole ? 22 : 8 + (int) (hash(i, 2, 80) * 9);
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
                double r = Math.hypot(x, z), turn = Math.atan2(z, x) / (2 * Math.PI) + 1;
                if (r <= 7.6) foundation(plan, cx + x, base - 6, cz + z);
                for (int y = -6; y <= top; y++) {
                    double outer = y < 2 ? 7.6 : y > 17 ? 7.6 : 6.6;
                    if (r > outer || (r < (y > 17 ? 5.6 : 4.6) && y > 0 && y != 10 && y != 18)) continue;
                    if (!whole && y > top - 5 && noise(cx + x, y, cz + z, 4) > 0.45) continue;
                    double slit = (turn * 8) % 1;
                    if (y >= 5 && y <= 7 && Math.abs(slit - 0.5) < 0.09) { plan.set(cx + x, base + y, cz + z, r > outer - 1 ? GLASS : LIGHT); continue; }
                    if (y > 20 && (r < outer - 1 || (int) (turn * 20) % 2 == 0)) continue;
                    plan.set(cx + x, base + y, cz + z, y == 2 || y == 17 ? TRIM : y == 18 && hash(x, i, z) < 0.3 ? GILDED : r > outer - 1 && (int) (turn * 16) % 4 == 0 ? basalt(Direction.Axis.Y) : brick(cx + x, y, cz + z));
                }
            }
            if (whole) plan.crystal(cx, base + 19, cz, 12, 2.4, i + 90);
            else plan.rubble(cx + (int) (Math.cos(a) * 10), base - 1, cz + (int) (Math.sin(a) * 10), 8, i + 90);
        }
    }

    /** Portes de la cité, dans l'axe de celles du sanctuaire : les mêmes, plus petites. */
    private static void outerGates(TemplePlan plan) {
        for (int g = 0; g < 4; g++) Renewal.gate(plan, g, (int) WALL + 1, Terrain.PLAIN, 0.72);
    }

    // ------------------------------------------------------------------ statues

    /** Quatre dragons de pierre assis, tournés vers le sanctuaire. */
    private static void statues(TemplePlan plan) {
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + i * Math.PI / 2;
            boolean headless = false;
            Frame f = new Frame(plan, Math.cos(a) * 110, TOWER_BASE - 2, Math.sin(a) * 110, -Math.cos(a), -Math.sin(a), i);
            for (int k = 0; k < 4; k++) f.box(-9 + k, 9 - k, -4 + k, k, -8 + k, 8 - k);
            f.limb(-4, 6, 0, 0, 14, 0, 5.2, 4.2);                  // corps
            f.limb(0, 14, 0, 2, 19, 0, 4.2, 2.6);                  // poitrail
            f.limb(2, 19, 0, 1, 25, 0, 2.6, 2.0);                  // cou
            if (!headless) {
                f.limb(1, 25, 0, 4, 28, 0, 2.0, 2.3);
                f.limb(4, 28, 0, 9, 27, 0, 2.4, 1.3);              // gueule
                for (int s = -1; s <= 1; s += 2) {
                    f.horn(3, 30, s * 1.6, -3, 34, s * 3.6);
                    f.at(6, 29, s * 2, LIGHT);
                    f.at(6, 28, s * 2, LIGHT);
                }
            } else plan.rubble((int) (Math.cos(a) * 98), TOWER_BASE + 1, (int) (Math.sin(a) * 98), 5, 300);
            for (int s = -1; s <= 1; s += 2) {
                f.limb(-3, 7, s * 4.5, 2, 4, s * 5.5, 3.2, 2.4);   // cuisse
                f.limb(2, 4, s * 5.5, 5, 4, s * 5.5, 1.8, 1.6);
                f.limb(2, 15, s * 3.2, 5, 9, s * 3.4, 1.9, 1.5);   // patte avant
                f.limb(5, 9, s * 3.4, 6, 4, s * 3.4, 1.5, 1.7);
                f.wing(s, headless && s > 0);
            }
            for (double t = 0; t < 1; t += 0.03)                   // queue enroulée
                f.ball(-5 - 3 * Math.sin(t * 3), 4.5, 9 * Math.sin(t * 2.6 - 0.2), 2.4 - 1.5 * t);
            f.ball(5, 15, 0, 1.2);
            for (int y = 14; y < 17; y++) f.at(6, y, 0, y == 15 ? LIGHT : GLASS); // coeur de chaos
        }
    }

    /** Repère local : X vers l'avant, Y vers le haut, Z sur le côté. */
    private record Frame(TemplePlan plan, double ox, int oy, double oz, double fx, double fz, int seed) {
        int wx(double x, double z) { return (int) Math.round(ox + fx * x - fz * z); }
        int wz(double x, double z) { return (int) Math.round(oz + fz * x + fx * z); }

        void at(double x, double y, double z, BlockState s) { plan.set(wx(x, z), oy + (int) Math.round(y), wz(x, z), s); }

        void ball(double x, double y, double z, double r) {
            plan.blob(ox + fx * x - fz * z, oy + y, oz + fz * x + fx * z, r, Frame::stone);
        }

        void limb(double x0, double y0, double z0, double x1, double y1, double z1, double r0, double r1) {
            for (double t = 0; t <= 1; t += 0.06) ball(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, z0 + (z1 - z0) * t, r0 + (r1 - r0) * t);
        }

        void horn(double x0, double y0, double z0, double x1, double y1, double z1) {
            for (double t = 0; t <= 1; t += 0.08) at(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t * t, z0 + (z1 - z0) * t, Blocks.POLISHED_BASALT.defaultBlockState());
        }

        /** Aile repliée, dressée derrière l'épaule. */
        void wing(int side, boolean broken) {
            for (double u = 0; u <= 1; u += 0.03) for (double v = 0; v <= 1; v += 0.03) {
                double top = 15 + 13 * Math.sin(u * 2.2), low = 8 + 5 * u + 2.5 * Math.abs(Math.sin(u * 9));
                double y = low + (top - low) * v;
                if (broken && y > 17 + noise((int) (u * 20), 3, seed, 4) * 5) continue;
                double x = -2 - 10 * u, z = side * (4 + 4.5 * Math.sin(u * 2.4));
                boolean bone = v > 0.93 || Math.abs((u * 4) % 1 - 0.5) < 0.09;
                at(x, y, z, bone ? TRIM : Blocks.DEEPSLATE_TILES.defaultBlockState());
            }
        }

        void box(int x0, int x1, int y0, int y1, int z0, int z1) {
            for (double x = x0; x <= x1; x += 0.5) for (double z = z0; z <= z1; z += 0.5) for (int y = y0; y <= y1; y++)
                at(x, y, z, y == y1 && (x < x0 + 1 || x > x1 - 1 || z < z0 + 1 || z > z1 - 1) ? (hash((int) x, y, (int) z) < 0.3 ? GILDED : CARVED) : brick((int) x, y, (int) z));
        }

        static BlockState stone(int x, int y, int z) {
            double n = noise(x, y, z, 4);
            return (n > 0.68 ? Blocks.COBBLED_DEEPSLATE : n < 0.32 ? Blocks.POLISHED_DEEPSLATE : hash(x, y, z) < 0.3 ? Blocks.TUFF : Blocks.POLISHED_TUFF).defaultBlockState();
        }
    }

    // ------------------------------------------------------------------ cité basse

    private static void city(TemplePlan plan) {
        for (Site s : sites()) {
            if (s.shrine) shrine(plan, s.x, s.y, s.z, s.id);
            else house(plan, s.x, s.y, s.z, s.w, s.d, 5 + (int) (hash(s.id, 6, 90) * 6), s.id);
        }
    }

    private static void house(TemplePlan plan, int cx, int base, int cz, int w, int d, int h, int seed) {
        int door = (int) (hash(seed, 7, 91) * 4);
        for (int x = -w; x <= w; x++) for (int z = -d; z <= d; z++) {
            boolean ex = Math.abs(x) == w, ez = Math.abs(z) == d;
            int wx = cx + x, wz = cz + z;
            if (!ex && !ez) {
                plan.set(wx, base, wz, noise(wx, 1, wz, 4) > 0.62 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : ((x + z) & 1) == 0 ? slate(wx, 0, wz) : Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                for (int y = -5; y < 0; y++) plan.set(wx, base + y, wz, Blocks.BLACKSTONE.defaultBlockState());
                for (int y = 1; y < 5; y++) plan.set(wx, base + y, wz, AIR);
                // Restes de toiture accrochés aux murs hauts.
                if (noise(wx, 40, wz, 6) > 0.62 && Math.min(w - Math.abs(x), d - Math.abs(z)) < 3) plan.set(wx, base + h, wz, slab(false));
                continue;
            }
            double height = h * (0.35 + 1.1 * noise(wx, 41, wz, 7));
            int along = ex ? z : x;
            boolean corner = ex && ez, doorway = !corner && Math.abs(along) <= 1 && door == (ex ? (x > 0 ? 0 : 1) : (z > 0 ? 2 : 3));
            for (int y = -5; y <= Math.min(height, h) || (corner && y <= h * 0.8); y++) {
                if (doorway && y > 0 && y < 4) continue;
                boolean window = !corner && y >= 3 && y <= 4 && Math.floorMod(along, 4) == 2;
                if (window) { if (hash(wx, y, wz) < 0.3) plan.set(wx, base + y, wz, Blocks.IRON_BARS.defaultBlockState()); continue; }
                plan.set(wx, base + y, wz, corner ? (y == h - 1 ? CARVED : basalt(Direction.Axis.Y)) : y == 1 ? TRIM : hash(seed, 1, 92) < 0.4 ? pale(wx, y, wz) : brick(wx, y, wz));
            }
        }
        roof(plan, cx, base + h, cz, w, d, seed);
        furnish(plan, cx, base + 1, cz, w, d, seed);
        double pick = hash(seed, 8, 91);
        if (pick < 0.4) plan.rubble(cx + w / 2, base + 1, cz - d / 2, 4, seed + 400);
        else if (pick < 0.7) plan.brazier(cx + w / 2, base + 1, cz + d / 2);
        else if (pick < 0.85) plan.crystal(cx, base + 1, cz, 6 + (int) (pick * 5), 1.5, seed);
    }

    /** Toit à deux pans, crevé par endroits. */
    private static void roof(TemplePlan plan, int cx, int y, int cz, int w, int d, int seed) {
        boolean alongZ = d >= w;
        int span = (alongZ ? w : d) + 1, length = (alongZ ? d : w) + 1;
        double gap = 0.42 + hash(seed, 3, 94) * 0.2;
        for (int a = -span; a <= span; a++) for (int b = -length; b <= length; b++) {
            int x = cx + (alongZ ? a : b), z = cz + (alongZ ? b : a), up = span - Math.abs(a);
            boolean gable = Math.abs(b) == length - 1;
            if (gable && Math.abs(a) < span) for (int k = 0; k < up; k++) if (noise(x, y + k, z, 5) < gap + 0.12) plan.set(x, y + k, z, k == up / 2 && a == 0 ? GLASS : pale(x, y + k, z));
            if (noise(x, 60, z, 6) > gap) { if (hash(x, 61, z) < 0.12) plan.set(x, y + up - 1, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState()); continue; }
            Direction in = alongZ ? (a > 0 ? Direction.WEST : Direction.EAST) : (a > 0 ? Direction.NORTH : Direction.SOUTH);
            boolean slate = hash(x, 62, z) < 0.18;
            plan.set(x, y + up, z, a == 0 ? Blocks.DARK_OAK_SLAB.defaultBlockState()
                    : (slate ? Blocks.CRIMSON_STAIRS : Blocks.DARK_OAK_STAIRS).defaultBlockState().setValue(StairBlock.FACING, in));
        }
    }

    /** Ce que les habitants ont laissé. */
    private static void furnish(TemplePlan plan, int cx, int y, int cz, int w, int d, int seed) {
        Block[] stuff = {Blocks.BOOKSHELF, Blocks.CAULDRON, Blocks.SMITHING_TABLE, Blocks.CRAFTING_TABLE, Blocks.COMPOSTER, Blocks.BOOKSHELF, Blocks.CARTOGRAPHY_TABLE, Blocks.HAY_BLOCK, Blocks.COBWEB, Blocks.DAMAGED_ANVIL, Blocks.COBWEB, Blocks.FLETCHING_TABLE};
        for (int k = 0; k < 11; k++) {
            boolean side = hash(seed, k, 101) < 0.5;
            int sx = hash(seed, k, 102) < 0.5 ? -1 : 1;
            int x = side ? sx * (w - 1) : (int) ((hash(seed, k, 103) * 2 - 1) * (w - 1)), z = side ? (int) ((hash(seed, k, 104) * 2 - 1) * (d - 1)) : sx * (d - 1);
            Block b = stuff[(int) (hash(seed, k, 105) * stuff.length)];
            plan.set(cx + x, y, cz + z, b.defaultBlockState());
            if (b == Blocks.BOOKSHELF) { plan.set(cx + x, y + 1, cz + z, b.defaultBlockState()); if (k % 2 == 0) plan.set(cx + x, y + 2, cz + z, b.defaultBlockState()); }
        }
        // Table et tabourets.
        plan.set(cx, y, cz + 1, Blocks.DARK_OAK_FENCE.defaultBlockState());
        plan.set(cx, y + 1, cz + 1, Blocks.DARK_OAK_PRESSURE_PLATE.defaultBlockState());
        plan.set(cx + 1, y, cz + 1, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
        plan.set(cx - 1, y, cz + 1, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
        for (int k = 0; k < 9; k++) {
            int x = cx - 1 + k % 3, z = cz - 2 + k / 3;
            if (plan.get(x, y, z) == null || plan.get(x, y, z).isAir()) plan.set(x, y, z, (k == 4 ? Blocks.RED_CARPET : Blocks.BLACK_CARPET).defaultBlockState());
        }
    }

    /** Maçonnerie claire des maisons, noircie par plaques. */
    private static BlockState pale(int x, int y, int z) {
        double n = noise(x, y, z, 5) + (hash(x, y, z) - 0.5) * 0.08;
        return (n > 0.6 ? Blocks.BLACKSTONE : n > 0.53 ? Blocks.POLISHED_BLACKSTONE_BRICKS : n < 0.3 ? Blocks.END_STONE : Blocks.END_STONE_BRICKS).defaultBlockState();
    }

    /** Petit temple rond à six colonnes. */
    private static void shrine(TemplePlan plan, int cx, int base, int cz, int seed) {
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
            double r = Math.hypot(x, z);
            for (int k = -5; k <= 1; k++) if (r < 7.4 - Math.max(0, k)) plan.set(cx + x, base + k, cz + z, r > 5.4 ? TRIM : slate(cx + x, k, cz + z));
            if (r < 6.4 && r > 3.6 && noise(cx + x, 3, cz + z, 4) < 0.62) plan.set(cx + x, base + 9, cz + z, brick(cx + x, 9, cz + z));
            if (r < 5 && r > 2.4 && noise(cx + x, 4, cz + z, 4) < 0.5) plan.set(cx + x, base + 10, cz + z, slab(false));
        }
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            int x = cx + (int) Math.round(Math.cos(a) * 5), z = cz + (int) Math.round(Math.sin(a) * 5), top = hash(seed, i, 93) < 0.7 ? 8 : 4;
            for (int y = 2; y <= top; y++) plan.set(x, base + y, z, y == 2 || y == 8 ? CARVED : basalt(Direction.Axis.Y));
        }
        plan.crystal(cx, base + 2, cz, 6, 1.3, seed + 7);
    }

    // ------------------------------------------------------------------ squelette du premier gardien

    private static final double BONE_ANGLE = 3.93, BONE_DIST = 146;
    private static final int BONE_GROUND = 8;

    /** Position le long de l'échine, de la queue (0) au crâne (1). */
    static double[] spine(double t) {
        double a = BONE_ANGLE + (t - 0.5) * 0.66, r = BONE_DIST + 5 * Math.sin(t * 5);
        return new double[]{Math.cos(a) * r, BONE_GROUND + 3 + 9 * Math.sin(Math.min(1, t * 1.15) * Math.PI) * (t < 0.9 ? 1 : 0.8), Math.sin(a) * r};
    }

    static boolean nearSkeleton(double x, double z, double margin) {
        for (double t = 0; t <= 1; t += 0.05) { double[] p = spine(t); if (Math.hypot(p[0] - x, p[2] - z) < margin) return true; }
        return false;
    }

    private static BlockState bone(int x, int y, int z) {
        double h = hash(x, y, z);
        return h < 0.12 ? Blocks.CALCITE.defaultBlockState() : Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, h < 0.5 ? Direction.Axis.Y : h < 0.75 ? Direction.Axis.X : Direction.Axis.Z);
    }

    private static void skeleton(TemplePlan plan) {
        for (double t = 0; t <= 1; t += 0.004) {
            double[] p = spine(t);
            plan.blob(p[0], p[1], p[2], 0.8 + 1.5 * Math.sin(Math.min(1, t * 1.3) * Math.PI * 0.8), OuterWorks::bone);
        }
        for (int i = 0; i < 13; i++) {
            double t = 0.3 + i * 0.043;
            double[] p = spine(t), q = spine(t + 0.01);
            double len = Math.hypot(q[0] - p[0], q[2] - p[2]), dx = (q[0] - p[0]) / len, dz = (q[2] - p[2]) / len, size = 5 + 8 * Math.sin((i + 1) / 14.0 * Math.PI);
            for (double k = 0; k < 4; k++) plan.blob(p[0], p[1] + 2 + k, p[2], 1.1 - k * 0.2, OuterWorks::bone); // apophyse
            for (int s = -1; s <= 1; s += 2) {
                double end = hash(i, s, 95) < 0.25 ? 0.55 : 1;                                                  // côtes brisées
                for (double u = 0; u <= end; u += 0.03) {
                    double out = Math.sin(u * 2.5) * size, down = (1 - Math.cos(u * 2.5)) * 0.5 * (p[1] - BONE_GROUND + 3) * 1.1;
                    plan.blob(p[0] - dz * out * s, p[1] - down, p[2] + dx * out * s, 1.25 - 0.5 * u, OuterWorks::bone);
                }
            }
        }
        // Crâne posé au sol, orbites encore ardentes.
        double[] p = spine(1), q = spine(0.98);
        double len = Math.hypot(p[0] - q[0], p[2] - q[2]), dx = (p[0] - q[0]) / len, dz = (p[2] - q[2]) / len;
        double y = p[1] + 2;
        for (double k = 0; k < 15; k += 0.5) plan.blob(p[0] + dx * k, y - k * 0.18, p[2] + dz * k, k < 6 ? 4.3 : 4.3 - (k - 6) * 0.27, OuterWorks::bone);
        for (double k = 3; k < 15; k += 0.5) for (int s = -1; s <= 1; s += 2) plan.blob(p[0] + dx * k - dz * 1.6 * s, y - 4.6 - k * 0.12, p[2] + dz * k + dx * 1.6 * s, 1.1, OuterWorks::bone);
        for (int s = -1; s <= 1; s += 2) {
            plan.blob(p[0] + dx * 5.5 - dz * 3.6 * s, y + 0.8, p[2] + dz * 5.5 + dx * 3.6 * s, 1.7, (bx, by, bz) -> AIR);
            plan.blob(p[0] + dx * 5.2 - dz * 2.6 * s, y + 0.8, p[2] + dz * 5.2 + dx * 2.6 * s, 1.0, (bx, by, bz) -> LIGHT);
            for (double u = 0; u <= 1; u += 0.05) plan.blob(p[0] - dx * u * 9 - dz * (3 + u * 3) * s, y + 3 + 5 * u * u, p[2] - dz * u * 9 + dx * (3 + u * 3) * s, 1.5 - u, OuterWorks::bone);
        }
    }

    // ------------------------------------------------------------------ cristaux et îlots

    static final int HILL_CRYSTALS = 46;

    /** Place et taille d'un cristal des collines, ou null s'il n'a pas été posé : mêmes tirages que crystals(). */
    static double[] hillCrystal(int i) {
        double a = hash(i, 0, 96) * 2 * Math.PI, r = 127 + hash(i, 1, 96) * 56, x = Math.cos(a) * r, z = Math.sin(a) * r;
        if (Math.min(Math.abs(x), Math.abs(z)) < 12 || nearSkeleton(x, z, 9) || Flow.near(x, z, 3)) return null;
        return new double[]{x, Terrain.at(x, z), z, 4 + (int) (hash(i, 2, 96) * 9)};
    }

    private static void crystals(TemplePlan plan) {
        for (int i = 0; i < 74; i++) {
            boolean deep = i >= HILL_CRYSTALS;                 // au fond du gouffre, plus grands
            double a = hash(i, 0, 96) * 2 * Math.PI, r = deep ? 111 + hash(i, 1, 96) * 3 : 127 + hash(i, 1, 96) * 56;
            double x = Math.cos(a) * r, z = Math.sin(a) * r;
            if (Math.min(Math.abs(x), Math.abs(z)) < 12 || nearSkeleton(x, z, 9) || (deep ? Terrain.at(x, z) > -6 : Flow.near(x, z, 3))) continue;
            int big = (deep ? 8 : 4) + (int) (hash(i, 2, 96) * 9);
            plan.crystal(x, Terrain.at(x, z) - 2, z, big + 2, 1.2 + big * 0.11, i);
            for (int k = 0; k < 3; k++) {
                double b = hash(i, k, 97) * 2 * Math.PI;
                plan.crystal(x + Math.cos(b) * 3, Terrain.at(x + Math.cos(b) * 3, z + Math.sin(b) * 3) - 2, z + Math.sin(b) * 3, 3 + (int) (hash(i, k, 98) * big * 0.6), 0.9, i * 5 + k + 1);
            }
        }
    }

    // ------------------------------------------------------------------ ponts et aiguilles de roche

    /** Quatre ponts en pente douce enjambent le gouffre, dans l'axe des portes. */
    private static void bridges(TemplePlan plan) {
        for (int g = 0; g < 4; g++) for (int al = 105; al <= 119; al++) for (int c = -7; c <= 7; c++) {
            int x = g == 0 ? al : g == 1 ? -al : c, z = g == 2 ? al : g == 3 ? -al : c, ac = Math.abs(c);
            int y = TOWER_BASE + (int) Math.round(Math.max(0, Math.min(1, (al - 106) / 11.0)) * (Terrain.PLAIN - TOWER_BASE));
            int before = TOWER_BASE + (int) Math.round(Math.max(0, Math.min(1, (al - 107) / 11.0)) * (Terrain.PLAIN - TOWER_BASE));
            double arch = 3 + 14 * Math.pow(Math.abs(al - 112) / 6.5, 2.2);
            for (int k = 1; k <= arch; k++) if (y - k > Terrain.at(x, z)) plan.set(x, y - k, z, k == 1 || ac < 7 && k > 2 ? brick(x, y - k, z) : ac == 7 ? TRIM : slate(x, y - k, z));
            Direction out = g == 0 ? Direction.EAST : g == 1 ? Direction.WEST : g == 2 ? Direction.SOUTH : Direction.NORTH;
            plan.set(x, y, z, y > before ? Blocks.POLISHED_TUFF_STAIRS.defaultBlockState().setValue(StairBlock.FACING, out) : ac < 2 ? CARVED : (al + c) % 2 == 0 ? slate(x, y, z) : Blocks.TUFF_BRICKS.defaultBlockState());
            if (ac < 7) continue;
            plan.set(x, y, z, TRIM);
            boolean post = al % 4 == 0;
            plan.set(x, y + 1, z, post ? CARVED : Blocks.TUFF_BRICK_WALL.defaultBlockState());
            if (post) { plan.set(x, y + 2, z, Blocks.TUFF_BRICK_WALL.defaultBlockState()); plan.set(x, y + 3, z, LIGHT); plan.set(x, y + 4, z, slab(false)); }
        }
    }

    /** Aiguilles courbes et arches naturelles qui hérissent les hauteurs. */
    private static void spires(TemplePlan plan) {
        for (int i = 0; i < 60; i++) {
            double a = hash(i, 1, 130) * 2 * Math.PI, r = 130 + hash(i, 2, 130) * 40, x = Math.cos(a) * r, z = Math.sin(a) * r;
            if (Math.min(Math.abs(x), Math.abs(z)) < 17 || nearSkeleton(x, z, 16) || nearSite(x, z, 11) || Flow.near(x, z, 5)) continue;
            double tall = 9 + hash(i, 3, 130) * (r > 155 ? 24 : 13), girth = 1.8 + tall * 0.085, bend = 2 + hash(i, 4, 130) * 7, way = hash(i, 5, 130) * 2 * Math.PI;
            int y = Terrain.at(x, z) - 3;
            for (double t = 0; t <= 1; t += 0.5 / tall)
                plan.blob(x + Math.cos(way) * bend * t * t, y + t * tall, z + Math.sin(way) * bend * t * t, girth * (1 - t) + 0.5, Terrain::rock);
        }
        for (int i = 0; i < 7; i++) {
            double a = (i + 0.3 + hash(i, 1, 131) * 0.3) * 2 * Math.PI / 7, r = 164, half = 0.075 + hash(i, 2, 131) * 0.03, rise = 12 + hash(i, 3, 131) * 9;
            boolean wet = false;
            for (double t = -1; t <= 1; t += 0.05) wet |= Flow.near(Math.cos(a + t * half) * r, Math.sin(a + t * half) * r, 5);
            if (wet) continue; // pas d'arche les pieds dans une rivière
            for (double t = -1; t <= 1; t += 0.03) {
                double b = a + t * half, x = Math.cos(b) * r, z = Math.sin(b) * r;
                if (Math.min(Math.abs(Math.cos(a) * r), Math.abs(Math.sin(a) * r)) < 28) break;
                plan.blob(x, 12 + rise * (1 - t * t), z, 2.1 + 1.4 * Math.abs(t), Terrain::rock);
                if (Math.abs(t) > 0.97) for (int y = 12; y > Terrain.at(x, z); y--) plan.blob(x, y, z, 3.4, Terrain::rock);
            }
        }
    }

    static boolean nearSite(double x, double z, double margin) {
        for (Site s : SITES) if (Math.hypot(s.x - x, s.z - z) < margin) return true;
        return false;
    }

    private static final List<Site> SITES = sites();
}
