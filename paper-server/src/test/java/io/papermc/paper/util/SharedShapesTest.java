package io.papermc.paper.util;

import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.bukkit.support.environment.AllFeatures;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@AllFeatures
class SharedShapesTest {

    @Test
    void everyBlockStateKeepsItsShapes() throws ReflectiveOperationException {
        final Method calculateFace = VoxelShape.class.getDeclaredMethod("calculateFace", Direction.class);
        final Method collision = BlockBehaviour.class.getDeclaredMethod("getCollisionShape", BlockState.class, BlockGetter.class, BlockPos.class, CollisionContext.class);
        final Method occlusion = BlockBehaviour.class.getDeclaredMethod("getOcclusionShape", BlockState.class);
        calculateFace.setAccessible(true);
        collision.setAccessible(true);
        occlusion.setAccessible(true);
        int compared = 0;
        for (final BlockState state : Block.BLOCK_STATE_REGISTRY) {
            if (state.canOcclude()) {
                final VoxelShape made = (VoxelShape) occlusion.invoke(state.getBlock(), state);
                assertEquals(made.toAabbs(), state.getOcclusionShape().toAabbs(), () -> "occlusion of " + state);
            }
            if (state.getBlock().hasDynamicShape()) {
                continue;
            }
            final VoxelShape made = (VoxelShape) collision.invoke(state.getBlock(), state, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty());
            final VoxelShape held = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            assertEquals(made.toAabbs(), held.toAabbs(), () -> "collision of " + state);
            for (final Direction direction : Direction.values()) {
                // Empty shapes and full blocks are their own faces
                if (!made.isEmpty() && made != Shapes.block()) {
                    final VoxelShape face = (VoxelShape) calculateFace.invoke(made, direction);
                    assertEquals(face.toAabbs(), held.getFaceShape(direction).toAabbs(), () -> direction + " face of " + state);
                }
            }
            compared++;
        }
        assertTrue(compared > 20_000, "compared only " + compared);
    }

    @Test
    void blocksOfTheSameFormShareOneShape() {
        final VoxelShape oak = Blocks.OAK_STAIRS.defaultBlockState().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        final VoxelShape stone = Blocks.STONE_STAIRS.defaultBlockState().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        assertSame(oak, stone);
        assertSame(oak.getFaceShape(Direction.DOWN), stone.getFaceShape(Direction.DOWN));
    }

    @Test
    void shapesThatDifferOnlyInPlaceStayApart() {
        final VoxelShape low = Shapes.or(Shapes.box(0, 0, 0, 0.3, 0.3, 0.3), Shapes.box(0.5, 0.5, 0.5, 0.7, 0.7, 0.7));
        final VoxelShape moved = low.move(0, 0.25, 0);
        assertNotSame(SharedShapes.of(low), SharedShapes.of(moved));
        assertEquals(moved.toAabbs(), SharedShapes.of(moved).toAabbs());
    }
}
