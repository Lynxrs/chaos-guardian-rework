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

    private static final Map<Integer, Live> LIVE = new HashMap<>();
    private static int time;
    private static ClientLevel world;

    private record Live(Effect effect, int start, int born) {}

    private EffectRenderer() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != world) { // autre dimension : rien de ce qui se passait là-bas ne doit la toucher
                world = mc.level;
                LIVE.clear();
                Pupil.forget();
            }
            if (mc.level == null || mc.isPaused()) return;
            time++;
            LIVE.values().removeIf(l -> time - l.start > l.effect.duration());
            Live eye = LIVE.values().stream().filter(l -> l.effect.kind() == Effect.Kind.ABYSS).findFirst().orElse(null);
            Pupil.tick(mc.level, eye == null ? null : eye.effect.a(), eye == null ? 0 : time - eye.start + eye.effect.p()[0]);
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            LIVE.clear();
            Pupil.forget();
        });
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
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            for (Live l : LIVE.values()) if (l.effect.kind() == Effect.Kind.ABYSS)
                Pupil.render(level, event.getPoseStack(), mc.renderBuffers().bufferSource(), event.getCamera().getPosition(), l.effect.a(), time - l.start + l.effect.p()[0] + event.getPartialTick().getGameTimeDeltaPartialTick(false));
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        java.util.List<com.brandon3055.draconicevolution.entity.guardian.GuardianProjectileEntity> balls = new java.util.ArrayList<>();
        for (Entity e : level.entitiesForRendering()) if (e instanceof com.brandon3055.draconicevolution.entity.guardian.GuardianProjectileEntity ball) balls.add(ball);
        if (LIVE.isEmpty() && balls.isEmpty()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Painter g = new Painter(buffers.getBuffer(Shapes.TYPE), event.getPoseStack().last().pose(), cam, level);
        for (var ball : balls) { // les boules de feu : même dessin que les autres attaques, au lieu de l'image plate d'origine
            Vec3 at = ball.getPosition(partial), v = ball.getDeltaMovement();
            double speed = v.length();
            Vec3 back = speed < 1e-3 ? new Vec3(0, 1, 0) : v.scale(-1 / speed);
            g.comet(at.x, at.y + ball.getBbHeight() / 2, at.z, back.x, back.y, back.z, 1.45, Effect.ORANGE & 0xFFFFFF, Effect.MAGENTA & 0xFFFFFF, ball.tickCount + partial + (ball.getId() & 31) * 0.6, 1);
        }
        for (Live l : LIVE.values()) {
            Effect e = l.effect;
            float[] p = e.p();
            Vec3 a = e.a(), b = e.b();
            double age = time - l.born + partial, since = time - l.start + partial, k = Mth.clamp(since / e.duration(), 0, 1);
            double in = switch (e.kind()) {
                case BLAST, SLASH, METEOR, BEAM, SKID, FLARE, SCYTHE, CHAIN, SNAP, NOVA -> 1;
                default -> Math.min(1, age / 3);
            };
            double alpha = Mth.clamp(in * Math.min(1, (e.duration() - since + 1) / 3), 0, 1);
            int rgb = e.color() & 0xFFFFFF;
            switch (e.kind()) {
                case ZONE -> g.zone(a.x, a.y, a.z, p[0], p[1], p[2], Mth.lerp(k, p[3], p[4]), e.terrain() ? p[5] : -1, rgb, age, alpha);
                case GATHER -> g.gather(a.x, a.y, a.z, Mth.lerp(k, p[0], p[1]), p[0], rgb, age, alpha);
                case WAVE -> g.wave(a.x, a.y, a.z, Mth.lerp(k, p[0], p[1]), 1, rgb, age, alpha);
                case COLUMN -> g.column(a.x, a.y, a.z, Mth.lerp(k, p[0], p[1]), p[2], rgb, age, alpha);
                case SIGHT, BEAM -> {
                    Vec3 from = end(level, e.from(), a, partial, true), to = end(level, e.to(), b, partial, false);
                    double w = Mth.lerp(k, p[0], p[1]);
                    if (e.kind() == Effect.Kind.SIGHT) g.sight(from.x, from.y, from.z, to.x, to.y, to.z, w, rgb, age, alpha);
                    else g.beam(from.x, from.y, from.z, to.x, to.y, to.z, w, rgb, age, alpha);
                }
                case TRACK -> g.track(a.x, a.y, a.z, p[0], p[1], p[2], k, rgb, age, alpha);
                case SCYTHE -> {
                    Vec3 mouth = end(level, e.from(), b, partial, true);
                    g.scythe(mouth.x, mouth.y, mouth.z, a.x, a.y, a.z, p[0], p[1], p[2], since, p[3], p[4], rgb, age, alpha);
                }
                case CURTAIN -> g.curtain(a.x, a.z, b.x + p[2] * k, b.z + p[3] * k, a.y, p[0], p[1], p[1] > 0.6 ? 1 : Math.min(1, k * 1.12), rgb, age, alpha);
                case STORM -> g.storm(a.x, a.y, a.z, p[0], Math.min(1, age / 24), rgb, age, Mth.clamp((e.duration() - since) / 20, 0, 1));
                case BLAST -> g.blast(a.x, a.y, a.z, p[0], k, rgb, age, alpha);
                case RIFT -> g.rift(a.x, a.y, a.z, p[0] * (0.4 + 0.6 * Math.min(1, age / 10)), p[1], k, rgb, age, alpha);
                case ORB -> {
                    Vec3 at = end(level, e.from(), a, partial, true);
                    g.orb(at.x, at.y, at.z, Mth.lerp(k, p[0], p[1]), k, rgb, age, alpha);
                }
                case BREATH -> {
                    Vec3 at = end(level, e.from(), a, partial, true);
                    g.breath(a.x, a.y, a.z, at.x, at.y, at.z, p[0], p[1], p[2], p[3], rgb, age, alpha);
                }
                case SLASH -> g.slash(a.x, a.y, a.z, p[0], p[1], p[2], rgb, age, alpha);
                case METEOR -> g.meteor(a.x, a.y, a.z, b.x, b.y, b.z, k, p[0], rgb, age, 1);
                case CHAIN -> {
                    Vec3 to = level.getEntity(e.to()) instanceof DraconicGuardianEntity guardian ? guardian.getPosition(partial).add(new Vec3(fr.chaostemple.guardian.GuardianHitboxes.shackle(guardian, partial, (int) p[2]))) : b;
                    g.chain(a.x, a.y, a.z, to.x, to.y, to.z, p[0], p[1], Math.min(1, age / 9), rgb, age, alpha);
                }
                case SNAP -> g.snap(a.x, a.y, a.z, b.x, b.y, b.z, p[0], k, rgb, age, alpha);
                case LANE -> g.lane(a.x, a.y, a.z, p[0], p[1], p[2], k, rgb, age, alpha);
                case SKID -> g.skid(a.x, a.y, a.z, p[0], p[1], p[2], k, rgb, age, alpha);
                case TORRENT -> {
                    Vec3 from = end(level, e.from(), a, partial, true), to = end(level, e.to(), b, partial, false);
                    double q = Math.min(1, since / 2);
                    // Il s'écrase juste devant celui qu'il touche : sinon, on ne verrait plus rien d'autre.
                    if (e.to() != 0) {
                        Vec3 way = to.subtract(from);
                        boolean me = mc.player != null && mc.player.getId() == e.to() && mc.options.getCameraType().isFirstPerson();
                        to = to.subtract(way.normalize().scale(Math.min(way.length() * 0.5, me ? 4.5 : 1.2)));
                    }
                    g.torrent(from.x, from.y, from.z, to.x, to.y, to.z, Mth.lerp(q, p[0], p[1]), Mth.lerp(q, p[2], p[3]), p[4] > 0, rgb, Effect.MAGENTA & 0xFFFFFF, age, alpha);
                }
                case BALL -> {
                    Vec3 at = level.getEntity(e.to()) instanceof DraconicGuardianEntity guardian ? guardian.getPosition(partial) : a;
                    at = p[2] > 0 ? heart(level, e.to(), at, partial) : cradle(level, e.to(), at, partial, since, e.duration() - 44);
                    g.ball(at.x, at.y, at.z, p[0], p[1], k, rgb, (int) p[3], age, Math.min(1, age / 3));
                }
                case NOVA -> g.nova(a.x, a.y, a.z, b.y, p[0], since, rgb, Effect.MAGENTA & 0xFFFFFF, alpha);
                case SIPHON -> {
                    Vec3 at = level.getEntity(e.to()) instanceof DraconicGuardianEntity guardian ? guardian.getPosition(partial) : a.add(0, 14, 0);
                    at = p[1] > 0 ? heart(level, e.to(), at, partial) : cradle(level, e.to(), at, partial, since, e.duration() - 44);
                    g.siphon(at.x, at.y, at.z, a.y, p[0], k, rgb, age, alpha);
                }
                case HEART, FLARE -> {
                    Vec3 at = level.getEntity(e.to()) instanceof DraconicGuardianEntity guardian ? guardian.getPosition(partial).add(new Vec3(fr.chaostemple.guardian.GuardianHitboxes.heart(guardian, partial, e.kind() == Effect.Kind.HEART))) : a;
                    if (e.kind() == Effect.Kind.FLARE && level.getEntity(e.to()) instanceof DraconicGuardianEntity guardian && fr.chaostemple.guardian.Entrance.time(guardian, partial) >= 0) at = heart(level, e.to(), at, partial);
                    if (e.kind() == Effect.Kind.HEART) g.orb(at.x, at.y, at.z, Mth.lerp(k, p[0], p[1]), k, rgb, age, alpha);
                    else g.flare(at.x, at.y, at.z, p[0], k, rgb, age, alpha);
                }
                case CRACKS -> g.cracks(a.x, a.y, a.z, p[0], k, rgb, age, alpha);
                case SKY -> sky(g, a, b, p[0], p[1], since + p[2], mc.player == null ? b : mc.player.getPosition(partial), rgb, Math.min(1, (e.duration() - since + 1) / 3));
                case ABYSS -> {
                    double t = since + p[0];
                    if (t >= 6 && t < 506) g.abyss(a.x, a.y + Pupil.FLOOR, a.z, 10.7, soft((t - 16) / 60) * (1 - soft((t - 456) / 40)), rgb, Effect.MAGENTA & 0xFFFFFF, t - 6, 1);
                }
            }
        }
        buffers.endBatch(Shapes.TYPE);
    }

    private static double soft(double x) {
        return fr.chaostemple.guardian.Entrance.soft(x);
    }

    /** Le ciel se brise : les rayons des cristaux, la voûte et son gouffre, puis l'oeil géant qui cherche le joueur. */
    private static void sky(Painter g, Vec3 sky, Vec3 court, double lx, double lz, double t, Vec3 me, int rgb, double alpha) {
        for (int k = 0; k < 14; k++) {
            int tower = k * 5 % 14, color = (k % 2 == 1 ? Effect.MAGENTA : Effect.VIOLET) & 0xFFFFFF;
            double x = court.x + (int) (Math.sin(tower * 0.45) * 90), y = court.y + 27.2, z = court.z + (int) (Math.cos(tower * 0.45) * 90);
            double from = Math.round(fr.chaostemple.fx.Fx.skyHit(k)) - 3, r = fr.chaostemple.fx.Fx.skyHitR(k), f = k * 2.39996;
            if (t >= from && t < 277) {
                double in = soft((t - 176) / 30), px = Mth.lerp(in, Math.cos(f) * r, Math.cos(f) * 1.5), py = Mth.lerp(in, -r * r / 220, 0), pz = Mth.lerp(in, Math.sin(f) * r, Math.sin(f) * 1.5);
                g.beam(x, y, z, sky.x + px, sky.y + py, sky.z + pz, Mth.lerp((t - from) / (277 - from), 0.55, 0.3), color, t - from, Math.min(1, (278 - t) / 3) * alpha);
            }
            double back = 534 + k;
            if (t >= back && t < 584) { // ils recollent les morceaux
                double w = 22 * (1 - soft((t - 544) / 38)) + 0.5, h = f + (t - 538) * 0.09;
                g.beam(x, y, z, sky.x + Math.cos(h) * w, sky.y - w * w / 220, sky.z + Math.sin(h) * w, Mth.lerp((t - back) / (584 - back), 0.4, 0.12), color, t - back, Math.min(1, (585 - t) / 3) * alpha);
            }
        }
        g.sky(sky.x, sky.y, sky.z, court.y, lx, lz, rgb, 0xE0307A, t, alpha);
        if (t < 278 || t >= 330) return;
        double off = Math.pow(Mth.clamp((t - 321) / 9, 0, 1), 2) * 40, open = 0.03 + 0.97 * soft((t - 282) / 8) * (1 - 0.96 * soft((t - 300) / 3) * (1 - soft((t - 304) / 4))) * (1 - soft((t - 315) / 5));
        double found = soft((t - 305) / 7), dx = me.x - sky.x, dz = me.z - sky.z, l = Math.max(1, Math.hypot(dx, dz));
        g.behind(sky, t, () -> g.gaze(sky.x + lx * off, sky.y - 0.1 + off, sky.z + lz * off, 7.7, open, Mth.lerp(found, Math.sin((t - 288) * 0.16) * 0.9, dx / l * 0.8), Mth.lerp(found, 0.25 * Math.cos(t * 0.1), dz / l * 0.8),
                Mth.lerp(soft((t - 308) / 6), 0.75, 0.06), Effect.GOLD & 0xFFFFFF, t - 278, alpha));
    }

    /** Dans sa poitrine, telle qu'elle est dessinée à cet instant. */
    private static Vec3 heart(ClientLevel level, int id, Vec3 fallback, float partial) {
        return level.getEntity(id) instanceof DraconicGuardianEntity guardian ? fr.chaostemple.guardian.Entrance.heart(guardian, partial) : fallback;
    }

    /** Recroquevillé, il tient la boule au creux de son corps ; puis il s'ouvre (bloom) et elle remonte entre ses ailes. at : ses pieds. */
    private static Vec3 cradle(ClientLevel level, int id, Vec3 at, float partial, double since, double bloom) {
        Vec3 open = at.add(0, fr.chaostemple.fx.Fx.cradle(Math.max(30, since), bloom), 0);
        if (since >= bloom - 2 || !(level.getEntity(id) instanceof DraconicGuardianEntity guardian)) return open;
        return open.lerp(at.add(new Vec3(fr.chaostemple.guardian.GuardianHitboxes.heart(guardian, partial, true))), soft((bloom - 2 - since) / 8));
    }

    /** Extrémité d'un rayon : l'entité si le client la connaît, sinon la position envoyée par le serveur. */
    private static Vec3 end(ClientLevel level, int id, Vec3 fallback, float partial, boolean head) {
        Entity entity = id == 0 ? null : level.getEntity(id);
        if (entity == null) return fallback;
        Vec3 pos = entity.getPosition(partial);
        if (!(entity instanceof DraconicGuardianEntity guardian)) return pos.add(0, entity.getBbHeight() / 2, 0);
        if (!head) return fr.chaostemple.guardian.Entrance.time(guardian, partial) < 0 ? pos.add(0, 3, 0) : fr.chaostemple.guardian.Entrance.aim(guardian, partial);
        return pos.add(new Vec3(fr.chaostemple.guardian.GuardianHitboxes.muzzle(guardian, partial)));
    }

    /** Comme RenderType.debugQuads, mais sans écrire la profondeur : les formes se superposent au lieu de se masquer entre elles. */
    private static final class Shapes extends RenderStateShard {
        static final RenderType TYPE = RenderType.create("betterchaosguardian_effects", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 65536, false, true,
                RenderType.CompositeState.builder().setShaderState(POSITION_COLOR_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));

        private Shapes() {
            super("betterchaosguardian_effects", () -> {}, () -> {});
        }
    }

    /** Branche le dessin (Fx) sur le jeu : la caméra, le relief et le tampon de sommets. */
    private static final class Painter extends fr.chaostemple.fx.Fx {
        private final VertexConsumer out;
        private final Matrix4f pose;
        private final ClientLevel level;
        private fr.chaostemple.fx.SkyHole hole;
        private Vec3 middle;

        /** Ce que dessine what est derrière le ciel : on ne le voit que par le trou. */
        void behind(Vec3 sky, double age, Runnable what) {
            middle = sky;
            hole = new fr.chaostemple.fx.SkyHole(cx - sky.x, cy - sky.y, cz - sky.z, age);
            what.run();
            hole = null;
        }

        @Override
        public void skyVoid(double x, double y, double z, double lx, double lz, int rgb, int beyond, double age, double a) {
            behind(new Vec3(x, y, z), age, () -> super.skyVoid(x, y, z, lx, lz, rgb, beyond, age, a));
        }

        Painter(VertexConsumer out, Matrix4f pose, Vec3 cam, ClientLevel level) {
            this.out = out;
            this.pose = pose;
            this.level = level;
            cx = cam.x;
            cy = cam.y;
            cz = cam.z;
        }

        @Override
        protected void quad(double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, int rgb, double a) {
            int color = Mth.clamp((int) (a * 255), 0, 255) << 24 | rgb;
            if (color >>> 24 == 0) return;
            if (hole != null) {
                double mx = middle.x, my = middle.y, mz = middle.z;
                hole.cut(new double[][]{{x0 - mx, y0 - my, z0 - mz}, {x1 - mx, y1 - my, z1 - mz}, {x2 - mx, y2 - my, z2 - mz}, {x3 - mx, y3 - my, z3 - mz}}, 4, (c, n) -> {
                    for (int k = 1; k + 1 < n; k += 2) for (double[] q : new double[][]{c[0], c[k], c[k + 1], c[Math.min(k + 2, n - 1)]}) vertex(q[0] + mx, q[1] + my, q[2] + mz, color);
                });
                return;
            }
            vertex(x0, y0, z0, color);
            vertex(x1, y1, z1, color);
            vertex(x2, y2, z2, color);
            vertex(x3, y3, z3, color);
        }

        private void vertex(double x, double y, double z, int color) {
            out.addVertex(pose, (float) (x - cx), (float) (y - cy), (float) (z - cz)).setColor(color);
        }

        @Override
        protected double ground(double x, double z, double none) {
            if (level == null) return none;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            return y <= level.getMinBuildHeight() + 1 ? none : fr.chaostemple.arena.Relief.surface(level, x, z, y);
        }

        /** La zone passe au travers d'une tour au lieu d'y monter ; climb négatif : elle flotte, sans suivre le sol. */
        @Override
        protected double near(double x, double z, double base, double climb) {
            if (climb < 0) return base;
            double y = ground(x, z, base);
            if (level != null && y != base) y = fr.chaostemple.arena.Relief.flat(level, x, z, (int) y);
            return Math.abs(y - base) > climb ? base : y;
        }
    }
}
