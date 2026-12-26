package com.chaosrework;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Côté client seulement : bouton « Config » dans la liste des mods (réglages modifiables en jeu). */
@Mod(value = ChaosRework.MODID, dist = Dist.CLIENT)
public final class ChaosReworkClient {
    public ChaosReworkClient(net.neoforged.bus.api.IEventBus modBus, ModContainer container) {
        fr.chaostemple.client.ChaosTempleClient.register(modBus);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        EffectRenderer.init();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ItemTooltipEvent.class, ChaosReworkClient::describe);
    }

    /** Explique nos enchantements sur leurs livres, sauf si un autre mod (Enchantment Descriptions...) l'a déjà fait avec la même clé. */
    private static void describe(ItemTooltipEvent event) {
        ItemEnchantments stored = event.getItemStack().get(DataComponents.STORED_ENCHANTMENTS);
        if (stored == null) return;
        for (Holder<Enchantment> holder : stored.keySet()) {
            ResourceKey<Enchantment> id = holder.unwrapKey().orElse(null);
            if (id == null || !id.location().getNamespace().equals(ChaosRework.MODID)) continue;
            Component text = Component.translatable(id.location().toLanguageKey("enchantment", "desc")).withStyle(ChatFormatting.DARK_GRAY);
            String name = Enchantment.getFullname(holder, stored.getLevel(holder)).getString();
            int at = event.getToolTip().size();
            for (int i = 0; i < event.getToolTip().size(); i++) {
                String line = event.getToolTip().get(i).getString();
                if (line.contains(text.getString())) return;
                if (line.equals(name)) at = i + 1;
            }
            event.getToolTip().add(at, text);
        }
    }
}
