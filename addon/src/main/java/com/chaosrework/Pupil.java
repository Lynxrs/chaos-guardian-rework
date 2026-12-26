package com.chaosrework;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * L'oeil qui s'ouvre pour laisser sortir le Gardien. Les dalles ne disparaissent que sur l'écran du joueur : dans le monde, elles n'ont pas bougé.
 * Une coupure, un départ ou un arrêt du jeu ne peut donc jamais laisser l'arène trouée.
 */
final class Pupil {
    private static final int RADIUS = 10, DEPTH = 3, FALL = 16;
    /** Ouverture puis fermeture : premier tick et durée. */
    private static final double OPEN = 10, OPENS = 70, CLOSE = 458, CLOSES = 44;
    /** Le noir au fond du trou, sous la cour. */
    static final double FLOOR = -2.6;

    private record Slab(int x, int z, double open, double close) {}

    private static final List<Slab> SLABS = new ArrayList<>();

    static {
        for (int x = -RADIUS; x <= RADIUS; x++) for (int z = -RADIUS; z <= RADIUS; z++) {
            if (Math.hypot(x, z) > RADIUS + 0.01) continue;
            double k = 0; // quand la pupille, de plus en plus large, atteint cette case
            while (k < 1 && Math.hypot(x / (0.7 + 9.7 * k), z / (9.6 + 0.8 * k)) > 1) k += 0.02;
            SLABS.add(new Slab(x, z, OPEN + OPENS * unsoft(k), CLOSE + CLOSES * unsoft(1 - k)));
        }
    }

    private static final Map<BlockPos, BlockState> HIDDEN = new HashMap<>();
    /** Lumière de chaque dalle avant que l'oeil ne s'ouvre : elle la garde en tombant, au lieu de devenir toute noire. */
    private static final Map<BlockPos, Integer> LIGHT = new HashMap<>();

    private Pupil() {}

    /** Le contraire de l'accélération douce : à quel moment elle atteint cette valeur. */
    private static double unsoft(double y) {
        return 0.5 - Math.sin(Math.asin(1 - 2 * Mth.clamp(y, 0, 1)) / 3);
    }

    /** @param court milieu de la cour, au niveau du sol ; nul s'il n'y a plus de scène */
    static void tick(ClientLevel level, Vec3 court, double age) {
        if (court == null) {
            if (!HIDDEN.isEmpty()) for (BlockPos p : List.copyOf(HIDDEN.keySet())) restore(level, p);
            LIGHT.clear();
            return;
        }
        BlockPos middle = BlockPos.containing(court.x, court.y - 0.5, court.z);
        if (LIGHT.isEmpty() && level.hasChunkAt(middle)) for (Slab s : SLABS) {
            BlockPos p = middle.offset(s.x, 0, s.z);
            int around = LevelRenderer.getLightColor(level, p.above());
            LIGHT.put(p, LightTexture.pack(Math.max(LightTexture.block(around), level.getBlockState(p).getLightEmission(level, p)), LightTexture.sky(around)));
        }
        for (Slab s : SLABS) for (int d = 0; d < DEPTH; d++) {
            BlockPos p = middle.offset(s.x, -d, s.z);
            if (age >= s.open && age < s.close) hide(level, p, d == 0);
            else restore(level, p);
        }
    }

    /** En haut, un bloc invisible mais solide : personne ne tombe dans un trou que le serveur ne connaît pas. */
    private static void hide(ClientLevel level, BlockPos p, boolean lid) {
        BlockState now = level.getBlockState(p), wanted = (lid ? Blocks.BARRIER : Blocks.AIR).defaultBlockState();
        if (now == wanted || !level.hasChunkAt(p)) return;
        HIDDEN.put(p, now);
        level.setBlock(p, wanted, 2 | 16);
    }

    private static void restore(ClientLevel level, BlockPos p) {
        BlockState was = HIDDEN.remove(p);
        if (was == null) return;
        BlockState now = level.getBlockState(p);
        if (now.is(Blocks.BARRIER) || now.isAir()) level.setBlock(p, was, 2 | 16);
    }

    static void forget() {
        HIDDEN.clear();
        LIGHT.clear();
    }

    /** Les dalles qui basculent dans le trou, puis remontent à leur place : ce sont les vrais blocs. */
    static void render(ClientLevel level, PoseStack pose, MultiBufferSource buffers, Vec3 cam, Vec3 court, double age) {
        BlockPos middle = BlockPos.containing(court.x, court.y - 0.5, court.z);
        int floor = LevelRenderer.getLightColor(level, middle.above());
        for (Slab s : SLABS) {
            double away = age < s.close - 20 ? age - s.open : s.close - age;
            if (away <= 0 || away >= FALL) continue;
            double up = 0.9 * Math.sin(Math.min(1, away / 5) * Math.PI), drop = away < 5 ? 0 : 0.05 * (away - 5) * (away - 5), pull = away < 5 ? 0 : (away - 5) * 0.035;
            if (drop > 5) continue;
            BlockPos p = middle.offset(s.x, 0, s.z);
            BlockState state = HIDDEN.get(p);
            if (state == null || state.getRenderShape() != RenderShape.MODEL) continue;
            double seed = s.x * 31 + s.z;
            pose.pushPose();
            pose.translate(court.x + s.x * (1 - pull) - cam.x, court.y - 0.5 + up - drop - cam.y, court.z + s.z * (1 - pull) - cam.z);
            pose.mulPose(Axis.YP.rotation((float) (away * 0.36 * (hash(seed) - 0.5))));
            pose.mulPose(Axis.XP.rotation((float) (away * 0.48 * (hash(seed + 9) - 0.5))));
            pose.scale(0.97F, 0.97F, 0.97F);
            pose.translate(-0.5, -0.5, -0.5);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffers, LIGHT.getOrDefault(p, floor), OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    private static double hash(double n) {
        double x = Math.sin(n * 127.1 + 11.7) * 43758.5453;
        return x - Math.floor(x);
    }
}
