package fr.chaostemple.arena;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Plan du temple, en coordonnées relatives au cristal du chaos (0,0,0).
 * Entièrement déterministe : chaque chunk peut être généré seul, dans n'importe quel ordre.
 */
public final class TemplePlan {
    public static final int NO_FLOOR = Integer.MIN_VALUE;
    /** Hauteur du dallage au-dessus du cristal. */
    static final int F = 14;
    /** Distance et nombre des cristaux : identiques à GuardianFightManager. */
    static final int CRYSTAL_DIST = 90, CRYSTALS = 14;
    static final int TOWER_BASE = 4;
    static final double PIT = 10;

    @FunctionalInterface
    public interface Sink { void set(int x, int y, int z, BlockState state); }
    @FunctionalInterface
    interface Mat { BlockState at(int x, int y, int z); }

    private static volatile TemplePlan instance;
    private final Long2ObjectOpenHashMap<Long2ObjectOpenHashMap<BlockState>> chunks = new Long2ObjectOpenHashMap<>();

    public static TemplePlan get() {
        TemplePlan p = instance;
        if (p == null) synchronized (TemplePlan.class) {
            p = instance;
            if (p == null) instance = p = new TemplePlan();
        }
        return p;
    }

    public Long2ObjectOpenHashMap<BlockState> chunk(int cx, int cz) {
        return chunks.get(key(cx, cz));
    }

    private static long key(int cx, int cz) { return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL); }

    BlockState get(int x, int y, int z) {
        Long2ObjectOpenHashMap<BlockState> c = chunks.get(key(x >> 4, z >> 4));
        return c == null ? null : c.get(BlockPos.asLong(x, y, z));
    }

    /** Copie de toutes les positions du plan, pour les passes de finition. */
    long[] positions() {
        return chunks.values().stream().flatMapToLong(c -> c.keySet().longStream()).sorted().toArray();
    }

    void set(int x, int y, int z, BlockState s) {
        if (s == null) return;
        chunks.computeIfAbsent(key(x >> 4, z >> 4), k -> new Long2ObjectOpenHashMap<>()).put(BlockPos.asLong(x, y, z), s);
    }

    private TemplePlan() {
        OuterWorks.build(this);
        floor();
        canal();
        pit();
        altars();
        rampart();
        podium();
        for (int g = 0; g < 4; g++) Renewal.gate(this, g, 73, F, 1);
        Ornaments.build(this);
        towerRuins();
        Renewal.debris(this);
        for (int g = 0; g < 4; g++) Renewal.causeway(this, g);
        Renewal.bonefield(this);
        Finish.apply(this);
        if (Skin.THEME == 5) {
            Ornaments.outbreak(this);
            CentreEye.draw(this);
        }
        Claws.build(this);
        Geodes.build(this);
        Renewal.cave(this);
        Renewal.life(this);
        Flow.build(this);
        Renewal.finish(this);
    }

    // ------------------------------------------------------------------ matériaux

    static final BlockState AIR = Blocks.CAVE_AIR.defaultBlockState();
    static final BlockState CRY = Blocks.CRYING_OBSIDIAN.defaultBlockState();
    static final BlockState GLASS = Blocks.RED_STAINED_GLASS.defaultBlockState();
    static final BlockState LIGHT = Blocks.SHROOMLIGHT.defaultBlockState();
    /** Moulures et blocs sculptés : du tuf, assez clair pour rester lisible avec des shaders. */
    static final BlockState TRIM = Blocks.POLISHED_TUFF.defaultBlockState(), CARVED = Blocks.CHISELED_TUFF_BRICKS.defaultBlockState(), BRONZE = Blocks.WAXED_CUT_COPPER.defaultBlockState();
    static final BlockState GILDED = Blocks.GILDED_BLACKSTONE.defaultBlockState();

    static BlockState pick(double h, Block... options) {
        return options[Math.min(options.length - 1, (int) (h * options.length))].defaultBlockState();
    }

    /** Maçonnerie : veines de tuf clair, d'ardoise et de blackstone, fondues par plaques. */
    static BlockState brick(int x, int y, int z) {
        double h = hash(x, y, z), tone = noise(x, y, z, 9) + (h - 0.5) * 0.22;
        if (tone < 0.34) return (h < 0.2 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState();
        if (tone < 0.47) return (h < 0.25 ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.DEEPSLATE_BRICKS).defaultBlockState();
        return (tone > 0.74 ? Blocks.TUFF : Blocks.TUFF_BRICKS).defaultBlockState();
    }

    static BlockState slate(int x, int y, int z) {
        double h = hash(x, y, z), n = noise(x, y, z, 6);
        if (n > 0.62) return pick(h, Blocks.CRACKED_DEEPSLATE_TILES, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES);
        return (h < 0.08 ? Blocks.CRACKED_DEEPSLATE_TILES : n < 0.3 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES).defaultBlockState();
    }

    static BlockState basalt(Direction.Axis axis) {
        return Blocks.POLISHED_BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    static BlockState fang(int x, int y, int z) {
        double h = hash(x, y, z);
        return noise(x, y, z, 4) + (h - 0.5) * 0.12 > 0.56 ? fr.chaostemple.TempleBlocks.of(fr.chaostemple.TempleBlocks.ROCK) : Blocks.OBSIDIAN.defaultBlockState();
    }

    static BlockState slab(boolean top) {
        return Blocks.TUFF_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
    }

    // ------------------------------------------------------------------ sol

    /** Rayon du sanctuaire, puis de l'esplanade des tours en contrebas. */
    static final int INNER = 80, ROAD = 106;

    /** Hauteur du dallage dans cette colonne, ou NO_FLOOR là où l'on garde le relief. */
    static int floorAt(int x, int z) {
        double r = Math.hypot(x, z);
        if (r <= PIT || r > ROAD) return NO_FLOOR;
        return r <= INNER ? F : TOWER_BASE;
    }

    private void floor() {
        for (int x = -110; x <= 110; x++) for (int z = -110; z <= 110; z++) {
            int f = floorAt(x, z);
            if (f == NO_FLOOR) continue;
            double r = Math.hypot(x, z);
            if (f < F) { set(x, f, z, esplanade(x, z, r, f)); continue; }
            set(x, f, z, pave(x, z, r));
        }
    }

    /** Esplanade des tours : dalles rayonnantes, cercle runique autour de chaque tour, chaussées usées. */
    private static BlockState esplanade(int x, int z, double r, int f) {
        for (int i = 0; i < CRYSTALS; i++) {
            double a = i * 0.45, d = Math.hypot(x - Math.sin(a) * CRYSTAL_DIST, z - Math.cos(a) * CRYSTAL_DIST);
            if (d < 9.6 && d > 8.4) return TRIM;
            if (d <= 8.4) return slate(x, 0, z);
        }
        if (Math.abs(r - 90) < 0.8 || Math.abs(r - 102) < 0.8) return TRIM;
        int sector = (int) Math.floor((Math.atan2(z, x) / (2 * Math.PI) + 1) * 72);
        return ((sector + (int) (r / 6)) & 1) == 0 ? slate(x, 0, z) : paler(x, z);
    }

    /** Dalles claires du damier : une seule teinte, pour que le motif se lise. */
    private static BlockState paler(int x, int z) {
        return (noise(x, 12, z, 5) > 0.72 ? Blocks.TUFF : Blocks.TUFF_BRICKS).defaultBlockState();
    }

    private static BlockState pave(int x, int z, double r) {
        BlockState smooth = TRIM;
        if (r < 12) return CARVED;
        if (r < 13.2) return hash(x, 1, z) < 0.45 ? GILDED : smooth;
        for (double ring : new double[]{22, 34, 57, 68}) if (Math.abs(r - ring) < 0.8) return Math.floorMod((int) ((Math.atan2(z, x) / Math.PI + 1) * 32 + 0.5), 4) == 0 ? GILDED : smooth;
        if (r >= 78) return smooth;
        double turn = (Math.atan2(z, x) / (2 * Math.PI) + 1);
        // Frise de médaillons entre les colonnes et le canal.
        double cell = (turn * 32) % 1 - 0.5, side = cell * 2 * Math.PI * r / 32, ring = Math.hypot(side, r - 62.5);
        if (ring < 3.4) return ring > 2.4 ? Blocks.CHISELED_DEEPSLATE.defaultBlockState() : ring < 0.9 ? CARVED : Blocks.RED_NETHER_BRICKS.defaultBlockState();
        // Damier à joints sombres, de plus en plus fin vers le centre.
        int sectors = r < 22 ? 28 : r < 34 ? 42 : r < 57 ? 56 : 84;
        double spot = (turn * sectors) % 1 * 2 * Math.PI * r / sectors;
        if (spot < 0.9) return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        return (((int) (turn * sectors) + (int) (r / 5)) & 1) == 0 ? slate(x, 0, z) : paler(x, z);
    }

    static double fissure(int x, int z, double r) {
        double best = 9, angle = Math.atan2(z, x);
        for (int i = 0; i < 5; i++) {
            double start = 18 + hash(i, 1, 7) * 14, wobble = (noise((int) r, i * 40, 3, 6) - 0.5) * 0.5;
            if (r < start) continue;
            double d = angle - (i * 1.2566 + 0.35 + wobble);
            d = Math.abs(Math.atan2(Math.sin(d), Math.cos(d))) * r;
            best = Math.min(best, d * (0.7 + 0.5 * (r - start) / 30));
        }
        return best;
    }

    /** Surface hors terrasse : chaussées vers les tours, allées des portes, éboulis. */
    static BlockState paintAt(int x, int z) {
        double r = Math.hypot(x, z);
        if (r < 122 || r > 184) return null;
        double h = noise(x, 5, z, 6);
        double lane = Math.min(Math.abs(x), Math.abs(z));
        if (lane < 5.5 && h < 1.05 - (r - 100) / 95) return lane > 4.5 ? TRIM : brick(x, 0, z);
        // Rues de la cité basse : une rocade et des ruelles rayonnantes.
        double turn = (Math.atan2(z, x) / (2 * Math.PI) + 1) * 16 % 1, alley = Math.abs(turn - 0.5) * 2 * Math.PI * r / 16;
        if (r > 126 && (Math.abs(r - 143) < 2.2 || alley < 1.6) && h < 0.8 - noise(x, 1, z, 6) * 0.5) return slate(x, 0, z);
        return null;
    }

    // ------------------------------------------------------------------ puits du chaos

    /** Fond du puits et nombre de marches entre la margelle et lui. */
    private static final int PIT_FLOOR = -5;

    private void pit() {
        for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) {
            double r = Math.hypot(x, z), turn = (Math.atan2(z, x) / (2 * Math.PI) + 1) % 1;
            if (r <= PIT) {
                for (int y = PIT_FLOOR + 1; y <= F + 8; y++) if (r > 3.2 || Math.abs(y) > 3) set(x, y, z, AIR);
                if (r > 2.5) set(x, PIT_FLOOR, z, r > 5.2 && r < 6.2 ? GLASS : r > 9 ? TRIM : ((int) (turn * 28) + (int) (r / 2.5)) % 2 == 0 ? slate(x, 0, z) : Blocks.TUFF_BRICKS.defaultBlockState());
                if (r > 2.5) set(x, PIT_FLOOR - 1, z, r > 5.2 && r < 6.2 ? LIGHT : Blocks.BLACKSTONE.defaultBlockState());
            } else if (r <= PIT + 2.6) {
                for (int y = PIT_FLOOR - 1; y < F; y++) set(x, y, z, y == F - 1 || y == PIT_FLOOR + 1 ? TRIM : (y + 40) % 6 == 0 ? CARVED : brick(x, y, z));
            }
        }
        Pit.build(this);
        lid();
    }

    /** Cases posées telles quelles, sans traduction : le dessin de l'oeil. */
    final it.unimi.dsi.fastutil.longs.LongOpenHashSet raw = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();

    /** Ce que la dalle centrale recouvre pendant le combat. */
    final Long2ObjectOpenHashMap<BlockState> well = new Long2ObjectOpenHashMap<>();

    /** Dalle pleine au-dessus du puits : le sol est plat pendant le combat. L'oeil du dragon marque le centre. */
    private void lid() {
        for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
            double r = Math.hypot(x, z);
            if (r > PIT) continue;
            for (int y = F - 1; y <= F + 2; y++) {
                BlockState below = get(x, y, z);
                well.putIfAbsent(BlockPos.asLong(x, y, z), below == null ? AIR : below);
            }
            double lens = Math.hypot(x / 9.3, z / 5.6), iris = Math.hypot(x, z);
            boolean glow = iris < 4.7 && Math.abs(x) > 1;
            set(x, F, z, glow ? GLASS : iris < 4.7 ? Blocks.OBSIDIAN.defaultBlockState() : lens < 0.88 ? slate(x, 0, z) : lens < 1.08 ? CRY : r > 9 ? TRIM : paler(x, z));
            set(x, F - 1, z, glow ? LIGHT : Blocks.OBSIDIAN.defaultBlockState());
            set(x, F + 1, z, AIR);
            set(x, F + 2, z, AIR);
        }
    }

    static Direction outward(int x, int z) {
        return Math.abs(x) >= Math.abs(z) ? (x > 0 ? Direction.EAST : Direction.WEST) : (z > 0 ? Direction.SOUTH : Direction.NORTH);
    }

    // ------------------------------------------------------------------ braseros

    /** Socle (ou chapiteau renversé) bordé d'escaliers. */
    void plinth(int cx, int y, int cz, int half, boolean top) {
        for (int x = -half; x <= half; x++) for (int z = -half; z <= half; z++) {
            if (Math.abs(x) == half && Math.abs(z) == half) { // coin : une vraie marche d'angle, plus de trou
                Direction a = x > 0 ? Direction.WEST : Direction.EAST, b = z > 0 ? Direction.NORTH : Direction.SOUTH;
                set(cx + x, y, cz + z, stairs(a, top).setValue(StairBlock.SHAPE, b == a.getClockWise() ? net.minecraft.world.level.block.state.properties.StairsShape.OUTER_RIGHT : net.minecraft.world.level.block.state.properties.StairsShape.OUTER_LEFT));
                continue;
            }
            boolean ex = Math.abs(x) == half, ez = Math.abs(z) == half;
            set(cx + x, y, cz + z, ex ? stairs(x > 0 ? Direction.WEST : Direction.EAST, top) : ez ? stairs(z > 0 ? Direction.NORTH : Direction.SOUTH, top) : TRIM);
        }
    }

    static BlockState stairs(Direction facing, boolean top) {
        return Blocks.TUFF_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM);
    }

    void lamp(double a, double rad, int top, int chain) {
        int x = (int) Math.round(Math.cos(a) * rad), z = (int) Math.round(Math.sin(a) * rad);
        for (int k = 0; k < chain; k++) set(x, top - k, z, Blocks.CHAIN.defaultBlockState());
        set(x, top - chain, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    void brazier(int x, int y, int z) {
        plinth(x, y, z, 1, false);
        set(x, y + 1, z, Blocks.TUFF_BRICK_WALL.defaultBlockState());
        set(x, y + 2, z, CARVED);
        set(x, y + 3, z, LIGHT);
        for (Direction d : Direction.Plane.HORIZONTAL) set(x + d.getStepX(), y + 2, z + d.getStepZ(), stairs(d.getOpposite(), true));
    }

    /** Éboulis : chaque colonne part du sol qu'elle a sous elle, et le tas s'éclaircit vers les bords. Rien ne dépasse au-dessus d'une pente. */
    void rubble(int cx, int y, int cz, int radius, int seed) {
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            int px = cx + x, pz = cz + z;
            double d = Math.hypot(x, z) / radius, high = Math.pow(Math.max(0, 1 - d), 1.2) * Math.min(3.4, 1.6 + radius * 0.25) * (0.15 + 1.25 * noise(px, seed, pz, 3));
            if (high < 0.25 || Math.hypot(px, pz) < PIT + 3 || d > 0.5 && hash(px, seed + 8, pz) < 0.35) continue;
            int soil = soil(px, y, pz);
            if (soil == NO_FLOOR || Math.abs(soil + 1 - y) > 1 + radius / 2) continue;
            int full = (int) high;
            double h = hash(px, seed + 9, pz);
            for (int k = 1; k <= full; k++) if (free(px, soil + k, pz)) set(px, soil + k, pz, i2(px, soil + k, pz));
            if (high - full > 0.45 && free(px, soil + full + 1, pz)) set(px, soil + full + 1, pz, h < 0.6 ? slab(false) : stairs(Direction.from2DDataValue((int) (h * 40) & 3), false));
        }
    }

    private boolean free(int x, int y, int z) {
        BlockState s = get(x, y, z);
        return s == null || s.isAir();
    }

    /** Dessus du sol sous une case, à quelques blocs près : dallage, construction, île suspendue ou relief. */
    private int soil(int x, int y, int z) {
        int f = floorAt(x, z);
        for (int k = y + 3; k >= y - 5; k--) {
            BlockState s = get(x, k, z);
            if (s != null ? s.canOcclude() && !(s.getBlock() instanceof StairBlock) && !(s.getBlock() instanceof SlabBlock) : f != NO_FLOOR ? k <= f : Terrain.inside(x, k, z)) return k;
        }
        return NO_FLOOR;
    }

    // ------------------------------------------------------------------ canal et autels

    /** Anneau de chaos liquide qui tourne lentement et passe sous seize ponts. */
    private void canal() {
        for (int x = -56; x <= 56; x++) for (int z = -56; z <= 56; z++) {
            double r = Math.hypot(x, z);
            if (r < 50 || r > 54.5) continue;
            double turn = (Math.atan2(z, x) / (2 * Math.PI) + 1) * 16, off = Math.abs(turn - Math.rint(turn)) * 2 * Math.PI * r / 16;
            boolean bank = r < 51 || r > 53.5;
            if (off < 3.4) {
                set(x, F, z, off > 2.4 ? TRIM : slate(x, 0, z));
                if (!bank) { set(x, F - 1, z, Flow.liquid(false, fr.chaostemple.ChaosLiquidBlock.flow(-z, x), false)); set(x, F - 2, z, Blocks.BLACKSTONE.defaultBlockState()); }
                if (off > 2.4 && bank) set(x, F + 1, z, Blocks.TUFF_BRICK_WALL.defaultBlockState());
            } else if (bank) {
                set(x, F, z, CARVED);
                set(x, F - 1, z, TRIM);
            } else {
                set(x, F, z, AIR);
                set(x, F - 1, z, Flow.liquid(false, fr.chaostemple.ChaosLiquidBlock.flow(-z, x), false));
                set(x, F - 2, z, Blocks.BLACKSTONE.defaultBlockState());
            }
        }
    }

    /** Un autel à chaque pointe du sceau, dominé par une aiguille de cristal. */
    private void altars() {
        for (int i = 0; i < 8; i++) {
            double a = (i + 0.5) * Math.PI / 4;
            int cx = (int) Math.round(Math.sin(a) * 59), cz = (int) Math.round(Math.cos(a) * 59);
            for (int k = 0; k < 3; k++) plinth(cx, F + 1 + k, cz, 5 - k, false);
            for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) {
                int post = 4;
                for (int k = 0; k < post; k++) set(cx + sx * 2, F + 4 + k, cz + sz * 2, k == post - 1 ? CARVED : Blocks.TUFF_BRICK_WALL.defaultBlockState());
                set(cx + sx * 2, F + 4 + post, cz + sz * 2, Blocks.RED_CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 1 + (int) (hash(i, 7, sx + sz) * 4)));
            }
            crystal(cx, F + 4, cz, 9, 1.7, i);
        }
    }

    /** Un cristal a une seule couleur, celle de son pied, même à cheval sur deux quartiers. */
    static BlockState gem(double cx, double cz) {
        return fr.chaostemple.TempleBlocks.of(Skin.warm((int) Math.round(cx), (int) Math.round(cz)) ? fr.chaostemple.TempleBlocks.ORANGE : fr.chaostemple.TempleBlocks.VIOLET);
    }

    static boolean isGem(BlockState s) {
        return s == GLASS || s.is(fr.chaostemple.TempleBlocks.ORANGE.get()) || s.is(fr.chaostemple.TempleBlocks.VIOLET.get());
    }

    /** Aiguille de cristal pleine : elle éclaire déjà d'elle-même, plus de lampe cachée dedans. */
    void crystal(double cx, double y, double cz, int height, double girth, int seed) {
        double lx = (hash(seed, 1, 70) - 0.5) * 0.5, lz = (hash(seed, 2, 70) - 0.5) * 0.5;
        BlockState gem = gem(cx, cz);
        for (int k = 0; k < height; k++) {
            double t = (double) k / height, r = girth * (t < 0.25 ? 0.75 + t : 1 - (t - 0.25) / 0.75) + 0.3, ox = cx + lx * k, oz = cz + lz * k;
            for (int x = (int) Math.floor(ox - r); x <= ox + r; x++) for (int z = (int) Math.floor(oz - r); z <= oz + r; z++) {
                double d = Math.abs(x - ox) + Math.abs(z - oz);
                if (d > r + 0.2) continue;
                set(x, (int) y + k, z, gem);
            }
        }
    }

    // ------------------------------------------------------------------ rempart et portes

    private void rampart() {
        final int arches = 52;
        for (int x = -78; x <= 78; x++) for (int z = -78; z <= 78; z++) {
            double r = Math.hypot(x, z);
            if (r < 71 || r > 75.6) continue;
            double t = Math.atan2(z, x) / (2 * Math.PI) + 1;
            double lane = Math.min(Math.abs(x), Math.abs(z));
            if (lane < 7) continue;
            double height = 5 + 20 * smooth((noise(x, 21, z, 17) - 0.3) / 0.4) + noise(x, 5, z, 3) * 4;
            double phase = (t * arches) % 1 - 0.5;        // -0.5..0.5 dans une arche
            double across = Math.abs(phase) * 2 * Math.PI * 73 / arches;
            for (int y = 1; y <= height && y <= 21; y++) {
                boolean door = across < 2.8 && y < 7 + Math.sqrt(Math.max(0, 7.8 - across * across));
                boolean window = across < 1.4 && y >= 13 && y < 17;
                if (window) {
                    if (Math.abs(r - 73.2) < 0.7 && hash(x, y, z) > 0.12) set(x, F + y, z, stained(y - 13, across, (int) (t * arches)));
                    continue;
                }
                if (door) continue;
                boolean voussoir = across < 3.9 && y < 8.2 + Math.sqrt(Math.max(0, 15 - across * across)) && y > 6, frame = across < 2.5 && y >= 12 && y < 18;
                boolean cornice = y == 11 || y == 12 || y == 19;
                if ((r > 74.6 || r < 72) && !cornice && across < 3.2) continue; // contreforts en saillie
                BlockState s = voussoir ? ((y + (int) (across * 2)) % 2 == 0 ? CARVED : TRIM) : frame ? TRIM : y == 10 ? BRONZE : y == 11 ? TRIM
                        : y == 12 ? (hash(x, y, z) < 0.22 ? GILDED : CARVED)
                        : across > 3.4 ? slate(x, y, z) : brick(x, y, z);
                if (y > height - 3 && hash(x, y, z) < 0.3) continue;
                set(x, F + y, z, s);
            }
            // Créneaux là où le mur est intact.
            if (height > 21.5 && (r > 74.6 || r < 72) && (int) ((t * arches * 4) % 2) == 0) for (int y = 22; y < 24; y++) set(x, F + y, z, brick(x, y, z));
        }
        for (int i = 0; i < arches; i++) {
            double a = i * 2 * Math.PI / arches, at = Math.cos(a) * 73, az = Math.sin(a) * 73;
            if (Math.min(Math.abs(at), Math.abs(az)) < 12) continue;
            boolean tall = noise((int) at, 21, (int) az, 17) > 0.52;
            if (tall && i % 2 == 0) gargoyle(a, 70.5, F + 17);
            if (!tall && hash(i, 3, 61) < 0.6) rubble((int) (Math.cos(a) * 69), F + 1, (int) (Math.sin(a) * 69), 5, i + 40);
            if (i % 2 == 1) lamp(a, 69.6, F + 10, 2);
        }
    }

    /** Morceau de vitrail : losanges rouges, orange et violets. */
    static BlockState stained(int row, double across, int seed) {
        int k = Math.floorMod(row + (int) Math.round(across * 1.6) + seed, 5);
        return (k == 0 ? Blocks.ORANGE_STAINED_GLASS : k == 1 ? Blocks.RED_STAINED_GLASS : k == 2 ? Blocks.MAGENTA_STAINED_GLASS : k == 3 ? Blocks.PURPLE_STAINED_GLASS : Blocks.RED_STAINED_GLASS).defaultBlockState();
    }

    /** Tête de dragon en pierre qui surplombe la cour. */
    private void gargoyle(double a, double rad, int y) {
        double ix = -Math.cos(a), iz = -Math.sin(a);
        for (int k = 0; k < 5; k++) for (int o = -1; o <= 1; o++) for (int v = 0; v < 3; v++) {
            if (k > 2 && (Math.abs(o) == 1 || v == 2)) continue;
            int x = (int) Math.round(Math.cos(a) * rad + ix * k - Math.sin(a) * o), z = (int) Math.round(Math.sin(a) * rad + iz * k + Math.cos(a) * o);
            set(x, y + v, z, k == 2 && v == 2 ? (o == 0 ? fang(x, y, z) : LIGHT) : k == 4 && v == 0 ? Blocks.BONE_BLOCK.defaultBlockState() : TRIM);
        }
    }

    /** Soubassement du sanctuaire : dix blocs de mur à pilastres et niches, puis les grands escaliers. */
    static boolean stairLane(int x, int z) {
        return Math.abs(x) > Math.abs(z) ? Math.abs(z) < 9 : Math.abs(x) < 15;
    }

    private void podium() {
        for (int x = -83; x <= 83; x++) for (int z = -83; z <= 83; z++) {
            double r = Math.hypot(x, z);
            if (r <= 78 || r > 82) continue;
            double bay = Math.abs(((Math.atan2(z, x) / (2 * Math.PI) + 1) * 60) % 1 - 0.5);
            boolean pilaster = bay > 0.34;
            for (int y = TOWER_BASE - 1; y < F; y++) {
                double face = y < TOWER_BASE + 3 ? 82 : y >= F - 1 ? 81.4 : pilaster ? 81.2 : 80;
                if (r > face) continue;
                boolean niche = bay < 0.14 && y > TOWER_BASE + 3 && y < F - 3;
                set(x, y, z, y == F - 1 || y == TOWER_BASE + 2 ? TRIM : y == TOWER_BASE + 3 ? CARVED : niche ? (r > 79 ? GLASS : LIGHT) : pilaster ? (y == F - 2 ? CARVED : basalt(Direction.Axis.Y)) : brick(x, y, z));
            }
            if (r > INNER && r <= 81.4) set(x, F, z, slab(false));
        }
        for (int al = 81; al <= 91; al++) for (int c = -14; c <= 14; c++) for (int g = 0; g < 4; g++) {
            boolean eastWest = g < 2;                          // au nord et au sud, une tour occupe l'axe : deux volées latérales
            int ac = Math.abs(c), y = F - (al - INNER) + 1;
            if (eastWest ? ac > 8 : ac < 7) continue;
            boolean rail = eastWest ? ac == 8 : ac == 7 || ac == 14;
            int x = g == 0 ? al : g == 1 ? -al : c, z = g == 2 ? al : g == 3 ? -al : c;
            Direction in = g == 0 ? Direction.WEST : g == 1 ? Direction.EAST : g == 2 ? Direction.NORTH : Direction.SOUTH;
            for (int k = TOWER_BASE; k < y; k++) set(x, k, z, brick(x, k, z));
            for (int k = y + 1; k < F + 5; k++) set(x, k, z, AIR);
            if (y < TOWER_BASE) continue;
            if (!rail) { if (y > TOWER_BASE) set(x, y, z, Blocks.POLISHED_TUFF_STAIRS.defaultBlockState().setValue(StairBlock.FACING, in)); continue; }
            set(x, y, z, TRIM);
            set(x, y + 1, z, al % 5 == 1 ? CARVED : Blocks.TUFF_BRICK_WALL.defaultBlockState());
            if (al % 5 == 1) set(x, y + 2, z, LIGHT);
        }
    }

    // ------------------------------------------------------------------ serres, couronne, débris

    /** Couronne brisée en lévitation au-dessus du puits, comme celle que porte le Gardien. */
    private void halo() {
        for (double a = 0; a < 2 * Math.PI; a += 0.02) {
            double seg = (a / (2 * Math.PI) * 9) % 1;
            if (seg > 0.74) continue;
            int id = (int) (a / (2 * Math.PI) * 9);
            double rad = 20 + (hash(id, 6, 6) - 0.5) * 2.4;
            double y = F + 30 + Math.sin(a + 0.6) * 3.2 + (hash(id, 7, 7) - 0.5) * 2;
            double x = Math.cos(a) * rad, z = Math.sin(a) * rad;
            boolean tip = seg < 0.1 || seg > 0.64;
            blob(x, y, z, tip ? 1.2 : 2.15, (px, py, pz) -> Math.hypot(px, pz) < rad - 1 ? CRY : hash(px, py, pz) < 0.2 ? GILDED : brick(px, py, pz));
            if (Math.abs(seg - 0.37) < 0.03) for (int k = 2; k < 6 + hash(id, 1, 1) * 5; k++)
                set((int) Math.round(x), (int) Math.round(y) - k, (int) Math.round(z), Blocks.CHAIN.defaultBlockState());
        }
    }

    private static BlockState i2(int x, int y, int z) { return hash(x, y, z) < 0.5 ? slate(x, y, z) : brick(x, y, z); }

    // ------------------------------------------------------------------ tours des cristaux

    private void towerRuins() {
        for (int i = 0; i < CRYSTALS; i++) {
            int cx = (int) (Math.sin(i * 0.45) * CRYSTAL_DIST), cz = (int) (Math.cos(i * 0.45) * CRYSTAL_DIST);
            int id = i;
            int stub = 5 + (int) (hash(i, 0, 50) * 7);
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) if (Math.abs(x) + Math.abs(z) < 11)
                for (int y = TOWER_BASE - 9; y < TOWER_BASE; y++) set(cx + x, y, cz + z, brick(cx + x, y, cz + z));
            tower((x, y, z, s) -> {
                int above = y + 40 - TOWER_BASE;
                if (above < 0 || above > stub) return;
                if (above > stub - 4 && noise(cx + x, above, cz + z, 3) > 0.42 + hash(id, x, z) * 0.1) return;
                set(cx + x, y + 40, cz + z, s);
            });
        }
    }

    /** Tour complète, relative au cristal (son socle est en 0,0,0 ; le combat pose lui-même ce bloc). */
    static void tower(Sink out) {
        for (int y = TOWER_BASE - 40; y < 0; y++) {
            int up = y + 40 - TOWER_BASE;                     // 0..35
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
                BlockState s = towerAt(x, up, z);
                if (s == null) continue;
                // Arêtes adoucies : marches en bas, encorbellements en haut.
                if (s.is(TRIM.getBlock())) {
                    Direction in = Math.abs(x) >= Math.abs(z) ? (x > 0 ? Direction.WEST : Direction.EAST) : (z > 0 ? Direction.NORTH : Direction.SOUTH);
                    boolean open = towerAt(x - in.getStepX(), up, z - in.getStepZ()) == null;
                    if (open && towerAt(x, up + 1, z) == null && up < 34) s = stairs(in, false);
                    else if (open && up > 0 && towerAt(x, up - 1, z) == null) s = stairs(in, true);
                }
                out.set(x, y, z, s);
            }
        }
        // Quatre griffes autour du cristal, sans cage : il reste visible et accessible de partout.
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) for (int k = 0; k < 9; k++) {
            int o = k < 2 ? 3 : k < 6 ? 4 : k < 8 ? 3 : 2;
            out.set(sx * o, k, sz * o, k == 5 ? CRY : fang(sx, k, sz));
            int past = k < 1 ? o : k - 1 < 2 ? 3 : k - 1 < 6 ? 4 : k - 1 < 8 ? 3 : 2;
            if (past != o) { // chaque coude de la griffe est plein : plus de bloc qui ne tient que par un coin
                out.set(sx * past, k, sz * past, fang(sx, k, sz));
                out.set(sx * past, k, sz * o, fang(sx, k, sz + 7));
            }
            if (k < 4) out.set(sx * (o == 4 ? 3 : o), k, sz * 4, Blocks.BLACKSTONE.defaultBlockState());
        }
    }

    /** Coupe de la tour : pilastres d'angle, fentes lumineuses encadrées, trois corniches. Null = vide. */
    private static BlockState towerAt(int x, int row, int z) {
        if (row < 0 || row > 39 - TOWER_BASE) return null;
        int up = row <= 12 ? row : row <= 19 ? row - 6 : row - 7; // sept rangs de fût répétés : la tour part de plus bas
        int ax = Math.abs(x), az = Math.abs(z), far = Math.max(ax, az), near = Math.min(ax, az);
        int shaft = up < 16 ? 3 : 2;
        int half = up == 0 ? 6 : up < 3 ? 5 : up == 3 ? 4 : up == 15 || up == 16 ? 4 : up == 24 ? 3 : up >= 26 ? 4 : shaft;
        boolean pilaster = ax == az && ax == shaft + 1 - (up < 16 ? 0 : 0) && up > 3 && up < 25 && up % 6 != 5;
        if (pilaster) return up % 6 == 4 ? CARVED : up % 6 == 0 ? Blocks.TUFF_BRICK_WALL.defaultBlockState() : basalt(Direction.Axis.Y);
        // Attache des pilastres au fût : ils ne tiennent plus seulement par un coin.
        if (up > 3 && up < 25 && up % 6 == 4 && far == shaft + 1 && near == shaft) return CARVED;
        if (far > half || (ax + az > 2 * half - 1 && half > 3)) return null;
        if (up < 3 || up == 15 || up >= 26) return far == half ? TRIM : brick(x, up, z);
        if (up == 3 || up == 24) return far == half && near % 2 == 0 ? BRONZE : CARVED;
        if (up == 16) return far == half ? null : CARVED;
        boolean slit = up > 5 && up < 23 && (up < 13 || up > 17);
        if (slit && near == 0 && far == half) return GLASS;
        if (slit && near == 0 && far == half - 1) return LIGHT;
        if (far == half && near == 1 && up > 4 && up < 24) return TRIM;
        return brick(x, up, z);
    }

    // ------------------------------------------------------------------ géométrie et bruit

    void blob(double cx, double cy, double cz, double r, Mat mat) {
        for (int x = (int) Math.floor(cx - r); x <= cx + r; x++) for (int y = (int) Math.floor(cy - r); y <= cy + r; y++) for (int z = (int) Math.floor(cz - r); z <= cz + r; z++) {
            double dx = x - cx, dy = y - cy, dz = z - cz;
            if (dx * dx + dy * dy + dz * dz <= r * r) set(x, y, z, mat.at(x, y, z));
        }
    }

    static double segment(double px, double pz, double ax, double az, double bx, double bz) {
        double dx = bx - ax, dz = bz - az, t = ((px - ax) * dx + (pz - az) * dz) / (dx * dx + dz * dz);
        t = Math.max(0, Math.min(1, t));
        return Math.hypot(px - ax - t * dx, pz - az - t * dz);
    }

    static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    static double hash(int x, int y, int z) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return ((h ^ (h >>> 31)) >>> 11) * 0x1.0p-53;
    }

    /** Bruit de valeur lissé, dans 0..1. */
    static double noise(int x, int y, int z, int scale) {
        double fx = (double) x / scale, fy = (double) y / scale, fz = (double) z / scale;
        int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy), iz = (int) Math.floor(fz);
        double tx = smooth(fx - ix), ty = smooth(fy - iy), tz = smooth(fz - iz), sum = 0;
        for (int i = 0; i < 8; i++) {
            int a = i & 1, b = i >> 1 & 1, c = i >> 2;
            sum += hash(ix + a, iy + b + 1000, iz + c) * (a == 1 ? tx : 1 - tx) * (b == 1 ? ty : 1 - ty) * (c == 1 ? tz : 1 - tz);
        }
        return sum;
    }
}
