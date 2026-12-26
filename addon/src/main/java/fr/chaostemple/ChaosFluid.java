package fr.chaostemple;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Le chaos liquide est un vrai fluide pour le jeu : même nage, même courant, même rendu que l'eau. Seule différence, il ne se répand
 * jamais : le sens du courant est écrit dans chaque case, donc une rivière ne coûte rien et ne déborde pas.
 */
public final class ChaosFluid extends Fluid {
    static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, ChaosTemple.ID);
    static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, ChaosTemple.ID);

    public static final DeferredHolder<FluidType, FluidType> LIQUID_TYPE = type("chaos_liquid"), MOLTEN_TYPE = type("molten_chaos");
    public static final DeferredHolder<Fluid, ChaosFluid> LIQUID = FLUIDS.register("chaos_liquid", () -> new ChaosFluid(LIQUID_TYPE, () -> TempleBlocks.of(TempleBlocks.LIQUID))),
            MOLTEN = FLUIDS.register("molten_chaos", () -> new ChaosFluid(MOLTEN_TYPE, () -> TempleBlocks.of(TempleBlocks.MOLTEN)));

    /** Courant pour chaque valeur de FLOW : 0 immobile, puis huit directions à partir de l'est. */
    private static final Vec3[] CURRENT = new Vec3[9];

    static {
        CURRENT[0] = Vec3.ZERO;
        for (int k = 0; k < 8; k++) CURRENT[k + 1] = new Vec3(Math.cos(k * Math.PI / 4), 0, Math.sin(k * Math.PI / 4));
    }

    private final Supplier<FluidType> type;
    private final Supplier<BlockState> block;

    private ChaosFluid(Supplier<FluidType> type, Supplier<BlockState> block) {
        this.type = type;
        this.block = block;
        registerDefaultState(getStateDefinition().any().setValue(ChaosLiquidBlock.FLOW, 0).setValue(ChaosLiquidBlock.FALLING, false));
    }

    /** Réglages de l'eau, mais on ne s'y noie pas : on peut y tomber en plein combat. */
    private static DeferredHolder<FluidType, FluidType> type(String name) {
        return TYPES.register(name, () -> new FluidType(FluidType.Properties.create().descriptionId("block.betterchaosguardian." + name).canSwim(true).canDrown(false).canPushEntity(true).fallDistanceModifier(0).supportsBoating(true).lightLevel(11)));
    }

    @Override
    public FluidType getFluidType() { return type.get(); }

    @Override
    protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
        builder.add(ChaosLiquidBlock.FLOW, ChaosLiquidBlock.FALLING);
    }

    @Override
    public Item getBucket() { return Items.AIR; }

    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid other, Direction side) { return false; }

    @Override
    protected Vec3 getFlow(BlockGetter level, BlockPos pos, FluidState state) {
        Vec3 way = CURRENT[state.getValue(ChaosLiquidBlock.FLOW)];
        return state.getValue(ChaosLiquidBlock.FALLING) ? way.add(0, -6, 0).normalize() : way;
    }

    @Override
    public int getTickDelay(LevelReader level) { return 5; }

    @Override
    protected float getExplosionResistance() { return 100; }

    @Override
    public float getHeight(FluidState state, BlockGetter level, BlockPos pos) {
        return level.getFluidState(pos.above()).getType() == this ? 1 : getOwnHeight(state);
    }

    @Override
    public float getOwnHeight(FluidState state) { return 8 / 9F; }

    @Override
    protected BlockState createLegacyBlock(FluidState state) {
        return block.get().setValue(ChaosLiquidBlock.FLOW, state.getValue(ChaosLiquidBlock.FLOW)).setValue(ChaosLiquidBlock.FALLING, state.getValue(ChaosLiquidBlock.FALLING));
    }

    @Override
    public boolean isSource(FluidState state) { return !state.getValue(ChaosLiquidBlock.FALLING); }

    @Override
    public int getAmount(FluidState state) { return 8; }

    @Override
    public VoxelShape getShape(FluidState state, BlockGetter level, BlockPos pos) {
        return Shapes.box(0, 0, 0, 1, state.getHeight(level, pos), 1);
    }
}
