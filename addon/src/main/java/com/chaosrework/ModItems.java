package com.chaosrework;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Sceau du Chaos (ré-invocation du Gardien en survie) et ses trois composants. Recettes : data/betterchaosguardian/recipe. */
public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ChaosRework.MODID);

    public static final DeferredItem<Item> CRACKED_HEART = ITEMS.registerItem("cracked_heart",
            p -> new ComponentItem(p), new Item.Properties().rarity(Rarity.RARE).stacksTo(16));
    public static final DeferredItem<Item> SUMMONING_SHARD = ITEMS.registerItem("summoning_shard",
            p -> new ComponentItem(p), new Item.Properties().rarity(Rarity.RARE).stacksTo(16));
    public static final DeferredItem<Item> GUARDIAN_EYE = ITEMS.registerItem("guardian_eye",
            p -> new ComponentItem(p), new Item.Properties().rarity(Rarity.RARE).stacksTo(16));
    public static final DeferredItem<Item> CHAOS_SEAL = ITEMS.registerItem("chaos_seal",
            ChaosSealItem::new, new Item.Properties().rarity(Rarity.EPIC).stacksTo(16));

    private ModItems() {}

    public static void register(IEventBus modBus) {
        Legacy.alias(ITEMS, "chaosrework");
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey().location().getPath().equals("ingredients")) {
                e.accept(CRACKED_HEART);
                e.accept(SUMMONING_SHARD);
                e.accept(GUARDIAN_EYE);
            } else if (e.getTabKey().location().getPath().equals("tools_and_utilities")) {
                e.accept(CHAOS_SEAL);
            }
        });
    }
}
