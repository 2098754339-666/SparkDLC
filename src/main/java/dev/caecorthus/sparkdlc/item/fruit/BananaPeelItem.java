package dev.caecorthus.sparkdlc.item.fruit;

import dev.caecorthus.sparkdlc.SparkDlcEntities;
import dev.caecorthus.sparkdlc.entity.BananaPeelEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/**
 * Drops a peel onto the ground as an entity. Uses {@code use} (not {@code useOnBlock}) with its own raycast, the way
 * the hunter's trap does: in a round you often look straight down at the floor, and a missing block hit would make
 * {@code useOnBlock} never fire. 把果皮作为实体放到地上。用 {@code use}（不是 {@code useOnBlock}）自己做射线，和猎人
 * 捕兽夹同一做法：局内常常低头看地板，方块命中失败会导致 useOnBlock 根本不触发。
 */
public class BananaPeelItem extends Item {

    private static final double MAX_SURFACE_SEARCH_DEPTH = 2.0D;

    public BananaPeelItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        BlockHitResult hit = Item.raycast(world, user, RaycastContext.FluidHandling.NONE);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return TypedActionResult.pass(stack);
        }
        Placement placement = findPlacement(world, hit.getPos());
        if (placement == null) {
            return TypedActionResult.pass(stack);
        }
        // One peel per spot: peels snap to the block centre, so without this any number of them could be stacked into
        // one place. Checked on both sides (the client tracks peels too), so a refused drop does not swing the hand.
        // 每个位置只放一张果皮：果皮会吸附到方块中心，不加限制就能在同一处叠放任意多张。两端都检查（客户端同样跟踪果皮），
        // 因此被拒绝的放置不会挥手。
        if (isOccupied(world, placement.spawn())) {
            return TypedActionResult.pass(stack);
        }
        if (world.isClient) {
            return TypedActionResult.success(stack, true);
        }
        if (!(world instanceof ServerWorld serverWorld)) {
            return TypedActionResult.pass(stack);
        }
        BananaPeelEntity peel = SparkDlcEntities.bananaPeel().create(serverWorld);
        if (peel == null) {
            return TypedActionResult.pass(stack);
        }
        peel.refreshPositionAndAngles(placement.spawn().x, placement.spawn().y, placement.spawn().z, 0.0F, 0.0F);
        serverWorld.spawnEntity(peel);
        serverWorld.playSound(null, placement.support(), SoundEvents.BLOCK_GRASS_PLACE, SoundCategory.PLAYERS,
                0.8F, 1.2F);
        stack.decrementUnlessCreative(1, user);
        return TypedActionResult.success(stack, false);
    }

    /** Whether a peel already lies where this one would go. / 这张果皮要放的位置是否已有果皮。 */
    private static boolean isOccupied(World world, Vec3d spawn) {
        Box box = SparkDlcEntities.bananaPeel().getDimensions().getBoxAt(spawn.x, spawn.y, spawn.z);
        return !world.getEntitiesByClass(BananaPeelEntity.class, box, peel -> !peel.isRemoved()).isEmpty();
    }

    /**
     * Same search as HunterTrapItem#findPlacement: scan down for the nearest solid top under the cursor that has room
     * for the entity. The one difference is the spawn height, a hair above the surface instead of on it.
     * 与 HunterTrapItem#findPlacement 相同的找面逻辑：向下扫描光标下方最近且容得下实体的实心顶面。唯一的差别是生成高度：
     * 略高于表面，而不是贴在表面上。
     */
    private static Placement findPlacement(World world, Vec3d hitPos) {
        int minBlockY = MathHelper.floor(hitPos.y - MAX_SURFACE_SEARCH_DEPTH);
        int maxBlockY = MathHelper.floor(hitPos.y);
        double bestTopY = Double.NEGATIVE_INFINITY;
        BlockPos bestSupport = null;
        for (int y = maxBlockY; y >= minBlockY; y--) {
            BlockPos support = BlockPos.ofFloored(hitPos.x, y, hitPos.z);
            VoxelShape shape = world.getBlockState(support).getCollisionShape(world, support);
            if (shape.isEmpty()) {
                continue;
            }
            double topY = support.getY() + shape.getMax(Direction.Axis.Y);
            if (topY <= bestTopY || hitPos.y < topY - 1.0E-4D) {
                continue;
            }
            Vec3d spawn = new Vec3d(support.getX() + 0.5D, topY + 0.01D, support.getZ() + 0.5D);
            Box box = SparkDlcEntities.bananaPeel().getDimensions().getBoxAt(spawn.x, spawn.y, spawn.z);
            if (!world.isSpaceEmpty(null, box)) {
                continue;
            }
            bestTopY = topY;
            bestSupport = support.toImmutable();
        }
        return bestSupport == null ? null
                : new Placement(bestSupport, new Vec3d(bestSupport.getX() + 0.5D, bestTopY + 0.01D,
                        bestSupport.getZ() + 0.5D));
    }

    private record Placement(BlockPos support, Vec3d spawn) {
    }
}
