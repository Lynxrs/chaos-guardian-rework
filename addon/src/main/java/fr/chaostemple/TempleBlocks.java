package fr.chaostemple;

import java.util.function.Function;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Blocs décoratifs aux couleurs de Draconic Evolution. Ils se fabriquent et se récupèrent, mais ne donnent jamais de draconium. */
public final class TempleBlocks {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ChaosTemple.ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ChaosTemple.ID);

    public static final DeferredBlock<Block> BRICKS = cube("draconium_bricks", 0), CRACKED = cube("cracked_draconium_bricks", 0), CHISELED = cube("chiseled_draconium", 0),
            PLATING = cube("draconium_plating", 0), AWAKENED = cube("awakened_plating", 0), EYE = cube("dragon_eye", 9), PANEL = cube("energy_panel", 8),
            LAMP = cube("draconium_lamp", 15), PLASMA = cube("reactor_plasma", 15), ROCK = cube("chaos_rock", 0), VIOLET_ROCK = cube("draconium_rock", 0),
            VEIN = cube("draconium_vein", 3), SHARD = cube("chaos_shard", 0), MOSS = cube("draconium_moss", 0), LEAVES = cube("draconium_leaves", 0);
    public static final DeferredBlock<Block> INFECTED = cube("infected_end_stone", 0), INFECTED_BRICKS = cube("infected_end_stone_bricks", 0), CORRUPTED = cube("corrupted_end_stone", 0), CORRUPTED_BRICKS = cube("corrupted_end_stone_bricks", 0), SPIKES = plant("crystal_spikes", 6), SPROUTS = plant("draconium_sprouts", 0), BLOOM = add("draconium_bloom", GlowPlantBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).noCollission().noOcclusion().instabreak().sound(SoundType.ROOTS).pushReaction(PushReaction.DESTROY).lightLevel(l -> 9)), VINES = plant("draconium_vines", 5);
    /** Bûche des arbres de l'île ; le reste du bois est dans {@link DraconiumWood}. */
    public static final DeferredBlock<Block> LOG = add("draconium_log", p -> new DraconiumWood.Log(() -> DraconiumWood.STRIPPED_LOG.get(), p), DraconiumWood.trunk());
    public static final DeferredBlock<Block> BRICK_STAIRS = add("draconium_brick_stairs", p -> new StairBlock(BRICKS.get().defaultBlockState(), p) {}, solid(0)), BRICK_SLAB = add("draconium_brick_slab", SlabBlock::new, solid(0)), BRICK_WALL = add("draconium_brick_wall", WallBlock::new, solid(0).forceSolidOn()),
            PLATING_STAIRS = add("draconium_plating_stairs", p -> new StairBlock(PLATING.get().defaultBlockState(), p) {}, solid(0)), PLATING_SLAB = add("draconium_plating_slab", SlabBlock::new, solid(0)), PLATING_WALL = add("draconium_plating_wall", WallBlock::new, solid(0).forceSolidOn()),
            AWAKENED_STAIRS = add("awakened_plating_stairs", p -> new StairBlock(AWAKENED.get().defaultBlockState(), p) {}, solid(0)), AWAKENED_SLAB = add("awakened_plating_slab", SlabBlock::new, solid(0));

    public static final DeferredBlock<Block> VIOLET = cube("violet_crystal", 10), PINK = cube("pink_crystal", 10), ORANGE = cube("orange_crystal", 11), YELLOW = cube("yellow_crystal", 12), RED = cube("red_crystal", 10);
    /** Pointes de cristal : une couleur par cristal, plus le plasma. */
    public static final DeferredBlock<Block> ORANGE_SPIKES = plant("orange_crystal_spikes", 7), PINK_SPIKES = plant("pink_crystal_spikes", 6), YELLOW_SPIKES = plant("yellow_crystal_spikes", 8), RED_SPIKES = plant("red_crystal_spikes", 6), PLASMA_SPIKES = plant("plasma_spikes", 9);

    /** Chaos liquide des rivières et des cascades, violet ou orange. */
    public static final DeferredBlock<Block> LIQUID = add("chaos_liquid", p -> new ChaosLiquidBlock(ChaosFluid.LIQUID, p), liquid(MapColor.COLOR_PURPLE)), MOLTEN = add("molten_chaos", p -> new ChaosLiquidBlock(ChaosFluid.MOLTEN, p), liquid(MapColor.COLOR_ORANGE));
    public static final DeferredBlock<Block> SAPLING = add("draconium_sapling", DraconiumSaplingBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).noCollission().randomTicks().instabreak().sound(SoundType.CHERRY_SAPLING).pushReaction(PushReaction.DESTROY).lightLevel(s -> 5));

    private static BlockBehaviour.Properties liquid(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).noCollission().noOcclusion().replaceable().liquid().strength(100, 1200).sound(SoundType.EMPTY).lightLevel(s -> 11).pushReaction(PushReaction.DESTROY)
                .isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false);
    }

    private TempleBlocks() {}

    private static BlockBehaviour.Properties solid(int light) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(2.5F, 1200).sound(SoundType.DEEPSLATE_BRICKS).lightLevel(s -> light);
    }

    private static DeferredBlock<Block> cube(String name, int light) {
        return add(name, Block::new, solid(light));
    }

    private static DeferredBlock<Block> plant(String name, int light) {
        return add(name, Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).noCollission().noOcclusion().instabreak().sound(SoundType.ROOTS).pushReaction(PushReaction.DESTROY).lightLevel(s -> light));
    }

    static DeferredBlock<Block> add(String name, Function<BlockBehaviour.Properties, ? extends Block> make, BlockBehaviour.Properties props) {
        DeferredBlock<Block> block = BLOCKS.register(name, () -> make.apply(props));
        ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    public static BlockState of(DeferredBlock<Block> block) {
        return block.get().defaultBlockState();
    }
}
