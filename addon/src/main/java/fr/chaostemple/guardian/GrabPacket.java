package fr.chaostemple.guardian;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import fr.chaostemple.ChaosTemple;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Le joueur est pris dans la gueule : son propre jeu le garde entre les mâchoires, sans à-coups. ticks à 0 : relâché. */
public record GrabPacket(int guardian, int ticks) implements CustomPacketPayload {
    public static final Type<GrabPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ChaosTemple.ID, "grab"));
    private static final StreamCodec<FriendlyByteBuf, GrabPacket> CODEC = StreamCodec.of((b, g) -> b.writeVarInt(g.guardian).writeVarInt(g.ticks), b -> new GrabPacket(b.readVarInt(), b.readVarInt()));
    private static int held, left;

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC, (g, context) -> context.enqueueWork(() -> {
            held = g.guardian;
            left = g.ticks;
        }));
    }

    public static void send(ServerPlayer player, DraconicGuardianEntity guardian, int ticks) {
        if (player.connection != null && player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, new GrabPacket(guardian.getId(), ticks));
    }

    /** Appelé à chaque tick chez le joueur concerné. */
    public static void hold(Player player) {
        if (left <= 0 || player == null) return;
        left--;
        if (!(player.level().getEntity(held) instanceof DraconicGuardianEntity guardian) || !player.isAlive()) {
            left = 0;
            return;
        }
        Vec3 mouth = guardian.position().add(new Vec3(GuardianHitboxes.muzzle(guardian, 1)));
        player.setPos(mouth.x, mouth.y - player.getBbHeight() * 0.55, mouth.z);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
    }

    @Override
    public Type<GrabPacket> type() {
        return TYPE;
    }
}
