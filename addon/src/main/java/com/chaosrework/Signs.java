package com.chaosrework;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Particules et sons des mécaniques (section 4.11), lus dans la config. Identifiant invalide = valeur par défaut. */
public final class Signs {
    /** Distance maximale d'affichage des particules longue distance (limite du client Minecraft). */
    private static final double LONG_RANGE = 512;
    /** Distance d'affichage normale des particules (limite du client Minecraft). */
    private static final double SHORT_RANGE = 32;

    private static final Map<String, ParticleOptions> PARTICLES = new HashMap<>();
    private static final Map<String, SoundEvent> SOUNDS = new HashMap<>();

    private Signs() {}

    public static void clearCache() {
        PARTICLES.clear();
        SOUNDS.clear();
    }

    public static ParticleOptions particle(Config.Sign sign) {
        String id = sign.particle().get();
        return PARTICLES.computeIfAbsent(sign.name() + "|" + id, k -> {
            ParticleOptions p = parseParticle(id);
            if (p == null) {
                Warnings.once("particle:" + sign.name(), "Particule « " + id + " » invalide pour " + sign.name() + " : " + sign.defaultParticle() + " utilisée");
                p = parseParticle(sign.defaultParticle());
            }
            return p;
        });
    }

    private static ParticleOptions parseParticle(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id == null ? "" : id.trim());
        if (rl == null) return null;
        ParticleType<?> type = BuiltInRegistries.PARTICLE_TYPE.get(rl);
        return type instanceof SimpleParticleType simple ? simple : null;
    }

    public static SoundEvent sound(Config.Sign sign) {
        String id = sign.sound().get();
        if (id == null || id.isBlank()) return null;
        String key = sign.name() + "|" + id;
        if (SOUNDS.containsKey(key)) return SOUNDS.get(key);
        SoundEvent s = parseSound(id);
        if (s == null && !sign.defaultSound().isBlank()) {
            Warnings.once("sound:" + sign.name(), "Son « " + id + " » invalide pour " + sign.name() + " : " + sign.defaultSound() + " utilisé");
            s = parseSound(sign.defaultSound());
        }
        SOUNDS.put(key, s);
        return s;
    }

    private static SoundEvent parseSound(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id.trim());
        return rl == null ? null : BuiltInRegistries.SOUND_EVENT.get(rl);
    }

    /** Nuage de particules (count > 0 : dx/dy/dz = dispersion). */
    public static void burst(ServerLevel level, Config.Sign sign, Vec3 pos, int count, double spread, double speed) {
        send(level, particle(sign), pos, count, spread, spread, spread, speed);
    }

    /** Une particule avec une vitesse précise (count = 0 : dx/dy/dz = direction). */
    public static void moving(ServerLevel level, Config.Sign sign, Vec3 pos, Vec3 motion) {
        send(level, particle(sign), pos, 0, motion.x, motion.y, motion.z, 1.0);
    }

    /** Cercle de particules à plat. */
    public static void ring(ServerLevel level, Config.Sign sign, Vec3 center, double radius, int points) {
        ParticleOptions p = particle(sign);
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            send(level, p, center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius), 1, 0, 0, 0, 0);
        }
    }

    /** Ligne de particules entre deux points. */
    public static void line(ServerLevel level, Config.Sign sign, Vec3 from, Vec3 to, double step) {
        ParticleOptions p = particle(sign);
        Vec3 delta = to.subtract(from);
        int n = (int) Math.max(1, Math.min(200, delta.length() / step));
        for (int i = 0; i <= n; i++) send(level, p, from.add(delta.scale((double) i / n)), 1, 0, 0, 0, 0);
    }

    private static void send(ServerLevel level, ParticleOptions p, Vec3 pos, int count, double dx, double dy, double dz, double speed) {
        if (p == null) return;
        boolean force = Config.PARTICLES_LONG_DISTANCE.get();
        double range = force ? LONG_RANGE : SHORT_RANGE;
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(pos) <= range * range) {
                level.sendParticles(player, p, force, pos.x, pos.y, pos.z, count, dx, dy, dz, speed);
            }
        }
    }

    public static void play(ServerLevel level, Config.Sign sign, Vec3 pos, float volume, float pitch) {
        SoundEvent s = sound(sign);
        if (s != null) level.playSound(null, pos.x, pos.y, pos.z, s, SoundSource.HOSTILE, volume, pitch);
    }
}
