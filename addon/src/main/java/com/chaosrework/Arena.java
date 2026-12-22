package com.chaosrework;

import com.brandon3055.draconicevolution.blocks.ChaosCrystal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

/**
 * Terrain de l'île : abris qui sortent du sol au début du combat, et cratère de l'explosion finale.
 * Tout ce qui est modifié est noté dans la sauvegarde : les abris sont retirés à la fin, le cratère est rebouché si le Gardien revient.
 */
final class Arena extends SavedData {
    private static final String NAME = "chaosrework_arena";
    /** Blocs changés sans prévenir les voisins (2 : envoi aux clients, 16 : pas de mise à jour des formes). */
    private static final int QUIET = 2 | 16;
    /** Profondeur du cratère sous le cristal du chaos : le sol de la chambre reste en place. */
    private static final int CRATER_BELOW = 2;
    private static final double PILLAR_MARGIN = 10, ANCHOR_MARGIN = 6, COVER_SPACING = 12;
    private static final int COVER_LAYER_TICKS = 3;
    private static final int CRATER_BLOCKS_PER_TICK = 1500;

    private final Map<Long, Island> islands = new HashMap<>();
    private static final List<Job> JOBS = new ArrayList<>();

    private static final class Island {
        final List<BlockPos> covers = new ArrayList<>();
        final List<BlockPos> crater = new ArrayList<>();
        final List<BlockState> craterStates = new ArrayList<>();
    }

    /** Pose étalée dans le temps : perTick blocs tous les interval ticks. */
    private static final class Job {
        final ServerLevel level;
        final List<BlockPos> positions;
        final List<BlockState> states;
        final boolean onlyIntoAir;
        final int perStep, interval;
        int next, wait;

        Job(ServerLevel level, List<BlockPos> positions, List<BlockState> states, boolean onlyIntoAir, int perStep, int interval) {
            this.level = level;
            this.positions = positions;
            this.states = states;
            this.onlyIntoAir = onlyIntoAir;
            this.perStep = perStep;
            this.interval = interval;
        }
    }

    static void tickJobs() {
        JOBS.removeIf(job -> {
            if (job.wait-- > 0) return false;
            job.wait = job.interval - 1;
            int end = Math.min(job.positions.size(), job.next + job.perStep);
            for (; job.next < end; job.next++) place(job.level, job.positions.get(job.next), job.states.get(job.next), job.onlyIntoAir);
            return job.next >= job.positions.size();
        });
    }

    static void clear() {
        JOBS.clear();
    }

    private static void place(ServerLevel level, BlockPos pos, BlockState state, boolean onlyIntoAir) {
        if (onlyIntoAir && !level.getBlockState(pos).canBeReplaced()) return;
        level.setBlock(pos, state, QUIET);
    }

    // =====================================================================
    // Abris
    // =====================================================================

    /** Fait sortir du sol des murs d'obsidienne où se cacher du laser. Sans effet si l'île en a déjà. */
    static void raiseCovers(ServerLevel level, BlockPos origin, List<BlockPos> pillars) {
        if (!Config.COVERS.get()) return;
        Island island = get(level).island(origin);
        if (!island.covers.isEmpty()) return;
        RandomSource random = FightController.RANDOM;
        Vec3 center = Vec3.atBottomCenterOf(origin);
        List<Vec3> spots = new ArrayList<>();
        int wanted = Config.COVER_COUNT.get();
        double anchors = Config.ANCHOR_RING_RADIUS.get();
        int height = Config.COVER_HEIGHT.get();
        List<List<BlockPos>> layers = new ArrayList<>();
        for (int y = 0; y < height; y++) layers.add(new ArrayList<>());
        for (int attempt = 0; attempt < wanted * 40 && spots.size() < wanted; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double r = Config.CRATER_RADIUS.get() + 3 + random.nextDouble() * 52;
            Vec3 spot = center.add(Math.cos(angle) * r, 0, Math.sin(angle) * r);
            if (Math.abs(r - anchors) < ANCHOR_MARGIN || spots.stream().anyMatch(s -> s.distanceTo(spot) < COVER_SPACING)) continue;
            if (pillars.stream().anyMatch(p -> Math.hypot(p.getX() + 0.5 - spot.x, p.getZ() + 0.5 - spot.z) < PILLAR_MARGIN)) continue;
            // Mur en travers du rayon : il protège de ce qui vient du centre, où le Gardien se perche.
            double sideX = -Math.sin(angle), sideZ = Math.cos(angle);
            int half = 2 + random.nextInt(2);
            List<BlockPos> columns = new ArrayList<>();
            boolean ok = true;
            int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
            for (int i = -half; i <= half && ok; i++) {
                for (int depth = 0; depth < 2; depth++) {
                    double x = spot.x + sideX * i + Math.cos(angle) * depth, z = spot.z + sideZ * i + Math.sin(angle) * depth;
                    if (!FightController.solidGround(level, x, z, origin)) ok = false;
                    int y = FightController.surface(level, x, z);
                    low = Math.min(low, y);
                    high = Math.max(high, y);
                    BlockPos column = new BlockPos(Mth.floor(x), y, Mth.floor(z));
                    if (!columns.contains(column)) columns.add(column);
                }
            }
            if (!ok || high - low > 4) continue;
            spots.add(spot);
            for (BlockPos column : columns) {
                double edge = Math.hypot(column.getX() + 0.5 - spot.x, column.getZ() + 0.5 - spot.z) / (half + 1);
                int top = low + height - (int) (edge * edge * height * 0.45) - random.nextInt(2);
                for (int y = column.getY(); y < top; y++) layers.get(Math.min(height - 1, y - low)).add(column.atY(y));
            }
        }
        if (spots.size() < wanted) ChaosRework.LOGGER.info("[Chaos Guardian Rework] {} abris placés sur {} (relief trop accidenté)", spots.size(), wanted);
        for (List<BlockPos> layer : layers) {
            island.covers.addAll(layer);
            if (layer.isEmpty()) continue;
            Job job = new Job(level, layer, layer.stream().map(p -> random.nextInt(3) == 0
                    ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState()).toList(), true, layer.size(), 1);
            job.wait = layers.indexOf(layer) * COVER_LAYER_TICKS;
            JOBS.add(job);
        }
        for (Vec3 spot : spots) {
            level.playSound(null, spot.x, FightController.surface(level, spot.x, spot.z), spot.z, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 2f, 1.2f);
        }
        get(level).setDirty();
    }

    /** Rayon d'une tour de cristal de DE, et hauteur du pied ajouté : assez pour arrêter le laser qui vise juste derrière. */
    static final double PILLAR_RADIUS = 3.5;
    private static final int BASE_HEIGHT = 13;

    /** Prolonge jusqu'au sol la tour de ce cristal : dans DE, elle flotte et son bas est plein de trous. */
    static void raiseBase(ServerLevel level, BlockPos origin, BlockPos crystal) {
        if (!Config.PILLAR_BASE.get()) return;
        RandomSource random = FightController.RANDOM;
        int r = (int) Math.ceil(PILLAR_RADIUS);
        List<List<BlockPos>> layers = new ArrayList<>();
        for (int i = 0; i < BASE_HEIGHT; i++) layers.add(new ArrayList<>());
        int ground = Integer.MIN_VALUE;
        for (int i = 0; i < 12; i++) {
            double angle = Math.PI * 2 * i / 12, x = crystal.getX() + 0.5 + Math.cos(angle) * (r + 1.5), z = crystal.getZ() + 0.5 + Math.sin(angle) * (r + 1.5);
            if (FightController.solidGround(level, x, z, origin)) ground = Math.max(ground, FightController.surface(level, x, z));
        }
        if (ground == Integer.MIN_VALUE || ground > crystal.getY() - 8) return; // île vide, ou tour déjà enterrée
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (Math.hypot(dx, dz) > PILLAR_RADIUS) continue;
                // Les deux couches du haut sont irrégulières, pour se fondre dans la tour.
                int top = Math.min(crystal.getY() - 2, ground + BASE_HEIGHT - random.nextInt(3));
                for (int y = top - 1; y >= ground - 8; y--) {
                    BlockPos pos = new BlockPos(crystal.getX() + dx, y, crystal.getZ() + dz);
                    if (level.getBlockState(pos).canBeReplaced()) layers.get(Math.max(0, y - ground)).add(pos);
                    else if (y < ground) break; // sol atteint
                }
            }
        }
        Island island = get(level).island(origin);
        for (int i = 0; i < layers.size(); i++) {
            List<BlockPos> layer = layers.get(i);
            if (layer.isEmpty()) continue;
            island.covers.addAll(layer);
            Job job = new Job(level, layer, layer.stream().map(p -> random.nextInt(4) == 0
                    ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState()).toList(), true, layer.size(), 1);
            job.wait = i * COVER_LAYER_TICKS;
            JOBS.add(job);
        }
        level.playSound(null, crystal.getX(), ground, crystal.getZ(), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 3f, 0.9f);
        get(level).setDirty();
    }

    /** Vrai si ce bloc appartient à un abri (les balises ne doivent pas se poser dessus). */
    static boolean isCover(ServerLevel level, BlockPos origin, BlockPos pos) {
        Island island = get(level).islands.get(origin.asLong());
        return island != null && island.covers.contains(pos);
    }

    static void removeCovers(ServerLevel level, BlockPos origin) {
        Island island = get(level).islands.get(origin.asLong());
        if (island == null || island.covers.isEmpty()) return;
        JOBS.removeIf(job -> job.level == level && job.onlyIntoAir);
        for (BlockPos pos : island.covers) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.OBSIDIAN) || state.is(Blocks.CRYING_OBSIDIAN)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
        }
        island.covers.clear();
        get(level).setDirty();
    }

    // =====================================================================
    // Cratère
    // =====================================================================

    /** Ouvre l'île jusqu'à la chambre du cristal du chaos. Rien n'est lâché au sol et aucun objet n'est touché. */
    static void openCrater(ServerLevel level, BlockPos origin) {
        int radius = Config.CRATER_RADIUS.get();
        if (radius <= 0) return;
        Island island = get(level).island(origin);
        RandomSource random = FightController.RANDOM;
        int bottom = origin.getY() - CRATER_BELOW;
        int rim = bottom + 1;
        for (int i = 0; i < 16; i++) {
            double angle = Math.PI * 2 * i / 16;
            rim = Math.max(rim, FightController.surface(level, origin.getX() + Math.cos(angle) * radius, origin.getZ() + Math.sin(angle) * radius));
        }
        List<BlockPos> positions = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) / radius;
                if (d > 1 - random.nextDouble() * 0.06) continue;
                int floor = bottom + (int) Math.round(d * d * d * (rim - bottom)) + (d > 0.3 ? random.nextInt(2) : 0);
                int top = FightController.surface(level, origin.getX() + dx, origin.getZ() + dz);
                for (int y = floor; y < top; y++) {
                    BlockPos pos = new BlockPos(origin.getX() + dx, y, origin.getZ() + dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir() || state.getBlock() instanceof ChaosCrystal || state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0) continue;
                    positions.add(pos);
                }
            }
        }
        // L'onde part du cristal : les blocs les plus proches disparaissent d'abord.
        positions.sort(Comparator.comparingDouble(p -> p.distSqr(origin)));
        List<BlockState> air = new ArrayList<>(positions.size());
        for (BlockPos pos : positions) {
            island.crater.add(pos);
            island.craterStates.add(level.getBlockState(pos));
            air.add(Blocks.AIR.defaultBlockState());
        }
        get(level).setDirty();
        JOBS.add(new Job(level, positions, air, false, CRATER_BLOCKS_PER_TICK, 1));
    }

    /** Rebouche le cratère et retire les abris, avant une réapparition. Les joueurs qui s'y trouvent sont remontés à la surface. */
    static void restore(ServerLevel level, BlockPos origin) {
        removeCovers(level, origin);
        Island island = get(level).islands.get(origin.asLong());
        if (island == null || island.crater.isEmpty()) return;
        JOBS.removeIf(job -> job.level == level);
        // Seuls les blocs encore vides sont remis : une construction de joueur dans le cratère reste en place.
        for (int i = 0; i < island.crater.size(); i++) place(level, island.crater.get(i), island.craterStates.get(i), true);
        island.crater.clear();
        island.craterStates.clear();
        get(level).setDirty();
        int radius = Config.CRATER_RADIUS.get() + 2;
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - origin.getX() - 0.5, dz = p.getZ() - origin.getZ() - 0.5;
            int top = FightController.surface(level, p.getX(), p.getZ());
            if (dx * dx + dz * dz <= radius * radius && p.getY() < top && p.getY() > origin.getY() - 10) p.teleportTo(p.getX(), top, p.getZ());
        }
    }

    // =====================================================================
    // Sauvegarde
    // =====================================================================

    private static Arena get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(Arena::new, (tag, lookup) -> read(tag, lookup), null), NAME);
    }

    private Island island(BlockPos origin) {
        return islands.computeIfAbsent(origin.asLong(), k -> new Island());
    }

    private static Arena read(CompoundTag tag, HolderLookup.Provider lookup) {
        Arena arena = new Arena();
        var blocks = lookup.lookupOrThrow(Registries.BLOCK);
        for (Tag t : tag.getList("islands", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Island island = new Island();
            for (long pos : c.getLongArray("covers")) island.covers.add(BlockPos.of(pos));
            List<BlockState> palette = new ArrayList<>();
            for (Tag s : c.getList("palette", Tag.TAG_COMPOUND)) palette.add(NbtUtils.readBlockState(blocks, (CompoundTag) s));
            long[] crater = c.getLongArray("crater");
            int[] states = c.getIntArray("states");
            for (int i = 0; i < Math.min(crater.length, states.length); i++) {
                if (states[i] < 0 || states[i] >= palette.size()) continue;
                island.crater.add(BlockPos.of(crater[i]));
                island.craterStates.add(palette.get(states[i]));
            }
            arena.islands.put(c.getLong("origin"), island);
        }
        return arena;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        ListTag list = new ListTag();
        islands.forEach((origin, island) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("origin", origin);
            c.putLongArray("covers", island.covers.stream().map(BlockPos::asLong).toList());
            Map<BlockState, Integer> ids = new HashMap<>();
            ListTag palette = new ListTag();
            int[] states = new int[island.craterStates.size()];
            for (int i = 0; i < states.length; i++) {
                states[i] = ids.computeIfAbsent(island.craterStates.get(i), s -> {
                    palette.add(NbtUtils.writeBlockState(s));
                    return palette.size() - 1;
                });
            }
            c.put("palette", palette);
            c.putLongArray("crater", island.crater.stream().map(BlockPos::asLong).toList());
            c.putIntArray("states", states);
            list.add(c);
        });
        tag.put("islands", list);
        return tag;
    }
}
