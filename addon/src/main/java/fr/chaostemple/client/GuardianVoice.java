package fr.chaostemple.client;

import fr.chaostemple.guardian.WingBeat;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import fr.chaostemple.ChaosTemple;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** Voix du Gardien : remplace, près de lui seulement, les sons empruntés à l'Ender Dragon. */
final class GuardianVoice {
    private static final SoundEvent ROAR = event("guardian.roar"), FLAP = event("guardian.flap"), HURT = event("guardian.hurt");
    /** Un hurlement dure cinq secondes : pas de second cri par-dessus. */
    private static final int ROAR_GAP = 110, HURT_GAP = 12;
    /** Volume du hurlement au fil du temps (secondes), suivi par la gueule. */
    private static final float[] TIME = {0, 0.5F, 1.1F, 1.6F, 2.6F, 3.4F, 4.3F, 4.9F}, OPEN = {0, 0.22F, 0.85F, 1, 0.92F, 0.55F, 0.15F, 0};
    /** Phase du battement où l'aile commence à descendre. */
    private static final float DOWNSTROKE = WingBeat.DOWNSTROKE - 0.05F;

    private static final Map<DraconicGuardianEntity, State> STATES = new WeakHashMap<>();

    private static final class State {
        int roaredAt = -1000, hurtAt = -1000;
    }

    private GuardianVoice() {}

    private static SoundEvent event(String path) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ChaosTemple.ID, path));
    }

    static void replace(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (sound == null) return;
        ResourceLocation id = sound.getLocation();
        boolean flap = id.equals(SoundEvents.ENDER_DRAGON_FLAP.getLocation()), hurt = id.equals(SoundEvents.ENDER_DRAGON_HURT.getLocation());
        if (!flap && !hurt && !id.equals(SoundEvents.ENDER_DRAGON_GROWL.getLocation()) && !id.equals(SoundEvents.ENDER_DRAGON_AMBIENT.getLocation())) return;
        DraconicGuardianEntity guardian = near(sound);
        if (guardian == null) return;
        State state = STATES.computeIfAbsent(guardian, g -> new State());
        int now = guardian.tickCount;
        if (hurt && now - state.hurtAt >= HURT_GAP) {
            state.hurtAt = now;
            event.setSound(bound(HURT, guardian));
        } else if (!flap && !hurt && now - state.roaredAt >= ROAR_GAP) {
            state.roaredAt = now;
            event.setSound(bound(ROAR, guardian));
        } else {
            event.setSound(null); // les ailes ont leur propre rythme, voir tick
        }
    }

    /** Hurlement de changement d'état. */
    static void shout(DraconicGuardianEntity guardian) {
        if (guardian.isSilent() || guardian.deathTicks > 0) return;
        STATES.computeIfAbsent(guardian, g -> new State()).roaredAt = guardian.tickCount;
        Minecraft.getInstance().getSoundManager().play(bound(ROAR, guardian));
    }

    private static DraconicGuardianEntity near(SoundInstance sound) {
        var level = Minecraft.getInstance().level;
        if (level == null) return null;
        DraconicGuardianEntity best = null;
        double distance = Double.MAX_VALUE;
        for (DraconicGuardianEntity g : level.getEntitiesOfClass(DraconicGuardianEntity.class, new AABB(sound.getX(), sound.getY(), sound.getZ(), sound.getX(), sound.getY(), sound.getZ()).inflate(24))) {
            double d = g.distanceToSqr(sound.getX(), sound.getY(), sound.getZ());
            if (d < distance) { distance = d; best = g; }
        }
        return best;
    }

    private static SoundInstance bound(SoundEvent event, DraconicGuardianEntity guardian) {
        var random = Minecraft.getInstance().level.random;
        return new EntityBoundSoundInstance(event, guardian.getSoundSource(), 1, 0.95F + random.nextFloat() * 0.1F, guardian, random.nextLong());
    }

    /** Un souffle à chaque descente de l'aile telle qu'on la voit. */
    static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof DraconicGuardianEntity guardian) || !guardian.level().isClientSide || guardian.deathTicks > 0 || guardian.isSilent() || fr.chaostemple.guardian.GuardianMotion.ground(guardian) > 0.5F) return;
        var gesture = fr.chaostemple.guardian.GuardianMotion.gesture(guardian);
        if (fr.chaostemple.guardian.Entrance.is(gesture)) { // ses ailes n'y suivent pas le battement ordinaire
            float t = fr.chaostemple.guardian.Entrance.time(guardian, 0);
            for (int at : fr.chaostemple.guardian.Entrance.flaps(gesture)) if (t >= at && t < at + 1) Minecraft.getInstance().getSoundManager().play(bound(FLAP, guardian));
            return;
        }
        float before = WingBeat.of(guardian, 0) - DOWNSTROKE, after = WingBeat.of(guardian, 1) - DOWNSTROKE;
        if (Mth.floor(after) > Mth.floor(before) && after - before < 1) Minecraft.getInstance().getSoundManager().play(bound(FLAP, guardian));
    }

    /** Ouverture de la gueule, 0 à 1. */
    static float roar(DraconicGuardianEntity guardian, float partial) {
        State state = STATES.get(guardian);
        if (state == null) return 0;
        float t = (guardian.tickCount + partial - state.roaredAt) / 20;
        for (int i = 1; i < TIME.length; i++) if (t >= 0 && t < TIME[i]) return Mth.lerp((t - TIME[i - 1]) / (TIME[i] - TIME[i - 1]), OPEN[i - 1], OPEN[i]);
        return 0;
    }
}
