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
    public enum Kind { ZONE, GATHER, WAVE, COLUMN, SIGHT, BEAM, TRACK, SCYTHE, CURTAIN, BLAST, RIFT, ORB, BREATH, SLASH, METEOR, CHAIN, CRACKS, LANE, SKID, HEART, FLARE, SNAP, STORM, SIPHON, NOVA, BALL, TORRENT, SKY, ABYSS }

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
        event.registrar("6").playToClient(TYPE, CODEC, (effect, context) -> context.enqueueWork(() -> EffectRenderer.accept(effect)));
    }

    static int nextId() {
        return NEXT.getAndIncrement();
    }

    /** Identifiant fixe d'une forme permanente du combat (balise, ancre, cristal actif), renvoyée régulièrement. */
    static int slot(Entity guardian, int slot) {
        return -(guardian.getId() * 64 + slot + 1);
    }

    /** Identifiant du grand décor d'une apparition : loin de tous les autres. */
    static int scene(Entity guardian) {
        return Integer.MIN_VALUE + guardian.getId();
    }

    /** Le ciel qui se brise au-dessus de la cour ; since : ticks déjà passés, pour un joueur qui arrive en cours de route. */
    static Effect sky(Entity guardian, Vec3 middle, Vec3 court, double lx, double lz, int since) {
        return new Effect(scene(guardian), Kind.SKY, fr.chaostemple.guardian.Entrance.TICKS + 8 - since, middle, court, new float[]{(float) lx, (float) lz, since}, false, VIOLET, 0, 0);
    }

    /** L'oeil de la cour ouvert sur un portail : les dalles tombent, puis remontent. */
    static Effect abyss(Entity guardian, Vec3 court, int since) {
        return new Effect(scene(guardian), Kind.ABYSS, 520 - since, court, Vec3.ZERO, new float[]{since}, false, VIOLET, 0, 0);
    }

    static void show(ServerLevel level, Effect e) {
        send(level, e);
    }

    static void show(ServerPlayer player, Effect e) {
        if (Config.BRIGHT_EFFECTS.get() && e.duration > 0 && player.connection != null && player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, e);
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

    /** Onde posée sur le relief, dont le rayon va de r0 à r1 ; si elle rétrécit, c'est l'annonce de l'onde à venir. */
    static int ring(ServerLevel level, Vec3 center, double r0, double r1, double height, int color, int ticks) {
        return send(level, new Effect(nextId(), r0 > r1 ? Kind.GATHER : Kind.WAVE, ticks, center, Vec3.ZERO, new float[]{(float) r0, (float) r1, (float) height}, true, color, 0, 0));
    }

    /** Colonne de lumière qui s'estompe vers le haut. */
    static int column(ServerLevel level, int id, Vec3 base, double w0, double w1, double height, int color, int ticks) {
        return send(level, new Effect(id, Kind.COLUMN, ticks, base, Vec3.ZERO, new float[]{(float) w0, (float) w1, (float) height}, false, color, 0, 0));
    }

    /** Grand rayon ; from : part de la gueule du Gardien. */
    static int beam(ServerLevel level, int id, Vec3 a, Vec3 b, Entity from, double w0, double w1, int color, int ticks) {
        return send(level, new Effect(id, Kind.BEAM, ticks, a, b, new float[]{(float) w0, (float) w1}, false, color, from == null ? 0 : from.getId(), 0));
    }

    /** Visée en pointillés ; ses extrémités suivent les entités données (la gueule du Gardien, le milieu du corps d'un joueur). */
    static int sight(ServerLevel level, int id, Vec3 a, Vec3 b, Entity from, Entity to, double w0, double w1, int color, int ticks) {
        return send(level, new Effect(id, Kind.SIGHT, ticks, a, b, new float[]{(float) w0, (float) w1}, false, color, from == null ? 0 : from.getId(), to == null ? 0 : to.getId()));
    }

    /** Chaîne d'une ancre à l'un des fers du Gardien (GuardianHitboxes.shackle) ; tight : tendue. Renvoyée sans arrêt, elle ne jaillit qu'une fois. */
    static int chain(ServerLevel level, int id, Vec3 anchor, Entity guardian, int where, boolean tight, int color, int ticks) {
        return send(level, new Effect(id, Kind.CHAIN, ticks, anchor, guardian.position(), new float[]{0.95f, tight ? 0.2f : 2.6f, where}, false, color, 0, guardian.getId()));
    }

    /** Chaîne rompue, du sol à l'endroit où elle le tenait. */
    static int snap(ServerLevel level, Vec3 anchor, Vec3 end, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.SNAP, ticks, anchor, end, new float[]{0.95f}, true, color, 0, 0));
    }

    /** Tempête au-dessus de la cour. */
    static int storm(ServerLevel level, int id, Vec3 center, double radius, int color, int ticks) {
        return send(level, new Effect(id, Kind.STORM, ticks, center, Vec3.ZERO, new float[]{(float) radius}, false, color, 0, 0));
    }

    /** Énergie qui grossit dans la gueule du Gardien. */
    static int orb(ServerLevel level, int id, Entity guardian, double r0, double r1, int color, int ticks) {
        return send(level, new Effect(id, Kind.ORB, ticks, guardian.position(), Vec3.ZERO, new float[]{(float) r0, (float) r1}, false, color, guardian.getId(), 0));
    }

    static int blast(ServerLevel level, Vec3 center, double radius, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.BLAST, ticks, center, Vec3.ZERO, new float[]{(float) radius}, false, color, 0, 0));
    }

    static int rift(ServerLevel level, Vec3 center, double core, double reach, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.RIFT, ticks, center, Vec3.ZERO, new float[]{(float) core, (float) reach}, false, color, 0, 0));
    }

    /** Souffle : le cône part de mouth, les flammes de la vraie gueule. */
    static int breath(ServerLevel level, Entity guardian, Vec3 mouth, double direction, double half, double range, double sway, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.BREATH, ticks, mouth, Vec3.ZERO, new float[]{(float) direction, (float) half, (float) range, (float) sway}, true, color, guardian.getId(), 0));
    }

    static int slash(ServerLevel level, Vec3 center, double back, double range, double side, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.SLASH, ticks, center, Vec3.ZERO, new float[]{(float) back, (float) range, (float) side}, false, color, 0, 0));
    }

    static int meteor(ServerLevel level, Vec3 a, Vec3 b, double size, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.METEOR, ticks, a, b, new float[]{(float) size}, false, color, 0, 0));
    }

    /** Couloir d'une charge au sol. */
    static int lane(ServerLevel level, Vec3 from, double direction, double length, double width, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.LANE, ticks, from, Vec3.ZERO, new float[]{(float) direction, (float) length, (float) width}, true, color, 0, 0));
    }

    /** Dérapage en fin de charge ; turn : de combien il se met en travers. */
    static int skid(ServerLevel level, Vec3 from, double direction, double length, double turn, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.SKID, ticks, from, Vec3.ZERO, new float[]{(float) direction, (float) length, (float) turn}, true, color, 0, 0));
    }

    /** Énergie qui s'amasse au coeur du Gardien, puis lumière qui en jaillit. */
    static int heart(ServerLevel level, Entity guardian, double r0, double r1, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.HEART, ticks, guardian.position(), Vec3.ZERO, new float[]{(float) r0, (float) r1}, false, color, 0, guardian.getId()));
    }

    static int flare(ServerLevel level, Entity guardian, double radius, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.FLARE, ticks, guardian.position(), Vec3.ZERO, new float[]{(float) radius}, false, color, 0, guardian.getId()));
    }

    /** Grand laser, de la gueule au joueur (to) ou au point touché ; force et surcharge vont de leur première à leur seconde valeur. */
    static int torrent(ServerLevel level, int id, Entity guardian, Entity to, Vec3 end, double p0, double p1, double o0, double o1, boolean hit, int ticks) {
        return send(level, new Effect(id, Kind.TORRENT, ticks, guardian.position(), end, new float[]{(float) p0, (float) p1, (float) o0, (float) o1, hit ? 1 : 0}, true, RED, guardian.getId(), to == null ? 0 : to.getId()));
    }

    /** Boule d'énergie qui grossit autour du coeur du Gardien jusqu'à l'explosion. */
    static int ball(ServerLevel level, Entity guardian, double r0, double r1, boolean awakening, int color, int end, int ticks) {
        return send(level, new Effect(nextId(), Kind.BALL, ticks, guardian.position(), Vec3.ZERO, new float[]{(float) r0, (float) r1, awakening ? 1 : 0, end & 0xFFFFFF}, false, color, 0, guardian.getId()));
    }

    /** L'énergie de toute la cour monte vers le coeur du Gardien. */
    static int siphon(ServerLevel level, Entity guardian, Vec3 court, double radius, boolean awakening, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.SIPHON, ticks, court, Vec3.ZERO, new float[]{(float) radius, awakening ? 1 : 0}, true, color, 0, guardian.getId()));
    }

    /** Dernière explosion : l'énergie part de heart et déferle sur la cour jusqu'à radius (voir Fx.front). */
    static int nova(ServerLevel level, Vec3 heart, Vec3 court, double radius, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.NOVA, ticks, heart, court, new float[]{(float) radius}, true, color, 0, 0));
    }

    /** Sol fendu après un impact. */
    static int cracks(ServerLevel level, Vec3 ground, double radius, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.CRACKS, ticks, ground, Vec3.ZERO, new float[]{(float) radius}, true, color, 0, 0));
    }

    /** Annonce d'une coupe : l'arc que le rayon va suivre. */
    static int track(ServerLevel level, Vec3 center, double radius, double from, double sweep, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.TRACK, ticks, center, Vec3.ZERO, new float[]{(float) radius, (float) from, (float) sweep}, true, color, 0, 0));
    }

    /** Coupe : le rayon part de la gueule et tourne de perTick pendant total ticks ; le sol éclate delay ticks après son passage. */
    static int scythe(ServerLevel level, Entity guardian, Vec3 center, double radius, double from, double perTick, int total, int delay, int color) {
        return send(level, new Effect(nextId(), Kind.SCYTHE, total + delay + 26, center, guardian.position(),
                new float[]{(float) radius, (float) from, (float) perTick, total, delay}, true, color, guardian.getId(), 0));
    }

    /** Mur du réseau posé sur le relief ; drift : de combien son bout glisse pendant sa durée. */
    static int curtain(ServerLevel level, Vec3 a, Vec3 b, Vec3 drift, double height, double alpha, int color, int ticks) {
        return send(level, new Effect(nextId(), Kind.CURTAIN, ticks, a, b, new float[]{(float) height, (float) alpha, (float) drift.x, (float) drift.z}, true, color, 0, 0));
    }

    static void remove(ServerLevel level, int id) {
        if (id == 0) return;
        for (ServerPlayer p : level.players()) {
            if (p.connection != null && p.connection.hasChannel(TYPE)) {
                PacketDistributor.sendToPlayer(p, new Effect(id, Kind.WAVE, 0, Vec3.ZERO, Vec3.ZERO, new float[0], false, 0, 0, 0));
            }
        }
    }

    @Override
    public Type<Effect> type() {
        return TYPE;
    }
}
