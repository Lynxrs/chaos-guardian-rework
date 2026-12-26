package fr.chaostemple;

import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SignItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

/** Le bois des arbres de draconium, en set complet. Comme les bois du Nether, il ne brûle pas et n'a pas de bateau. */
public final class DraconiumWood {
    /** Le nom mène aux textures : celles du chêne noir, recolorées par la palette « ct_drac » (assets/minecraft/atlases/signs.json). */
    public static final WoodType TYPE = WoodType.register(new WoodType("minecraft:dark_oak_ct_drac", BlockSetType.CRIMSON, SoundType.NETHER_WOOD, SoundType.NETHER_WOOD_HANGING_SIGN,
            SoundEvents.NETHER_WOOD_FENCE_GATE_CLOSE, SoundEvents.NETHER_WOOD_FENCE_GATE_OPEN));

    public static final DeferredBlock<Block> STRIPPED_LOG = TempleBlocks.add("stripped_draconium_log", RotatedPillarBlock::new, trunk()),
            STRIPPED_WOOD = TempleBlocks.add("stripped_draconium_wood", RotatedPillarBlock::new, trunk()),
            WOOD = TempleBlocks.add("draconium_wood", p -> new Log(STRIPPED_WOOD, p), trunk()),
            PLANKS = TempleBlocks.add("draconium_planks", Block::new, planks()),
            STAIRS = TempleBlocks.add("draconium_stairs", p -> new StairBlock(PLANKS.get().defaultBlockState(), p) {}, planks()),
            SLAB = TempleBlocks.add("draconium_slab", SlabBlock::new, planks()),
            FENCE = TempleBlocks.add("draconium_fence", FenceBlock::new, planks().forceSolidOn()),
            GATE = TempleBlocks.add("draconium_fence_gate", p -> new FenceGateBlock(TYPE, p), planks().forceSolidOn());
    public static final DeferredBlock<Block> DOOR = TempleBlocks.BLOCKS.register("draconium_door", () -> new DoorBlock(TYPE.setType(), planks().strength(3).noOcclusion().pushReaction(PushReaction.DESTROY)));
    public static final DeferredBlock<Block> TRAPDOOR = TempleBlocks.add("draconium_trapdoor", p -> new TrapDoorBlock(TYPE.setType(), p), planks().strength(3).noOcclusion().isValidSpawn((s, l, at, t) -> false)),
            BUTTON = TempleBlocks.add("draconium_button", p -> new ButtonBlock(TYPE.setType(), 30, p), planks().strength(0.5F).noCollission().pushReaction(PushReaction.DESTROY)),
            PLATE = TempleBlocks.add("draconium_pressure_plate", p -> new PressurePlateBlock(TYPE.setType(), p), planks().strength(0.5F).forceSolidOn().noCollission().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<Block> SIGN = TempleBlocks.BLOCKS.register("draconium_sign", () -> new StandingSignBlock(TYPE, sign())),
            WALL_SIGN = TempleBlocks.BLOCKS.register("draconium_wall_sign", () -> new WallSignBlock(TYPE, sign().lootFrom(SIGN))),
            HANGING_SIGN = TempleBlocks.BLOCKS.register("draconium_hanging_sign", () -> new CeilingHangingSignBlock(TYPE, sign())),
            WALL_HANGING_SIGN = TempleBlocks.BLOCKS.register("draconium_wall_hanging_sign", () -> new WallHangingSignBlock(TYPE, sign().lootFrom(HANGING_SIGN)));

    static {
        TempleBlocks.ITEMS.register("draconium_door", () -> new DoubleHighBlockItem(DOOR.get(), new Item.Properties()));
        TempleBlocks.ITEMS.register("draconium_sign", () -> new SignItem(new Item.Properties().stacksTo(16), SIGN.get(), WALL_SIGN.get()));
        TempleBlocks.ITEMS.register("draconium_hanging_sign", () -> new HangingSignItem(HANGING_SIGN.get(), WALL_HANGING_SIGN.get(), new Item.Properties().stacksTo(16)));
    }

    private DraconiumWood() {}

    /** Les panneaux utilisent ceux de Minecraft : il faut leur dire que nos blocs en sont. */
    static void signs(BlockEntityTypeAddBlocksEvent event) {
        event.modify(BlockEntityType.SIGN, SIGN.get(), WALL_SIGN.get());
        event.modify(BlockEntityType.HANGING_SIGN, HANGING_SIGN.get(), WALL_HANGING_SIGN.get());
    }

    /** Troncs : ils résistent aux explosions du combat, comme le reste du temple. */
    static BlockBehaviour.Properties trunk() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(2, 1200).sound(SoundType.NETHER_WOOD);
    }

    private static BlockBehaviour.Properties planks() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(2, 3).sound(SoundType.NETHER_WOOD);
    }

    private static BlockBehaviour.Properties sign() {
        return planks().strength(1).forceSolidOn().noCollission();
    }

    /** Bûche ou bois que la hache écorce. */
    static final class Log extends RotatedPillarBlock {
        private final Supplier<Block> stripped;

        Log(Supplier<Block> stripped, BlockBehaviour.Properties properties) {
            super(properties);
            this.stripped = stripped;
        }

        @Override
        public BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
            return ability == ItemAbilities.AXE_STRIP ? stripped.get().defaultBlockState().setValue(AXIS, state.getValue(AXIS)) : super.getToolModifiedState(state, context, ability, simulate);
        }
    }
}
