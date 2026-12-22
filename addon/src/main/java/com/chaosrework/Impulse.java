package com.chaosrework;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Poussée ajoutée à la vitesse du joueur, côté client. Le paquet vanilla remplace la vitesse au lieu de l'ajouter :
 * envoyé à chaque tick (faille gravitationnelle), il bloquerait les déplacements du joueur.
 */
public record Impulse(double x, double y, double z) implements CustomPacketPayload {
    public static final Type<Impulse> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ChaosRework.MODID, "impulse"));
    private static final StreamCodec<ByteBuf, Impulse> CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Impulse::x, ByteBufCodecs.DOUBLE, Impulse::y, ByteBufCodecs.DOUBLE, Impulse::z, Impulse::new);

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (impulse, context) ->
                context.enqueueWork(() -> context.player().addDeltaMovement(new Vec3(impulse.x, impulse.y, impulse.z))));
    }

    static void send(ServerPlayer player, Vec3 push) {
        if (player.connection != null && player.connection.hasChannel(TYPE)) {
            PacketDistributor.sendToPlayer(player, new Impulse(push.x, push.y, push.z));
        }
    }

    @Override
    public Type<Impulse> type() {
        return TYPE;
    }
}
