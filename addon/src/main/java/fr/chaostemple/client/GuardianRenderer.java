package fr.chaostemple.client;

import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.client.DEShaders;
import com.brandon3055.draconicevolution.client.render.entity.DraconicGuardianRenderer;
import com.brandon3055.draconicevolution.client.render.entity.GuardianCrystalRenderer;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.control.ChargeUpPhase;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.chaostemple.ChaosTemple;
import fr.chaostemple.guardian.Entrance;
import fr.chaostemple.guardian.GuardianHitboxes;
import fr.chaostemple.guardian.GuardianMotion;
import fr.chaostemple.guardian.Pose;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Rendu du Gardien : nouveau modèle, mêmes signaux de combat que l'original (bouclier, faisceaux, charge). */
public class GuardianRenderer extends EntityRenderer<DraconicGuardianEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(ChaosTemple.ID, "chaos_guardian"), "main");
    private static final ResourceLocation DISSOLVE = ResourceLocation.withDefaultNamespace("textures/entity/enderdragon/dragon_exploding.png");
    /** Durée de l'ouverture finale, partagée avec le serveur (DeathBlast). */
    public static final int BLOOM_TICKS = 44;
    private static final float DEATH_TICKS = 200, SIZE = 2, CENTRE = 2.7F;

    private final GuardianModel model;
    private final ChaosUnrest unrest = new ChaosUnrest();
    private final GuardianModel.Frame frame = new GuardianModel.Frame();

    public GuardianRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.5F;
        model = new GuardianModel(context.bakeLayer(LAYER));
    }

    @Override
    public ResourceLocation getTextureLocation(DraconicGuardianEntity guardian) {
        return GuardianStage.view(guardian).now.skin;
    }

    /** Sous le sol ou dans un bloc, il prend la lumière de la cour : il ne devient jamais tout noir. */
    @Override
    protected int getBlockLightLevel(DraconicGuardianEntity guardian, net.minecraft.core.BlockPos pos) {
        int here = super.getBlockLightLevel(guardian, pos);
        if (!guardian.level().getBlockState(pos).canOcclude()) return here;
        var top = guardian.level().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, pos);
        return Math.max(here, guardian.level().getBrightness(net.minecraft.world.level.LightLayer.BLOCK, top));
    }

    @Override
    public void render(DraconicGuardianEntity guardian, float yaw, float partial, PoseStack pose, MultiBufferSource plain, int light) {
        if (Entrance.gone(guardian, partial)) return;
        float scene = Entrance.time(guardian, partial), lit = Entrance.light(guardian, partial);
        MultiBufferSource buffers = behindSky(guardian, scene, partial, pose, plain);
        if (buffers == null) return;
        gather(guardian, scene, partial, pose);
        for (int i = 0; i < frame.trail.length; i++) frame.trail[i] = guardian.getLatencyPos(i, partial);
        System.arraycopy(GuardianHitboxes.lift(frame.trail, GuardianMotion.still(guardian, partial)), 0, frame.neckLift, 0, 6);
        frame.flap = fr.chaostemple.guardian.WingBeat.of(guardian, partial);
        frame.age = guardian.tickCount + partial;
        GuardianStage.View stage = GuardianStage.view(guardian);
        float old = stage.old(frame.age), burst = stage.burst(frame.age);
        frame.roar = GuardianVoice.roar(guardian, partial);
        frame.pose = GuardianMotion.sample(guardian, partial);

        pose.pushPose();
        place(pose);

        int overlay = OverlayTexture.pack(0, guardian.hurtTime > 0);
        // Il se referme, s'ouvre, et ne se désagrège qu'au tout dernier moment.
        float death = (guardian.deathTicks + partial - DEATH_TICKS + 12) / 12;
        if (guardian.deathTicks > 0 && death > 0) {
            model.render(frame, pose, buffers.getBuffer(RenderType.dragonExplosionAlpha(DISSOLVE)), light, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(Mth.floor(Math.min(death, 1) * 255), 0xFFFFFF));
            model.render(frame, pose, buffers.getBuffer(RenderType.entityDecal(stage.now.skin)), light, overlay, -1);
        } else {
            model.render(frame, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(old >= 1 ? stage.before.skin : stage.now.skin)), light, overlay, -1);
            if (old > 0 && old < 1) model.render(frame, pose, buffers.getBuffer(RenderType.entityTranslucent(stage.before.skin)), light, overlay, FastColor.ARGB32.color(Mth.floor(old * 255), 0xFFFFFF));
        }

        renderShield(guardian, pose, buffers, light, overlay);

        // Les runes et le coeur battent, de plus en plus vite quand la vie baisse.
        boolean enraged = guardian.getHealth() < guardian.getMaxHealth() * 0.35F;
        int pulse = Mth.floor(255 * (enraged ? 0.82F + 0.18F * Mth.sin(frame.age * 0.35F) : 0.72F + 0.16F * Mth.sin(frame.age * 0.09F)));
        glow(stage.now.glow, (1 - old) * pulse * lit, pose, buffers, light);
        glow(stage.before.glow, old * pulse * lit, pose, buffers, light);
        // Éclat du changement d'état, ou coeur qui s'emballe pendant une attaque.
        glow(stage.shown(frame.age).glow, Math.max(burst, frame.pose[Pose.GLOW] * 0.85F) * 255, pose, buffers, light);

        pose.popPose();

        if (guardian.deathTicks < DEATH_TICKS && buffers == plain && frame.pieces == null && !Entrance.asleep(guardian)) unrest.render(guardian, frame.age, stage.shown(frame.age), burst, this::trace, pose, buffers);
        if (scene < 0 && !Entrance.asleep(guardian)) renderBeams(guardian, partial, pose, plain, light);
        super.render(guardian, yaw, partial, pose, plain, light);
    }

    /** Derrière le ciel, on ne le voit que par le trou. Nul : rien à dessiner. */
    private static MultiBufferSource behindSky(DraconicGuardianEntity guardian, float scene, float partial, PoseStack pose, MultiBufferSource plain) {
        if (scene < 0 || GuardianMotion.gesture(guardian) != GuardianMotion.Gesture.BREACH) return plain;
        Vec3 at = guardian.getPosition(partial).subtract(GuardianMotion.look(guardian));
        if (fr.chaostemple.fx.SkyHole.under(at.y + 26)) return plain;
        org.joml.Matrix4f m = pose.last().pose();
        // La carte d'ombres d'un shader regarde d'ailleurs : de là, mieux vaut pas d'ombre qu'une ombre fausse.
        if (Math.abs(m.m00() - 1) > 1.0E-3 || Math.abs(m.m11() - 1) > 1.0E-3 || Math.abs(m.m22() - 1) > 1.0E-3) return null;
        double x = at.x - m.m30(), y = at.y - m.m31(), z = at.z - m.m32();
        fr.chaostemple.fx.SkyHole hole = new fr.chaostemple.fx.SkyHole(x, y, z, scene);
        return type -> new CutConsumer(plain.getBuffer(type), hole, x, y, z);
    }

    /** Les morceaux de son corps volent des cristaux jusqu'à leur place. */
    private void gather(DraconicGuardianEntity guardian, float scene, float partial, PoseStack pose) {
        frame.pieces = null;
        if (scene < 0 || GuardianMotion.gesture(guardian) != GuardianMotion.Gesture.FORGE || Entrance.piece(GuardianModel.PIECES - 1, scene) >= 1) return;
        frame.pieces = pieces(new org.joml.Matrix4f(pose.last().pose()), GuardianHitboxes.pieces(guardian, partial), guardian.getPosition(partial), GuardianMotion.look(guardian), scene);
    }

    /** @param base du repère de l'entité à celui du dessin ; at : milieu de chaque morceau une fois en place, relatif à me ; court : milieu de la cour */
    static org.joml.Matrix4f[] pieces(org.joml.Matrix4f base, org.joml.Vector3f[] at, Vec3 me, Vec3 court, float scene) {
        org.joml.Matrix4f back = new org.joml.Matrix4f(base).invert();
        org.joml.Matrix4f[] out = new org.joml.Matrix4f[GuardianModel.PIECES];
        for (int i = 0; i < out.length; i++) {
            float k = Entrance.piece(i, scene);
            if (k >= 1) continue;
            if (k <= 0) {
                out[i] = new org.joml.Matrix4f().scale(0);
                continue;
            }
            double turn = i * 0.45, e = 1 - Math.pow(1 - k, 2.2), r = 1 - k, arch = Math.sin(Math.PI * e);
            double tx = court.x + (int) (Math.sin(turn) * 90) - me.x, ty = court.y + 28 - me.y, tz = court.z + (int) (Math.cos(turn) * 90) - me.z, l = Math.max(1, Math.hypot(tx, tz)), aside = 12 * arch * (i % 2 == 1 ? 1 : -1);
            org.joml.Vector3f c = at[i];
            out[i] = new org.joml.Matrix4f(base)
                    .translate((float) (c.x + (tx - c.x) * (1 - e) - tz / l * aside), (float) (c.y + (ty - c.y) * (1 - e) + 16 * arch * (i % 2 == 1 ? 1 : 0.4)), (float) (c.z + (tz - c.z) * (1 - e) + tx / l * aside))
                    .rotateY((float) (r * r * 7 + i * r)).scale(Math.min(1, 0.15F + k * 1.4F)).translate(-c.x, -c.y, -c.z).mul(back);
        }
        return out;
    }

    private void glow(ResourceLocation texture, float power, PoseStack pose, MultiBufferSource buffers, int light) {
        int c = Mth.clamp(Mth.floor(power), 0, 255);
        if (c > 0) model.render(frame, pose, buffers.getBuffer(RenderType.eyes(texture)), light, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, c, c, c));
    }

    /** Oriente et agrandit le modèle autour du centre de sa zone de collision, qui garde sa taille d'origine. */
    private void place(PoseStack pose) {
        place(pose, frame);
    }

    static void place(PoseStack pose, GuardianModel.Frame frame) {
        pose.mulPose(Axis.YP.rotationDegrees((float) -frame.trail[7][0]));
        pose.mulPose(Axis.XP.rotation(GuardianHitboxes.tilt(frame.trail) * Pose.free(frame.pose)));
        pose.translate(0, CENTRE, 0);
        pose.scale(SIZE, SIZE, SIZE);
        pose.translate(0, -CENTRE, 0);
        pose.translate(0, 0, 1);
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501F, 0);
    }

    /** Points de la surface, relatifs à l'entité : ancrages des éclairs et des braises. */
    private void trace(VertexConsumer sink) {
        PoseStack local = new PoseStack();
        place(local);
        model.render(frame, local, sink, 0, 0, -1);
    }

    /** Bleu : invulnérable, comme l'original. Sinon, le bouclier prend la couleur de l'état. */
    private void renderShield(DraconicGuardianEntity guardian, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        boolean immune = guardian.getPhaseManager().getCurrentPhase().isInvulnerable();
        float power = guardian.getEntityData().get(DraconicGuardianEntity.SHIELD_POWER) / (float) DEConfig.guardianShield;
        // Il apparaît vite et s'efface en douceur : une coupure d'une ou deux images entre deux phases ne se voit plus.
        GuardianStage stage = GuardianStage.view(guardian).now;
        float goal = immune ? 0.5F : power > 0 ? 0.42F * Math.min(1, power) + 0.05F : 0, now = guardian.tickCount + frame.age - (int) frame.age;
        float[] s = shields.computeIfAbsent(guardian, g -> new float[]{0, now, 0, 1, 1});
        float dt = Mth.clamp(now - s[1], 0, 5);
        s[1] = now;
        s[0] += Mth.clamp(goal - s[0], -0.02F * dt, 0.12F * dt);
        if (goal > 0) {
            float blend = Math.min(1, dt * 0.12F);
            s[2] = Mth.lerp(blend, s[2], immune ? 0 : stage.r);
            s[3] = Mth.lerp(blend, s[3], immune ? 1 : stage.g);
            s[4] = Mth.lerp(blend, s[4], immune ? 1 : stage.b);
        }
        if (s[0] < 0.01F) return;
        DEShaders.shieldColour.glUniform4f(s[2], s[3], s[4], s[0]);
        DEShaders.shieldBarMode.glUniform1i(0);
        DEShaders.shieldActivation.glUniform1f(1);
        model.render(frame, pose, buffers.getBuffer(DraconicGuardianRenderer.SHIELD_TYPE), light, overlay, -1);
    }

    /** Pour chaque Gardien : force affichée, dernier instant dessiné, couleur affichée. */
    private final java.util.Map<DraconicGuardianEntity, float[]> shields = new java.util.WeakHashMap<>();

    private static void renderBeams(DraconicGuardianEntity guardian, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Vec3 at = guardian.getPosition(partial);
        if (guardian.closestGuardianCrystal != null) {
            Vec3 to = guardian.closestGuardianCrystal.position().subtract(at);
            float bob = GuardianCrystalRenderer.getY(guardian.closestGuardianCrystal, partial);
            DraconicGuardianRenderer.renderBeam((float) to.x, (float) to.y + bob, (float) to.z, partial, guardian.tickCount, pose, buffers, light);
        }
        if (guardian.getPhaseManager().getCurrentPhase() instanceof ChargeUpPhase phase && phase.animState() != 0 && guardian.getArenaOrigin() != null) {
            Vec3 to = guardian.getArenaOrigin().getCenter().subtract(at);
            DraconicGuardianRenderer.renderChargingBeam((float) to.x, (float) to.y, (float) to.z, partial, guardian.tickCount, pose, buffers, light, Mth.sin(phase.animState() * Mth.PI));
        }
    }
}
