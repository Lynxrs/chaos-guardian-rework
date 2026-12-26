package fr.chaostemple.guardian;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import fr.chaostemple.ChaosTemple;
import fr.chaostemple.guardian.GuardianMotion.Gesture;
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

/** Annonce d'un geste du Gardien aux joueurs. */
public record MotionPacket(int guardian, Gesture gesture, float length, int follow, Vec3 look, float value, float rate, float altitude, float skip) implements CustomPacketPayload {
    public static final Type<MotionPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ChaosTemple.ID, "motion"));
    private static final StreamCodec<FriendlyByteBuf, MotionPacket> CODEC = StreamCodec.of(MotionPacket::write, MotionPacket::read);

    private static void write(FriendlyByteBuf buf, MotionPacket m) {
        buf.writeVarInt(m.guardian);
        buf.writeEnum(m.gesture);
        buf.writeFloat(m.length);
        buf.writeVarInt(m.follow);
        buf.writeBoolean(m.look != null);
        if (m.look != null) buf.writeVec3(m.look);
        buf.writeFloat(m.value);
        buf.writeFloat(m.rate);
        buf.writeFloat(m.altitude);
        buf.writeFloat(m.skip);
    }

    private static MotionPacket read(FriendlyByteBuf buf) {
        return new MotionPacket(buf.readVarInt(), buf.readEnum(Gesture.class), buf.readFloat(), buf.readVarInt(), buf.readBoolean() ? buf.readVec3() : null, buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").optional().playToClient(TYPE, CODEC, (m, context) -> context.enqueueWork(() -> {
            if (context.player().level().getEntity(m.guardian) instanceof DraconicGuardianEntity g) {
                GuardianMotion.stand(g, m.altitude);
                GuardianMotion.begin(g, m.gesture, m.length, m.follow, m.look, m.value, m.rate);
                GuardianMotion.skip(g, m.skip);
            }
        }));
    }

    /** Lance un geste, côté serveur et chez tous les joueurs de la dimension. */
    public static void play(DraconicGuardianEntity guardian, Gesture gesture, float length, Entity follow, Vec3 look, float value, float rate) {
        play(guardian, gesture, length, follow, look, value, rate, 0);
    }

    /** @param skip ticks déjà joués de ce geste, quand on le reprend en cours de route */
    public static void play(DraconicGuardianEntity guardian, Gesture gesture, float length, Entity follow, Vec3 look, float value, float rate, float skip) {
        if (!(guardian.level() instanceof ServerLevel level)) return;
        int id = follow == null ? 0 : follow.getId();
        GuardianMotion.begin(guardian, gesture, length, id, look, value, rate);
        GuardianMotion.skip(guardian, skip);
        MotionPacket packet = new MotionPacket(guardian.getId(), gesture, length, id, look, value, rate, GuardianMotion.altitude(guardian), skip);
        for (ServerPlayer p : level.players()) if (p.connection != null && p.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(p, packet);
    }

    /** Un joueur arrive en cours de route : il reçoit le geste où il en est, au lieu de voir le Gardien au repos. */
    public static void resend(DraconicGuardianEntity guardian, ServerPlayer player) {
        GuardianMotion.State s = GuardianMotion.of(guardian);
        if (s.gesture == Gesture.NONE && GuardianMotion.altitude(guardian) == 0 || player.connection == null || !player.connection.hasChannel(TYPE)) return;
        PacketDistributor.sendToPlayer(player, new MotionPacket(guardian.getId(), s.gesture, s.length, s.follow, s.look, s.value, s.rate, GuardianMotion.altitude(guardian), GuardianMotion.elapsed(guardian)));
    }

    @Override
    public Type<MotionPacket> type() {
        return TYPE;
    }
}
