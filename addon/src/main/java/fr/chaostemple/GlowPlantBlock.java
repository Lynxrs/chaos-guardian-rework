package fr.chaostemple;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Fleur de draconium : de rares lueurs s'en échappent et montent, comme des lucioles. */
public class GlowPlantBlock extends Block {
    public GlowPlantBlock(BlockBehaviour.Properties properties) { super(properties); }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(5) == 0) level.addParticle(ParticleTypes.END_ROD, pos.getX() + random.nextDouble() * 3 - 1, pos.getY() + 0.4 + random.nextDouble() * 1.6, pos.getZ() + random.nextDouble() * 3 - 1, (random.nextDouble() - 0.5) * 0.03, 0.008, (random.nextDouble() - 0.5) * 0.03);
    }
}
