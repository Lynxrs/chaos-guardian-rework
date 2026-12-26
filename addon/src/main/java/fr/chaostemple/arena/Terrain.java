package fr.chaostemple.arena;

import fr.chaostemple.TempleBlocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

import static fr.chaostemple.arena.TemplePlan.*;

/**
 * Relief autour de l'esplanade : un gouffre en anneau, des collines en terrasses entaillées de canyons,
 * puis une couronne de montagnes. Hauteurs relatives au cristal, calculées une fois pour toutes.
 */
final class Terrain {
    static final int RADIUS = 246;
    /** Bord intérieur et extérieur du gouffre. */
    static final double RIM_IN = 107, RIM_OUT = 117.5;
    /** Assise de la seconde enceinte et des allées. */
    static final int PLAIN = 9;

    /** Zone aplanie pour une construction. */
    record Pad(double x, double z, double radius, int y) {}

    private static final int SIZE = 2 * RADIUS + 1;
    private static volatile short[] heights;
    /** Roche en surplomb des grands sommets, celle que la carte des hauteurs ne peut pas dire. */
    private static it.unimi.dsi.fastutil.longs.LongOpenHashSet hooks;

    private Terrain() {}

    static int at(double x, double z) {
        short[] h = heights;
        if (h == null) synchronized (Terrain.class) {
            h = heights;
            if (h == null) heights = h = compute();
        }
        int ix = (int) Math.round(x) + RADIUS, iz = (int) Math.round(z) + RADIUS;
        return ix < 0 || iz < 0 || ix >= SIZE || iz >= SIZE ? 5 : h[ix * SIZE + iz];
    }

    private static short[] compute() {
        List<Pad> pads = new ArrayList<>(OuterWorks.pads());
        double[] raw = new double[SIZE * SIZE];
        for (int x = -RADIUS; x <= RADIUS; x++) for (int z = -RADIUS; z <= RADIUS; z++) raw[(x + RADIUS) * SIZE + z + RADIUS] = natural(x, z);
        for (Pad p : pads) {
            int reach = (int) p.radius + 7;
            for (int x = (int) p.x - reach; x <= p.x + reach; x++) for (int z = (int) p.z - reach; z <= p.z + reach; z++) {
                if (Math.abs(x) > RADIUS || Math.abs(z) > RADIUS) continue;
                int i = (x + RADIUS) * SIZE + z + RADIUS;
                raw[i] = mix(raw[i], p.y, 1 - smooth((Math.hypot(x - p.x, z - p.z) - p.radius) / 6));
            }
        }
        short[] out = new short[SIZE * SIZE];
        for (int i = 0; i < out.length; i++) out[i] = (short) Math.min(TOP, Math.round(raw[i]));
        trim(out);
        hooks = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        for (Peak p : PEAKS) if (p.great) bend(out, p, hooks);
        return out;
    }

    /** Aucun relief ne dépasse cette hauteur. */
    static final int TOP = 146;

    /** Ni lame ni colonne d'un seul bloc d'épaisseur : elles redescendent au niveau de leurs voisines. */
    private static void trim(short[] h) {
        for (int pass = 0; pass < 4; pass++) for (int x = 1; x < SIZE - 1; x++) for (int z = 1; z < SIZE - 1; z++) {
            int i = x * SIZE + z, e = h[i + SIZE], w = h[i - SIZE], n = h[i - 1], s = h[i + 1], me = h[i];
            int high = Math.min(Math.max(e, w), Math.max(n, s)), low = Math.max(Math.min(e, w), Math.min(n, s));
            if (me > high + 1) h[i] = (short) (high + 1);
            else if (me < low - 1) h[i] = (short) (low - 1);
        }
    }

    /**
     * Un grand sommet penche vers l'arène et finit en croc. Chaque tranche horizontale glisse vers le centre, de plus en plus vite
     * en montant : on garde exactement les arêtes et les gradins de la montagne, mais plus rien n'est droit.
     */
    private static void bend(short[] h, Peak p, it.unimi.dsi.fastutil.longs.LongOpenHashSet over) {
        int cx = (int) p.x + RADIUS, cz = (int) p.z + RADIUS, reach = 34, summit = -99;
        for (int x = cx - 12; x <= cx + 12; x++) for (int z = cz - 12; z <= cz + 12; z++) if (x >= 0 && z >= 0 && x < SIZE && z < SIZE) summit = Math.max(summit, h[x * SIZE + z]);
        double r = Math.hypot(p.x, p.z), fx = -p.x / r, fz = -p.z / r, side = (hash((int) p.x, 7, (int) p.z) - 0.5) * 0.5, gx = fx - fz * side, gz = fz + fx * side;
        int tall = (int) Math.min(46, summit * 0.52), from = summit - tall;
        double slide = 15 + hash((int) p.x, 8, (int) p.z) * 5;
        short[] old = h.clone();
        for (int x = Math.max(1, cx - reach); x < Math.min(SIZE - 1, cx + reach); x++) for (int z = Math.max(1, cz - reach); z < Math.min(SIZE - 1, cz + reach); z++) {
            if (Math.hypot(x - cx, z - cz) > reach) continue;
            int i = x * SIZE + z, top = Math.min(old[i], from);
            boolean open = old[i] < from;
            for (int y = from + 1; y <= summit; y++) {
                double up = (y - from) / (double) tall, s = slide * Math.pow(up, 2.1);
                int sx = (int) Math.round(x - gx * s), sz = (int) Math.round(z - gz * s);
                boolean rock = sx >= 0 && sz >= 0 && sx < SIZE && sz < SIZE && old[sx * SIZE + sz] >= y;
                if (!rock) { open = true; continue; }
                if (open) over.add(net.minecraft.core.BlockPos.asLong(x - RADIUS, y, z - RADIUS));
                else top = y;
            }
            h[i] = (short) top;
        }
    }

    /** Pose la roche en surplomb dans le plan. */
    static void overhang(TemplePlan plan) {
        at(0, 0);
        for (long key : hooks) {
            int x = net.minecraft.core.BlockPos.getX(key), y = net.minecraft.core.BlockPos.getY(key), z = net.minecraft.core.BlockPos.getZ(key);
            plan.set(x, y, z, hooks.contains(net.minecraft.core.BlockPos.asLong(x, y + 1, z)) ? rock(x, y, z) : ground(x, y, z));
        }
    }

    /** Le sommet d'une grande montagne une fois penchée, le bout du croc. */
    static int[] tip(Peak p) {
        at(0, 0);
        int[] best = {(int) p.x, at(p.x, p.z), (int) p.z};
        for (long key : hooks) {
            int x = net.minecraft.core.BlockPos.getX(key), y = net.minecraft.core.BlockPos.getY(key), z = net.minecraft.core.BlockPos.getZ(key);
            if (y > best[1] && Math.hypot(x - p.x, z - p.z) < 34) best = new int[]{x, y, z};
        }
        return best;
    }

    // ------------------------------------------------------------------ sommets

    /** Un sommet : position, hauteur, rayon du pied, nombre d'arêtes et leur orientation. */
    record Peak(double x, double z, double height, double foot, int ribs, double phase, boolean great) {}

    static final List<Peak> PEAKS = peaks();

    /** Huit grands sommets, deux entre chaque paire de portes, et leurs contreforts. */
    private static List<Peak> peaks() {
        List<Peak> out = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians((i / 2) * 90 + (i % 2 == 0 ? 25 : 65) + (hash(i, 1, 150) - 0.5) * 9), r = 190 + hash(i, 2, 150) * 12;
            out.add(new Peak(Math.cos(a) * r, Math.sin(a) * r, 58 + hash(i, 3, 150) * 26, 44 + hash(i, 4, 150) * 9, 5 + (int) (hash(i, 5, 150) * 3), hash(i, 6, 150) * 6, true));
        }
        for (int i = 0; i < 30; i++) {
            double a = hash(i, 1, 151) * 2 * Math.PI, r = 170 + hash(i, 2, 151) * 52, x = Math.cos(a) * r, z = Math.sin(a) * r, foot = 20 + hash(i, 4, 151) * 13;
            if (Math.min(Math.abs(x), Math.abs(z)) < 12 + foot * 0.7) continue;
            out.add(new Peak(x, z, 20 + hash(i, 3, 151) * 24, foot, 4 + (int) (hash(i, 5, 151) * 3), hash(i, 6, 151) * 6, false));
        }
        return out;
    }

    /** Pyramides à arêtes vives, coupées de falaises en gradins, soudées entre elles par des crêtes. */
    private static double massif(int x, int z, double mid, double fine) {
        double wx = x + (noise(x, 70, z, 15) - 0.5) * 15 + (noise(x, 71, z, 6) - 0.5) * 4, wz = z + (noise(x, 72, z, 15) - 0.5) * 15 + (noise(x, 73, z, 6) - 0.5) * 4, sum = 0;
        for (Peak p : PEAKS) {
            double dx = wx - p.x, dz = wz - p.z, d = Math.hypot(dx, dz);
            if (d >= p.foot) continue;
            double t = 1 - d / p.foot, rib = Math.pow(Math.abs(Math.cos(Math.atan2(dz, dx) * p.ribs / 2 + p.phase + Math.sin(d * 0.1) * 0.5)), 0.7);
            double high = p.height * Math.pow(t, 1.45) * mix(0.55 + 0.45 * rib, 1, smooth((t - 0.8) / 0.2));
            // Pointe des grands sommets : la même roche qui se redresse, avec ses arêtes, au lieu d'un cône posé dessus.
            if (p.great && t > 0.5) {
                double up = (t - 0.5) / 0.5;
                high += (24 + 10 * noise((int) p.x, 78, (int) p.z, 3)) * Math.pow(up, 2.3) * (0.42 + 0.58 * rib) * (0.8 + 0.5 * fine);
            }
            sum += high * high * high;
        }
        double h = Math.cbrt(sum);
        if (h < 1) return 0;
        h += ((mid - 0.5) * 12 + (fine - 0.5) * 4) * Math.min(1, h / 18);
        double step = 7, level = Math.floor(h / step), within = h / step - level;   // gradins : une falaise, puis une pente
        return Math.max(0, mix(h, (level + smooth((within - 0.3) / 0.35)) * step, 0.65));
    }

    /** Rivage déchiqueté : au-delà, le vide ou ce qu'il reste de l'île d'origine. */
    static double coast(int x, int z) {
        double r = Math.max(1, Math.hypot(x, z));
        int ux = (int) Math.round(x / r * 200), uz = (int) Math.round(z / r * 200);
        return Math.min(RADIUS - 1, 208 + 44 * noise(ux, 75, uz, 34) + 16 * (noise(ux, 76, uz, 12) - 0.5) + 6 * (noise(x, 77, z, 5) - 0.5));
    }

    static double mix(double a, double b, double t) { return a + (b - a) * t; }

    /** Relief avant aplanissement des constructions. */
    static double natural(int x, int z) {
        double r = Math.hypot(x, z), wide = noise(x, 50, z, 26), mid = noise(x, 51, z, 11), fine = noise(x, 52, z, 5);
        if (r < RIM_IN) return TOWER_BASE;
        double lane = Math.min(Math.abs(x), Math.abs(z));

        // Collines, découpées en paliers de quatre blocs.
        double h = PLAIN + ((wide - 0.5) * 34 + (mid - 0.5) * 9) * smooth((r - 124) / 14);
        double level = Math.floor(h / 4), within = h / 4 - level;
        h = (level + smooth((within - 0.45) / 0.4)) * 4 + (fine - 0.5) * 0.9;

        // Couronne de montagnes déchiquetées, qui retombe vers le vide.
        double ridge = 1 - Math.abs(2 * noise(x, 53, z, 17) - 1), range = smooth((r - 152) / 16) * (1 - smooth((r - coast(x, z) + 15) / 17));
        if (range > 0) h += range * (3 + 13 * ridge * ridge + massif(x, z, mid, fine));

        // Canyons dans le prolongement des fissures du sanctuaire.
        if (r > 124) {
            double d = fissure(x, z, r) * 1.5;
            h = mix(h, Math.min(h, -5 + fine * 4), (1 - smooth((d - 2.5 - mid * 3) / 4)) * smooth((r - 124) / 6));
        }
        // Cols dans l'axe des quatre portes.
        // Au ras de la route c'est plat ; dès qu'on s'écarte, le sol remonte en bosses et en talus.
        double off = smooth((lane - 5) / 7);
        h = mix(h, PLAIN + (mid - 0.5) * (2 + 7 * off) + (fine - 0.5) * 2.6 * off + 2.2 * off * wide, 1 - smooth((lane - 8) / 10));
        if (r > 190) h = mix(h, 3 + (fine - 0.5) * 4, smooth((r - coast(x, z) + 13) / 13));

        // Gouffre annulaire à parois étagées.
        double in = smooth((r - RIM_IN - mid * 1.5) / 3), out = 1 - smooth((r - RIM_OUT + 3.5 - fine * 1.5) / 3);
        double floor = -16 + (wide - 0.5) * 6 + mid * 2.5, bank = r < 112 ? TOWER_BASE : h, depth = Math.min(in, out);
        if (r < 122) { h = mix(bank, floor, depth); if (depth > 0.15 && depth < 0.85) h = Math.round(h / 5) * 5; }
        return h;
    }

    /** Vrai si la case est dans la roche du relief sculpté. */
    static boolean inside(int x, int y, int z) {
        double r = Math.hypot(x, z);
        return r > ROAD && r < coast(x, z) && y <= at(x, z) && y >= bottom(x, z);
    }

    static int slope(int x, int z) {
        int h = at(x, z);
        return Math.max(Math.max(Math.abs(at(x + 1, z) - h), Math.abs(at(x - 1, z) - h)), Math.max(Math.abs(at(x, z + 1) - h), Math.abs(at(x, z - 1) - h)));
    }

    /** Point le plus bas visible de cette colonne : au-dessous, inutile de soigner la roche. */
    static int exposed(int x, int z) {
        return Math.min(at(x, z), Math.min(Math.min(at(x + 1, z), at(x - 1, z)), Math.min(at(x, z + 1), at(x, z - 1))));
    }

    /** Épaisseur de roche sous la surface, hérissée de stalactites par en dessous. */
    static int bottom(int x, int z) {
        double r = Math.hypot(x, z), spike = noise(x, 55, z, 4);
        double thick = 7 + 9 * noise(x, 56, z, 13) + (spike > 0.62 ? (spike - 0.62) * 45 : 0);
        return (int) Math.min(at(x, z) - mix(thick, 2, smooth((r - coast(x, z) + 14) / 14)), r < coast(x, z) - 11 ? -7 - thick * 0.4 : 99);
    }

    /** Roche des montagnes et du sol extérieur : 0 volcan, 1 terre rouge, 2 nuit violette, 3 draconium. */
    static final int STYLE = Integer.getInteger("betterchaosguardian.sol", 3);
    /** Au-delà du relief sculpté, l'île d'origine continue : on ne fait qu'y changer la pierre. */
    static final int REPAINT = 368;

    /** Pierre de l'End partout, sauf en thème fondu où la roche s'assombrit par plaques en approchant de l'arène. */
    private static boolean pale(int x, int y, int z) {
        if (Skin.THEME == 5) return Skin.infection(x, y, z) < Skin.FULL;
        if (Skin.THEME != 4) return true;
        double r = Math.hypot(x, z) + (y < 0 ? 40 : 0);
        return (r - 122) / 60 > noise(x, y, z, 9) * 0.6 + noise(x, y + 90, z, 3) * 0.3 + hash(x, y, z) * 0.1;
    }

    /** Roche posée par une version précédente, à reprendre dans le thème actuel. */
    static boolean ours(BlockState s, double r) {
        return s.is(Blocks.END_STONE) || s.is(TempleBlocks.INFECTED.get()) || s.is(TempleBlocks.CORRUPTED.get()) || s.is(TempleBlocks.ROCK.get()) || s.is(TempleBlocks.VIOLET_ROCK.get()) || s.is(TempleBlocks.VEIN.get()) || s.is(TempleBlocks.SHARD.get())
                || s.is(Blocks.CALCITE) || s.is(Blocks.SMOOTH_SANDSTONE) || s.is(Blocks.BLACKSTONE) || s.is(Blocks.SMOOTH_BASALT) || s.is(Blocks.DEEPSLATE)
                || (r > TemplePlan.ROAD && (s.is(Blocks.OBSIDIAN) || s.is(TempleBuilder.infused().getBlock())));
    }

    /** Strates des falaises. */
    static BlockState rock(int x, int y, int z) {
        if (Skin.THEME == 5) { double sick = Skin.infection(x, y, z); if (sick >= Skin.PARTIAL && sick < Skin.FULL) return TempleBlocks.of(sick < Skin.DEEP ? TempleBlocks.INFECTED : TempleBlocks.CORRUPTED); }
        if (pale(x, y, z)) {
            // Strates claires, inclinées, pour que les grandes falaises se lisent de loin.
            double tilt = y + x * 0.12 - z * 0.07 + (noise(x, 74, z, 21) - 0.5) * 9, layer = ((tilt % 17) + 17) % 17;
            return (y < 6 ? Blocks.END_STONE : layer < 2.2 ? Blocks.CALCITE : layer > 8 && layer < 11 ? Blocks.SMOOTH_SANDSTONE : Blocks.END_STONE).defaultBlockState();
        }
        double wave = y + (noise(x, 57, z, 19) - 0.5) * 12 + (hash(x, y, z) - 0.5) * 0.9, band = ((wave % 13) + 13) % 13, h = hash(x, y, z);
        boolean vein = Math.abs(noise(x, y + 400, z, 11) - 0.5) < 0.022 && noise(x, y + 500, z, 23) > 0.42;
        Block b = switch (STYLE) {
            case 1 -> band < 3 ? Blocks.RED_TERRACOTTA : band < 5.5 ? Blocks.GRANITE : band < 8 ? Blocks.NETHERRACK : band < 9 ? Blocks.BLACK_TERRACOTTA : band < 11.5 ? Blocks.RED_TERRACOTTA : Blocks.BROWN_TERRACOTTA;
            case 2 -> vein ? Blocks.AMETHYST_BLOCK : band < 4 ? Blocks.DEEPSLATE : band < 6 ? Blocks.OBSIDIAN : band < 8.5 ? Blocks.PURPLE_TERRACOTTA : band < 11 ? Blocks.DEEPSLATE : Blocks.BLACK_TERRACOTTA;
            case 3 -> vein ? com.brandon3055.draconicevolution.init.DEContent.INFUSED_OBSIDIAN.get() : band > 5 && band < 6 && h < 0.3 ? TempleBlocks.VEIN.get() : band < 5 ? TempleBlocks.ROCK.get() : band < 7.5 ? TempleBlocks.VIOLET_ROCK.get() : band < 10.5 ? TempleBlocks.ROCK.get() : band < 11.5 ? Blocks.OBSIDIAN : TempleBlocks.VIOLET_ROCK.get();
            default -> vein ? Blocks.MAGMA_BLOCK : band < 4.5 ? Blocks.BASALT : band < 7 ? Blocks.BLACKSTONE : band < 9.5 ? Blocks.SMOOTH_BASALT : band < 11 ? Blocks.DEEPSLATE : Blocks.BLACKSTONE;
        };
        if (y < -8 && !vein) b = h < 0.5 ? Blocks.BLACKSTONE : h < 0.8 ? Blocks.SMOOTH_BASALT : Blocks.DEEPSLATE;
        return b.defaultBlockState();
    }

    /** Sol : grandes plaques fondues l'une dans l'autre. Jamais de magma, on y marche. */
    static BlockState ground(int x, int y, int z) {
        if (Skin.THEME == 5) { double sick = Skin.infection(x, y, z); if (sick >= Skin.PARTIAL && sick < Skin.FULL) return TempleBlocks.of(sick < Skin.DEEP ? TempleBlocks.INFECTED : TempleBlocks.CORRUPTED); }
        if (pale(x, y, z)) return Blocks.END_STONE.defaultBlockState();
        double h = hash(x, 58, z), n = noise(x, 59, z, 9) * 0.65 + noise(x, 62, z, 4) * 0.35 + (h - 0.5) * 0.12;
        boolean peak = y > 30;
        Block b = switch (STYLE) {
            case 1 -> peak ? (n < 0.5 ? Blocks.BLACK_TERRACOTTA : Blocks.BROWN_TERRACOTTA) : n < 0.4 ? Blocks.NETHERRACK : n < 0.52 ? Blocks.RED_TERRACOTTA : n < 0.62 ? Blocks.GRANITE : Blocks.PACKED_MUD;
            case 2 -> peak ? (n < 0.5 ? Blocks.AMETHYST_BLOCK : Blocks.PURPLE_TERRACOTTA) : n < 0.42 ? Blocks.BLACK_TERRACOTTA : n < 0.53 ? Blocks.DEEPSLATE : n < 0.63 ? Blocks.PURPLE_TERRACOTTA : Blocks.OBSIDIAN;
            case 3 -> peak ? (n < 0.52 ? TempleBlocks.SHARD.get() : TempleBlocks.VIOLET_ROCK.get()) : h < 0.012 ? TempleBlocks.VEIN.get() : n < 0.45 ? TempleBlocks.ROCK.get() : n < 0.58 ? TempleBlocks.VIOLET_ROCK.get() : TempleBlocks.ROCK.get();
            default -> peak ? (n < 0.5 ? Blocks.SMOOTH_BASALT : Blocks.DEEPSLATE) : n < 0.42 ? Blocks.BLACKSTONE : n < 0.52 ? Blocks.SMOOTH_BASALT : n < 0.62 ? Blocks.COBBLED_DEEPSLATE : Blocks.BLACKSTONE;
        };
        return b.defaultBlockState();
    }

    static BlockState top(int x, int z) {
        double r = Math.hypot(x, z), h = hash(x, 58, z);
        int y = at(x, z), slope = slope(x, z);
        if (r < 124) {
            if (y < -5) return TempleBlocks.of(noise(x, 63, z, 6) > 0.5 ? TempleBlocks.ROCK : TempleBlocks.VIOLET_ROCK);
            return slope > 2 ? rock(x, y, z) : r < RIM_OUT ? slate(x, 0, z) : brick(x, 0, z);
        }
        if (slope > 3) return rock(x, y, z);
        BlockState road = paintAt(x, z);
        if (road != null) return road;
        if (nylium(x, z)) return Blocks.CRIMSON_NYLIUM.defaultBlockState();
        return ground(x, y, z);
    }

    static boolean nylium(int x, int z) {
        return noise(x, 54, z, 14) + (hash(x, 60, z) - 0.5) * 0.04 > 0.56 && at(x, z) < 26;
    }
}
