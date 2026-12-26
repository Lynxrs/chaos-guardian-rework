package com.chaosrework;

import com.brandon3055.draconicevolution.blocks.ChaosCrystal;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
public final class Arena extends SavedData {
    private static final String NAME = "chaosrework_arena";
    /** Blocs changés sans prévenir les voisins (2 : envoi aux clients, 16 : pas de mise à jour des formes). */
    private static final int QUIET = 2 | 16;
    /** L'oeil et ses abords : aucun abri n'y sort. C'était aussi le rayon du cratère des versions précédentes. */
    private static final int MIDDLE = 20;
    private static final double PILLAR_MARGIN = 10, ANCHOR_MARGIN = 6, COVER_SPACING = 12;
    private static final int COVER_LAYER_TICKS = 3;

    private final Map<Long, Island> islands = new HashMap<>();
    private static final List<Job> JOBS = new ArrayList<>();

    private static final class Island {
        /** Les ruines, et à part les socles d'obsidienne sous les tours. */
        final List<BlockPos> covers = new ArrayList<>(), bases = new ArrayList<>();
        final List<BlockPos> crater = new ArrayList<>();
        final List<BlockState> craterStates = new ArrayList<>();
        /** Copie de covers pour des recherches rapides, refaite quand la liste change de taille. */
        private Set<BlockPos> set = Set.of();
        private int counted = -1;

        Set<BlockPos> coverSet() {
            if (counted != covers.size()) {
                set = new HashSet<>(covers);
                counted = covers.size();
            }
            return set;
        }

        void forget(BlockPos pos) {
            coverSet().remove(pos);
            covers.remove(pos);
            counted = covers.size();
        }
    }

    /** Pose étalée dans le temps : perTick blocs tous les interval ticks. */
    private static final class Job {
        final ServerLevel level;
        final List<BlockPos> positions;
        final List<BlockState> states;
        final boolean onlyIntoAir;
        final int perStep, interval;
        /** Ruines qui rentrent dans le sol : l'île dont la cour reprend sa place. */
        BlockPos sinkInto;
        boolean ruin;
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
            if (job.sinkInto != null) {
                job.positions.forEach(p -> lower(job.level, job.sinkInto, p));
                Island island = get(job.level).islands.get(job.sinkInto.asLong());
                if (island != null) {
                    Set<BlockPos> gone = new HashSet<>(job.positions);
                    island.covers.removeAll(gone);
                    island.bases.removeAll(gone);
                }
                get(job.level).setDirty();
                return true;
            }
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

    /** Cour du temple : hors du cratère, et assez loin des remparts pour rester dans la zone du boss. */
    private static final double COURT_MIN = 28, COURT_MAX = 47;

    /** Nombre d'abris réglé pour les combats. */
    public static int coverCount() { return Config.COVER_COUNT.get(); }

    /** Remplace les abris de cette île par de nouveaux, tirés au hasard dans la cour. @return leur nombre */
    public static int raise(ServerLevel level, BlockPos origin, RandomSource random, int wanted) { return raise(level, origin, random, wanted, List.of(), 0); }

    /** @param keepClear points à laisser libres (les ancres), avec leur rayon */
    static int raise(ServerLevel level, BlockPos origin, RandomSource random, int wanted, List<Vec3> keepClear, double clearRadius) {
        removeRuins(level, origin);
        Island island = get(level).island(origin);
        int floor = origin.getY() + fr.chaostemple.arena.Relief.COURT_HEIGHT;
        java.util.function.BiPredicate<Integer, Integer> flat = flatCourt(level, origin, floor);
        List<List<BlockPos>> ground = new ArrayList<>(), around = new ArrayList<>();
        for (int f = 0; f < 8; f++) {
            ground.add(fr.chaostemple.arena.Shelter.footprint(f, 0));
            around.add(fr.chaostemple.arena.Shelter.footprint(f, 2));
        }
        Set<Long> reserved = new HashSet<>();
        int reach = Mth.ceil(clearRadius);
        for (Vec3 c : keepClear) for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++)
            if (Math.hypot(x, z) <= clearRadius) reserved.add(BlockPos.asLong(Mth.floor(c.x) + x, 0, Mth.floor(c.z) + z));
        List<Vec3> spots = List.of();
        // Plusieurs tirages complets, d'abord bien espacés, puis plus serrés s'il en faut beaucoup ; on garde le mieux rempli.
        for (int draw = 0; draw < 40 && spots.size() < wanted; draw++) {
            double spacing = 27 - draw * 0.6;
            List<Vec3> tried = new ArrayList<>();
            Set<Long> taken = new HashSet<>(reserved);
            for (int attempt = 0; attempt < 500 && tried.size() < wanted; attempt++) {
                double angle = random.nextDouble() * Math.PI * 2, r = Mth.lerp(random.nextDouble(), COURT_MIN, COURT_MAX);
                BlockPos at = BlockPos.containing(origin.getX() + Math.cos(angle) * r, floor, origin.getZ() + Math.sin(angle) * r);
                Vec3 spot = Vec3.atBottomCenterOf(at);
                int facing = fr.chaostemple.arena.Shelter.facing(at.getX() - origin.getX(), at.getZ() - origin.getZ());
                if (tried.stream().anyMatch(s -> s.distanceTo(spot) < spacing) || !fits(level, origin, at, ground.get(facing), taken, flat)) continue;
                tried.add(spot);
                // Toujours un passage entre deux abris.
                for (BlockPos p : around.get(facing)) taken.add(BlockPos.asLong(at.getX() + p.getX(), 0, at.getZ() + p.getZ()));
            }
            if (tried.size() > spots.size()) spots = tried;
        }
        Map<Integer, Map<BlockPos, BlockState>> layers = new java.util.TreeMap<>();
        for (Vec3 spot : spots) {
            BlockPos at = BlockPos.containing(spot);
            fr.chaostemple.arena.Shelter.build(fr.chaostemple.arena.Shelter.facing(at.getX() - origin.getX(), at.getZ() - origin.getZ()), random)
                    .forEach((p, s) -> layers.computeIfAbsent(p.getY(), k -> new HashMap<>()).put(at.offset(p), s));
        }
        if (spots.size() < wanted) ChaosRework.LOGGER.info("[Better Chaos Guardian] {} abris placés sur {}", spots.size(), wanted);
        layers.forEach((y, layer) -> {
            List<BlockPos> positions = layer.keySet().stream().filter(p -> level.getBlockState(p).canBeReplaced()).toList();
            if (positions.isEmpty()) return;
            island.covers.addAll(positions);
            Job job = new Job(level, positions, positions.stream().map(layer::get).toList(), true, positions.size(), 1);
            job.wait = y * COVER_LAYER_TICKS;
            job.ruin = true;
            JOBS.add(job);
        });
        for (Vec3 spot : spots) {
            level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 2f, 1.2f);
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, Blocks.CRYING_OBSIDIAN.defaultBlockState()),
                    spot.x, spot.y + 0.5, spot.z, 60, 3, 0.4, 3, 0.2);
        }
        get(level).setDirty();
        return spots.size();
    }

    /** Les cases de la cour à la bonne hauteur, lues une seule fois. */
    private static java.util.function.BiPredicate<Integer, Integer> flatCourt(ServerLevel level, BlockPos origin, int floor) {
        int n = 56;
        boolean[][] flat = new boolean[2 * n + 1][2 * n + 1];
        for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) flat[x + n][z + n] = FightController.surface(level, origin.getX() + x + 0.5, origin.getZ() + z + 0.5) == floor;
        return (x, z) -> Math.abs(x) <= n && Math.abs(z) <= n && flat[x + n][z + n];
    }

    /** Toute l'emprise est sur le dallage plat de la cour, sans joueur dessus. */
    private static boolean fits(ServerLevel level, BlockPos origin, BlockPos at, List<BlockPos> ground, Set<Long> taken, java.util.function.BiPredicate<Integer, Integer> flat) {
        for (BlockPos cell : ground) {
            int x = at.getX() + cell.getX(), z = at.getZ() + cell.getZ(), dx = x - origin.getX(), dz = z - origin.getZ();
            double r = Math.hypot(dx, dz);
            if (r < MIDDLE + 1 || r > 55 || !flat.test(dx, dz) || taken.contains(BlockPos.asLong(x, 0, z))) return false;
        }
        return level.players().stream().noneMatch(p -> p.position().distanceTo(Vec3.atBottomCenterOf(at)) < 10);
    }

    private static boolean isShelterBlock(BlockState state) {
        return state.is(Blocks.OBSIDIAN) || state.is(Blocks.CRYING_OBSIDIAN) || state.is(Blocks.END_STONE_BRICKS) || state.is(Blocks.END_STONE_BRICK_STAIRS) || state.is(Blocks.END_STONE_BRICK_SLAB)
                || net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals("betterchaosguardian");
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
            island.bases.addAll(layer);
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
        return island != null && (island.coverSet().contains(pos) || island.bases.contains(pos));
    }

    /** La cour retrouve ce qui était prévu là, lumières comprises. */
    private static void lower(ServerLevel level, BlockPos origin, BlockPos pos) {
        if (isShelterBlock(level.getBlockState(pos))) level.setBlock(pos, fr.chaostemple.arena.Relief.planned(origin, pos), QUIET);
    }

    /** Fait rentrer les abris dans le sol, du haut vers le bas. @return s'il y en avait */
    static boolean sinkCovers(ServerLevel level, BlockPos origin, boolean bases) {
        Island island = get(level).islands.get(origin.asLong());
        if (island == null || (island.covers.isEmpty() && (!bases || island.bases.isEmpty()))) return false;
        JOBS.removeIf(job -> job.level == level && (job.ruin || (bases && job.onlyIntoAir)));
        java.util.TreeMap<Integer, List<BlockPos>> layers = new java.util.TreeMap<>();
        for (BlockPos p : island.covers) layers.computeIfAbsent(p.getY(), k -> new ArrayList<>()).add(p);
        if (bases) for (BlockPos p : island.bases) layers.computeIfAbsent(p.getY(), k -> new ArrayList<>()).add(p);
        int step = 0;
        for (List<BlockPos> layer : layers.descendingMap().values()) {
            Job job = new Job(level, layer, List.of(), false, layer.size(), 1);
            job.sinkInto = origin;
            job.ruin = true;
            job.wait = Math.min(step++ * 2, 44);
            JOBS.add(job);
        }
        level.playSound(null, origin.getX() + 0.5, origin.getY() + fr.chaostemple.arena.Relief.COURT_HEIGHT, origin.getZ() + 0.5, SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 4f, 0.8f);
        return true;
    }

    /** Enlève tout d'un coup : ruines et socles des tours (fin du combat, remise à neuf). */
    public static void removeCovers(ServerLevel level, BlockPos origin) {
        removeRuins(level, origin);
        Island island = get(level).islands.get(origin.asLong());
        if (island == null || island.bases.isEmpty()) return;
        JOBS.removeIf(job -> job.level == level && job.onlyIntoAir);
        for (BlockPos pos : island.bases) lower(level, origin, pos);
        island.bases.clear();
        get(level).setDirty();
    }

    /** Enlève seulement les ruines. */
    public static void removeRuins(ServerLevel level, BlockPos origin) {
        Island island = get(level).islands.get(origin.asLong());
        if (island == null) return;
        JOBS.removeIf(job -> job.level == level && job.ruin);
        for (BlockPos pos : island.covers) lower(level, origin, pos);
        island.covers.clear();
        get(level).setDirty();
    }

    // =====================================================================
    // Casse et réparation
    // =====================================================================

    /** Le Gardien écrase ce qui le gêne : ruines, petits décors et blocs posés par les joueurs. Le sol, les tours, les griffes et les coffres restent. */
    static int smash(ServerLevel level, DraconicGuardianEntity guardian, Vec3 at, double radius, double height) {
        if (!Config.BREAK_BLOCKS.get()) return 0;
        BlockPos origin = guardian.getArenaOrigin();
        Island island = get(level).island(origin);
        List<BlockPos> towers = guardian.getFightManager() == null ? List.of() : guardian.getFightManager().getCrystalPositions();
        Set<BlockPos> bases = island.bases.isEmpty() ? Set.of() : new HashSet<>(island.bases);
        int floor = origin.getY() + fr.chaostemple.arena.Relief.COURT_HEIGHT, r = Mth.ceil(radius), broken = 0;
        RandomSource random = FightController.RANDOM;
        BlockPos.MutableBlockPos up = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            double d = Math.hypot(dx, dz) / radius;
            if (d > 1) continue;
            int x = Mth.floor(at.x) + dx, z = Mth.floor(at.z) + dz;
            double out = Math.hypot(x - origin.getX(), z - origin.getZ());
            if (towers.stream().anyMatch(t -> Math.hypot(t.getX() - x, t.getZ() - z) < 8)) continue;
            int low = Math.max(Mth.floor(at.y), out < 60 ? floor : Mth.floor(at.y)), high = low + Mth.ceil(height * Math.sqrt(1 - d * d * 0.6));
            for (int y = low; y <= high; y++) {
                BlockPos pos = new BlockPos(x, y, z);
                BlockState state = level.getBlockState(pos);
                if (state.isAir() || state.is(Blocks.LIGHT) || !state.getFluidState().isEmpty() || state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0 || bases.contains(pos)) continue;
                boolean cover = island.coverSet().contains(pos);
                if (!cover) {
                    BlockState plan = fr.chaostemple.arena.Relief.planned(origin, pos);
                    if (state.is(plan.getBlock())) {
                        // Décor du temple : seulement ce qui est bas, jamais un mur ou une griffe.
                        up.set(x, low + 5, z);
                        if (out > 48 || !fr.chaostemple.arena.Relief.planned(origin, up).isAir()) continue;
                        island.crater.add(pos);
                        island.craterStates.add(state);
                    } else if (state.getBlock().getExplosionResistance() > 1300) continue; // blocs renforcés des joueurs
                }
                if (random.nextInt(12) == 0) level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, state), x + 0.5, y + 0.5, z + 0.5, 8, 0.4, 0.4, 0.4, 0.2);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                if (cover) island.forget(pos);
                broken++;
            }
        }
        if (broken == 0) return 0;
        settle(level, island, at, radius + 4);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 3f, 0.6f);
        get(level).setDirty();
        return broken;
    }

    /** Ce qui reste d'une ruine sans rien dessous tombe avec le reste : pas de blocs suspendus. */
    private static void settle(ServerLevel level, Island island, Vec3 at, double radius) {
        List<BlockPos> near = island.covers.stream().filter(p -> Math.abs(p.getX() - at.x) <= radius + 6 && Math.abs(p.getZ() - at.z) <= radius + 6).toList();
        if (near.isEmpty()) return;
        Set<BlockPos> left = new HashSet<>(near), held = new HashSet<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        for (BlockPos p : near) if (!left.contains(p.below()) && !level.getBlockState(p.below()).canBeReplaced()) {
            held.add(p);
            queue.add(p);
        }
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                BlockPos q = p.relative(d);
                if (left.contains(q) && held.add(q)) queue.add(q);
            }
        }
        for (BlockPos p : near) if (!held.contains(p)) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            island.forget(p);
        }
    }

    /** Autour des trous rebouchés : marches et murets reprennent leur forme, lanternes et bougies tombées reviennent. */
    private static void tidy(ServerLevel level, BlockPos origin, List<BlockPos> crater) {
        Set<BlockPos> near = new HashSet<>();
        for (BlockPos p : crater) for (int k = 0; k < 27; k++) near.add(p.offset(k % 3 - 1, k / 3 % 3 - 1, k / 9 - 1));
        for (BlockPos p : crater) for (int k = 2; k < 6; k++) near.add(p.below(k));   // une chaîne et sa lanterne
        for (BlockPos p : near) {
            BlockState plan = fr.chaostemple.arena.Relief.planned(origin, p), now = level.getBlockState(p);
            if (plan == now || plan.isAir() || plan.is(Blocks.LIGHT)) continue;
            if (now.is(plan.getBlock()) && !now.hasBlockEntity() || now.isAir() && !plan.canOcclude() && !plan.hasBlockEntity()) level.setBlock(p, plan, QUIET);
        }
    }

    /** Referme le puits du cristal si le combat précédent l'a ouvert : on compare au plan et on ne change que ce qui est différent. */
    private static void closeWell(ServerLevel level, BlockPos origin) {
        List<BlockPos> positions = new ArrayList<>();
        List<BlockState> states = new ArrayList<>();
        fr.chaostemple.arena.TempleBuilder.wellCells().forEach(rel -> {
            BlockPos pos = origin.offset(rel);
            BlockState plan = fr.chaostemple.arena.Relief.planned(origin, pos), now = level.getBlockState(pos);
            if (now == plan || now.hasBlockEntity()) return;
            positions.add(pos);
            states.add(plan);
        });
        for (int i = 0; i < positions.size(); i++) level.setBlock(positions.get(i), states.get(i), QUIET);
    }

    // =====================================================================
    // Centre de la cour
    // =====================================================================

    /** Referme l'oeil et retire les abris, avant une réapparition. Un cratère laissé par une version précédente est rebouché. */
    static void restore(ServerLevel level, BlockPos origin) {
        fr.chaostemple.arena.EyeOpening.cancel(origin);
        removeCovers(level, origin);
        Island island = get(level).islands.get(origin.asLong());
        JOBS.removeIf(job -> job.level == level);
        if (island != null && !island.crater.isEmpty()) {
            // Seuls les blocs encore vides sont remis : une construction de joueur dans le cratère reste en place.
            for (int i = 0; i < island.crater.size(); i++) place(level, island.crater.get(i), island.craterStates.get(i), true);
            tidy(level, origin, island.crater);
            island.crater.clear();
            island.craterStates.clear();
            get(level).setDirty();
        }
        // Personne ne reste enfermé dessous.
        int court = origin.getY() + fr.chaostemple.arena.Relief.COURT_HEIGHT;
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - origin.getX() - 0.5, dz = p.getZ() - origin.getZ() - 0.5;
            if (dx * dx + dz * dz <= MIDDLE * MIDDLE && p.getY() < court && p.getY() > origin.getY() - 10) p.teleportTo(p.getX(), court + 1, p.getZ());
        }
        closeWell(level, origin);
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
            for (long pos : c.getLongArray("bases")) island.bases.add(BlockPos.of(pos));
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
            c.putLongArray("bases", island.bases.stream().map(BlockPos::asLong).toList());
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
