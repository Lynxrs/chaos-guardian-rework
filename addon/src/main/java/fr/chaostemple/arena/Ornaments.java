package fr.chaostemple.arena;

import fr.chaostemple.TempleBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredBlock;

import static fr.chaostemple.arena.OuterWorks.*;
import static fr.chaostemple.arena.TemplePlan.*;

/** Mobilier du temple : galerie, rosaces, herses, arbres, lampadaires, tombes, fontaines, gravures. */
final class Ornaments {
    private static final BlockState POST = Blocks.TUFF_BRICK_WALL.defaultBlockState();

    private Ornaments() {}

    static void build(TemplePlan plan) {
        gallery(plan);
        gatehouses(plan);
        pit(plan);
        floorRunes(plan);
        fountains(plan);
        lampposts(plan);
        graves(plan);
        if (Skin.THEME == 3 || Skin.THEME == 5) trees(plan);
        esplanade(plan);
        undergrowth(plan);
    }

    static BlockState candle(double h) {
        return (h < 0.6 ? Blocks.RED_CANDLE : Blocks.BLACK_CANDLE).defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 1 + (int) (h * 977 % 1 * 4));
    }

    private static int px(double a, double r) { return (int) Math.round(Math.cos(a) * r); }
    private static int pz(double a, double r) { return (int) Math.round(Math.sin(a) * r); }

    /** Vers le centre, arrondi à une direction de bloc. */
    private static Direction inward(int x, int z) {
        return Math.abs(x) >= Math.abs(z) ? (x > 0 ? Direction.WEST : Direction.EAST) : (z > 0 ? Direction.NORTH : Direction.SOUTH);
    }

    private static boolean free(TemplePlan plan, int x, int y, int z) {
        BlockState s = plan.get(x, y, z);
        return s == null || s.isAir();
    }

    // ------------------------------------------------------------------ galerie du rempart

    /** Balcon couvert le long du rempart, porté par des consoles, avec garde-corps et colonnettes. */
    private static void gallery(TemplePlan plan) {
        for (int x = -73; x <= 73; x++) for (int z = -73; z <= 73; z++) {
            double r = Math.hypot(x, z);
            if (r < 67.4 || r > 71.6 || Math.min(Math.abs(x), Math.abs(z)) < 17) continue;
            double whole = noise(x, 21, z, 17);
            if (whole < 0.45 || noise(x, 70, z, 5) > 0.72) continue;
            double t = Math.atan2(z, x) / (2 * Math.PI) + 1, bay = Math.abs((t * 104) % 1 - 0.5);
            boolean edge = r < 68.4, post = bay > 0.4;
            plan.set(x, F + 11, z, edge ? TRIM : ((x + z) & 1) == 0 ? slate(x, 0, z) : brick(x, 0, z));
            if (r > 69.6 && post) plan.set(x, F + 10, z, stairs(inward(x, z).getOpposite(), true));
            if (!edge) continue;
            if (post) {
                for (int y = 12; y < 17; y++) plan.set(x, F + y, z, y == 12 || y == 16 ? CARVED : POST);
                if (hash(x, 1, z) < 0.35) plan.set(x, F + 17, z, candle(hash(x, 2, z)));
            } else plan.set(x, F + 12, z, hash(x, 3, z) < 0.85 ? POST : slab(false));
            if (!post) plan.set(x, F + 16, z, slab(true));
        }
        // Bas-reliefs entre les arches, côté cour.
        for (int i = 0; i < 52; i++) {
            double a = (i + 0.5) * 2 * Math.PI / 52;
            int x = px(a, 71), z = pz(a, 71);
            if (Math.min(Math.abs(x), Math.abs(z)) < 12) continue;
            for (int y = 1; y < 9; y++) if (!free(plan, x, F + y, z)) plan.set(x, F + y, z, y == 1 || y == 8 ? CARVED : y == 4 ? BRONZE : y == 5 ? Blocks.CHISELED_DEEPSLATE.defaultBlockState() : TRIM);
            if (i % 3 == 0) sconce(plan, px(a, 69.8), F + 5, pz(a, 69.8), inward(x, z).getOpposite());
        }
    }

    /** Applique murale : console, chaîne et lanterne. */
    private static void sconce(TemplePlan plan, int x, int y, int z, Direction wall) {
        if (!free(plan, x, y, z)) return;
        plan.set(x, y + 1, z, stairs(wall, true));
        plan.set(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    // ------------------------------------------------------------------ portes

    private static void gatehouses(TemplePlan plan) {
        int[][] dirs = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        for (int g = 0; g < 4; g++) {
            int[] d = dirs[g];
            // Gradins, vasques et sentinelles de part et d'autre du passage.
            for (int side = -1; side <= 1; side += 2) for (int in = 0; in < 3; in++) {
                int along = 64 - in * 7, across = side * 8, x = d[0] * along - d[1] * across, z = d[1] * along + d[0] * across;
                if (in == 1) { plan.brazier(x, F + 1, z); continue; }
                sentinel(plan, x, F + 1, z, -d[0], -d[1], g * 10 + in + side);
            }
        }
    }

    /** Chevalier de pierre, épée plantée devant lui. */
    private static void sentinel(TemplePlan plan, int x, int y, int z, int fx, int fz, int seed) {
        plan.plinth(x, y, z, 2, false);
        plan.set(x, y + 1, z, CARVED);
        BlockState body = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        int lost = hash(seed, 1, 111) < 0.3 ? 5 : 8;
        for (int k = 2; k < lost; k++) for (int s = -1; s <= 1; s++) {
            if (k < 4 && s == 0) continue;                     // jambes
            if (k == 7 && s != 0) continue;                    // heaume
            int wx = x - fz * s, wz = z + fx * s;
            plan.set(wx, y + k, wz, k == 7 ? CARVED : k == 6 && s != 0 ? stairs(inward(-(s * -fz), s * fx), false) : k == 5 && s == 0 ? BRONZE : body);
        }
        for (int k = 2; k < 6; k++) plan.set(x + fx, y + k, z + fz, k == 5 ? Blocks.TUFF_BRICK_SLAB.defaultBlockState() : Blocks.CHAIN.defaultBlockState());
        if (lost == 8) plan.set(x, y + 8, z, Blocks.LIGHTNING_ROD.defaultBlockState());
        else plan.rubble(x + fx * 3, y, z + fz * 3, 3, seed + 500);
    }

    // ------------------------------------------------------------------ puits

    /** Margelle du puits, ouverte là où commence l'escalier. */
    private static void pit(TemplePlan plan) {
        for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) {
            double r = Math.hypot(x, z), turn = (Math.atan2(z, x) / (2 * Math.PI) + 1) % 1, bay = Math.abs(turn * 14 % 1 - 0.5);
            if (r <= 10 || r > 11.2 || x >= 5 && z >= 5) continue; // ouverte à l'angle où commence l'escalier
            boolean post = bay > 0.36;
            plan.set(x, F + 1, z, post ? CARVED : POST);
            if (post) plan.set(x, F + 2, z, hash(x, 1, z) < 0.7 ? candle(hash(x, 5, z)) : slab(false));
        }
    }

    // ------------------------------------------------------------------ gravures du sol

    /** Deux anneaux de glyphes incrustés dans le dallage du sanctuaire. */
    private static void floorRunes(TemplePlan plan) {
        String[] glyphs = {"#.#.#.###.#", ".#.###.#.#.", "##..#..#..#", "###.#.#.#.#", "#.##.#.##.#", ".##.#.##.#.", "#..###..###"};
        double[] rings = {28, 71};
        for (int ring = 1; ring < rings.length; ring++) {
            int n = (int) (rings[ring] * 2 * Math.PI / 6);
            for (int i = 0; i < n; i++) {
                if (hash(i, ring, 113) < 0.16) continue;
                double a = i * 2 * Math.PI / n;
                String g = glyphs[(int) (hash(i, ring, 114) * glyphs.length)];
                for (int c = 0; c < g.length(); c++) if (g.charAt(c) == '#') {
                    double r = rings[ring] + (c / 3 - 1.5), o = c % 3 - 1;
                    int x = (int) Math.round(Math.cos(a) * r - Math.sin(a) * o), z = (int) Math.round(Math.sin(a) * r + Math.cos(a) * o);
                    BlockState s = plan.get(x, F, z);
                    if (s != null && !s.isAir() && s != GLASS && s != CRY) plan.set(x, F, z, ring == 0 ? BRONZE : Blocks.RED_NETHER_BRICKS.defaultBlockState());
                }
            }
        }
    }

    // ------------------------------------------------------------------ esplanade et alentours

    private static void fountains(TemplePlan plan) {
        for (int i : new int[]{1, 4, 8, 12}) {
            double a = (i + 0.5) * 0.45;
            int cx = (int) Math.round(Math.sin(a) * 97), cz = (int) Math.round(Math.cos(a) * 97), y = TOWER_BASE + 1;
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
                double r = Math.hypot(x, z);
                if (r > 5.3) continue;
                if (r > 4.2) plan.set(cx + x, y, cz + z, (x + z) % 3 == 0 ? CARVED : TRIM);
                else { plan.set(cx + x, y - 1, cz + z, brick(cx + x, y - 1, cz + z)); plan.set(cx + x, y, cz + z, Flow.liquid(Skin.warm(cx, cz), 0, false)); }
            }
            for (int k = 0; k < 4; k++) plan.set(cx, y + k, cz, k == 3 ? CARVED : basalt(Direction.Axis.Y));
            plan.plinth(cx, y + 4, cz, 2, true);
            for (Direction d : Direction.Plane.HORIZONTAL) for (int k = 1; k < 4; k++) plan.set(cx + d.getStepX() * 2, y + k, cz + d.getStepZ() * 2, Flow.liquid(Skin.warm(cx, cz), 0, true)); // filets qui tombent du bord de la vasque
            plan.crystal(cx, y + 5, cz, 6, 1.2, i + 700);
        }
    }

    private static void lampposts(TemplePlan plan) {
        for (int i = 0; i < 28; i++) {                         // rocade de l'esplanade
            double a = (i + 0.5) * 2 * Math.PI / 28;
            if (!TemplePlan.stairLane(px(a, 86), pz(a, 86))) lamppost(plan, px(a, 86), TOWER_BASE + 1, pz(a, 86), i);
            if (i % 2 == 0) lamppost(plan, px(a, 101.5), TOWER_BASE + 1, pz(a, 101.5), i + 30);
        }
        for (int k = 0; k < 6; k++) for (int s = -1; s <= 1; s += 2) for (int g = 0; g < 4; g++) { // allées
            int along = 108 + k * 10, x = g % 2 == 0 ? (g == 0 ? along : -along) : s * 7, z = g % 2 == 0 ? s * 7 : (g == 1 ? along : -along);
            if (along > 126 && Math.abs(Math.floorMod(along - 133, 14) - 7) < 4 && !Flow.near(x, z, 1)) lamppost(plan, x, Terrain.at(x, z) + 1, z, k + g * 7);
        }
        for (int i = 0; i < 24; i++) {                         // rues de la cité
            double a = (i + 0.25) * 2 * Math.PI / 24;
            if (Math.min(Math.abs(px(a, 144)), Math.abs(pz(a, 144))) > 12 && !nearSkeleton(px(a, 144), pz(a, 144), 8) && Terrain.at(px(a, 144), pz(a, 144)) > 3 && !Flow.near(px(a, 144), pz(a, 144), 2) && !nearSite(px(a, 144), pz(a, 144), 7)) lamppost(plan, px(a, 144), Terrain.at(px(a, 144), pz(a, 144)) + 1, pz(a, 144), i + 90);
        }
    }

    private static void lamppost(TemplePlan plan, int x, int y, int z, int seed) {
        if (!free(plan, x, y, z) || !free(plan, x, y + 3, z)) return;
        // Pas de lampadaire collé à une paroi ni au bord d'un trou.
        if (Math.hypot(x, z) > 124) for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) if (Math.abs(Terrain.at(x + a, z + b) - y + 1) > (Math.max(Math.abs(a), Math.abs(b)) == 2 ? 3 : 1)) return;
        for (int k = -4; k < 0; k++) if (plan.get(x, y + k, z) == null) plan.set(x, y + k, z, brick(x, y + k, z));
        plan.set(x, y, z, CARVED);
        int top = hash(seed, 1, 115) < 0.2 ? 2 : 5;
        for (int k = 1; k < top; k++) plan.set(x, y + k, z, POST);
        if (top < 5) return;
        plan.set(x, y + 5, z, BRONZE);
        plan.set(x, y + 6, z, slab(false));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if ((d.getAxis() == Direction.Axis.X) != (seed % 2 == 0)) continue;
            plan.set(x + d.getStepX(), y + 5, z + d.getStepZ(), stairs(d.getOpposite(), true));
            plan.set(x + d.getStepX(), y + 4, z + d.getStepZ(), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
    }

    private static void graves(TemplePlan plan) {
        for (int[] g : graveyards()) {
            int cx = g[0], y = g[1], cz = g[2];
            for (int i = -2; i <= 2; i++) for (int j = -1; j <= 1; j++) {
                int x = cx + i * 3, z = cz + j * 5;
                if (hash(x, 1, z) < 0.2 || !free(plan, x, y + 1, z)) continue;
                for (int k = 0; k < 3; k++) for (int b = -4; b <= 0; b++) if (plan.get(x, y + b, z + k) == null) plan.set(x, y + b, z + k, Blocks.COBBLED_DEEPSLATE.defaultBlockState());
                double kind = hash(x, 2, z);
                plan.set(x, y + 1, z, kind < 0.4 ? CARVED : Blocks.CHISELED_DEEPSLATE.defaultBlockState());
                if (kind < 0.7) plan.set(x, y + 2, z, kind < 0.3 ? POST : stairs(Direction.NORTH, false));
                for (int k = 1; k < 3; k++) if (hash(x, k, z) < 0.85) plan.set(x, y + 1, z + k, Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState());
                if (hash(x, 4, z) < 0.4) plan.set(x + 1, y + 1, z, candle(hash(x, 5, z)));
            }
        }
    }

    // ------------------------------------------------------------------ arbres du chaos

    private static void trees(TemplePlan plan) {
        for (int i = 0; i < 96; i++) {
            double a = (i + hash(i, 0, 116) * 0.8) * 2 * Math.PI / 96, r = 128 + hash(i, 1, 116) * 44;
            int x = px(a, r), z = pz(a, r);
            if (Math.min(Math.abs(x), Math.abs(z)) < 10 || nearSkeleton(x, z, 10) || Terrain.at(x, z) < 3 || Terrain.at(x, z) > 27 || Terrain.slope(x, z) > 3 || Flow.near(x, z, 4) || nearSite(x, z, 9) || !free(plan, x, Terrain.at(x, z) + 1, z)) continue;
            if (Skin.THEME == 5 && Skin.infection(x, Terrain.at(x, z), z) < 0.5) continue;
            tree(plan, x, Terrain.at(x, z) - 3, z, 9 + (int) (hash(i, 2, 116) * 8), i);
        }
    }

    /** L'arbre suit le sol : chaque racine descend ou remonte avec le terrain, et s'arrête là où il se dérobe. */
    static void tree(TemplePlan plan, int cx, int y, int cz, int height, int seed) {
        int foot = y + 3;
        java.util.Map<net.minecraft.core.BlockPos, BlockState> parts = Tree.build(height, seed);
        parts.forEach((at, state) -> {
            if (state.is(TempleBlocks.LOG.get())) return;
            int x = cx + at.getX(), py = foot + at.getY(), z = cz + at.getZ();
            if (free(plan, x, py, z) && !Terrain.inside(x, py, z)) plan.set(x, py, z, state);
        });
        parts.forEach((at, state) -> {
            if (!state.is(TempleBlocks.LOG.get())) return;
            int x = cx + at.getX(), py = foot + at.getY(), z = cz + at.getZ();
            if (at.getY() > 3) { plan.set(x, py, z, state); return; }
            int soil = soil(plan, x, foot, z);
            double d = Math.hypot(at.getX(), at.getZ());
            if (d < 2.3) { // le pied du tronc descend jusqu'au sol
                plan.set(x, py, z, state);
                if (soil != Integer.MIN_VALUE && at.getY() <= 0) for (int k = py - 1; k > soil; k--) plan.set(x, k, z, state);
                return;
            }
            if (soil == Integer.MIN_VALUE || Math.abs(soil - foot) > d * 1.2 || at.getY() < 0) return;
            if (soil + at.getY() > soil - 1) plan.set(x, soil + at.getY(), z, state);
        });
    }

    /** Dessus du sol sous un arbre, à cinq blocs près, que ce soit le relief ou une île suspendue. */
    private static int soil(TemplePlan plan, int x, int foot, int z) {
        for (int k = foot + 5; k >= foot - 6; k--) {
            BlockState s = plan.get(x, k, z);
            if (s != null && (s.isAir() || !s.canOcclude() || s.is(TempleBlocks.LOG.get()) || s.is(TempleBlocks.LEAVES.get()))) continue;
            if (s != null || Terrain.inside(x, k, z)) return k;
        }
        return Integer.MIN_VALUE;
    }

    // ------------------------------------------------------------------ petits riens

    /** Balustrade du bord de terrasse et bancs de l'esplanade. */
    private static void esplanade(TemplePlan plan) {
        for (int x = -80; x <= 80; x++) for (int z = -80; z <= 80; z++) {
            double r = Math.hypot(x, z);
            if (r < 78.9 || r > 80 || TemplePlan.stairLane(x, z)) continue;
            double t = (Math.atan2(z, x) / (2 * Math.PI) + 1) * 72 % 1;
            if (noise(x, 81, z, 7) > 0.66 || !free(plan, x, F + 1, z)) continue;
            plan.set(x, F + 1, z, t < 0.2 ? CARVED : POST);
            plan.set(x, F + 2, z, t < 0.2 ? (hash(x, 1, z) < 0.5 ? candle(hash(x, 2, z)) : POST) : slab(false));
        }
        for (int i = 0; i < 42; i++) {
            double a = (i + 0.3) * 2 * Math.PI / 42;
            int x = px(a, 100), z = pz(a, 100);
            if (!free(plan, x, TOWER_BASE + 1, z)) continue;
            Direction in = inward(x, z), side = in.getClockWise();
            for (int k = -1; k <= 1; k++) if (free(plan, x + side.getStepX() * k, TOWER_BASE + 1, z + side.getStepZ() * k)) plan.set(x + side.getStepX() * k, TOWER_BASE + 1, z + side.getStepZ() * k, stairs(in.getOpposite(), false));
        }
    }

    /** Racines et champignons sur le nylium des collines. */
    /** Pousses de cristal : grandes au pied des tours, petites pointes partout où la pierre est malade. */
    static void outbreak(TemplePlan plan) {
        for (int i = 0; i < CRYSTALS; i++) for (int k = 0; k < 4; k++) {
            double a = hash(i, k, 131) * 2 * Math.PI, d = 9 + hash(i, k, 132) * 6;
            int x = (int) Math.round(Math.sin(i * 0.45) * CRYSTAL_DIST + Math.cos(a) * d), z = (int) Math.round(Math.cos(i * 0.45) * CRYSTAL_DIST + Math.sin(a) * d);
            if (Math.hypot(x, z) < 84 || Math.hypot(x, z) > 104 || Math.min(Math.abs(x), Math.abs(z)) < 7) continue;
            plan.crystal(x, TOWER_BASE - 1, z, 4 + (int) (hash(i, k, 133) * 6), 0.9 + hash(i, k, 134) * 0.6, i * 7 + k);
        }
        for (int x = -240; x <= 240; x++) for (int z = -240; z <= 240; z++) {
            double r = Math.hypot(x, z);
            if (r < 56 || r > 238 || (r > 200 && r > Terrain.coast(x, z) - 2)) continue;
            int floor = floorAt(x, z), y = floor == NO_FLOOR ? Terrain.at(x, z) : floor;
            if (hash(x, 3, z + 500) > (Skin.infection(x, y, z) - 0.42) * (r < 80 ? 0.05 : 0.14)) continue;
            BlockState under = plan.get(x, y, z);
            if ((under == null || under.canOcclude()) && free(plan, x, y + 1, z)) plan.set(x, y + 1, z, TempleBlocks.of(spikes(x, z)));
        }
    }

    /** Violet partout, avec des coins orange près des tours, et de rares touffes roses, rouges ou jaunes. */
    static DeferredBlock<net.minecraft.world.level.block.Block> spikes(int x, int z) {
        double patch = noise(x, 410, z, 13), h = hash(x, 411, z);
        if (Skin.warm(x, z)) return h < 0.6 ? TempleBlocks.ORANGE_SPIKES : h < 0.8 ? TempleBlocks.PLASMA_SPIKES : h < 0.92 ? TempleBlocks.YELLOW_SPIKES : TempleBlocks.RED_SPIKES;
        return patch > 0.6 && h < 0.7 ? TempleBlocks.PINK_SPIKES : patch < 0.3 && h < 0.5 ? TempleBlocks.ORANGE_SPIKES : TempleBlocks.SPIKES;
    }

    private static void undergrowth(TemplePlan plan) {
        for (int x = -186; x <= 186; x++) for (int z = -186; z <= 186; z++) {
            double r = Math.hypot(x, z), h = hash(x, 1, z + 900);
            if (r < 125 || r > 185 || h > 0.34) continue;
            int y = Terrain.at(x, z);
            if (Terrain.top(x, z).is(Blocks.CRIMSON_NYLIUM) && plan.get(x, y, z) == null && free(plan, x, y + 1, z))
                plan.set(x, y + 1, z, (h < 0.02 ? Blocks.CRIMSON_FUNGUS : Blocks.CRIMSON_ROOTS).defaultBlockState());
        }
    }
}
