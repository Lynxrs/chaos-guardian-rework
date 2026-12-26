package fr.chaostemple.arena;

import fr.chaostemple.TempleBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

import static fr.chaostemple.arena.TemplePlan.*;

/**
 * La cour du sanctuaire, à l'intérieur du canal : l'oeil du dragon, puis une étoile faite de deux carrés croisés. Toutes les lignes
 * suivent la grille des blocs ou sa diagonale, et le dessin est le même dans les huit directions : aucune ligne n'est jamais brisée.
 */
final class CentreEye {
    /** Bord de la cour, demi-côté du carré droit, et somme |x| + |z| du carré tourné : leurs pointes sont à la même distance. */
    private static final int EDGE = 50, SQUARE = 30, DIAMOND = 42;

    private CentreEye() {}

    static void draw(TemplePlan plan) {
        for (int x = -EDGE; x <= EDGE; x++) for (int z = -EDGE; z <= EDGE; z++) {
            double r = Math.hypot(x, z);
            if (r >= EDGE) continue;
            for (int y = F + 1; y <= F + 4; y++) { // rien ne traîne au sol
                BlockState s = plan.get(x, y, z);
                if (s != null && !(s.getBlock() instanceof LightBlock)) plan.set(x, y, z, AIR);
            }
            put(plan, x, F, z, (r < 14.6 ? eye(x, z, r) : court(x, z, r)).defaultBlockState());
            if (r > PIT) put(plan, x, F - 1, z, Blocks.OBSIDIAN.defaultBlockState());
            else plan.set(x, F - 1, z, Blocks.OBSIDIAN.defaultBlockState());
        }
        for (int x = -75; x <= 75; x++) for (int z = -75; z <= 75; z++) { // le parvis, entre le canal et le rempart
            double r = Math.hypot(x, z);
            BlockState s = plan.get(x, F, z);
            if (r <= 54.5 || r > 74.5 || s == null || s.isAir() || !s.canOcclude() || s == GLASS) continue;
            put(plan, x, F, z, terrace(x, z, r).defaultBlockState());
        }
        for (int i = 0; i < 8; i++) { // huit braseros, chacun devant un autel
            double a = (i + 0.5) * Math.PI / 4;
            int bx = (int) Math.round(Math.cos(a) * 44), bz = (int) Math.round(Math.sin(a) * 44);
            plan.brazier(bx, F + 1, bz);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 1; y <= 4; y++) {
                BlockState s = plan.get(bx + x, F + y, bz + z);
                if (s != null && !s.isAir()) put(plan, bx + x, F + y, bz + z, Skin.clean(s));
            }
        }
    }

    private static void put(TemplePlan plan, int x, int y, int z, BlockState s) {
        plan.set(x, y, z, s);
        plan.raw.add(BlockPos.asLong(x, y, z));
    }

    /** Pupille fendue, puis des bandes nettes : jaune, orange, rouge, violet, et deux cercles sombres. */
    private static Block eye(int x, int z, double r) {
        if (r > 13.5) return Blocks.OBSIDIAN;
        if (r > 12.4) return TempleBlocks.PLATING.get();
        if (r > 11.4) return TempleBlocks.AWAKENED.get();
        int ax = Math.abs(x), az = Math.abs(z);
        if (ax <= (az <= 4 ? 2 : az <= 7 ? 1 : az <= 9 ? 0 : -1)) return Blocks.OBSIDIAN;
        if (r > 10.3) return TempleBlocks.VIOLET.get();
        double band = Math.max(0, Math.hypot(ax / 1.0, az / 1.75) - 1.2);
        boolean streak = r > 5 && Math.abs(Math.sin(Math.atan2(az, ax) * 8)) > 0.86; // seize stries régulières : un ton plus sombre
        int tone = (band < 3.4 ? 0 : band < 6.4 ? 1 : 2) + (streak ? 1 : 0);
        return tone == 0 ? TempleBlocks.YELLOW.get() : tone == 1 ? TempleBlocks.ORANGE.get() : TempleBlocks.RED.get();
    }

    /** Parvis : une allée vers chaque porte, un cercle gravé, et l'infection autour des huit autels. */
    private static Block terrace(int x, int z, double r) {
        int ax = Math.abs(x), az = Math.abs(z), lane = Math.min(ax, az);
        if (r < 55.6) return TempleBlocks.BRICKS.get();
        if (lane == 4) return TempleBlocks.BRICKS.get();
        if (lane < 4) return lane == 0 && Math.max(ax, az) % 4 == 2 ? TempleBlocks.CHISELED.get() : Blocks.PURPUR_BLOCK;
        if (r > 67.3 && r < 70.7) return r < 68.3 || r > 69.7 ? TempleBlocks.BRICKS.get() : Blocks.PURPUR_BLOCK;
        double d = Math.min(Math.hypot(ax - 54.5, az - 22.6), Math.hypot(ax - 22.6, az - 54.5)) - 6, n = noise(x, 31, z, 5) - 0.5;
        if (d < 1.5 + n * 6) return TempleBlocks.CORRUPTED_BRICKS.get();
        if (d < 4 + n * 9) return TempleBlocks.INFECTED_BRICKS.get();
        return Blocks.END_STONE_BRICKS;
    }

    private static Block court(int x, int z, double r) {
        int ax = Math.abs(x), az = Math.abs(z), far = Math.max(ax, az), sum = ax + az;
        // Cercle gravé autour de l'oeil.
        if (r < 15.6) return TempleBlocks.BRICKS.get();
        if (r < 18.5) {
            // Seize clous : un panneau d'énergie serti dans quatre pierres gravées.
            int low = Math.min(ax, az), stud = Math.min(Math.abs(far - 17) + low, Math.min(Math.abs(ax - 12) + Math.abs(az - 12), Math.abs(far - 16) + Math.abs(low - 6)));
            return stud == 0 ? TempleBlocks.PANEL.get() : stud == 1 ? TempleBlocks.CHISELED.get() : Blocks.PURPUR_BLOCK;
        }
        if (r < 19.6) return TempleBlocks.BRICKS.get();
        // Médaillons aux huit pointes.
        int tip = Math.min(Math.max(Math.abs(far - DIAMOND), Math.min(ax, az)), Math.max(Math.abs(ax - SQUARE), Math.abs(az - SQUARE)));
        if (tip == 0) return TempleBlocks.EYE.get();
        if (tip == 1) return TempleBlocks.CHISELED.get();
        if (tip == 2) return TempleBlocks.BRICKS.get();
        // Rayons orange de l'oeil jusqu'à l'étoile, puis les deux carrés violets.
        int side = Math.abs(far - SQUARE);
        boolean in = far < SQUARE && sum < DIAMOND;
        int ray = Math.min(Math.min(ax, az), Math.abs(ax - az));
        if (far == SQUARE || sum == DIAMOND || sum == DIAMOND + 1) return TempleBlocks.VIOLET.get();
        if (side == 1 && (far > SQUARE ? Math.min(ax, az) <= SQUARE + 1 : true) || sum == DIAMOND - 1 || sum == DIAMOND - 2 || sum == DIAMOND + 2 || sum == DIAMOND + 3) return TempleBlocks.BRICKS.get();
        if (in && ray == 0) return TempleBlocks.ORANGE.get();
        if (in && ray == 1) return TempleBlocks.BRICKS.get();
        if (r >= 48.8) return TempleBlocks.BRICKS.get();
        if (!in && (far < SQUARE || sum < DIAMOND)) return Blocks.PURPUR_BLOCK; // les branches de l'étoile
        if (r > 45.6 && r < 46.8) return Blocks.PURPUR_BLOCK;
        // L'infection part des lignes de cristal et s'arrête quelques blocs plus loin.
        double line = Math.min(Math.min(side, Math.abs(sum - DIAMOND) / 1.4), in ? Math.min(ray, r - 19) : 99), n = noise(x, 31, z, 5) - 0.5;
        if (line < 2.2 + n * 5) return TempleBlocks.CORRUPTED_BRICKS.get();
        if (line < 4 + n * 7) return TempleBlocks.INFECTED_BRICKS.get();
        return Blocks.END_STONE_BRICKS;
    }
}
