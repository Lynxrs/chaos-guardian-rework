package fr.chaostemple.arena;

import fr.chaostemple.TempleBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.HashMap;
import java.util.Map;

/**
 * Les abris du combat : des chapelles de l'End en ruine, en demi-cercle. Quatre piliers de draconium, trois niches entre eux et une arche ;
 * un côté s'est écroulé et le draconium ronge la pierre autour de la cassure. Repère local : u en travers, y en hauteur, v vers l'extérieur ;
 * l'arrondi (v = 0) regarde le centre, l'ouverture est derrière. Huit orientations, diagonales comprises : tout se calcule sur la
 * position réelle de chaque bloc, donc l'arrondi reste rond dans tous les sens.
 */
public final class Shelter {
    /** Emprise au sol, marge comprise. */
    public static final int HALF_WIDTH = 7, FRONT = -2, BACK = 6, REACH = 11;
    /** Centre du demi-cercle, et rayon du parement. */
    private static final int CENTER = 5;
    private static final double OUTER = 5.5, MIDDLE = 4.5, INNER = 3.5;
    private static final int[] PILLARS = {-80, -30, 30, 80};
    private static final int WALL = 4, CROWN = 6;

    private final Map<BlockPos, BlockState> out = new HashMap<>();
    private final RandomSource random;
    /** Vers l'extérieur de la cour, et en travers. */
    private final double ox, oz, px, pz;
    private final boolean diagonal;
    /** Côté écroulé, angle et profondeur de la brèche. */
    private final int side;
    private final double breach, depth;
    private final boolean warm;
    private final double[] crack = new double[CROWN + 4];

    private Shelter(int facing, RandomSource random) {
        this.random = random;
        ox = Math.round(Math.sin(facing * Math.PI / 4) * 1e6) / 1e6;
        oz = Math.round(Math.cos(facing * Math.PI / 4) * 1e6) / 1e6;
        px = oz;
        pz = -ox;
        diagonal = (facing & 1) == 1;
        side = random.nextBoolean() ? 1 : -1;
        breach = side * (49 + random.nextInt(13));
        depth = 2.4 + random.nextDouble() * 0.6;
        warm = random.nextInt(3) == 0;
        double a = breach;
        for (int y = crack.length - 1; y >= 0; y--) {
            crack[y] = a;
            a += (random.nextInt(3) - 1) * 9 - side * 2.5;
        }
    }

    /** Orientation (0 à 7, de 45° en 45°) qui met l'arrondi face au centre de la cour. */
    public static int facing(double x, double z) { return Math.floorMod((int) Math.round(Math.atan2(x, z) / (Math.PI / 4)), 8); }

    /** @param facing voir {@link #facing} ; positions relatives au centre du demi-cercle, au ras du sol */
    public static Map<BlockPos, BlockState> build(int facing, RandomSource random) {
        Shelter s = new Shelter(facing, random);
        s.walls();
        s.plinth();
        s.arch();
        s.rubble();
        return s.out;
    }

    /** Cases occupées au sol, agrandies de tant de blocs. */
    public static java.util.List<BlockPos> footprint(int facing, double margin) {
        Shelter s = new Shelter(facing, RandomSource.create(0));
        java.util.List<BlockPos> cells = new java.util.ArrayList<>();
        for (int x = -REACH; x <= REACH; x++) for (int z = -REACH; z <= REACH; z++)
            if (Math.abs(s.u(x, z)) <= HALF_WIDTH + margin && s.v(x, z) >= FRONT - margin && s.v(x, z) <= BACK + margin) cells.add(new BlockPos(x, 0, z));
        return cells;
    }

    private double u(int x, int z) { return x * px + z * pz; }

    private double v(int x, int z) { return CENTER + x * ox + z * oz; }

    private interface Cell { void at(int x, int z, double u, double v); }

    private void each(Cell cell) {
        for (int x = -REACH; x <= REACH; x++) for (int z = -REACH; z <= REACH; z++) cell.at(x, z, u(x, z), v(x, z));
    }

    // ---- outils
    private void put(int x, int y, int z, BlockState s) { if (y >= 0) out.put(new BlockPos(x, y, z), s); }

    private void put(int x, int y, int z, DeferredBlock<Block> b) { put(x, y, z, TempleBlocks.of(b)); }

    private void soft(int x, int y, int z, BlockState s) { if (y >= 0) out.putIfAbsent(new BlockPos(x, y, z), s); }

    private boolean has(int x, int y, int z) { return out.containsKey(new BlockPos(x, y, z)); }

    private static double radius(int x, int z) { return Math.hypot(x, z); }

    /** 0 = plein centre de l'arrondi, ±90 = les deux bouts. */
    private double angle(int x, int z) { return Math.toDegrees(Math.atan2(u(x, z), CENTER - v(x, z))); }

    private boolean ring(int x, int z) {
        double r = radius(x, z);
        return v(x, z) <= CENTER + 0.1 && r > INNER && r <= OUTER;
    }

    private static int pillar(double a) {
        for (int p : PILLARS) if (Math.abs(a - p) < 11) return p;
        return 0;
    }

    /** Vers l'intérieur du demi-cercle. */
    private static Direction inward(int x, int z) { return toward(-x, -z); }

    private static Direction toward(double x, double z) {
        return Math.abs(x) > Math.abs(z) + 1e-6 ? x > 0 ? Direction.EAST : Direction.WEST : z > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    private static BlockState stairs(BlockState b, Direction up, boolean top) { return b.setValue(StairBlock.FACING, up).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM); }

    private static BlockState plating(Direction up, boolean top) { return stairs(TempleBlocks.of(TempleBlocks.PLATING_STAIRS), up, top); }

    private static BlockState endStairs(Direction up, boolean top) { return stairs(Blocks.END_STONE_BRICK_STAIRS.defaultBlockState(), up, top); }

    /** Hauteur du mur à cet angle : pleine d'un côté, en dents de l'autre. */
    private int top(double a, int full) {
        double d = (a - breach) / 19;
        double cut = depth * Math.exp(-d * d);
        return (int) Math.round(full - cut);
    }

    /** Pierre de l'End saine loin de la fissure, infectée puis corrompue tout près. */
    private BlockState stone(double a, int y) {
        double d = Math.abs(a - crack[Math.min(y, crack.length - 1)]) / 9.5 + random.nextDouble() * 0.9;
        return d < 1.35 ? TempleBlocks.of(TempleBlocks.CORRUPTED_BRICKS) : d < 3 ? TempleBlocks.of(TempleBlocks.INFECTED_BRICKS) : Blocks.END_STONE_BRICKS.defaultBlockState();
    }

    // ---- 1. Mur, piliers et niches
    private void walls() {
        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
            if (!ring(x, z)) continue;
            double a = angle(x, z);
            if (pillar(a) != 0) { column(x, z, pillar(a)); continue; }
            boolean outer = radius(x, z) > MIDDLE;
            int top = top(a, WALL);
            for (int y = 0; y <= top; y++) {
                boolean niche = outer && y >= 1 && y <= 3 && bay(a);
                if (niche && y < 3) continue;
                put(x, y, z, y == 0 || y == WALL ? TempleBlocks.of(TempleBlocks.PLATING) : niche ? endStairs(inward(x, z), true) : stone(a, y));
            }
            // La pierre cassée finit en escaliers et en dalles, jamais en cubes nets.
            if (top == WALL) put(x, WALL + 1, z, outer ? plating(inward(x, z), false) : TempleBlocks.of(TempleBlocks.PLATING_SLAB));
            else if (random.nextInt(3) > 0) put(x, top + 1, z, random.nextBoolean() ? Blocks.END_STONE_BRICK_SLAB.defaultBlockState() : endStairs(a > breach ? toward(px, pz) : toward(-px, -pz), false));
        }
        // Une fine fissure de crying obsidian descend depuis la brèche.
        for (int y = CROWN; y > 0; y--) {
            BlockPos best = null;
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
                BlockPos p = new BlockPos(x, y, z);
                if (!ring(x, z) || !out.containsKey(p) || out.get(p).getBlock() instanceof SlabBlock || out.get(p).getBlock() instanceof StairBlock) continue;
                if (best == null || Math.abs(angle(x, z) - crack[y]) - radius(x, z) < Math.abs(angle(best.getX(), best.getZ()) - crack[y]) - radius(best.getX(), best.getZ())) best = p;
            }
            if (best != null && random.nextInt(5) < 2) out.put(best, Blocks.CRYING_OBSIDIAN.defaultBlockState());
        }
        niches();
    }

    /** Le milieu des travées : trois blocs de niche. */
    private static boolean bay(double a) { return Math.abs(a) < 18 || Math.abs(Math.abs(a) - 55) < 14; }

    /** Un pilier de draconium : base, fût, bague éveillée et chapiteau, plus haut que le mur. */
    private void column(int x, int z, int p) {
        boolean broken = p * side > 60;
        int top = broken ? 4 + Math.floorMod(x + z, 2) : CROWN;
        for (int y = 0; y <= top; y++)
            put(x, y, z, y <= 1 || y == CROWN ? TempleBlocks.of(TempleBlocks.PLATING) : y == CROWN - 1 && !broken ? TempleBlocks.of(TempleBlocks.AWAKENED) : TempleBlocks.of(random.nextInt(broken ? 3 : 7) == 0 ? TempleBlocks.CRACKED : TempleBlocks.BRICKS));
        put(x, top + 1, z, TempleBlocks.of(broken ? TempleBlocks.BRICK_SLAB : TempleBlocks.PLATING_SLAB));
    }

    /** Le fond des trois niches : l'oeil au milieu, un vitrail d'énergie de chaque côté. */
    private void niches() {
        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
            if (!ring(x, z) || radius(x, z) > MIDDLE) continue;
            double a = angle(x, z);
            if (pillar(a) != 0) continue;
            for (int y = 1; y <= 3; y++) {
                if (!has(x, y, z)) continue;
                if (Math.abs(a) < 18) put(x, y, z, Math.abs(u(x, z)) < 0.8 ? y == 2 && (!diagonal || Math.abs(u(x, z)) < 0.1) ? TempleBlocks.EYE : TempleBlocks.CHISELED : TempleBlocks.PLATING);
                else if (bay(a) && y < 3 && a * side < 0) put(x, y, z, TempleBlocks.PANEL);
            }
        }
        // Deux lampes à l'intérieur, au dos des piliers du milieu.
        for (int s = -1; s <= 1; s += 2) {
            BlockPos best = null;
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++)
                if (ring(x, z) && pillar(angle(x, z)) == 30 * s && (best == null || radius(x, z) < radius(best.getX(), best.getZ()))) best = new BlockPos(x, 2, z);
            if (best != null) out.put(best, TempleBlocks.of(TempleBlocks.LAMP));
        }
    }

    // ---- 2. Socle : une marche tout autour, plus haute devant les piliers
    private void plinth() {
        for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
            double r = radius(x, z), a = angle(x, z);
            if (r <= OUTER || r > OUTER + 1.05 || v(x, z) > CENTER + 0.1) continue;
            Direction in = inward(x, z);
            int p = pillar(a);
            if (p != 0) {
                boolean broken = p * side > 60;
                put(x, 0, z, TempleBlocks.PLATING);
                put(x, 1, z, plating(in, false));
                if (!broken) { put(x, CROWN - 1, z, stairs(TempleBlocks.of(TempleBlocks.AWAKENED_STAIRS), in, true)); put(x, CROWN, z, TempleBlocks.of(TempleBlocks.PLATING_SLAB)); }
            } else put(x, 0, z, plating(in, false));
        }
        // Les deux bouts du demi-cercle sont fermés proprement.
        each((x, z, u, v) -> { if (v > CENTER + 0.1 && v < CENTER + 1.1 && Math.abs(u) > INNER && Math.abs(u) < OUTER) soft(x, 0, z, plating(toward(-ox, -oz), false)); });
    }

    // ---- 3. Arche : elle partait du pilier debout et enjambait l'ouverture ; il en reste un peu plus de la moitié
    private void arch() {
        double end = 0.9 + random.nextDouble() * 0.8, wide = diagonal ? 0.75 : 0.45;
        each((x, z, u, v) -> {
            double along = u * side; // de -4,5 (pilier debout) vers le côté écroulé
            if (Math.abs(v - CENTER) > wide || along < -4.7 || along > end) return;
            int low = height(along - 0.5), high = Math.max(low, height(along + 0.5));
            if (along > 0) { int swap = low; low = height(along + 0.5); high = Math.max(low, swap - 1); }
            boolean last = along > end - 0.9, key = Math.abs(u) < 0.8 && !last;
            for (int y = low; y <= high; y++) put(x, y, z, last ? TempleBlocks.CRACKED : key ? TempleBlocks.AWAKENED : TempleBlocks.BRICKS);
            if (key) put(x, high + 1, z, TempleBlocks.of(TempleBlocks.AWAKENED_SLAB));
            // Intrados en pierre de l'End, seulement près du départ.
            if (along > -3.8 && along < -1.1) soft(x, low - 1, z, endStairs(toward(-side * px, -side * pz), true));
        });
    }

    private static int height(double along) {
        double c = Math.min(1, Math.abs(along) / 4.7);
        return (int) Math.round(CROWN + 0.6 + 3 * Math.sqrt(1 - c * c));
    }

    // ---- 4. Au pied de la brèche : morceaux de colonne tombés, cristaux qui poussent, pointes
    private void rubble() {
        DeferredBlock<Block> crystal = warm ? TempleBlocks.ORANGE : TempleBlocks.VIOLET, tip = warm ? TempleBlocks.YELLOW : TempleBlocks.PINK, spikes = warm ? TempleBlocks.ORANGE_SPIKES : TempleBlocks.SPIKES;
        // Le tambour de colonne couché dans l'angle, côté écroulé.
        int fall = random.nextInt(2);
        double fu = 4.5 * side, fv = -1 + fall - CENTER;
        Direction lie = toward(side * px, side * pz);
        BlockPos drum = new BlockPos((int) Math.round(fu * px + fv * ox), 0, (int) Math.round(fu * pz + fv * oz));
        for (int i = -1; i < 3; i++) {
            BlockPos p = drum.relative(lie, i);
            if (i < 0) soft(p.getX(), 0, p.getZ(), endStairs(lie, false));
            else soft(p.getX(), 0, p.getZ(), TempleBlocks.of(i == 0 ? TempleBlocks.BRICKS : i == 1 ? TempleBlocks.AWAKENED : TempleBlocks.CRACKED));
        }
        soft(drum.getX(), 1, drum.getZ(), TempleBlocks.of(TempleBlocks.BRICK_SLAB));
        // Des cristaux ont poussé dans la brèche et la referment : hauts au milieu, bas sur les bords, un peu débordants dehors.
        for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
            double r = radius(x, z), d = Math.abs(angle(x, z) - breach) / 11;
            if (v(x, z) > CENTER || r <= MIDDLE || r > OUTER + 1.05 || d > 1.9 || pillar(angle(x, z)) != 0) continue;
            boolean front = r > OUTER;
            int high = (int) Math.round((front ? 2.2 : 5.4) - d * 2.4 - Math.floorMod(x + z * 2, 3) * 0.7), base = front ? 0 : top(angle(x, z), WALL) + 1;
            for (int y = base; y <= high; y++) put(x, y, z, y >= high - (high > 3 ? 1 : 0) ? tip : crystal);
        }
        for (int x = -REACH; x <= REACH; x++) for (int z = -REACH; z <= REACH; z++) {
            if (Math.abs(u(x, z)) > HALF_WIDTH || v(x, z) < FRONT || v(x, z) > CENTER || radius(x, z) <= OUTER + 0.6 || has(x, 0, z)) continue;
            double near = Math.abs(angle(x, z) - breach);
            if (near < 30 && random.nextInt(4) == 0) put(x, 0, z, random.nextInt(3) == 0 ? TempleBlocks.of(spikes) : random.nextBoolean() ? Blocks.END_STONE_BRICK_SLAB.defaultBlockState() : TempleBlocks.of(TempleBlocks.BRICK_SLAB));
            else if (random.nextInt(16) == 0) put(x, 0, z, spikes);
        }
    }
}
