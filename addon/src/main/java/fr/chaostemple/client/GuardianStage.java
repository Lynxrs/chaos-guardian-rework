package fr.chaostemple.client;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import fr.chaostemple.ChaosTemple;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/** Les trois états du combat, aux couleurs des armes du même palier. Tout est lu dans ce que le Gardien envoie déjà au client. */
enum GuardianStage {
    /** Il reste des cristaux : intouchable. */
    WYVERN(0xB0A010D0, 0xB0DC6CFF, 0xFFFBE0FF, 0.55F, 0, 0.65F),
    /** Plus de cristaux, le bouclier tient encore. */
    DRACONIC(0xB0FF6A10, 0xB0FFB830, 0xFFFFF4C0, 0.8F, 0.5F, 0.1F),
    /** Plus de bouclier : il ne reste que sa vie. */
    CHAOTIC(0xB0E00C0C, 0xB0FF3A18, 0xFFFFC8A8, 0.75F, 0.05F, 0.05F);

    /** Durée du changement (ticks) et moment du fondu. */
    static final int CHANGE = 60;
    private static final float FADE_FROM = 14, FADE_TO = 34;
    /** Un état doit durer avant d'être affiché : entre deux cristaux, le Gardien n'en vise parfois aucun un instant. */
    private static final int SETTLE = 25;

    final ResourceLocation skin, glow;
    final int arc, arc2, core;
    final float r, g, b;

    /** @param r couleur d'énergie de ce palier dans Draconic Evolution (ToolRenderBase.baseColours) */
    GuardianStage(int arc, int arc2, int core, float r, float g, float b) {
        String path = "textures/entity/chaos_guardian_" + name().toLowerCase(Locale.ROOT);
        skin = ResourceLocation.fromNamespaceAndPath(ChaosTemple.ID, path + ".png");
        glow = ResourceLocation.fromNamespaceAndPath(ChaosTemple.ID, path + "_glow.png");
        this.arc = arc;
        this.arc2 = arc2;
        this.core = core;
        this.r = r;
        this.g = g;
        this.b = b;
    }

    static GuardianStage of(boolean crystals, float shield, boolean dying) {
        return dying ? CHAOTIC : crystals ? WYVERN : shield > 0 ? DRACONIC : CHAOTIC;
    }

    /** Ce qu'affiche un Gardien : l'état d'avant, l'actuel, et l'avancement du changement. */
    static final class View {
        GuardianStage before, now, wanted;
        int wantedSince, changedAt = -1000, seen = -1;

        /** @return vrai au moment où un changement commence. */
        boolean update(GuardianStage read, int tick) {
            if (now == null) { // il vient d'apparaître à l'écran : pas d'animation
                before = now = wanted = read;
                wantedSince = tick;
                return false;
            }
            if (read != wanted) {
                wanted = read;
                wantedSince = tick;
            }
            if (wanted == now || tick - wantedSince < SETTLE || tick - changedAt < CHANGE) return false;
            before = now;
            now = wanted;
            changedAt = tick;
            return true;
        }

        /** Part de l'ancienne couleur encore visible, de 1 à 0. */
        float old(float age) {
            return 1 - Mth.clamp((age - changedAt - FADE_FROM) / (FADE_TO - FADE_FROM), 0, 1);
        }

        /** Force de l'éclat pendant le changement, 0 à 1. */
        float burst(float age) {
            float t = (age - changedAt) / CHANGE;
            return t < 0 || t > 1 ? 0 : Mth.sin(Mth.PI * Mth.sqrt(t));
        }

        GuardianStage shown(float age) {
            return old(age) > 0.5F ? before : now;
        }
    }

    private static final Map<DraconicGuardianEntity, View> VIEWS = new WeakHashMap<>();

    static View view(DraconicGuardianEntity guardian) {
        View view = VIEWS.computeIfAbsent(guardian, g -> new View());
        if (view.seen != guardian.tickCount) {
            view.seen = guardian.tickCount;
            // Au tout début, le numéro du cristal visé n'est pas encore arrivé : on suppose qu'il en reste.
            boolean crystals = guardian.getEntityData().get(DraconicGuardianEntity.CRYSTAL_ID) != -1 || (view.now == null && guardian.getHealth() >= guardian.getMaxHealth());
            if (view.update(of(crystals, guardian.getShieldPower(), guardian.deathTicks > 0), guardian.tickCount)) GuardianVoice.shout(guardian);
        }
        return view;
    }
}
