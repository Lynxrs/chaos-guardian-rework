package com.chaosrework;

import com.brandon3055.brandonscore.worldentity.WorldEntity;
import com.brandon3055.brandonscore.worldentity.WorldEntityHandler;
import com.brandon3055.draconicevolution.blocks.tileentity.TileChaosCrystal;
import com.brandon3055.draconicevolution.entity.guardian.GuardianFightManager;
import com.brandon3055.draconicevolution.entity.guardian.GuardianSpawnState;
import com.brandon3055.draconicevolution.init.DEContent;
import com.brandon3055.draconicevolution.world.ChaosIslandFeature;
import com.brandon3055.draconicevolution.DEConfig;
import com.chaosrework.mixin.GuardianFightManagerAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/** Réapparition du Chaos Guardian sur une île déjà vaincue, en relançant la séquence d'invocation de DE. */
public final class Respawn {
    /** Distance maximale entre la position donnée et le cristal du chaos de l'île. */
    public static final double MAX_DISTANCE = 250;

    public record Result(boolean ok, Component message) {}

    private Respawn() {}

    /** Cristal du chaos de l'île la plus proche, calculé comme DE le fait à la génération (grille chaosIslandSeparation). */
    public static BlockPos islandOrigin(Vec3 near) {
        ChunkPos spawn = ChaosIslandFeature.getClosestSpawn(new ChunkPos(BlockPos.containing(near)));
        if (spawn.x == 0 && spawn.z == 0) return null;
        return spawn.getBlockAt(0, DEConfig.chaosIslandYPosition, 0);
    }

    public static GuardianFightManager nearestManager(ServerLevel level, Vec3 near) {
        GuardianFightManager best = null;
        double bestDist = MAX_DISTANCE * MAX_DISTANCE;
        for (WorldEntity entity : WorldEntityHandler.getWorldEntities()) {
            if (!(entity instanceof GuardianFightManager manager) || entity.getLevel() != level || manager.getArenaOrigin() == null) continue;
            double d = Vec3.atCenterOf(manager.getArenaOrigin()).distanceToSqr(near);
            if (d <= bestDist) {
                bestDist = d;
                best = manager;
            }
        }
        return best;
    }

    /**
     * @param skipWait vrai : l'invocation démarre tout de suite ; faux : DE attend qu'un joueur
     *                 s'approche du cristal du chaos (comme lors de la première rencontre).
     */
    public static Result respawn(ServerLevel level, Vec3 near, boolean skipWait) {
        if (level.dimension() != net.minecraft.world.level.Level.END) return fail("not_in_end");
        BlockPos origin = islandOrigin(near);
        if (origin == null || Vec3.atCenterOf(origin).distanceToSqr(near) > MAX_DISTANCE * MAX_DISTANCE) {
            return fail("no_island", (int) MAX_DISTANCE);
        }
        // Un Gardien de cette île encore en vie ?
        for (var guardian : FightController.guardians()) {
            if (guardian.isAlive() && guardian.level() == level && origin.equals(guardian.getArenaOrigin())) {
                return fail("still_alive");
            }
        }
        // DE supprime le gestionnaire du combat à la mort du Gardien : s'il existe encore, le combat n'est pas fini.
        GuardianFightManager existing = nearestManager(level, Vec3.atCenterOf(origin));
        if (existing != null && origin.equals(existing.getArenaOrigin())) {
            if (existing.respawnState != null) return fail("in_progress");
            if (!((GuardianFightManagerAccessor) (Object) existing).chaosrework$isGuardianKilled()) {
                return fail("not_finished");
            }
            existing.removeEntity();
        }

        Arena.restore(level, origin);
        restoreChaosCrystal(level, origin);
        GuardianFightManager manager = new GuardianFightManager(origin);
        WorldEntityHandler.addWorldEntity(level, manager);
        if (skipWait) manager.respawnState = GuardianSpawnState.PREPARING_TO_SUMMON_PILLARS;
        ((GuardianFightManagerAccessor) (Object) manager).chaosrework$setRespawnStateTicks(0);
        ChaosRework.LOGGER.info("[Chaos Guardian Rework] Réapparition du Gardien lancée sur l'île en {}", origin.toShortString());
        return new Result(true, Component.translatable(skipWait ? "respawn.chaosrework.started" : "respawn.chaosrework.waiting", origin.toShortString()));
    }

    private static Result fail(String reason, Object... args) {
        return new Result(false, Component.translatable("respawn.chaosrework." + reason, args));
    }

    /** Remet le cristal du chaos au centre (s'il a été cassé) et efface sa marque « vaincu ». */
    private static void restoreChaosCrystal(ServerLevel level, BlockPos origin) {
        BlockEntity tile = level.getBlockEntity(origin);
        if (!(tile instanceof TileChaosCrystal)) {
            level.setBlock(origin, DEContent.CHAOS_CRYSTAL.get().defaultBlockState(), 3);
            tile = level.getBlockEntity(origin);
            if (tile instanceof TileChaosCrystal crystal) crystal.onValidPlacement();
        }
        if (tile instanceof TileChaosCrystal crystal) crystal.guardianDefeated.set(false);
    }
}
