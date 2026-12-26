package fr.chaostemple;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import fr.chaostemple.arena.RebuildCommand;
import fr.chaostemple.arena.TempleIslandFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Temple du Chaos : habille l'île et le Gardien du Chaos de Draconic Evolution sans toucher au combat. */
public final class ChaosTemple {
    public static final String ID = com.chaosrework.ChaosRework.MODID;
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ID);

    public static final TagKey<Block> GUARDIAN_PROOF = BlockTags.create(ResourceLocation.fromNamespaceAndPath(ID, "guardian_proof"));

    static {
        // Référencée par data/draconicevolution/worldgen/configured_feature/chaos_island.json
        FEATURES.register("temple_island", () -> new TempleIslandFeature(NoneFeatureConfiguration.CODEC));
    }

    private ChaosTemple() {}

    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
        modBus.addListener(DraconiumWood::signs); // charge aussi la classe, avant l'enregistrement des blocs
        for (DeferredRegister<?> r : java.util.List.of(ChaosFluid.TYPES, ChaosFluid.FLUIDS, TempleBlocks.BLOCKS, TempleBlocks.ITEMS)) com.chaosrework.Legacy.alias(r, "chaostemple");
        ChaosFluid.TYPES.register(modBus);
        ChaosFluid.FLUIDS.register(modBus);
        TempleBlocks.BLOCKS.register(modBus);
        TempleBlocks.ITEMS.register(modBus);
        fr.chaostemple.guardian.Drakelin.register(modBus);
        modBus.addListener(fr.chaostemple.guardian.MotionPacket::register);
        modBus.addListener(fr.chaostemple.guardian.GrabPacket::register);
        NeoForge.EVENT_BUS.addListener(ChaosTemple::protectTemple);
        NeoForge.EVENT_BUS.addListener(RebuildCommand::tick);
        NeoForge.EVENT_BUS.addListener(RebuildCommand::stopped);
        NeoForge.EVENT_BUS.addListener(fr.chaostemple.arena.EyeOpening::tick);
        NeoForge.EVENT_BUS.addListener(fr.chaostemple.arena.EyeOpening::stopped);
    }

    /** L'île d'origine (pierre de l'End, obsidienne) résistait au passage du Gardien : le temple aussi. */
    private static void protectTemple(LivingDestroyBlockEvent event) {
        if (event.getEntity() instanceof DraconicGuardianEntity && event.getState().is(GUARDIAN_PROOF)) event.setCanceled(true);
    }
}
