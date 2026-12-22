package com.chaosrework;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

/** Point d'entrée de l'addon. La logique du combat tourne côté serveur ; les objets existent des deux côtés. */
@Mod(ChaosRework.MODID)
public final class ChaosRework {
    public static final String MODID = "chaosrework";
    public static final Logger LOGGER = LogUtils.getLogger();
    private static boolean serverRunning;
    /** Faux si les points d'accroche dans DE ne se sont pas appliqués (version de DE différente) : l'addon se met en pause. */
    public static boolean hooksOk = true;

    public ChaosRework(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        ModItems.register(modBus);
        modBus.addListener(RegisterPayloadHandlersEvent.class, Impulse::register);
        modBus.addListener(RegisterPayloadHandlersEvent.class, Effect::register);
        modBus.addListener(ModConfigEvent.Loading.class, e -> onConfigChanged());
        modBus.addListener(ModConfigEvent.Reloading.class, e -> onConfigChanged());

        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> FightController.tickAll());
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, e -> {
            if (!e.getLevel().isClientSide() && e.getEntity() instanceof DraconicGuardianEntity g) FightController.track(g);
        });
        NeoForge.EVENT_BUS.addListener(EntityLeaveLevelEvent.class, e -> {
            if (!e.getLevel().isClientSide() && e.getEntity() instanceof DraconicGuardianEntity g) FightController.untrack(g);
        });
        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, e -> {
            if (e.getEntity() instanceof Player p && !p.level().isClientSide()) {
                e.setAmount(FightController.modifyOutgoingDamage(p, e.getSource(), e.getAmount()));
            }
        });
        NeoForge.EVENT_BUS.addListener(LivingFallEvent.class, e -> {
            if (e.getEntity() instanceof Player p && !p.level().isClientSide() && FightController.fallProtected(p)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> Commands.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, e -> {
            serverRunning = true;
            checkHooks();
            LootTable.load();
            FightController.applyPhaseWeights();
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> {
            serverRunning = false;
            FightController.clear();
        });
    }

    /** Fichier TOML chargé ou modifié (NeoForge le relit tout seul à chaque enregistrement). */
    private static void onConfigChanged() {
        Signs.clearCache();
        Warnings.reset();
        if (serverRunning) FightController.applyPhaseWeights();
    }

    /** Charge les classes de DE modifiées et vérifie que les accroches sont en place. */
    private static void checkHooks() {
        try {
            hooksOk = com.chaosrework.mixin.PhaseAccessor.class.isAssignableFrom(com.brandon3055.draconicevolution.entity.guardian.control.Phase.class)
                    && com.chaosrework.mixin.LaserBeamPhaseAccessor.class.isAssignableFrom(com.brandon3055.draconicevolution.entity.guardian.control.LaserBeamPhase.class)
                    && com.chaosrework.mixin.ChargeUpPhaseAccessor.class.isAssignableFrom(com.brandon3055.draconicevolution.entity.guardian.control.ChargeUpPhase.class);
            for (String name : new String[]{"control.PhaseManager", "control.StartPhase", "control.ChargingPlayerPhase", "control.GroundEffectPhase",
                    "GuardianFightManager", "DraconicGuardianEntity"}) {
                Class.forName("com.brandon3055.draconicevolution.entity.guardian." + name);
            }
            Class.forName("com.brandon3055.draconicevolution.entity.GuardianCrystalEntity");
        } catch (Throwable t) {
            hooksOk = false;
            LOGGER.error("[Chaos Guardian Rework] Impossible de charger les classes du Chaos Guardian de DE", t);
        }
        if (hooksOk) LOGGER.info("[Chaos Guardian Rework] Accroches dans Draconic Evolution en place, addon actif");
        else LOGGER.error("[Chaos Guardian Rework] Les accroches dans Draconic Evolution ne se sont pas appliquées (version de DE différente ?) : addon désactivé, combat de base");
    }

    public static void reloadAll() {
        onConfigChanged();
        LootTable.load();
    }
}
