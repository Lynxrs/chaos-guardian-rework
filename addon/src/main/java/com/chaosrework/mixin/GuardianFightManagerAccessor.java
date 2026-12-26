package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.GuardianFightManager;
import com.brandon3055.draconicevolution.world.ShieldedServerBossInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Accès aux champs privés du gestionnaire de combat de DE (réapparition du Gardien). */
@Mixin(value = GuardianFightManager.class, remap = false)
public interface GuardianFightManagerAccessor {
    @Accessor("guardianKilled")
    boolean chaosrework$isGuardianKilled();

    @Accessor("guardianKilled")
    void chaosrework$setGuardianKilled(boolean killed);

    @Accessor("bossInfo")
    ShieldedServerBossInfo chaosrework$getBossInfo();

    @org.spongepowered.asm.mixin.gen.Invoker("findAliveCrystals")
    void chaosrework$findAliveCrystals();

    @Accessor("respawnStateTicks")
    void chaosrework$setRespawnStateTicks(int ticks);
}
