package fr.chaostemple.arena;

import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.world.ChaosIslandFeature;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Génère l'île d'origine (cristal, gestionnaire de combat, relief), puis pose le temple par-dessus. */
public class TempleIslandFeature extends ChaosIslandFeature {
    public TempleIslandFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        boolean changed = super.place(context);
        if (!DEConfig.chaosIslandEnabled || DEConfig.chaosIslandVoidMode) return changed;

        ChunkPos chunk = new ChunkPos(context.origin());
        ChunkPos spawn = getClosestSpawn(chunk);
        if (spawn.x == 0 && spawn.z == 0) return changed;

        BlockPos arena = spawn.getBlockAt(0, DEConfig.chaosIslandYPosition, 0);
        return TempleBuilder.apply(context.level(), chunk, arena) | changed;
    }
}
