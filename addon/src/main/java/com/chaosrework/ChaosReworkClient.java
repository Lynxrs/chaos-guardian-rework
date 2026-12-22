package com.chaosrework;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Côté client seulement : bouton « Config » dans la liste des mods (réglages modifiables en jeu). */
@Mod(value = ChaosRework.MODID, dist = Dist.CLIENT)
public final class ChaosReworkClient {
    public ChaosReworkClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        EffectRenderer.init();
    }
}
