package fr.chaostemple.arena;

import static fr.chaostemple.arena.TemplePlan.*;

import fr.chaostemple.ChaosLiquidBlock;
import fr.chaostemple.TempleBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Sous l'oeil : deux escaliers en colimaçon enroulés l'un dans l'autre. Chacun fait un tour complet autour du cristal, d'abord le long
 * des murs d'un puits rond, puis dans le vide d'une salle voûtée portée par huit colonnes.
 * Les marches sont des secteurs de cercle qui descendent d'un demi-bloc : la courbe est vraie, et on marche sans jamais sauter.
 */
final class Pit {
    /** Sol de la salle, rayon de la salle, premier rang de maçonnerie du puits au-dessus de la voûte. */
    static final int HALL = -3, WIDE = 16, SHAFT = 6;
    /** Rampe intérieure, puis marches jusqu'au mur du puits. */
    private static final double RAIL_IN = 5.4, TREAD = 6.6, SHELL = 10, RAIL_OUT = 11.1;
    /** Angle de la première entrée ; l'autre est en face. Les passages sous les volées tombent alors dans l'axe des deux ponts. */
    private static final double START = Math.toRadians(133);
    /** Demi-blocs descendus en un tour, et part du tour prise par le palier d'entrée. */
    private static final int HALVES = 34;
    private static final double LANDING = 0.035;
    private static final BlockState WALL = Blocks.POLISHED_TUFF_WALL.defaultBlockState();

    /** Une matière et sa dalle. */
    private record Stone(BlockState full, BlockState slab) {}

    private static final Stone SMOOTH = new Stone(TRIM, Blocks.POLISHED_TUFF_SLAB.defaultBlockState()), MASON = new Stone(Blocks.TUFF_BRICKS.defaultBlockState(), Blocks.TUFF_BRICK_SLAB.defaultBlockState()),
            COPPER = new Stone(BRONZE, Blocks.WAXED_CUT_COPPER_SLAB.defaultBlockState());

    private final TemplePlan plan;

    private Pit(TemplePlan plan) { this.plan = plan; }

    static void build(TemplePlan plan) {
        Pit p = new Pit(plan);
        p.hall();
        p.shaft();
        p.water();
        for (int h = 0; h < 2; h++) p.helix(h);
        p.windows();
        for (int side = -1; side <= 1; side += 2) p.anchor(side);
        p.columns();
        p.crown();
    }

    /** Dans la salle ou le puits, sous le dallage de la cour : rien d'autre ne doit y toucher. */
    static boolean inside(int x, int y, int z) { return y < F && x * x + z * z < 20 * 20; }

    /** Dernière case libre sous la voûte. */
    private static int vault(double r) { return r <= 13.4 ? 5 : r <= 14.5 ? 4 : r <= 15.4 ? 3 : 2; }

    // ------------------------------------------------------------------ la salle

    private void hall() {
        for (int x = -19; x <= 19; x++) for (int z = -19; z <= 19; z++) {
            double r = Math.hypot(x, z), a = Math.atan2(z, x), eighth = Math.abs(Math.IEEEremainder(a - Math.PI / 8, Math.PI / 4)) * r, axis = Math.abs(Math.IEEEremainder(a, Math.PI / 4)) * r;
            if (r > WIDE + 2.4) continue;
            for (int y = HALL - 3; y < F; y++) {
                boolean shaft = r <= SHELL;
                if (r <= 3.4 && y <= 3) continue;             // le cristal et sa sphère restent tels quels
                if (y <= HALL) {
                    if (r > WIDE) { plan.set(x, y, z, brick(x, y, z)); continue; }
                    plan.set(x, y, z, y < HALL ? brick(x, y, z) : r < 7.4 ? TRIM : r > WIDE - 1.1 ? TRIM : Math.abs(r - 11.5) < 0.6 ? BRONZE
                            : axis < 0.7 && r > 8 ? CARVED : ((int) Math.floor((a / Math.PI + 1) * 16) + (int) (r / 2.5)) % 2 == 0 ? slate(x, 0, z) : Blocks.TUFF_BRICKS.defaultBlockState());
                } else if (r <= WIDE && y <= vault(r) || shaft) {
                    boolean pilaster = r > WIDE - 1.2 && eighth < 0.8 && y <= vault(r);
                    plan.set(x, y, z, !pilaster ? AIR : y == HALL + 1 || y == vault(r) ? CARVED : basalt(Direction.Axis.Y));
                } else if (y <= SHAFT + 1 || r > WIDE && y <= SHAFT) {
                    // Voûte : nervures de bronze qui montent des pilastres vers le puits.
                    plan.set(x, y, z, r < WIDE && y == vault(r) + 1 ? (eighth < 0.7 ? BRONZE : axis < 0.6 ? TRIM : brick(x, y, z)) : y == HALL + 2 && r < WIDE + 1.2 ? TRIM : brick(x, y, z));
                }
            }
            // Quatre grands vitraux en ogive dans les diagonales, éclairés par derrière.
            double diagonal = Math.abs(Math.IEEEremainder(a - Math.PI / 4, Math.PI / 2)) * r;
            if (r > WIDE && r <= WIDE + 2.4) for (int y = HALL + 2; y <= 2; y++) {
                double half = y < 1 ? 1.6 : y == 1 ? 1.2 : 0.5;
                if (diagonal < half) plan.set(x, y, z, r < WIDE + 1.3 ? (y == 0 ? TRIM : GLASS) : LIGHT);
                else if (diagonal < half + 1.1 && r < WIDE + 1.3) plan.set(x, y, z, BRONZE);
            }
            // La vie est revenue ici : mousse, pousses, lianes sous la voûte.
            double h = hash(x, 21, z);
            if (r > 8.5 && r < WIDE - 1.2 && noise(x, 930, z, 4) > 0.6 && eighth > 1.5) {
                plan.set(x, HALL, z, TempleBlocks.of(TempleBlocks.MOSS));
                if (h < 0.4) plan.set(x, HALL + 1, z, TempleBlocks.of(h < 0.08 ? TempleBlocks.BLOOM : TempleBlocks.SPROUTS));
            }
            if (r > 9.5 && r < 14 && h > 0.93 && Math.abs(z) > 3) for (int k = 0; k < 1 + (h - 0.93) * 50; k++) plan.set(x, vault(r) - k, z, TempleBlocks.of(TempleBlocks.VINES));
        }
    }

    // ------------------------------------------------------------------ l'eau

    /** Deux cascades sortent du mur, au nord et au sud ; deux rigoles les mènent à la douve autour du cristal. */
    private void water() {
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
            double r = Math.hypot(x, z);
            if (r > 2.2 && r <= 3.4) {
                plan.set(x, HALL - 2, z, TempleBlocks.of(TempleBlocks.ROCK));
                plan.set(x, HALL - 1, z, r > 2.9 || hash(x, 22, z) < 0.6 ? TempleBlocks.of(TempleBlocks.ROCK) : CRY);
                plan.set(x, HALL - 3, z, Blocks.OBSIDIAN.defaultBlockState());
            } else if (r > 3.4 && r < 6.5) {
                int flow = ChaosLiquidBlock.flow(-z, x);
                plan.set(x, HALL - 3, z, Blocks.OBSIDIAN.defaultBlockState());
                plan.set(x, HALL - 2, z, Flow.liquid(false, flow, false));
                plan.set(x, HALL - 1, z, Flow.liquid(false, flow, false));
                // Deux ponts, à l'est et à l'ouest.
                plan.set(x, HALL, z, Math.abs(z) <= 1 ? (z == 0 ? CARVED : TRIM) : AIR);
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            for (int d = 13; d <= 15; d++) for (int x = -2; x <= 2; x++) {
                if (Math.hypot(x, d) > WIDE - 0.7) continue;
                plan.set(x, HALL - 2, s * d, Flow.liquid(false, 0, false));
                plan.set(x, HALL - 1, s * d, Flow.liquid(false, 0, false));
                for (int y = HALL; y <= vault(Math.hypot(x, d)); y++) plan.set(x, y, s * d, d == 15 && Math.abs(x) <= 1 ? Flow.liquid(false, ChaosLiquidBlock.flow(0, -s), true) : AIR);
            }
            for (int x = -1; x <= 1; x++) plan.set(x, 4, s * 15, x == 0 ? TempleBlocks.of(TempleBlocks.EYE) : CARVED);
            for (int d = 7; d <= 12; d++) {
                plan.set(0, HALL - 1, s * d, Flow.liquid(false, ChaosLiquidBlock.flow(0, -s), false));
                plan.set(0, HALL - 2, s * d, brick(0, HALL - 2, d));
                boolean bridge = d <= 11;                      // la rigole passe sous l'escalier
                plan.set(0, HALL, s * d, bridge ? TRIM : AIR);
                plan.set(0, HALL + 1, s * d, AIR);
                if (!bridge) for (int x = -1; x <= 1; x += 2) { plan.set(x, HALL, s * d, TRIM); plan.set(x, HALL + 1, s * d, AIR); }
            }
        }
    }

    // ------------------------------------------------------------------ le puits

    /** Mur rond du puits, de la voûte au dallage. */
    private void shaft() {
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
            double r = Math.hypot(x, z);
            if (r <= SHELL || r > 12.4) continue;
            for (int y = SHAFT; y < F; y++) plan.set(x, y, z, y == F - 1 || y == SHAFT ? TRIM : brick(x, y, z));
        }
    }

    /** Part du tour déjà descendue à cet angle, pour l'un des deux escaliers : 0 à l'entrée, 1 en bas. */
    private static double turn(double angle, int helix) {
        double t = (angle - START) / (2 * Math.PI) - helix * 0.5;
        return t - Math.floor(t);
    }

    /** Dessus de la marche, en demi-blocs au-dessus du cristal. */
    private static int top(double angle, int helix) {
        double t = turn(angle, helix);
        return 2 * (F + 1) - (t < LANDING ? 0 : 1 + (int) ((t - LANDING) / (1 - LANDING) * (HALVES - 1)));
    }

    /** Remplit une colonne entre deux hauteurs en demi-blocs, avec des blocs et des dalles. */
    private void fill(int x, int z, int low, int high, Stone stone) {
        for (int y = Math.floorDiv(low, 2); 2 * y < high; y++) {
            boolean under = low <= 2 * y, over = high >= 2 * y + 2;
            plan.set(x, y, z, under && over ? stone.full : stone.slab.setValue(SlabBlock.TYPE, over ? SlabType.TOP : SlabType.BOTTOM));
        }
    }

    private void helix(int h) {
        int ground = 2 * (HALL + 1);
        for (int x = -11; x <= 11; x++) for (int z = -11; z <= 11; z++) {
            double r = Math.hypot(x, z), a = Math.atan2(z, x);
            if (r <= RAIL_IN || r > RAIL_OUT) continue;
            int s = top(a, h), low = s - 4;
            boolean footing = low < ground + 5;                 // trop bas pour passer dessous : l'escalier devient plein
            if (r > SHELL) {
                // Rampe extérieure, seulement là où le mur du puits s'arrête.
                if (s + 2 > 2 * SHAFT) continue;
                ribbon(x, z, footing ? ground : low - 1, s);
                if (footing) foot(x, z, ground, low);
            } else if (r <= TREAD) {
                ribbon(x, z, footing ? ground : low - 1, s);
                if (footing) foot(x, z, ground, low);
            } else {
                fill(x, z, footing ? ground : low, s, r < 7.5 || r > 9.2 ? SMOOTH : MASON);
                if (footing) foot(x, z, ground, low);
            }
        }
        // Bornes à bougies le long de la rampe intérieure, tous les huitièmes de tour.
        for (int k = 0; k < 8; k++) {
            double a = START + h * Math.PI + (k + 0.3) * Math.PI / 4;
            int x = (int) Math.round(Math.cos(a) * 6), z = (int) Math.round(Math.sin(a) * 6), y = Math.floorDiv(top(Math.atan2(z, x), h) + 1, 2);
            plan.set(x, y, z, CARVED);
            plan.set(x, y + 1, z, Ornaments.candle(0.25 + k * 0.05));
        }
        // Une lanterne sous chaque volée, au milieu du passage.
        double a = START + h * Math.PI + 0.585 * 2 * Math.PI;
        int x = (int) Math.round(Math.cos(a) * 8.3), z = (int) Math.round(Math.sin(a) * 8.3), y = Math.floorDiv(top(Math.atan2(z, x), h) - 4, 2) - 1;
        plan.set(x, y + 1, z, CARVED);
        plan.set(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    /** La rampe : un ruban de pierre qui suit la courbe, avec un filet de bronze au ras des marches et un appui lisse au-dessus. */
    private void ribbon(int x, int z, int low, int s) {
        for (int y = Math.floorDiv(low, 2); 2 * y < s + 2; y++) {
            boolean under = low <= 2 * y, over = s + 2 >= 2 * y + 2;
            Stone stone = 2 * y >= s ? SMOOTH : 2 * y + 2 >= s ? COPPER : MASON;
            plan.set(x, y, z, under && over ? stone.full : stone.slab.setValue(SlabBlock.TYPE, over ? SlabType.TOP : SlabType.BOTTOM));
        }
    }

    /** Sous une volée basse, le massif est en briques, pas en bronze. */
    private void foot(int x, int z, int ground, int low) {
        for (int y = ground / 2; 2 * y + 2 <= low; y++) plan.set(x, y, z, y == ground / 2 ? TRIM : brick(x, y, z));
    }

    /** Vitraux du puits, là où le mur est libre entre les deux volées, et une main courante de pierre lisse qui suit la pente. */
    private void windows() {
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
            double r = Math.hypot(x, z), a = Math.atan2(z, x);
            if (r <= SHELL || r > 12.4) continue;
            boolean face = r <= 11.2;
            int first = turn(a, 0) < 0.5 ? 0 : 1;               // l'escalier du dessus à cet endroit
            int rail = Math.floorDiv(top(a, first), 2) + 1;
            if (face && rail > SHAFT && rail < F - 1) plan.set(x, rail, z, TRIM);
            double t = turn(a, first) * 8, near = Math.floor(t) + 0.5, off = (t - near) / 8 * 2 * Math.PI * 10.6, mid = START + first * Math.PI + near / 8 * 2 * Math.PI;
            int above = top(mid, first), below = Math.floorDiv(top(mid, 1 - first), 2) + 3, low = Math.max(SHAFT + 1, below), high = Math.floorDiv(above - 4, 2) - 2;
            if (high - low < 1) { low = Math.floorDiv(above, 2) + 3; high = F - 2; }
            if (high - low < 1) continue;
            for (int y = low; y <= high; y++) {
                double half = y == high ? 0.7 : 1.6;
                if (Math.abs(off) < half) plan.set(x, y, z, face ? GLASS : LIGHT);
                else if (face && Math.abs(off) < half + 0.95) plan.set(x, y, z, BRONZE);
            }
        }
    }

    /** Une des vieilles ancres : un anneau debout face au cristal, ses chaînes rompues. */
    private void anchor(int side) {
        int x = side * 14;
        for (int z = -3; z <= 3; z++) for (int y = HALL + 1; y <= 4; y++) {
            double r = Math.hypot(z, y - 1);
            if (r > 2.2 && r < 3.7) plan.set(x, y, z, Math.abs(z) == Math.abs(y - 1) ? CARVED : BRONZE);
            else if (r <= 2.2) plan.set(x, y, z, AIR);
        }
        for (int z = -4; z <= 4; z++) if (Math.abs(z) > 2) plan.set(x, HALL + 1, z, TRIM);
        for (int y = 3; y >= 2; y--) plan.set(x, y, 0, Blocks.CHAIN.defaultBlockState());
        plan.set(x, 2, side, Blocks.CHAIN.defaultBlockState());
    }

    /** Huit colonnes rondes portent la voûte, au bord du puits ; quatre lanternes entre elles. */
    private void columns() {
        for (int k = 0; k < 8; k++) {
            double a = Math.PI / 8 + k * Math.PI / 4;
            int cx = (int) Math.round(Math.cos(a) * 12.6), cz = (int) Math.round(Math.sin(a) * 12.6);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = HALL + 1; y <= 5; y++) {
                boolean core = x == 0 && z == 0, edge = x != 0 && z != 0, base = y == HALL + 1 || y == 5;
                if (Math.hypot(cx + x, cz + z) <= RAIL_OUT || edge && !base) continue;
                plan.set(cx + x, y, cz + z, base ? TRIM : core || y == HALL + 2 || y == 4 ? CARVED : y == 1 ? BRONZE : basalt(Direction.Axis.Y));
            }
            if (k % 2 == 0) continue;
            double b = Math.PI / 4 * k;
            int lx = (int) Math.round(Math.cos(b) * 13), lz = (int) Math.round(Math.sin(b) * 13);
            plan.set(lx, 5, lz, Blocks.CHAIN.defaultBlockState());
            plan.set(lx, 4, lz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            plan.set(lx, 3, lz, AIR);
        }
    }

    // ------------------------------------------------------------------ au bord du trou

    /** Le tour du trou, d'une case d'épaisseur, coins compris : chaque muret en touche toujours un autre par un côté, donc ils se relient tous. */
    private static boolean rim(int x, int z) {
        if (Math.hypot(x, z) <= SHELL) return false;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (Math.hypot(x + dx, z + dz) <= SHELL) return true;
        return false;
    }

    /**
     * Muret rond autour de l'ouverture : une seule ligne continue, un pilier à bougie à intervalles réguliers, et deux entrées encadrées chacune
     * par deux piliers hauts. Tout cela ne se voit qu'une fois l'oeil ouvert.
     */
    private void crown() {
        double way = 0.105;                                     // part du tour laissée ouverte à chaque entrée
        for (int h = 0; h < 2; h++) {
            java.util.List<int[]> line = new java.util.ArrayList<>();
            for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
                if (!rim(x, z)) continue;
                show(x, F - 1, z, TRIM);
                double t = turn(Math.atan2(z, x), h);
                if (t >= way && t < 0.5 + 0.018) line.add(new int[]{x, z});
            }
            final int helix = h;
            line.sort(java.util.Comparator.comparingDouble(c -> turn(Math.atan2(c[1], c[0]), helix)));
            int last = line.size() - 1, parts = 6;
            for (int i = 0; i <= last; i++) {
                int x = line.get(i)[0], z = line.get(i)[1];
                boolean end = i == 0 || i == last, post = end;
                for (int k = 1; k < parts; k++) post |= i == Math.round((float) last * k / parts);
                show(x, F + 1, z, post ? CARVED : WALL);
                if (end) {
                    show(x, F + 2, z, basalt(Direction.Axis.Y));
                    show(x, F + 3, z, CARVED);
                }
                if (post) show(x, end ? F + 4 : F + 2, z, Ornaments.candle(0.3));
            }
            // Le bout du palier donne sur le vide : le même muret, en une ligne d'une case qui rejoint le pilier de l'entrée.
            double a = START + h * Math.PI, nx = -Math.sin(a), nz = Math.cos(a), thick = Math.abs(nx) + Math.abs(nz);
            for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
                double r = Math.hypot(x, z), off = nx * x + nz * z;
                if (r <= TREAD || r > SHELL || x * Math.cos(a) + z * Math.sin(a) <= 0 || off < 0 || off >= thick) continue;
                // La dernière case passe du côté de l'entrée : elle touche le pilier sans doubler le muret du bord.
                int side = r > 9.6 ? 1 : 0;
                show(x + side * Integer.signum(x), F + 1, z - side * Integer.signum(z), WALL);
            }
        }
    }

    private void show(int x, int y, int z, BlockState s) { plan.well.put(BlockPos.asLong(x, y, z), s); }
}
