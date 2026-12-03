package dev.caecorthus.sparkdlc.role.neutral.ferryman;

import dev.doctor4t.wathe.index.WatheBlocks;
import dev.doctor4t.wathe.index.WatheProperties;
import java.util.LinkedHashMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.state.property.Properties;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;

public final class FerrymanCarriageGameTest implements FabricGameTest {
    @GameTest(templateName = EMPTY_STRUCTURE)
    public void blackoutRestoresOnlyLightsInTheCurrentInterior(TestContext test) {
        var world = test.getWorld();
        var origin = test.getAbsolutePos(new BlockPos(1, 32, 1));
        var saved = new LinkedHashMap<BlockPos, BlockState>();
        long start = world.getTime();
        try {
            for (var cell : BlockPos.iterate(origin.add(-1, -1, -1), origin.add(3, 2, 1))) {
                BlockPos pos = cell.toImmutable();
                saved.put(pos, world.getBlockState(pos));
                boolean wall = pos.getX() != origin.getX() && pos.getX() != origin.getX() + 2;
                boolean interior = !wall && pos.getZ() == origin.getZ()
                        && pos.getY() >= origin.getY() && pos.getY() < origin.getY() + 2;
                world.setBlockState(pos, (interior ? Blocks.AIR : Blocks.STONE).getDefaultState(), Block.NOTIFY_LISTENERS);
            }
            var here = origin.up();
            var nextCarriage = here.east(2);
            var lit = WatheBlocks.WALL_LAMP.getDefaultState().with(Properties.LIT, true)
                    .with(WatheProperties.ACTIVE, true);
            world.setBlockState(here, lit, Block.NOTIFY_LISTENERS);
            world.setBlockState(nextCarriage, lit, Block.NOTIFY_LISTENERS);
            FerrymanCarriageLights.start(world, origin);
            test.assertFalse(world.getBlockState(here).get(Properties.LIT), "current carriage lamp goes out");
            test.assertTrue(world.getBlockState(nextCarriage).get(Properties.LIT), "adjacent carriage stays lit");

            world.getServer().getSaveProperties().getMainWorldProperties().setTime(start + 59);
            FerrymanCarriageLights.tick(world);
            test.assertFalse(world.getBlockState(here).get(Properties.LIT), "lamp stays off before three seconds");
            world.getServer().getSaveProperties().getMainWorldProperties().setTime(start + 60);
            FerrymanCarriageLights.tick(world);
            test.assertEquals(lit, world.getBlockState(here), "lamp's original state is restored");
        } finally {
            FerrymanCarriageLights.end(world);
            world.getServer().getSaveProperties().getMainWorldProperties().setTime(start);
            saved.forEach((pos, state) -> world.setBlockState(pos, state, Block.NOTIFY_LISTENERS));
        }
        test.complete();
    }
}
