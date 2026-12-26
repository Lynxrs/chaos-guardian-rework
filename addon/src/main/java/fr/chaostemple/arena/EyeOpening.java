package fr.chaostemple.arena;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Le Gardien est mort : l'oeil de la cour s'ouvre. Sa pupille se dilate jusqu'au bord, puis le noir s'écarte depuis la fente et découvre
 * le puits, son escalier et le cristal ; le muret du bord se dresse en dernier. Rien d'autre n'est touché dans la cour.
 */
public final class EyeOpening {
    /** Ticks que met la pupille à atteindre le bord, retard de l'ouverture sur elle, puis montée du muret. */
    private static final int SPREAD = 44, LAG = 14, CROWN = 26;
    /** Demi-longueur de la pupille fermée, et bord du puits. */
    private static final double SLIT = 9.6, EDGE = TemplePlan.PIT + 0.4;
    private static final int FLAGS = 2 | 16;

    /** Une colonne du puits, relative au cristal ; when : moment de l'ouverture, de 0 (la fente) à 1 (le bord). */
    private record Column(int x, int z, double when, boolean crown, List<BlockPos> cells) {}

    private static final class Eye {
        final ServerLevel level;
        final BlockPos crystal;
        /** Il attend que la déferlante de l'explosion soit passée. */
        int ticks = -34, black, open, raised;

        Eye(ServerLevel level, BlockPos crystal) {
            this.level = level;
            this.crystal = crystal;
        }
    }

    private static final Map<Long, Eye> OPENING = new HashMap<>();
    private static List<Column> hole, crown;

    private EyeOpening() {}

    /** Quand la pupille, de plus en plus large, atteint cette case. */
    private static double reach(int x, int z) {
        for (int i = 0; i <= 60; i++) {
            double k = i / 60.0, wide = 0.7 + (EDGE - 0.7) * k, tall = SLIT + (EDGE - SLIT) * k;
            if (x * x / (wide * wide) + z * z / (tall * tall) <= 1) return k;
        }
        return 1;
    }

    private static void prepare() {
        if (hole != null) return;
        Map<Long, List<BlockPos>> columns = new HashMap<>();
        TemplePlan.get().well.keySet().forEach((long key) -> {
            BlockPos p = BlockPos.of(key);
            columns.computeIfAbsent(BlockPos.asLong(p.getX(), 0, p.getZ()), k -> new ArrayList<>()).add(p);
        });
        List<Column> in = new ArrayList<>(), rim = new ArrayList<>();
        columns.forEach((key, cells) -> {
            BlockPos c = BlockPos.of(key);
            boolean edge = Math.hypot(c.getX(), c.getZ()) > TemplePlan.PIT;
            cells.sort(Comparator.comparingInt((BlockPos p) -> edge ? p.getY() : -p.getY()));
            (edge ? rim : in).add(new Column(c.getX(), c.getZ(), edge ? Math.abs(Math.atan2(c.getX(), c.getZ())) / Math.PI : reach(c.getX(), c.getZ()), edge, cells));
        });
        in.sort(Comparator.comparingDouble(Column::when));
        rim.sort(Comparator.comparingDouble(Column::when));
        crown = rim;
        hole = in;
    }

    private static BlockState planned(BlockPos rel) {
        return Skin.dress(TemplePlan.get().well.get(rel.asLong()), rel.getX(), rel.getY(), rel.getZ());
    }

    /** L'oeil est-il encore fermé, même en partie ? */
    private static boolean closed(ServerLevel level, BlockPos crystal) {
        for (Column c : List.of(hole.get(0), hole.get(hole.size() / 2), hole.get(hole.size() - 1))) {
            if (TempleBuilder.isTemple(level.getBlockState(crystal.offset(c.x, TemplePlan.F, c.z))) && !planned(new BlockPos(c.x, TemplePlan.F, c.z)).canOcclude()) return true;
        }
        return false;
    }

    /** Ouvre l'oeil s'il est fermé. Sans effet s'il s'ouvre déjà. */
    public static void start(ServerLevel level, BlockPos crystal) {
        prepare();
        if (OPENING.containsKey(crystal.asLong()) || !closed(level, crystal)) return;
        OPENING.put(crystal.asLong(), new Eye(level, crystal.immutable()));
    }

    /** Un nouveau combat commence : l'oeil va être refermé d'un coup. */
    public static void cancel(BlockPos crystal) {
        OPENING.remove(crystal.asLong());
    }

    public static boolean running(BlockPos crystal) {
        return OPENING.containsKey(crystal.asLong());
    }

    public static void tick(ServerTickEvent.Post event) {
        if (!OPENING.isEmpty()) OPENING.values().removeIf(eye -> eye.level.tickRateManager().runsNormally() && advance(eye));
    }

    public static void stopped(ServerStoppedEvent event) {
        OPENING.clear();
    }

    /** Doux au départ, rapide au milieu, doux à l'arrivée. */
    private static double ease(double k) {
        k = Math.clamp(k, 0, 1);
        return k * k * (3 - 2 * k);
    }

    private static boolean advance(Eye eye) {
        int t = eye.ticks++;
        ServerLevel level = eye.level;
        BlockPos middle = eye.crystal.above(TemplePlan.F);
        double dark = ease((double) t / SPREAD), gap = ease((double) (t - LAG) / SPREAD);
        if (t == 0) {
            sound(level, middle, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.5F);
            sound(level, middle, SoundEvents.WARDEN_HEARTBEAT, 0.5F);
        }
        if (t >= 0 && t < SPREAD + LAG && t % 5 == 0) sound(level, middle, SoundEvents.GRINDSTONE_USE, 0.5F + 0.3F * t / SPREAD);
        for (; eye.black < hole.size() && hole.get(eye.black).when <= dark && t > 0; eye.black++) {
            Column c = hole.get(eye.black);
            BlockPos p = eye.crystal.offset(c.x, TemplePlan.F, c.z);
            BlockState old = level.getBlockState(p);
            if (!TempleBuilder.isTemple(old) || old.is(Blocks.OBSIDIAN)) continue;
            level.setBlock(p, Blocks.OBSIDIAN.defaultBlockState(), FLAGS);
            if ((c.x + c.z & 1) == 0) level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 2, 0.2, 0.1, 0.2, 0.03);
        }
        for (; eye.open < hole.size() && hole.get(eye.open).when <= gap && t > LAG; eye.open++) {
            Column c = hole.get(eye.open);
            for (BlockPos rel : c.cells) put(level, eye.crystal.offset(rel), planned(rel));
            BlockPos p = eye.crystal.offset(c.x, TemplePlan.F, c.z);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OBSIDIAN.defaultBlockState()), p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.05);
            if ((c.x * 3 + c.z) % 4 == 0) level.sendParticles(ParticleTypes.END_ROD, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.04);
        }
        double rise = ease((double) (t - SPREAD - LAG) / CROWN);
        for (; eye.raised < crown.size() && crown.get(eye.raised).when <= rise && t > SPREAD + LAG; eye.raised++) {
            for (BlockPos rel : crown.get(eye.raised).cells) put(level, eye.crystal.offset(rel), planned(rel));
        }
        if (t == SPREAD + LAG) sound(level, middle, SoundEvents.END_PORTAL_SPAWN, 0.7F);
        return eye.open >= hole.size() && eye.raised >= crown.size();
    }

    private static void put(ServerLevel level, BlockPos p, BlockState now) {
        BlockState old = level.getBlockState(p);
        if (old != now && !old.hasBlockEntity()) level.setBlock(p, now, FLAGS); // les murets sont déjà reliés entre eux dans le plan
    }

    private static void sound(ServerLevel level, BlockPos at, Object sound, float pitch) {
        SoundEvent s = sound instanceof net.minecraft.core.Holder<?> h ? (SoundEvent) h.value() : (SoundEvent) sound;
        level.playSound(null, at, s, SoundSource.HOSTILE, 8, pitch);
    }
}
