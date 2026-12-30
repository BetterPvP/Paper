package io.papermc.paper.util;

import ca.spottedleaf.moonrise.patches.collisions.shape.CachedShapeData;
import ca.spottedleaf.moonrise.patches.collisions.shape.CollisionVoxelShape;
import com.google.common.collect.MapMaker;
import java.util.Arrays;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NullMarked;

/**
 * Keeps one copy of each shape block states and their faces use, since thousands of them have equal ones. Shapes that
 * nothing holds anymore are let go, because entities and moving blocks make shapes while the server runs.
 */
@NullMarked
public final class SharedShapes {

    private static final ConcurrentMap<Key, VoxelShape> SHAPES = new MapMaker().weakValues().makeMap();

    private SharedShapes() {
    }

    public static VoxelShape of(final VoxelShape shape) {
        if (shape.getClass() != ArrayVoxelShape.class) {
            return shape;
        }
        final CollisionVoxelShape parts = (CollisionVoxelShape) shape;
        final double[][] coordinates = {
            parts.moonrise$rootCoordinatesX(), parts.moonrise$rootCoordinatesY(), parts.moonrise$rootCoordinatesZ(),
            {parts.moonrise$offsetX(), parts.moonrise$offsetY(), parts.moonrise$offsetZ()}
        };
        final VoxelShape known = SHAPES.putIfAbsent(new Key(parts.moonrise$getCachedVoxelData(), coordinates), shape);
        return known == null ? shape : known;
    }

    private record Key(CachedShapeData voxels, double[][] coordinates) {

        @Override
        public boolean equals(final Object other) {
            return other instanceof final Key key
                && this.voxels.sizeX() == key.voxels.sizeX()
                && this.voxels.sizeY() == key.voxels.sizeY()
                && this.voxels.sizeZ() == key.voxels.sizeZ()
                && Arrays.equals(this.voxels.voxelSet(), key.voxels.voxelSet())
                && Arrays.deepEquals(this.coordinates, key.coordinates);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(this.voxels.voxelSet()) * 31 + Arrays.deepHashCode(this.coordinates);
        }
    }
}
