package dev.q.hammerspace.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.jspecify.annotations.Nullable;

/**
 * Void Tile, with connected textures.
 *
 * <p>The floor is one continuous astral inlay four blocks across: {@link #U} and {@link #V} pick which slice
 * of it this block shows, from its position, so a whole floor reads as a single surface rather than a grid
 * of repeated squares. The four side flags say whether another Void Tile sits next to it; a silver trim is
 * drawn only along edges that have none, so a floor is framed around its outline and nowhere else.
 */
public class VoidTileBlock extends Block {
    public static final MapCodec<VoidTileBlock> CODEC = simpleCodec(VoidTileBlock::new);

    public static final IntegerProperty U = IntegerProperty.create("u", 0, 3);
    public static final IntegerProperty V = IntegerProperty.create("v", 0, 3);
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;

    public VoidTileBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(U, 0).setValue(V, 0)
                .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(U, V, NORTH, EAST, SOUTH, WEST);
    }

    public static BooleanProperty sideProperty(Direction direction) {
        return switch (direction) {
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            default -> WEST;
        };
    }

    /** The slice of the four-block inlay for this position. */
    public BlockState slice(BlockPos pos) {
        return defaultBlockState().setValue(U, Math.floorMod(pos.getX(), 4)).setValue(V, Math.floorMod(pos.getZ(), 4));
    }

    /** The state for this position, connected to whichever neighbours are already Void Tile. */
    public BlockState stateAt(BlockGetter level, BlockPos pos) {
        BlockState state = slice(pos);
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            state = state.setValue(sideProperty(direction), level.getBlockState(pos.relative(direction)).is(this));
        }
        return state;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return stateAt(context.getLevel(), context.getClickedPos());
    }

    /** A new tile joins up with its neighbours: their trim on that side goes away. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        setNeighbourSides(level, pos, true);
    }

    /** A removed tile (creative mode) leaves its neighbours with a trimmed edge again. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        setNeighbourSides(level, pos, false);
        return super.playerWillDestroy(level, pos, state, player);
    }

    private void setNeighbourSides(Level level, BlockPos pos, boolean connected) {
        if (level.isClientSide()) {
            return;
        }
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos neighbour = pos.relative(direction);
            BlockState other = level.getBlockState(neighbour);
            if (other.is(this)) {
                level.setBlock(neighbour, other.setValue(sideProperty(direction.getOpposite()), connected), Block.UPDATE_CLIENTS);
            }
        }
    }
}
