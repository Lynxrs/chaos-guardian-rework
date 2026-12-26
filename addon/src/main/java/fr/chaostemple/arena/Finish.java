package fr.chaostemple.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;

import java.util.HashMap;
import java.util.Map;

import static fr.chaostemple.arena.TemplePlan.*;

/**
 * Dernières passes sur tout le plan : les arêtes de cubes deviennent des marches et des corniches,
 * puis lianes, chaînes, gravats et éclairage d'ambiance s'accrochent aux surfaces libres.
 */
final class Finish {
    private record Cut(Block stairs, Block slab) {}

    private static final Map<Block, Cut> CUTS = new HashMap<>();
    private static final BlockState VINE = Blocks.WEEPING_VINES_PLANT.defaultBlockState();
    /** Âge maximal : l'extrémité ne pousse plus. */
    private static final BlockState VINE_TIP = Blocks.WEEPING_VINES.defaultBlockState().setValue(GrowingPlantHeadBlock.AGE, GrowingPlantHeadBlock.MAX_AGE);

    static {
        cut(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS);
        cut(Blocks.BLACKSTONE_STAIRS, Blocks.BLACKSTONE_SLAB, Blocks.BLACKSTONE);
        cut(Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILE_SLAB, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES);
        cut(Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.DEEPSLATE_BRICK_SLAB, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS);
        cut(Blocks.POLISHED_DEEPSLATE_STAIRS, Blocks.POLISHED_DEEPSLATE_SLAB, Blocks.POLISHED_DEEPSLATE);
        cut(Blocks.COBBLED_DEEPSLATE_STAIRS, Blocks.COBBLED_DEEPSLATE_SLAB, Blocks.COBBLED_DEEPSLATE);
        cut(Blocks.TUFF_BRICK_STAIRS, Blocks.TUFF_BRICK_SLAB, Blocks.TUFF_BRICKS, Blocks.CHISELED_TUFF);
        cut(Blocks.POLISHED_TUFF_STAIRS, Blocks.POLISHED_TUFF_SLAB, Blocks.POLISHED_TUFF);
        cut(Blocks.TUFF_STAIRS, Blocks.TUFF_SLAB, Blocks.TUFF);
        cut(Blocks.END_STONE_BRICK_STAIRS, Blocks.END_STONE_BRICK_SLAB, Blocks.END_STONE_BRICKS);
        cut(Blocks.WAXED_CUT_COPPER_STAIRS, Blocks.WAXED_CUT_COPPER_SLAB, Blocks.WAXED_CUT_COPPER);
    }

    private static void cut(Block stairs, Block slab, Block... from) {
        for (Block b : from) CUTS.put(b, new Cut(stairs, slab));
    }

    private Finish() {}

    static BlockState barsAcross(boolean x) {
        BlockState s = Blocks.IRON_BARS.defaultBlockState();
        return x ? s.setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true) : s.setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true);
    }

    /** Vrai pour une pierre de taille ordinaire, celle des murs et des sols. */
    static boolean masonry(BlockState s) { return CUTS.containsKey(s.getBlock()) || s.getBlock() instanceof SlabBlock && s.getValue(SlabBlock.TYPE) == SlabType.BOTTOM; }

    static void apply(TemplePlan plan) {
        long[] all = plan.positions();
        carve(plan, all);
        dress(plan, all);
        light(plan);
    }

    /** Vrai si la case est pleine : dans le plan, ou dans le relief de l'île sous la surface. */
    private static boolean solid(TemplePlan plan, int x, int y, int z) {
        BlockState s = plan.get(x, y, z);
        if (s != null) return !s.isAir() && s.canOcclude() && !(s.getBlock() instanceof StairBlock) && !(s.getBlock() instanceof SlabBlock) || s == GLASS;
        return y <= surface(x, z);
    }

    private static int surface(int x, int z) {
        int f = floorAt(x, z);
        if (f != NO_FLOOR) return f;
        double r = Math.hypot(x, z);
        return r < 14 ? -100 : Terrain.at(x, z);
    }

    private static boolean open(TemplePlan plan, int x, int y, int z) {
        BlockState s = plan.get(x, y, z);
        return s == null ? y > surface(x, z) + 1 || (floorAt(x, z) != NO_FLOOR && y > floorAt(x, z)) : s.isAir();
    }

    /** Un cube exposé devient marche, corniche ou dalle selon ses voisins. Décidé sur le plan d'origine, posé ensuite. */
    private static void carve(TemplePlan plan, long[] all) {
        Map<Long, BlockState> changes = new HashMap<>();
        for (long key : all) {
            int x = BlockPos.getX(key), y = BlockPos.getY(key), z = BlockPos.getZ(key);
            BlockState s = plan.get(x, y, z);
            Cut cut = CUTS.get(s.getBlock());
            if (cut == null || Pit.inside(x, y, z)) continue; // le puits a déjà ses vraies marches
            if (Math.hypot(x, z) > 124 && s == Terrain.rock(x, y, z)) continue; // les rochers restent bruts
            boolean up = solid(plan, x, y + 1, z), down = solid(plan, x, y - 1, z);
            if (up == down && up) continue;
            if (!up && plan.get(x, y + 1, z) != null && !plan.get(x, y + 1, z).isAir()) continue; // quelque chose est posé dessus
            if (!down && plan.get(x, y - 1, z) != null && !plan.get(x, y - 1, z).isAir()) continue;
            Direction first = null, second = null, gap = null;
            int n = 0;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (solid(plan, x + d.getStepX(), y, z + d.getStepZ())) { n++; if (first == null) first = d; else second = d; }
                else gap = d;
            }
            double h = hash(x, y, z);
            Half half = up ? Half.TOP : Half.BOTTOM;
            boolean paving = y == floorAt(x, z);
            BlockState out = null;
            if (!up && !down) { if (n < 2 && h < 0.6) out = cut.slab.defaultBlockState(); }
            else if (n == 1) out = step(cut, first, half);
            else if (n == 2 && first != second.getOpposite()) out = corner(cut, first, second, half);
            else if (n == 3 && (paving || up ? h < 0.92 : noise(x, y, z, 3) < 0.52)) out = step(cut, gap.getOpposite(), half);
            else if (n == 0 && h < 0.55) out = cut.slab.defaultBlockState().setValue(SlabBlock.TYPE, up ? SlabType.TOP : SlabType.BOTTOM);
            if (out != null) changes.put(key, out);
        }
        changes.forEach((k, s) -> plan.set(BlockPos.getX(k), BlockPos.getY(k), BlockPos.getZ(k), s));
    }

    private static BlockState step(Cut cut, Direction high, Half half) {
        return cut.stairs.defaultBlockState().setValue(StairBlock.FACING, high).setValue(StairBlock.HALF, half);
    }

    private static BlockState corner(Cut cut, Direction a, Direction b, Half half) {
        return step(cut, a, half).setValue(StairBlock.SHAPE, b == a.getClockWise() ? StairsShape.OUTER_RIGHT : StairsShape.OUTER_LEFT);
    }

    private static void dress(TemplePlan plan, long[] all) {
        for (long key : all) {
            int x = BlockPos.getX(key), y = BlockPos.getY(key), z = BlockPos.getZ(key);
            BlockState s = plan.get(x, y, z);
            if (s.isAir() || !s.canOcclude() || s.getBlock() instanceof StairBlock || s.getBlock() instanceof SlabBlock) continue;
            if (isGem(s)) continue; // rien ne pousse sur un cristal
            double h = hash(x, y + 300, z), r = Math.hypot(x, z);
            if (r < 14 || Pit.inside(x, y, z) || (y == F && r < 80) || (floorAt(x, z) != F && r < 122 && stairLane(x, z))) continue; // escaliers et ponts restent dégagés
            boolean leafy = s.is(Blocks.NETHER_WART_BLOCK);
            // Sous les surplombs : lianes rouges, chaînes, lanternes.
            boolean built = CUTS.containsKey(s.getBlock()) && !(r > 124 && s == Terrain.rock(x, y, z)) || s == TRIM || s == CARVED || s == BRONZE;
            if (h < (leafy ? 0.34 : built ? 0.05 : 0.03) && r > 12 && open(plan, x, y - 1, z)) {
                int room = 0;
                while (room < 14 && open(plan, x, y - 1 - room, z)) room++;
                if (room > 3) {
                    double kind = hash(x, y + 301, z);
                    int length = 1 + (int) (hash(x, y + 302, z) * Math.min(room - 2, leafy ? 7 : built ? 4 : 5));
                    // Chaînes et lanternes : seulement sous une construction, et au-dessus d'un sol proche.
                    if (leafy || !built || room >= 14 || kind < 0.62) for (int k = 1; k <= length; k++) plan.set(x, y - k, z, k == length ? VINE_TIP : VINE);
                    else {
                        for (int k = 1; k <= length; k++) plan.set(x, y - k, z, Blocks.CHAIN.defaultBlockState());
                        if (kind > 0.8) plan.set(x, y - length - 1, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                    }
                }
            }
            // Quelques bougies sur les faces libres, rien qui ressemble à un bloc oublié.
            double g = hash(x, y + 303, z);
            if (g < 0.012 && built && y <= 40 && open(plan, x, y + 1, z) && s != GLASS && s != LIGHT) plan.set(x, y + 1, z, Ornaments.candle(hash(x, y + 304, z)));
        }
    }

    /** Blocs de lumière invisibles, bas et réguliers : le décor reste lisible même avec des shaders sombres. */
    private static void light(TemplePlan plan) {
        for (int gx = -27; gx <= 27; gx++) for (int gz = -27; gz <= 27; gz++) {
            int x = gx * 7 + (int) (hash(gx, 1, gz) * 4), z = gz * 7 + (int) (hash(gx, 2, gz) * 4);
            double r = Math.hypot(x, z);
            if (r < 13 || r > 186) continue;
            int base = surface(x, z), power = r < 106 ? 10 : 8;
            for (int up : r < 126 ? new int[]{3, 11} : new int[]{4}) {
                if (up == 11 && ((gx + gz) & 1) == 0) continue;
                for (int k = 0; k < 3; k++) if (plan.get(x, base + up + k, z) == null || plan.get(x, base + up + k, z).isAir()) {
                    plan.set(x, base + up + k, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, power));
                    break;
                }
            }
        }
    }
}
