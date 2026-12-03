package dev.caecorthus.sparkdlc.role.neutral.ferryman;

import dev.doctor4t.wathe.block.SmallDoorBlock;
import dev.doctor4t.wathe.block.TrainDoorBlock;
import dev.doctor4t.wathe.cca.WorldBlackoutComponent;
import dev.doctor4t.wathe.index.WatheProperties;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

final class FerrymanCarriageLights {
    private static final int OUTAGE_TICKS = 60;
    private static final int HORIZONTAL_LIMIT = 40;
    private static final int VERTICAL_LIMIT = 7;
    private static final int SEARCH_LIMIT = 8_192;
    private static final Map<ServerWorld, Outage> OUTAGES = new HashMap<>();

    private record Outage(long until, Map<BlockPos, BlockState> lights) {}

    private FerrymanCarriageLights() {}

    static void start(ServerWorld world, BlockPos origin) {
        if (OUTAGES.containsKey(world) || WorldBlackoutComponent.KEY.get(world).isBlackoutActive()) return;
        Map<BlockPos, BlockState> lights = findCarriageLights(world, origin);
        if (lights.isEmpty()) return;
        lights.forEach((pos, state) -> world.setBlockState(pos, switchedOff(state), Block.NOTIFY_ALL));
        OUTAGES.put(world, new Outage(world.getTime() + OUTAGE_TICKS, lights));
    }

    // Wathe has no live carriage-region registry. Walk the covered interior, stopping at train doors.
    // Wathe 没有运行时车厢区域登记。沿有屋顶的内部空间查找，遇到车厢门停止。
    private static Map<BlockPos, BlockState> findCarriageLights(ServerWorld world, BlockPos origin) {
        Map<BlockPos, BlockState> lights = new HashMap<>();
        if (!hasCeiling(world, origin)) return lights;
        var queued = new ArrayDeque<BlockPos>();
        Set<BlockPos> seen = new HashSet<>();
        queued.add(origin);
        seen.add(origin);
        while (!queued.isEmpty() && seen.size() < SEARCH_LIMIT) {
            BlockPos pos = queued.removeFirst();
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.offset(direction);
                if (Math.abs(next.getX() - origin.getX()) > HORIZONTAL_LIMIT
                        || Math.abs(next.getZ() - origin.getZ()) > HORIZONTAL_LIMIT
                        || Math.abs(next.getY() - origin.getY()) > VERTICAL_LIMIT
                        || !seen.add(next) || !world.isChunkLoaded(next)) continue;
                BlockState state = world.getBlockState(next);
                if (state.contains(WatheProperties.ACTIVE) && state.contains(Properties.LIT) && state.get(Properties.LIT)) {
                    lights.put(next, state);
                }
                if (state.getBlock() instanceof TrainDoorBlock || !hasCeiling(world, next)) continue;
                if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof SmallDoorBlock
                        || state.getCollisionShape(world, next).isEmpty()) {
                    queued.addLast(next);
                }
            }
        }
        return lights;
    }

    private static boolean hasCeiling(ServerWorld world, BlockPos pos) {
        for (int height = 1; height <= VERTICAL_LIMIT; height++) {
            BlockPos above = pos.up(height);
            BlockState roof = world.getBlockState(above);
            if (Block.isShapeFullCube(roof.getCollisionShape(world, above))) return true;
        }
        return false;
    }

    private static BlockState switchedOff(BlockState state) {
        return state.with(Properties.LIT, false).with(WatheProperties.ACTIVE, false);
    }

    static void tick(ServerWorld world) {
        Outage outage = OUTAGES.get(world);
        if (outage != null && world.getTime() >= outage.until()
                && !WorldBlackoutComponent.KEY.get(world).isBlackoutActive()) end(world);
    }

    static void end(ServerWorld world) {
        Outage outage = OUTAGES.remove(world);
        if (outage == null) return;
        outage.lights().forEach((pos, original) -> {
            // Restore only our change. A concurrent map edit or lamp replacement stays as it is.
            // 只还原我们的改动，保留同时发生的地图或灯具变更。
            BlockState current = world.getBlockState(pos);
            BlockState dark = switchedOff(original);
            if (current == dark || current == dark.with(WatheProperties.ACTIVE, true)) {
                world.setBlockState(pos, original, Block.NOTIFY_ALL);
            }
        });
    }
}
