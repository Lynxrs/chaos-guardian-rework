package fr.chaostemple.arena;

import com.brandon3055.draconicevolution.init.DEContent;
import fr.chaostemple.ChaosTemple;
import fr.chaostemple.TempleBlocks;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Applique le plan du temple au monde, un chunk à la fois, sans jamais écrire hors du chunk demandé. */
public final class TempleBuilder {
    /** Rayon (blocs) au-delà duquel le temple ne pose plus rien. */
    public static final int RADIUS = Terrain.RADIUS;
    private static final int FLAGS = 2 | 16;

    /** Coffres d'une version précédente dont l'île a changé de place : retirés à la reconstruction, leur contenu tombe au sol. */
    private static final java.util.Set<Long> MOVED_CHESTS = java.util.Set.of(BlockPos.asLong(-66, 66, -121));

    private TempleBuilder() {}

    public static boolean apply(WorldGenLevel level, ChunkPos chunk, BlockPos arena) {
        return apply(level, chunk, arena, false);
    }

    /** @param rebuild efface d'abord le temple existant (d'une version précédente, ou abîmé par un combat). */
    public static boolean apply(WorldGenLevel level, ChunkPos chunk, BlockPos arena, boolean rebuild) {
        int minX = chunk.getMinBlockX() - arena.getX(), minZ = chunk.getMinBlockZ() - arena.getZ();
        double nearX = Math.max(0, Math.max(minX, -minX - 15)), nearZ = Math.max(0, Math.max(minZ, -minZ - 15));
        if (nearX * nearX + nearZ * nearZ > (double) Terrain.REPAINT * Terrain.REPAINT) return false;

        TemplePlan plan = TemplePlan.get();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        List<BlockPos> raised = rebuild ? raisedTowers(level, arena, minX, minZ) : List.of();
        for (int x = minX; x < minX + 16; x++) {
            for (int z = minZ; z < minZ + 16; z++) {
                double r = Math.hypot(x, z);
                if (r > TemplePlan.PIT) repaint(level, pos, arena, x, z, r);
                if (r <= TemplePlan.PIT || r > RADIUS || (r > 200 && r > Terrain.coast(x, z))) continue;
                int floor = TemplePlan.floorAt(x, z);
                boolean paved = floor != TemplePlan.NO_FLOOR;
                if (!paved) floor = Terrain.at(x, z);
                if (rebuild) wipe(level, pos, arena, x, z, floor, raised);
                // CAVE_AIR : l'île d'origine déborde d'un bloc sur le chunk voisin et ne remplit que l'air normal.
                for (int y = floor + 1; y <= 20; y++) clear(level, pos, arena, x, y, z);
                if (paved) fill(level, pos, arena, x, z, floor - 1, floor - 14, false);
                else land(level, pos, arena, x, z, floor);
            }
        }
        Long2ObjectOpenHashMap<BlockState> blocks = plan.chunk(minX >> 4, minZ >> 4);
        if (blocks != null) {
            for (Map.Entry<Long, BlockState> e : blocks.long2ObjectEntrySet()) {
                BlockPos rel = BlockPos.of(e.getKey());
                put(level, pos, arena, rel.getX(), rel.getY(), rel.getZ(), e.getValue());
            }
        }
        // Cage des versions précédentes, encore debout autour d'un cristal.
        for (BlockPos crystal : raised) for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 0; y <= 4; y++) {
            int rx = crystal.getX() + x, rz = crystal.getZ() + z;
            if (rx < minX || rx >= minX + 16 || rz < minZ || rz >= minZ + 16) continue;
            pos.set(arena.getX() + rx, arena.getY() + 40 + y, arena.getZ() + rz);
            BlockState old = level.getBlockState(pos);
            if (y == 4 ? old.getBlock() instanceof net.minecraft.world.level.block.SlabBlock : old.is(Blocks.IRON_BARS)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
        }
        for (BlockPos crystal : raised) TemplePlan.tower((x, y, z, state) -> {
            int rx = crystal.getX() + x, rz = crystal.getZ() + z;
            if (y < 0 && rx >= minX && rx < minX + 16 && rz >= minZ && rz < minZ + 16) put(level, pos, arena, rx, y + 40, rz, state);
        });
        return true;
    }

    /** Tours déjà dressées pour un combat, à portée de ce chunk (positions relatives). */
    private static List<BlockPos> raisedTowers(WorldGenLevel level, BlockPos arena, int minX, int minZ) {
        List<BlockPos> found = new ArrayList<>();
        for (int i = 0; i < TemplePlan.CRYSTALS; i++) {
            int cx = (int) (Math.sin(i * 0.45) * TemplePlan.CRYSTAL_DIST), cz = (int) (Math.cos(i * 0.45) * TemplePlan.CRYSTAL_DIST);
            if (cx < minX - 7 || cx > minX + 22 || cz < minZ - 7 || cz > minZ + 22) continue;
            if (level.getBlockState(arena.offset(cx, 40, cz)).is(DEContent.INFUSED_OBSIDIAN.get()) || level.getBlockState(arena.offset(cx + 2, 41, cz)).is(Blocks.IRON_BARS)) found.add(new BlockPos(cx, 40, cz));
        }
        return found;
    }

    /** Remplace la pierre de l'End de l'île d'origine, dessous compris, sans changer sa forme. */
    private static void repaint(WorldGenLevel level, BlockPos.MutableBlockPos pos, BlockPos arena, int x, int z, double r) {
        boolean open = true;
        for (int y = r > RADIUS + 3 ? 12 : Terrain.TOP; y >= (r > RADIUS + 3 ? -12 : -45); y--) {
            pos.set(arena.getX() + x, arena.getY() + y, arena.getZ() + z);
            BlockState old = level.getBlockState(pos);
            if (Terrain.ours(old, r)) {
                BlockState now = open ? Terrain.ground(x, y, z) : Terrain.rock(x, y, z);
                if (now != old) level.setBlock(pos, now, FLAGS);
            }
            open = old.isAir();
        }
    }

    /** Retire les blocs du temple au-dessus du sol, sauf les griffes d'un cristal en jeu. */
    private static void wipe(WorldGenLevel level, BlockPos.MutableBlockPos pos, BlockPos arena, int x, int z, int floor, List<BlockPos> raised) {
        int top = 172;
        for (BlockPos t : raised) if (Math.abs(x - t.getX()) <= 5 && Math.abs(z - t.getZ()) <= 5) top = 39;
        for (int y = top; y > Math.max(floor, 20); y--) {
            pos.set(arena.getX() + x, arena.getY() + y, arena.getZ() + z);
            BlockState old = level.getBlockState(pos);
            boolean stray = MOVED_CHESTS.contains(BlockPos.asLong(x, y, z)) && old.hasBlockEntity();
            if (!old.isAir() && (stray || isTemple(old) || old.is(Blocks.END_STONE))) level.setBlock(pos, Blocks.CAVE_AIR.defaultBlockState(), FLAGS);
        }
        // Sous la surface aussi : l'ancien liquide s'en va avant que le nouveau relief se referme.
        for (int y = Math.max(floor, 20); y > -24; y--) {
            pos.set(arena.getX() + x, arena.getY() + y, arena.getZ() + z);
            if (level.getBlockState(pos).getBlock() instanceof fr.chaostemple.ChaosLiquidBlock) level.setBlock(pos, Blocks.CAVE_AIR.defaultBlockState(), FLAGS);
        }
    }

    private static void clear(WorldGenLevel level, BlockPos.MutableBlockPos pos, BlockPos arena, int x, int y, int z) {
        pos.set(arena.getX() + x, arena.getY() + y, arena.getZ() + z);
        BlockState old = level.getBlockState(pos);
        if (!old.isAir() && !old.hasBlockEntity()) level.setBlock(pos, Blocks.CAVE_AIR.defaultBlockState(), FLAGS);
    }

    /** Liquide, lampe ou cristal d'une version précédente, resté sous la nouvelle surface. */
    private static boolean buried(BlockState s) {
        return isTemple(s) && !s.canOcclude() && !s.hasBlockEntity() || s.getBlock() instanceof fr.chaostemple.ChaosLiquidBlock || s.is(Blocks.PEARLESCENT_FROGLIGHT) || s.is(TempleBlocks.LAMP.get()) || s.is(TempleBlocks.VIOLET.get()) || s.is(TempleBlocks.ORANGE.get());
    }

    /** Comble les vides sous la surface, de haut en bas. */
    private static void fill(WorldGenLevel level, BlockPos.MutableBlockPos pos, BlockPos arena, int x, int z, int from, int to, boolean strata) {
        for (int y = from; y >= to; y--) {
            pos.set(arena.getX() + x, arena.getY() + y, arena.getZ() + z);
            BlockState old = level.getBlockState(pos);
            if (old.isAir() || buried(old)) level.setBlock(pos, strata ? Terrain.rock(x, y, z) : Blocks.BLACKSTONE.defaultBlockState(), FLAGS);
        }
    }

    /** Relief sculpté : surface, strates visibles sur les falaises, puis la masse. */
    private static void land(WorldGenLevel level, BlockPos.MutableBlockPos pos, BlockPos arena, int x, int z, int height) {
        BlockState top = Terrain.top(x, z);
        put(level, pos, arena, x, height, z, top);
        for (int y = height - 1; y >= Terrain.exposed(x, z); y--) put(level, pos, arena, x, y, z, Terrain.rock(x, y, z));
        fill(level, pos, arena, x, z, height - 1, Terrain.bottom(x, z), true);
    }

    static boolean isTemple(BlockState state) {
        return state.is(ChaosTemple.GUARDIAN_PROOF) || state.is(Blocks.CRYING_OBSIDIAN) || state.is(Blocks.OBSIDIAN) || state.is(DEContent.INFUSED_OBSIDIAN.get());
    }

    private static void put(WorldGenLevel level, BlockPos.MutableBlockPos pos, BlockPos arena, int x, int y, int z, BlockState state) {
        state = Skin.of(state, x, y, z);
        pos.set(arena.getX() + x, arena.getY() + y, arena.getZ() + z);
        BlockState old = level.getBlockState(pos);
        if (old == state || (old.isAir() && state.isAir() && !state.is(Blocks.CAVE_AIR)) || old.hasBlockEntity()) return;
        level.setBlock(pos, state, FLAGS);
        // Coffres des îles : butin tiré à l'ouverture. Avec Lootr, chaque joueur a le sien.
        String loot = state.is(Blocks.CHEST) ? Renewal.CHESTS.get(BlockPos.asLong(x, y, z)) : null;
        if (loot != null) net.minecraft.world.RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), pos, net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ChaosTemple.ID, "chests/" + loot)));
    }

    /** Appelé au début du combat, une fois par cristal : la tour jaillit de sa ruine. */
    public static void raiseTower(ServerLevel level, BlockPos crystal, RandomSource rand) {
        for (int i = 0; i < 20; i += 3) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt == null) continue;
            bolt.moveTo(crystal.getX() - 2 + rand.nextInt(5), crystal.getY() - rand.nextInt(20), crystal.getZ() - 2 + rand.nextInt(5));
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        ChunkPos arena = com.brandon3055.draconicevolution.world.ChaosIslandFeature.getClosestSpawn(new ChunkPos(crystal));
        int ox = crystal.getX() - arena.getMinBlockX(), oz = crystal.getZ() - arena.getMinBlockZ();
        TemplePlan.tower((x, y, z, state) -> {
            BlockPos p = crystal.offset(x, y, z);
            if (!level.getBlockState(p).hasBlockEntity()) level.setBlock(p, Skin.of(state, ox + x, 40 + y, oz + z), 3);
        });
    }

    /** Cases changées par l'ouverture du puits, relatives au cristal. */
    public static java.util.List<BlockPos> wellCells() {
        return TemplePlan.get().well.keySet().longStream().mapToObj(BlockPos::of).toList();
    }

    static BlockState infused() {
        return DEContent.INFUSED_OBSIDIAN.get().defaultBlockState();
    }
}
