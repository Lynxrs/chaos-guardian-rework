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
    public static final String MODID = "betterchaosguardian";
    public static final Logger LOGGER = LogUtils.getLogger();
    private static boolean serverRunning;
    /** Faux si les points d'accroche dans DE ne se sont pas appliqués (version de DE différente) : l'addon se met en pause. */
    public static boolean hooksOk = true;

    public ChaosRework(IEventBus modBus, ModContainer container) {
        Legacy.config();
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        fr.chaostemple.ChaosTemple.register(modBus);
        ModItems.register(modBus);
        ModTab.register(modBus);
        modBus.addListener(RegisterPayloadHandlersEvent.class, Impulse::register);
        modBus.addListener(RegisterPayloadHandlersEvent.class, Effect::register);
        modBus.addListener(ModConfigEvent.Loading.class, e -> onConfigChanged());
        modBus.addListener(ModConfigEvent.Reloading.class, e -> onConfigChanged());

        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> FightController.tickAll());
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, DeathBlast::tick);
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, DeathBlast::stopped);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> Surge.tick());
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> Surge.clear());
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre.class, Surge::spare);
        // Les Drakelins blessent, mais n'abîment jamais le décor : ni leurs crânes, ni leur arrivée.
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate.class, e -> {
            if (Config.on() && drakelin(e.getExplosion().getDirectSourceEntity())) e.getAffectedBlocks().clear();
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityMobGriefingEvent.class, e -> {
            if (Config.on() && drakelin(e.getEntity())) e.setCanGrief(false);
        });
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, e -> {
            if (!e.getLevel().isClientSide() && e.getEntity() instanceof DraconicGuardianEntity g) FightController.track(g, e.loadedFromDisk());
        });
        NeoForge.EVENT_BUS.addListener(EntityLeaveLevelEvent.class, e -> {
            if (!e.getLevel().isClientSide() && e.getEntity() instanceof DraconicGuardianEntity g) FightController.untrack(g);
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking.class, e -> {
            if (e.getTarget() instanceof DraconicGuardianEntity g && e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) Opening.joined(g, p);
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, net.neoforged.neoforge.event.entity.living.LivingDeathEvent.class, e -> {
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) Islands.died(p);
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

    /** Un Drakelin, ou l'un des crânes qu'il lance. */
    private static boolean drakelin(net.minecraft.world.entity.Entity entity) {
        if (entity instanceof net.minecraft.world.entity.projectile.Projectile p) entity = p.getOwner();
        return entity instanceof com.brandon3055.draconicevolution.entity.guardian.GuardianWither;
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
            LOGGER.error("[Better Chaos Guardian] Impossible de charger les classes du Chaos Guardian de DE", t);
        }
        if (hooksOk) LOGGER.info("[Better Chaos Guardian] Accroches dans Draconic Evolution en place, addon actif");
        else LOGGER.error("[Better Chaos Guardian] Les accroches dans Draconic Evolution ne se sont pas appliquées (version de DE différente ?) : addon désactivé, combat de base");
    }

    public static void reloadAll() {
        onConfigChanged();
        LootTable.load();
    }
}
