package fr.chaostemple.guardian;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianPartEntity;
import com.brandon3055.draconicevolution.entity.guardian.GuardianWither;
import fr.chaostemple.ChaosTemple;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Serviteur du Gardien, à la place du Guardian Wither de DE. Il en hérite (vie, vol, crânes) : tout ce que DE et l'addon prévoient pour ce dernier vaut aussi pour lui. */
public class Drakelin extends GuardianWither {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, ChaosTemple.ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ChaosTemple.ID);

    public static final DeferredHolder<EntityType<?>, EntityType<Drakelin>> TYPE = TYPES.register("drakelin", () -> EntityType.Builder.of(Drakelin::new, MobCategory.MONSTER)
            .fireImmune().immuneTo(Blocks.WITHER_ROSE).sized(2, 2.9F).eyeHeight(2.5F).clientTrackingRange(10).build("drakelin"));
    private static final DeferredHolder<Item, Item> EGG = ITEMS.register("drakelin_spawn_egg", () -> new DeferredSpawnEggItem(TYPE, 0x2A1440, 0xB44CFF, new Item.Properties()));

    public Drakelin(EntityType<? extends WitherBoss> type, Level level) {
        super(type, level);
        // Sa portée de 200 blocs lui faisait explorer des milliers de cases vers un joueur en vol, à chaque tick. Un dixième suffit pour s'approcher.
        getNavigation().setMaxVisitedNodesMultiplier(0.1F);
    }

    public static void register(IEventBus modBus) {
        com.chaosrework.Legacy.alias(TYPES, "chaostemple");
        com.chaosrework.Legacy.alias(ITEMS, "chaostemple");
        TYPES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(TYPE.get(), createAttributes().build()));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) e.accept(EGG.get());
        });
    }

    /** Il n'en veut qu'aux joueurs : jamais au Gardien qui l'a appelé, ni aux autres Drakelins. Vaut pour ses trois têtes. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return target instanceof Player && super.canAttack(target);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target == null || target instanceof Player) super.setTarget(target);
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        return brood(other) || super.isAlliedTo(other);
    }

    /** Ni les coups, ni les boules de feu, ni les rayons du Gardien ne le touchent. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !brood(source.getEntity()) && !brood(source.getDirectEntity()) && super.hurt(source, amount);
    }

    private static boolean brood(@Nullable Entity e) {
        return e instanceof DraconicGuardianEntity || e instanceof DraconicGuardianPartEntity || e instanceof GuardianWither;
    }
}
