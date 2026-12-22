package com.chaosrework;

import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Forme lumineuse dessinée par le client (zone au sol, anneau, faisceau...). Contrairement aux particules, elle reste visible
 * de loin, sans shaders et quels que soient les réglages de particules du joueur.
 * Le même identifiant renvoyé remplace la forme ; une durée nulle la supprime.
 */
public record Effect(int id, Kind kind, int duration, Vec3 a, Vec3 b, float[] p, boolean terrain, int color, int from, int to) implements CustomPacketPayload {
    public enum Kind { ZONE, RING, COLUMN, BEAM, ARM, CURTAIN, SPHERE }

    public static final int WHITE = 0xFFFFFFFF, RED = 0xFFFF2A2A, ORANGE = 0xFFFF8A1E, GOLD = 0xFFFFC83D, CYAN = 0xFF2FE6FF, BLUE = 0xFF3D7BFF,
            MAGENTA = 0xFFFF3DF2, VIOLET = 0xFF9B3DFF;
    private static final double RANGE = 400;
    /** Écart de relief suivi par une petite zone : au-delà (paroi d'une tour), elle reste plate au lieu de grimper. */
    static final double FLAT = 1.5;
    private static final AtomicInteger NEXT = new AtomicInteger(1);

    public static final Type<Effect> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ChaosRework.MODID, "effect"));
    private static final StreamCodec<FriendlyByteBuf, Effect> CODEC = StreamCodec.of(Effect::write, Effect::read);

    private static void write(FriendlyByteBuf buf, Effect e) {
        buf.writeVarInt(e.id);
        buf.writeEnum(e.kind);
        buf.writeVarInt(e.duration);
        buf.writeVec3(e.a);
        buf.writeVec3(e.b);
        buf.writeByte(e.p.length);
        for (float f : e.p) buf.writeFloat(f);
        buf.writeBoolean(e.terrain);
        buf.writeInt(e.color);
        buf.writeVarInt(e.from);
        buf.writeVarInt(e.to);
    }

    private static Effect read(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        Kind kind = buf.readEnum(Kind.class);
        int duration = buf.readVarInt();
        Vec3 a = buf.readVec3(), b = buf.readVec3();
        float[] p = new float[Math.min(8, buf.readByte())];
        for (int i = 0; i < p.length; i++) p[i] = buf.readFloat();
        return new Effect(id, kind, duration, a, b, p, buf.readBoolean(), buf.readInt(), buf.readVarInt(), buf.readVarInt());
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (effect, context) -> context.enqueueWork(() -> EffectRenderer.accept(effect)));
    }

    static int nextId() {
        return NEXT.getAndIncrement();
    }

    /** Identifiant fixe d'une forme permanente du combat (balise, ancre, cristal actif), renvoyée régulièrement. */
    static int slot(Entity guardian, int slot) {
        return -(guardian.getId() * 64 + slot + 1);
    }

    private static int send(ServerLevel level, Effect e) {
        if (!Config.BRIGHT_EFFECTS.get()) return e.id;
        for (ServerPlayer p : level.players()) {
            if (p.connection != null && p.position().distanceToSqr(e.a) <= RANGE * RANGE && p.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(p, e);
        }
        return e.id;
    }

    /** Zone de danger au sol (disque ou secteur) dont le remplissage passe de fill0 à fill1 : pleine = impact. */
    static int zone(ServerLevel level, int id, Vec3 center, double radius, double direction, double half, double fill0, double fill1, boolean terrain, int color, int ticks) {
        return zone(level, id, center, radius, direction, half, fill0, fill1, terrain, color, ticks, 1000);
    }

    /** @param climb écart de relief suivi par rapport au centre (voir FLAT) */
    static int zone(ServerLevel level, int id, Vec3 center, double radius, double direction, double half, double fill0, double fill1, boolean terrain, int color, int ticks, double climb) {
        return send(level, new Effect(id, Kind.ZONE, ticks, center, Vec3.ZERO,
                new float[]{(float) radius, (float) direction, (float) half, (float) fill0, (float) fill1, (float) climb}, terrain, color, 0, 0));
    }

    static int circle(ServerLevel level, Vec3 center, double radius, boolean terrain, int color, int ticks) {
        return zone(level, nextId(), center, radius, 0, Math.PI, 0, 1, terrain, color, ticks, FLAT);
    }

    /** Anneau posé sur le relief, dont le rayon va de r0 à r1. */
    static int ring(ServerLevel level, Vec3 center, double r0, double r1, double height, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.RING, ticks, center, Vec3.ZERO, new float[]{(float) r0, (float) r1, (float) height}, true, color, 0, 0));
    }

    /** Colonne de lumière qui s'estompe vers le haut. */
    static int column(ServerLevel level, int id, Vec3 base, double w0, double w1, double height, int color, int ticks) {
        return send(level, new Effect(id, Kind.COLUMN, ticks, base, Vec3.ZERO, new float[]{(float) w0, (float) w1, (float) height}, false, color, 0, 0));
    }

    /** Faisceau ; ses extrémités suivent les entités données (from : tête du Gardien si c'est lui, to : milieu du corps). */
    static int beam(ServerLevel level, int id, Vec3 a, Vec3 b, Entity from, Entity to, double w0, double w1, int color, int ticks) {
        return send(level, new Effect(id, Kind.BEAM, ticks, a, b, new float[]{(float) w0, (float) w1}, false, color,
                from == null ? 0 : from.getId(), to == null ? 0 : to.getId()));
    }

    /** Rayon du balayage : part de angle et tourne de perTick à chaque tick. */
    static int arm(ServerLevel level, Vec3 center, double angle, double perTick, double start, double length, double height, double wall, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.ARM, ticks, center, Vec3.ZERO,
                new float[]{(float) angle, (float) perTick, (float) start, (float) length, (float) height, (float) wall}, true, color, 0, 0));
    }

    /** Mur d'énergie posé sur le relief entre deux points. */
    static int curtain(ServerLevel level, Vec3 a, Vec3 b, double height, double alpha, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.CURTAIN, ticks, a, b, new float[]{(float) height, (float) alpha}, true, color, 0, 0));
    }

    static int sphere(ServerLevel level, Vec3 center, double r0, double r1, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.SPHERE, ticks, center, Vec3.ZERO, new float[]{(float) r0, (float) r1}, false, color, 0, 0));
    }

    static void remove(ServerLevel level, int id) {
        if (id == 0) return;
        for (ServerPlayer p : level.players()) {
            if (p.connection != null && p.connection.hasChannel(TYPE)) {
                PacketDistributor.sendToPlayer(p, new Effect(id, Kind.RING, 0, Vec3.ZERO, Vec3.ZERO, new float[0], false, 0, 0, 0));
            }
        }
    }

    @Override
    public Type<Effect> type() {
        return TYPE;
    }
}
