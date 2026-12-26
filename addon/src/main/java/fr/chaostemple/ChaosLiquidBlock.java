package fr.chaostemple;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Une case de chaos liquide. Le jeu la dessine et la fait nager comme de l'eau ; rien ne la fait bouger toute seule. */
public class ChaosLiquidBlock extends Block {
    /** Sens du courant : 0 immobile, puis huit directions à partir de l'est, par huitièmes de tour. */
    public static final IntegerProperty FLOW = IntegerProperty.create("flow", 0, 8);
    /** Vrai dans une chute. */
    public static final BooleanProperty FALLING = BooleanProperty.create("falling");

    private final Supplier<ChaosFluid> fluid;

    public ChaosLiquidBlock(Supplier<ChaosFluid> fluid, BlockBehaviour.Properties properties) {
        super(properties);
        this.fluid = fluid;
        registerDefaultState(defaultBlockState().setValue(FLOW, 0).setValue(FALLING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FLOW, FALLING);
    }

    /** Valeur de FLOW la plus proche d'une direction. */
    public static int flow(double dx, double dz) {
        return Math.hypot(dx, dz) < 1e-3 ? 0 : 1 + Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return fluid.get().defaultFluidState().setValue(FLOW, state.getValue(FLOW)).setValue(FALLING, state.getValue(FALLING));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return Shapes.empty(); }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) { return false; }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) { return true; }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!level.getBlockState(pos.above()).isAir()) return;
        if (random.nextInt(14) == 0) level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.END_ROD : ParticleTypes.WITCH, pos.getX() + random.nextDouble(), pos.getY() + 0.95, pos.getZ() + random.nextDouble(), 0, 0.02, 0);
        if (state.getValue(FLOW) != 0 && random.nextInt(90) == 0) level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, net.minecraft.sounds.SoundEvents.WATER_AMBIENT, net.minecraft.sounds.SoundSource.BLOCKS, random.nextFloat() * 0.25F + 0.6F, random.nextFloat() * 0.4F + 0.4F, false);
    }
}
