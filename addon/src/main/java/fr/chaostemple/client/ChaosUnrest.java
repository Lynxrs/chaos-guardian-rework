package fr.chaostemple.client;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/** Éclairs qui courent sur le Gardien et braises qui s'en échappent. Purement visuel. */
final class ChaosUnrest {
    private static final int ARCS = 9, STEPS = 7, EMBERS_PER_TICK = 5;
    private static final Map<GuardianStage, DustParticleOptions[]> EMBERS = new EnumMap<>(GuardianStage.class);

    private final Points points = new Points();
    private int lastTick = Integer.MIN_VALUE;

    /** Ne garde que le premier sommet de chaque face : l'indice désigne toujours le même endroit du corps. */
    private static final class Points implements VertexConsumer {
        private float[] at = new float[12288];
        private int seen, count;

        void clear() { seen = count = 0; }

        void get(int i, Vector3f out) { out.set(at[i * 3], at[i * 3 + 1], at[i * 3 + 2]); }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (seen++ % 4 != 0) return this;
            if (count * 3 + 3 > at.length) at = Arrays.copyOf(at, at.length * 2);
            at[count * 3] = x;
            at[count * 3 + 1] = y;
            at[count++ * 3 + 2] = z;
            return this;
        }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }

    void render(DraconicGuardianEntity guardian, float age, GuardianStage stage, float burst, Consumer<VertexConsumer> trace, PoseStack pose, MultiBufferSource buffers) {
        points.clear();
        trace.accept(points);
        if (points.count == 0) return;
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        for (int i = 0; i < ARCS + Mth.floor(burst * 14); i++) arc(RandomSource.create(Mth.floor((age + i * 1.3F) / 2.7F) * 7919L + i * 104729L), stage, pose.last().pose(), out);
        if (guardian.tickCount != lastTick && !Minecraft.getInstance().isPaused()) {
            lastTick = guardian.tickCount;
            embers(guardian, stage, EMBERS_PER_TICK + Mth.floor(burst * 30));
        }
    }

    private void arc(RandomSource random, GuardianStage stage, Matrix4f matrix, VertexConsumer out) {
        if (random.nextFloat() < 0.35F) return;
        Vector3f from = new Vector3f(), to = new Vector3f();
        points.get(random.nextInt(points.count), from);
        boolean found = false;
        for (int t = 0; t < 40 && !found; t++) {
            points.get(random.nextInt(points.count), to);
            float d = from.distance(to);
            found = d > 3.5F && d < 10;
        }
        if (!found) return;
        int halo = random.nextFloat() < 0.3F ? stage.arc2 : stage.arc;
        Vector3f last = new Vector3f(from), next = new Vector3f();
        for (int i = 1; i <= STEPS; i++) {
            from.lerp(to, i / (float) STEPS, next);
            if (i < STEPS) next.add(jitter(random, 1.5F), jitter(random, 1.5F), jitter(random, 1.5F));
            bolt(matrix, out, last, next, 0.07F, halo);
            bolt(matrix, out, last, next, 0.025F, stage.core);
            if (random.nextFloat() < 0.18F) bolt(matrix, out, next, new Vector3f(next).add(jitter(random, 3), jitter(random, 3), jitter(random, 3)), 0.04F, halo);
            last.set(next);
        }
    }

    private static float jitter(RandomSource random, float size) {
        return (random.nextFloat() - 0.5F) * size;
    }

    /** Segment à section carrée, visible de tous les côtés. */
    private static void bolt(Matrix4f m, VertexConsumer out, Vector3f a, Vector3f b, float r, int colour) {
        Vector3f along = new Vector3f(b).sub(a);
        if (along.lengthSquared() < 1.0E-5F) return;
        Vector3f u = new Vector3f(along).cross(Math.abs(along.y) > Math.abs(along.x) ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize(r);
        Vector3f v = new Vector3f(along).cross(u).normalize(r);
        for (int i = 0; i < 4; i++) {
            float p = i == 0 || i == 3 ? 1 : -1, q = i < 2 ? 1 : -1, p2 = i == 3 || i == 2 ? 1 : -1, q2 = i == 0 || i == 3 ? 1 : -1;
            float x1 = u.x * p + v.x * q, y1 = u.y * p + v.y * q, z1 = u.z * p + v.z * q, x2 = u.x * p2 + v.x * q2, y2 = u.y * p2 + v.y * q2, z2 = u.z * p2 + v.z * q2;
            corner(m, out, a, x1, y1, z1, colour);
            corner(m, out, b, x1, y1, z1, colour);
            corner(m, out, b, x2, y2, z2, colour);
            corner(m, out, a, x2, y2, z2, colour);
        }
    }

    private static void corner(Matrix4f m, VertexConsumer out, Vector3f at, float x, float y, float z, int colour) {
        out.addVertex(m, at.x + x, at.y + y, at.z + z).setColor(colour);
    }

    private void embers(DraconicGuardianEntity guardian, GuardianStage stage, int count) {
        DustParticleOptions[] dust = EMBERS.computeIfAbsent(stage, s -> new DustParticleOptions[]{dust(s.arc, 1.6F), dust(s.arc2, 1.1F)});
        RandomSource random = guardian.level().random;
        Vector3f at = new Vector3f();
        for (int i = 0; i < count; i++) {
            points.get(random.nextInt(points.count), at);
            guardian.level().addParticle(dust[random.nextInt(2)], true, guardian.getX() + at.x, guardian.getY() + at.y, guardian.getZ() + at.z, 0, 0.05, 0);
        }
    }

    private static DustParticleOptions dust(int colour, float size) {
        return new DustParticleOptions(new Vector3f((colour >> 16 & 255) / 255F, (colour >> 8 & 255) / 255F, (colour & 255) / 255F), size);
    }
}
