package com.chaosrework;

import fr.chaostemple.TempleBlocks;
import fr.chaostemple.guardian.Drakelin;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Onglet créatif avec tout le contenu du mod. JEI ne montre que ce qui est rangé dans un onglet. */
final class ModTab {
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ChaosRework.MODID);

    static {
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.betterchaosguardian"))
                .icon(() -> ModItems.CHAOS_SEAL.get().getDefaultInstance())
                .displayItems((parameters, output) -> {
                    for (DeferredRegister<net.minecraft.world.item.Item> items : java.util.List.of(ModItems.ITEMS, TempleBlocks.ITEMS, Drakelin.ITEMS))
                        for (DeferredHolder<net.minecraft.world.item.Item, ?> item : items.getEntries()) output.accept(item.get());
                }).build());
    }

    private ModTab() {}

    static void register(IEventBus modBus) {
        TABS.register(modBus);
    }
}
