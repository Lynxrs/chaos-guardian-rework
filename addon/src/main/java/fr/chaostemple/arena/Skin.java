package fr.chaostemple.arena;

import com.brandon3055.draconicevolution.init.DEContent;
import fr.chaostemple.TempleBlocks;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Habillage Draconic Evolution : le plan reste écrit en blocs ordinaires, chaque bloc est traduit au moment d'être posé. */
final class Skin {
    private static Map<Block, Block> map, infected;

    private Skin() {}

    /** 1 cité de l'End, 2 obsidienne, 3 draconium sur pierre de l'End, 4 fondu, 5 End infecté (1 vers 3). */
    static final int THEME = Integer.getInteger("betterchaosguardian.theme", 5);

    private static Map<Block, Block> map() {
        return map != null ? map : (map = build(THEME == 5 ? 1 : THEME));
    }

    private static Map<Block, Block> infected() {
        return infected != null ? infected : (infected = stained());
    }

    /** Draconium pur : l'ardoise et la pierre noire du plan y passent aussi, sinon elles restent en blocs noirs isolés. */
    private static Map<Block, Block> stained() {
        Map<Block, Block> m = build(3);
        for (Block b : new Block[]{Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS}) m.put(b, TempleBlocks.BRICKS.get());
        for (Block b : new Block[]{Blocks.CRACKED_DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS}) m.put(b, TempleBlocks.CRACKED.get());
        m.put(Blocks.POLISHED_DEEPSLATE, TempleBlocks.PLATING.get());
        m.put(Blocks.COBBLED_DEEPSLATE, TempleBlocks.VIOLET_ROCK.get());
        m.put(Blocks.BLACKSTONE, TempleBlocks.VIOLET_ROCK.get());
        m.put(Blocks.CHISELED_DEEPSLATE, TempleBlocks.CHISELED.get());
        for (Block b : new Block[]{Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.BLACKSTONE_STAIRS, Blocks.COBBLED_DEEPSLATE_STAIRS, Blocks.POLISHED_DEEPSLATE_STAIRS}) m.put(b, TempleBlocks.BRICK_STAIRS.get());
        for (Block b : new Block[]{Blocks.DEEPSLATE_TILE_SLAB, Blocks.DEEPSLATE_BRICK_SLAB, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, Blocks.BLACKSTONE_SLAB, Blocks.COBBLED_DEEPSLATE_SLAB, Blocks.POLISHED_DEEPSLATE_SLAB, Blocks.POLISHED_BLACKSTONE_SLAB}) m.put(b, TempleBlocks.BRICK_SLAB.get());
        return m;
    }

    private static Map<Block, Block> build(int theme) {
        Map<Block, Block> m = draconic();
        // Tous les thèmes : moins de motifs, plus de pierre unie.
        m.put(Blocks.CRYING_OBSIDIAN, Blocks.OBSIDIAN);
        m.put(DEContent.INFUSED_OBSIDIAN.get(), Blocks.OBSIDIAN);
        m.put(Blocks.GILDED_BLACKSTONE, TempleBlocks.CHISELED.get());
        if (theme != 3) {
            m.put(Blocks.RED_STAINED_GLASS, TempleBlocks.VIOLET.get());
            m.put(Blocks.ORANGE_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS);
            m.put(Blocks.SHROOMLIGHT, Blocks.PEARLESCENT_FROGLIGHT);
            m.put(Blocks.CRIMSON_NYLIUM, theme == 4 ? TempleBlocks.VIOLET_ROCK.get() : Blocks.END_STONE);
            for (Block b : new Block[]{Blocks.NETHER_WART_BLOCK, Blocks.CRIMSON_HYPHAE, Blocks.CRIMSON_ROOTS, Blocks.CRIMSON_FUNGUS, Blocks.WEEPING_VINES, Blocks.WEEPING_VINES_PLANT, Blocks.RED_CARPET}) m.put(b, Blocks.CAVE_AIR);
        }
        if (theme == 1) {
            m.put(Blocks.TUFF_BRICKS, Blocks.END_STONE_BRICKS);
            m.put(Blocks.TUFF, Blocks.END_STONE);
            m.put(Blocks.TUFF_BRICK_STAIRS, Blocks.END_STONE_BRICK_STAIRS);
            m.put(Blocks.TUFF_STAIRS, Blocks.END_STONE_BRICK_STAIRS);
            m.put(Blocks.TUFF_BRICK_SLAB, Blocks.END_STONE_BRICK_SLAB);
            m.put(Blocks.TUFF_SLAB, Blocks.END_STONE_BRICK_SLAB);
            m.put(Blocks.TUFF_BRICK_WALL, Blocks.END_STONE_BRICK_WALL);
            m.put(Blocks.CHISELED_TUFF, Blocks.PURPUR_PILLAR);
            m.put(Blocks.CHISELED_TUFF_BRICKS, Blocks.PURPUR_PILLAR);
            m.put(Blocks.GILDED_BLACKSTONE, Blocks.PURPUR_PILLAR);
            m.put(Blocks.POLISHED_TUFF, Blocks.PURPUR_BLOCK);
            m.put(Blocks.POLISHED_TUFF_STAIRS, Blocks.PURPUR_STAIRS);
            m.put(Blocks.POLISHED_TUFF_SLAB, Blocks.PURPUR_SLAB);
            m.put(Blocks.POLISHED_TUFF_WALL, Blocks.END_STONE_BRICK_WALL);
            m.put(Blocks.WAXED_CUT_COPPER, Blocks.PURPUR_BLOCK);
            m.put(Blocks.WAXED_CUT_COPPER_STAIRS, Blocks.PURPUR_STAIRS);
            m.put(Blocks.WAXED_CUT_COPPER_SLAB, Blocks.PURPUR_SLAB);
            m.put(Blocks.RED_NETHER_BRICKS, Blocks.PURPUR_BLOCK);
            for (Block b : new Block[]{Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS}) m.put(b, Blocks.END_STONE_BRICKS);
            for (Block b : new Block[]{Blocks.CRACKED_DEEPSLATE_TILES, Blocks.COBBLED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.BLACKSTONE}) m.put(b, Blocks.END_STONE);
            for (Block b : new Block[]{Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.BLACKSTONE_STAIRS, Blocks.COBBLED_DEEPSLATE_STAIRS, Blocks.POLISHED_DEEPSLATE_STAIRS}) m.put(b, Blocks.END_STONE_BRICK_STAIRS);
            for (Block b : new Block[]{Blocks.DEEPSLATE_TILE_SLAB, Blocks.DEEPSLATE_BRICK_SLAB, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, Blocks.BLACKSTONE_SLAB, Blocks.COBBLED_DEEPSLATE_SLAB, Blocks.POLISHED_DEEPSLATE_SLAB, Blocks.POLISHED_BLACKSTONE_SLAB}) m.put(b, Blocks.END_STONE_BRICK_SLAB);
            m.put(Blocks.CHISELED_DEEPSLATE, Blocks.PURPUR_PILLAR);
            m.put(Blocks.POLISHED_BASALT, Blocks.PURPUR_PILLAR);
            m.put(Blocks.POLISHED_BLACKSTONE_BUTTON, Blocks.CAVE_AIR);
        } else if (theme == 2) {
            m.put(Blocks.TUFF_BRICKS, Blocks.DEEPSLATE_BRICKS);
            m.put(Blocks.TUFF, Blocks.COBBLED_DEEPSLATE);
            m.put(Blocks.TUFF_BRICK_STAIRS, Blocks.DEEPSLATE_BRICK_STAIRS);
            m.put(Blocks.TUFF_STAIRS, Blocks.COBBLED_DEEPSLATE_STAIRS);
            m.put(Blocks.TUFF_BRICK_SLAB, Blocks.DEEPSLATE_BRICK_SLAB);
            m.put(Blocks.TUFF_SLAB, Blocks.COBBLED_DEEPSLATE_SLAB);
            m.put(Blocks.TUFF_BRICK_WALL, Blocks.DEEPSLATE_BRICK_WALL);
            m.put(Blocks.CHISELED_TUFF, Blocks.CHISELED_DEEPSLATE);
            m.put(Blocks.CHISELED_TUFF_BRICKS, Blocks.CHISELED_DEEPSLATE);
            m.put(Blocks.GILDED_BLACKSTONE, Blocks.CRYING_OBSIDIAN);
            m.put(Blocks.POLISHED_TUFF, Blocks.OBSIDIAN);
            m.put(Blocks.POLISHED_TUFF_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS);
            m.put(Blocks.POLISHED_TUFF_SLAB, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);
            m.put(Blocks.POLISHED_TUFF_WALL, Blocks.DEEPSLATE_BRICK_WALL);
            m.put(Blocks.WAXED_CUT_COPPER, Blocks.OBSIDIAN);
            m.put(Blocks.WAXED_CUT_COPPER_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS);
            m.put(Blocks.WAXED_CUT_COPPER_SLAB, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);
            m.put(Blocks.RED_NETHER_BRICKS, Blocks.OBSIDIAN);
        } else if (theme == 4) {
            m.put(Blocks.WAXED_CUT_COPPER, TempleBlocks.PLATING.get());
            m.put(Blocks.WAXED_CUT_COPPER_STAIRS, TempleBlocks.PLATING_STAIRS.get());
            m.put(Blocks.WAXED_CUT_COPPER_SLAB, TempleBlocks.PLATING_SLAB.get());
            m.put(Blocks.RED_NETHER_BRICKS, TempleBlocks.PLATING.get());
        }
        return m;
    }

    private static Map<Block, Block> draconic() {
        Map<Block, Block> m = new HashMap<>();
        m.put(Blocks.TUFF_BRICKS, TempleBlocks.BRICKS.get());
        m.put(Blocks.TUFF, TempleBlocks.CRACKED.get());
        m.put(Blocks.TUFF_BRICK_STAIRS, TempleBlocks.BRICK_STAIRS.get());
        m.put(Blocks.TUFF_STAIRS, TempleBlocks.BRICK_STAIRS.get());
        m.put(Blocks.TUFF_BRICK_SLAB, TempleBlocks.BRICK_SLAB.get());
        m.put(Blocks.TUFF_SLAB, TempleBlocks.BRICK_SLAB.get());
        m.put(Blocks.TUFF_BRICK_WALL, TempleBlocks.BRICK_WALL.get());
        m.put(Blocks.CHISELED_TUFF, TempleBlocks.CHISELED.get());
        m.put(Blocks.CHISELED_TUFF_BRICKS, TempleBlocks.CHISELED.get());
        m.put(Blocks.POLISHED_TUFF, TempleBlocks.PLATING.get());
        m.put(Blocks.POLISHED_TUFF_STAIRS, TempleBlocks.PLATING_STAIRS.get());
        m.put(Blocks.POLISHED_TUFF_SLAB, TempleBlocks.PLATING_SLAB.get());
        m.put(Blocks.POLISHED_TUFF_WALL, TempleBlocks.PLATING_WALL.get());
        m.put(Blocks.WAXED_CUT_COPPER, TempleBlocks.AWAKENED.get());
        m.put(Blocks.WAXED_CUT_COPPER_STAIRS, TempleBlocks.AWAKENED_STAIRS.get());
        m.put(Blocks.WAXED_CUT_COPPER_SLAB, TempleBlocks.AWAKENED_SLAB.get());
        m.put(Blocks.RED_NETHER_BRICKS, TempleBlocks.AWAKENED.get());
        m.put(Blocks.GILDED_BLACKSTONE, TempleBlocks.PANEL.get());
        m.put(Blocks.CRYING_OBSIDIAN, DEContent.INFUSED_OBSIDIAN.get());
        m.put(Blocks.RED_STAINED_GLASS, TempleBlocks.ORANGE.get());
        m.put(Blocks.MAGENTA_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS);
        m.put(Blocks.SHROOMLIGHT, TempleBlocks.LAMP.get());
        m.put(Blocks.RED_CANDLE, Blocks.PURPLE_CANDLE);
        m.put(Blocks.RED_CARPET, Blocks.PURPLE_CARPET);
        m.put(Blocks.RED_WOOL, Blocks.PURPLE_WOOL);
        m.put(Blocks.CRIMSON_NYLIUM, TempleBlocks.MOSS.get());
        m.put(Blocks.NETHER_WART_BLOCK, TempleBlocks.LEAVES.get());
        m.put(Blocks.CRIMSON_HYPHAE, TempleBlocks.LOG.get());
        m.put(Blocks.CRIMSON_ROOTS, TempleBlocks.SPROUTS.get());
        m.put(Blocks.CRIMSON_FUNGUS, TempleBlocks.BLOOM.get());
        m.put(Blocks.WEEPING_VINES, TempleBlocks.VINES.get());
        m.put(Blocks.WEEPING_VINES_PLANT, TempleBlocks.VINES.get());
        return m;
    }

    static BlockState of(BlockState state, int x, int y, int z) {
        return TemplePlan.get().raw.contains(net.minecraft.core.BlockPos.asLong(x, y, z)) ? state : dress(state, x, y, z);
    }

    /** Traduction sans exception : sert aussi pour ce que l'oeil central recouvre. */
    static BlockState dress(BlockState state, int x, int y, int z) {
        if (THEME == 5 && (state.is(Blocks.RED_STAINED_GLASS) || state.is(Blocks.SHROOMLIGHT))) {
            boolean warm = warm(x, z), glass = state.is(Blocks.RED_STAINED_GLASS);
            return warm ? TempleBlocks.of(glass ? TempleBlocks.ORANGE : TempleBlocks.LAMP) : glass ? TempleBlocks.of(TempleBlocks.VIOLET) : Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
        }
        boolean tree = state.is(Blocks.NETHER_WART_BLOCK) || state.is(Blocks.CRIMSON_HYPHAE), hanging = state.is(Blocks.WEEPING_VINES) || state.is(Blocks.WEEPING_VINES_PLANT);
        double sick = THEME != 5 ? 0 : tree || Pit.inside(x, y, z) ? 1 : infection(x, hanging ? 14 : y, z);
        if (THEME == 3 || sick >= FULL) {
            if (state.is(Blocks.CHISELED_TUFF_BRICKS) && Math.floorMod(x + y + z, 8) == 0) return TempleBlocks.of(TempleBlocks.EYE);
            return swap(THEME == 3 ? map() : infected(), state);
        }
        BlockState now = swap(map(), state);
        if (THEME != 5 || sick < PARTIAL) return now;
        if (now.is(Blocks.END_STONE)) return TempleBlocks.of(sick < DEEP ? TempleBlocks.INFECTED : TempleBlocks.CORRUPTED);
        if (now.is(Blocks.END_STONE_BRICKS)) return TempleBlocks.of(sick < DEEP ? TempleBlocks.INFECTED_BRICKS : TempleBlocks.CORRUPTED_BRICKS);
        return (TemplePlan.noise(x, y + 300, z, 3) - 0.5) * 1.5 + 0.5 < (sick - PARTIAL) / (FULL - PARTIAL) ? swap(infected(), state) : now;
    }

    /** Orange pour les tours des cristaux et par grands quartiers dehors, violet dans le sanctuaire. */
    static boolean warm(int x, int z) {
        double r = Math.hypot(x, z);
        if (r < 82) return false;
        double turn = Math.atan2(x, z);
        if (turn < 0) turn += 2 * Math.PI;
        for (int i = 0; i < TemplePlan.CRYSTALS; i++) if (Math.hypot(x - Math.sin(i * 0.45) * TemplePlan.CRYSTAL_DIST, z - Math.cos(i * 0.45) * TemplePlan.CRYSTAL_DIST) < 8.5) return true;
        return r > 124 && (int) (turn / (2 * Math.PI) * 16 + 0.5) % 2 == 0;
    }

    /** Pierre saine, quoi qu'il y ait autour : pour ce qui doit garder une seule matière. */
    static BlockState clean(BlockState state) {
        return swap(map(), state);
    }

    private static BlockState swap(Map<Block, Block> to, BlockState state) {
        Block block = to.get(state.getBlock());
        return block == null ? state : block.withPropertiesOf(state);
    }

    // ------------------------------------------------------------------ infection

    /** À partir de ces seuils : pierre veinée, pierre presque mangée, puis draconium. */
    static final double PARTIAL = 0.3, DEEP = 0.5, FULL = 0.68;
    private static double[][] outside;

    /** Grands cristaux des collines, chacun son foyer : x, y, z, portée. */
    private static double[][] outside() {
        if (outside != null) return outside;
        java.util.List<double[]> all = new java.util.ArrayList<>();
        for (int i = 0; i < OuterWorks.HILL_CRYSTALS; i++) {
            double[] c = OuterWorks.hillCrystal(i);
            if (c != null) all.add(new double[]{c[0], c[1], c[2], 4 + c[3] * 0.7});
        }
        all.addAll(SkyIslands.sources());
        return outside = all.toArray(new double[0][]);
    }

    /**
     * Force de l'infection, de moins de 0 (saine) à plus de 1. Elle part du cristal du chaos et des quatorze cristaux du combat,
     * coule le long des tours, s'étale au sol en taches irrégulières, puis file en veines dans la pierre saine.
     */
    static double infection(int x, int y, int z) {
        double r = Math.hypot(x, z);
        if (r > 248) return -1;
        double base = 0.5 - (Math.hypot(r, (y - TemplePlan.F) * 0.8) - 19) / 34;
        if (r > 40 && r < 160) {
            double turn = Math.atan2(x, z);
            if (turn < 0) turn += 2 * Math.PI;
            for (int i = 0; i < TemplePlan.CRYSTALS; i++) {
                double off = Math.abs(turn - i * 0.45);
                if (Math.min(off, 2 * Math.PI - off) > 1.1) continue;
                double d = Math.hypot(Math.hypot(x - Math.sin(i * 0.45) * TemplePlan.CRYSTAL_DIST, z - Math.cos(i * 0.45) * TemplePlan.CRYSTAL_DIST), (y - 40) * 0.22);
                base = Math.max(base, 0.5 - (d - 16 - TemplePlan.hash(i, 5, 77) * 9) / 36);
            }
        }
        if (r > 112) for (double[] c : outside()) {
            double dx = x - c[0], dz = z - c[2];
            if (dx * dx + dz * dz < 900) base = Math.max(base, 0.5 - (Math.hypot(Math.hypot(dx, dz), (y - c[1]) * 0.5) - c[3] - 2) / 18);
        }
        if (base > 1.2) return base;
        if (base < -0.75) return -1;
        double sick = base + (TemplePlan.noise(x, y + 700, z, 9) - 0.5) * 0.9 + (TemplePlan.noise(x, y + 800, z, 4) - 0.5) * 0.35;
        double vein = Math.abs(TemplePlan.noise(x, y + 900, z, 13) - 0.5);
        if (sick < PARTIAL && vein < 0.075 * (base + 0.75)) return vein < 0.028 * (base + 0.75) ? FULL : vein < 0.05 * (base + 0.75) ? DEEP : PARTIAL;
        return sick;
    }
}
