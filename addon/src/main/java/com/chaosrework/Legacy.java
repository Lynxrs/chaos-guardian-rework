package com.chaosrework;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Avant la version 1.0.0, le mod en faisait deux (« chaosrework » et « chaostemple ») : les mondes et les réglages d'alors restent valables. */
public final class Legacy {
    private Legacy() {}

    /** À appeler avant l'enregistrement : l'ancien nom de chaque élément mène au nouveau. */
    public static void alias(DeferredRegister<?> register, String oldNamespace) {
        for (DeferredHolder<?, ?> entry : register.getEntries())
            register.addAlias(ResourceLocation.fromNamespaceAndPath(oldNamespace, entry.getId().getPath()), entry.getId());
    }

    /** Reprend l'ancien fichier de réglages s'il n'y en a pas encore de nouveau. L'ancien reste en place. */
    static void config() {
        Path dir = FMLPaths.CONFIGDIR.get(), old = dir.resolve("chaosrework-common.toml"), now = dir.resolve(ChaosRework.MODID + "-common.toml");
        if (!Files.exists(old) || Files.exists(now)) return;
        try {
            Files.copy(old, now);
            ChaosRework.LOGGER.info("[Better Chaos Guardian] Réglages repris de {}", old.getFileName());
        } catch (IOException e) {
            ChaosRework.LOGGER.warn("[Better Chaos Guardian] Anciens réglages illisibles, valeurs par défaut utilisées", e);
        }
    }
}
