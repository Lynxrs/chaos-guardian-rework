package com.chaosrework;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/** Dessin des formes lumineuses (voir Effect), côté client seulement. */
final class EffectRenderer {
    /** Décollement du sol, pour que les zones ne scintillent pas dans les blocs. */
    private static final double LIFT = 0.08;
    /** Même valeur que la tête du Gardien dans DE (LaserBeamPhase). */
    private static final double HEAD_OFFSET = 7;
    private static final int BANDS = 6;

    private static final Map<Integer, Live> LIVE = new HashMap<>();
    private static int time;

    private record Live(Effect effect, int start, int born) {}

    private EffectRenderer() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.isPaused()) return;
            time++;
            LIVE.values().removeIf(l -> time - l.start > l.effect.duration());
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> LIVE.clear());
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, EffectRenderer::render);
    }

    static void accept(Effect e) {
        if (e.duration() <= 0) {
            LIVE.remove(e.id());
            return;
        }
        Live old = LIVE.get(e.id());
        LIVE.put(e.id(), new Live(e, time, old == null ? time : old.born));
    }

    private static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || LIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Painter g = new Painter(buffers.getBuffer(Shapes.TYPE), event.getPoseStack().last().pose(), cam, level);
        for (Live l : LIVE.values()) {
            Effect e = l.effect;
            float age = time - l.start + partial;
            float progress = Mth.clamp(age / e.duration(), 0, 1);
            float fade = Math.min(1, (time - l.born + partial) / 3f) * Math.min(1, (e.duration() - age + 1) / 3f);
            g.color(e.color(), Mth.clamp(fade, 0, 1));
            switch (e.kind()) {
                case ZONE -> g.zone(e, Mth.lerp(progress, e.p()[3], e.p()[4]));
                case RING -> g.ring(e.a(), Mth.lerp(progress, e.p()[0], e.p()[1]), e.p()[2]);
                case COLUMN -> g.column(e.a(), Mth.lerp(progress, e.p()[0], e.p()[1]), e.p()[2]);
                case BEAM -> g.beam(end(level, e.from(), e.a(), partial, true), end(level, e.to(), e.b(), partial, false), Mth.lerp(progress, e.p()[0], e.p()[1]));
                case ARM -> g.arm(e.a(), e.p()[0] + e.p()[1] * age, e.p()[2], e.p()[3], e.p()[4], e.p()[5]);
                case CURTAIN -> g.curtain(e.a(), e.b(), e.p()[0], e.p()[1], age);
                case SPHERE -> g.sphere(e.a(), Mth.lerp(progress, e.p()[0], e.p()[1]));
            }
        }
        buffers.endBatch(Shapes.TYPE);
    }

    /** Extrémité d'un faisceau : l'entité si le client la connaît, sinon la position envoyée par le serveur. */
    private static Vec3 end(ClientLevel level, int id, Vec3 fallback, float partial, boolean head) {
        Entity entity = id == 0 ? null : level.getEntity(id);
        if (entity == null) return fallback;
        Vec3 pos = entity.getPosition(partial);
        if (!(entity instanceof DraconicGuardianEntity)) return pos.add(0, entity.getBbHeight() / 2, 0);
        if (!head) return pos.add(0, 2, 0);
        double angle = Math.toRadians(entity.getViewYRot(partial) - 90);
        return pos.add(Math.cos(angle) * HEAD_OFFSET, 0, Math.sin(angle) * HEAD_OFFSET);
    }

    /** Comme RenderType.debugQuads, mais sans écrire la profondeur : les formes se superposent au lieu de se masquer entre elles. */
    private static final class Shapes extends RenderStateShard {
        static final RenderType TYPE = RenderType.create("chaosrework_effects", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 65536, false, true,
                RenderType.CompositeState.builder().setShaderState(POSITION_COLOR_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));

        private Shapes() {
            super("chaosrework_effects", () -> {}, () -> {});
        }
    }

    /** Quadrilatères colorés, positions relatives à la caméra. */
    private static final class Painter {
        private final VertexConsumer out;
        private final Matrix4f pose;
        private final Vec3 cam;
        private final ClientLevel level;
        private int rgb;
        private float alpha;

        Painter(VertexConsumer out, Matrix4f pose, Vec3 cam, ClientLevel level) {
            this.out = out;
            this.pose = pose;
            this.cam = cam;
            this.level = level;
        }

        void color(int argb, float alpha) {
            this.rgb = argb & 0xFFFFFF;
            this.alpha = alpha;
        }

        private int argb(int rgb, double a) {
            return (Mth.clamp((int) (a * alpha * 255), 0, 255) << 24) | rgb;
        }

        private void vertex(Vec3 p, int color) {
            out.addVertex(pose, (float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z)).setColor(color);
        }

        /** Dégradé de ab à cd, en bandes unies : les shaders d'Iris n'interpolent pas la couleur dans un quadrilatère. */
        private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ab, int cd) {
            int bands = ab == cd ? 1 : BANDS;
            for (int i = 0; i < bands; i++) {
                double t0 = (double) i / bands, t1 = (i + 1.0) / bands;
                int color = FastColor.ARGB32.lerp((float) (i + 0.5) / bands, ab, cd);
                vertex(a.lerp(d, t0), color);
                vertex(b.lerp(c, t0), color);
                vertex(b.lerp(c, t1), color);
                vertex(a.lerp(d, t1), color);
            }
        }

        /** Hauteur du sol, ou fallback au-dessus du vide et des chunks non chargés. */
        private double ground(double x, double z, double fallback) {
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            return y <= level.getMinBuildHeight() + 1 ? fallback : y;
        }

        /** Hauteur du sol si elle est à moins de climb de base, sinon base : la zone passe au travers d'une tour au lieu d'y monter. */
        private double ground(double x, double z, double base, double climb) {
            double y = ground(x, z, base);
            return Math.abs(y - base) > climb ? base : y;
        }

        /** Muret lumineux entre deux points au sol : trait plein en bas, dégradé vers le haut. */
        private void wall(double x0, double y0, double z0, double x1, double y1, double z1, double height, double strength) {
            Vec3 a = new Vec3(x0, y0, z0), b = new Vec3(x1, y1, z1);
            double line = Math.min(0.25, height / 2);
            quad(a, b, b.add(0, line, 0), a.add(0, line, 0), argb(0xFFFFFF, strength), argb(rgb, strength));
            quad(a.add(0, line, 0), b.add(0, line, 0), b.add(0, height, 0), a.add(0, height, 0), argb(rgb, 0.75 * strength), argb(rgb, 0));
        }

        void ring(Vec3 c, double radius, double height) {
            arc(c, radius, 0, Math.PI, height, true, Double.MAX_VALUE);
        }

        private void arc(Vec3 c, double radius, double direction, double half, double height, boolean terrain, double climb) {
            int n = Mth.clamp((int) (radius * half * 2 / 1.2), 12, 220);
            double px = 0, py = 0, pz = 0;
            for (int i = 0; i <= n; i++) {
                double angle = direction - half + 2 * half * i / n;
                double x = c.x + Math.cos(angle) * radius, z = c.z + Math.sin(angle) * radius;
                double y = (terrain ? ground(x, z, c.y, climb) : c.y) + LIFT;
                if (i > 0) {
                    wall(px, py, pz, x, y, z, height, 1);
                    // Bande au sol, visible d'en haut.
                    double in = Math.max(0, radius - 0.5) / Math.max(0.01, radius);
                    quad(new Vec3(px, py, pz), new Vec3(x, y, z), new Vec3(c.x + (x - c.x) * in, y, c.z + (z - c.z) * in),
                            new Vec3(c.x + (px - c.x) * in, py, c.z + (pz - c.z) * in), argb(rgb, 0.95), argb(rgb, 0.5));
                }
                px = x;
                py = y;
                pz = z;
            }
        }

        void zone(Effect e, double fill) {
            Vec3 c = e.a();
            double radius = e.p()[0], direction = e.p()[1], half = e.p()[2];
            double climb = e.p().length > 5 ? e.p()[5] : Double.MAX_VALUE;
            boolean full = half >= Math.PI - 1e-3;
            int r = Mth.ceil(radius);
            int bx = Mth.floor(c.x), bz = Mth.floor(c.z);
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    double x = bx + dx, z = bz + dz;
                    double ox = x + 0.5 - c.x, oz = z + 0.5 - c.z;
                    double d = Math.sqrt(ox * ox + oz * oz);
                    if (d > radius) continue;
                    if (!full && Math.abs(Mth.wrapDegrees(Math.toDegrees(Math.atan2(oz, ox) - direction))) > Math.toDegrees(half)) continue;
                    double y = (e.terrain() ? ground(x, z, c.y, climb) : c.y) + LIFT;
                    int color = argb(rgb, d <= radius * fill ? 0.55 : 0.22);
                    quad(new Vec3(x, y, z), new Vec3(x, y, z + 1), new Vec3(x + 1, y, z + 1), new Vec3(x + 1, y, z), color, color);
                }
            }
            arc(c, radius, direction, half, 1.6, e.terrain(), climb);
        }

        void column(Vec3 base, double width, double height) {
            Vec3 side = new Vec3(cam.z - base.z, 0, base.x - cam.x);
            side = side.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : side.normalize();
            Vec3 top = base.add(0, height, 0);
            for (int layer = 0; layer < 2; layer++) {
                Vec3 s = side.scale(width * (layer == 0 ? 0.5 : 0.18));
                int color = layer == 0 ? rgb : 0xFFFFFF;
                quad(base.subtract(s), base.add(s), top.add(s), top.subtract(s), argb(color, layer == 0 ? 0.6 : 0.9), argb(color, 0));
            }
        }

        void beam(Vec3 a, Vec3 b, double width) {
            Vec3 dir = b.subtract(a);
            Vec3 mid = a.add(dir.scale(Mth.clamp(cam.subtract(a).dot(dir) / Math.max(1e-6, dir.lengthSqr()), 0, 1)));
            Vec3 side = dir.cross(cam.subtract(mid));
            if (side.lengthSqr() < 1e-6) return;
            side = side.normalize();
            // Largeur minimale à l'écran : un faisceau fin reste visible de loin.
            double shown = Math.max(width, cam.distanceTo(mid) * 0.006);
            double[] widths = {1, 0.55, 0.22};
            double[] alphas = {0.3, 0.6, 0.95};
            for (int i = 0; i < 3; i++) {
                Vec3 s = side.scale(shown * widths[i]);
                int color = argb(i == 2 ? 0xFFFFFF : rgb, alphas[i]);
                quad(a.subtract(s), a.add(s), b.add(s), b.subtract(s), color, color);
            }
        }

        void arm(Vec3 c, double angle, double start, double length, double height, double wallStep) {
            double cos = Math.cos(angle), sin = Math.sin(angle);
            double previous = Double.NaN, px = 0, py = 0, pz = 0;
            for (double r = start; r <= length; r++) {
                double x = c.x + cos * r, z = c.z + sin * r;
                double y = ground(x, z, Double.NaN);
                if (Double.isNaN(y)) {
                    previous = Double.NaN;
                    continue;
                }
                if (y > previous + wallStep) return;
                if (!Double.isNaN(previous)) {
                    double top = Math.max(y, py) + LIFT;
                    wall(px, top, pz, x, top, z, height, 1);
                    Vec3 s = new Vec3(-sin * 0.6, 0, cos * 0.6);
                    Vec3 a = new Vec3(px, top, pz), b = new Vec3(x, top, z);
                    int color = argb(rgb, 0.7);
                    quad(a.subtract(s), a.add(s), b.add(s), b.subtract(s), color, color);
                }
                previous = y;
                px = x;
                py = y;
                pz = z;
            }
        }

        void curtain(Vec3 a, Vec3 b, double height, double strength, float age) {
            Vec3 delta = new Vec3(b.x - a.x, 0, b.z - a.z);
            int n = Math.max(1, (int) (delta.length() / 1.5));
            for (int i = 0; i < n; i++) {
                double x0 = a.x + delta.x * i / n, z0 = a.z + delta.z * i / n;
                double x1 = a.x + delta.x * (i + 1) / n, z1 = a.z + delta.z * (i + 1) / n;
                double y0 = ground(x0, z0, Double.NaN), y1 = ground(x1, z1, Double.NaN);
                if (Double.isNaN(y0) || Double.isNaN(y1)) continue;
                double y = Math.min(y0, y1) + LIFT;
                double pulse = strength * (0.75 + 0.25 * Math.sin(age * 0.6 + i * 0.9));
                wall(x0, y, z0, x1, y, z1, height, pulse);
                Vec3 low = new Vec3(x0, y + height, z0), high = new Vec3(x1, y + height, z1);
                quad(low, high, high.add(0, 0.2, 0), low.add(0, 0.2, 0), argb(rgb, pulse), argb(0xFFFFFF, pulse));
            }
        }

        void sphere(Vec3 c, double radius) {
            shell(c, radius, rgb, 0.3);
            shell(c, radius * 0.6, rgb, 0.4);
            shell(c, radius * 0.3, 0xFFFFFF, 0.85);
        }

        private void shell(Vec3 c, double radius, int color, double strength) {
            int rows = 10, columns = 20;
            int shade = argb(color, strength);
            for (int i = 0; i < rows; i++) {
                double t0 = Math.PI * i / rows, t1 = Math.PI * (i + 1) / rows;
                for (int j = 0; j < columns; j++) {
                    double f0 = Math.PI * 2 * j / columns, f1 = Math.PI * 2 * (j + 1) / columns;
                    quad(point(c, radius, t0, f0), point(c, radius, t0, f1), point(c, radius, t1, f1), point(c, radius, t1, f0), shade, shade);
                }
            }
        }

        private static Vec3 point(Vec3 c, double r, double theta, double phi) {
            return c.add(r * Math.sin(theta) * Math.cos(phi), r * Math.cos(theta), r * Math.sin(theta) * Math.sin(phi));
        }
    }
}
