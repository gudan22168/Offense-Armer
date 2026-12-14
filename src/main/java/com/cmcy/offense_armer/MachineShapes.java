package com.cmcy.offense_armer;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 以少量包围盒匹配主要台阶和高度，避免每次碰撞遍历管线和装饰面。 */
final class MachineShapes {
    private MachineShapes() {}

    private static final VoxelShape[] TANKS = new VoxelShape[6];
    private static final VoxelShape[] CABINET = new VoxelShape[6];
    private static final VoxelShape[][] PLANT = new VoxelShape[4][2];

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            int i = facing.ordinal();
            CABINET[i] = rotate(Shapes.or(
                    Block.box(0, 0, 0.5, 15.5, 3, 15.5),
                    Block.box(0, 3, 0.5, 15.5, 15, 15.5),
                    Block.box(1, 15, 0.5, 15, 16, 15)), facing);
            TANKS[i] = rotate(Shapes.or(
                    Block.box(0.5, 0, 0.5, 16, 3, 15.5),
                    Block.box(0.5, 3, 11, 16, 12, 15.5),
                    Block.box(1.5, 3, 3.5, 16, 12, 10.5),
                    Block.box(2, 12, 4, 15.5, 13.5, 10),
                    Block.box(3.5, 13.5, 5.5, 16, 16, 8.5),
                    Block.box(4, 3, 0.5, 16, 5.5, 3.5)), facing);
        }
        VoxelShape nw = Shapes.or(
                Block.box(0.5, 0, 0.5, 16, 5, 16),
                Block.box(0.5, 5, 0.5, 9, 12.5, 9),
                Block.box(9, 5, 0.5, 16, 9, 7),
                Block.box(0.5, 5, 9, 7, 9, 16),
                Block.box(7, 5, 7, 16, 6.5, 16),
                Block.box(8, 6.5, 10, 11, 12.5, 16),
                Block.box(10, 6.5, 8, 16, 12.5, 11),
                Block.box(10, 6.5, 10, 13, 12.5, 13));
        var installed = Shapes.or(nw, Block.box(12, 6.5, 12, 16, 16, 16));
        for (var part : GeothermalPlantBlock.Part.values()) {
            Direction rotation = switch (part) {
                case NW -> Direction.NORTH;
                case NE -> Direction.EAST;
                case SE -> Direction.SOUTH;
                case SW -> Direction.WEST;
            };
            PLANT[part.ordinal()][0] = rotate(nw, rotation);
            PLANT[part.ordinal()][1] = rotate(installed, rotation);
        }
    }

    private static VoxelShape rotate(VoxelShape shape, Direction facing) {
        for (Direction d = Direction.NORTH; d != facing; d = d.getClockWise()) {
            var rotated = Shapes.empty();
            for (var box : shape.toAabbs()) {
                rotated = Shapes.or(rotated, Shapes.box(1 - box.maxZ, box.minY, box.minX,
                        1 - box.minZ, box.maxY, box.maxX));
            }
            shape = rotated;
        }
        return shape;
    }

    static VoxelShape generator(NitrogenGeneratorBlock.Part part, Direction facing) {
        return (part == NitrogenGeneratorBlock.Part.RIGHT ? CABINET : TANKS)[facing.ordinal()];
    }

    static VoxelShape plant(GeothermalPlantBlock.Part part, boolean rod) {
        return PLANT[part.ordinal()][rod ? 1 : 0];
    }
}
