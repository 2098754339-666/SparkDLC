package dev.caecorthus.sparkdlc.entity;

import dev.caecorthus.sparkdlc.role.civilian.fruitvendor.BananaPeelService;
import dev.caecorthus.sparkdlc.role.civilian.fruitvendor.FruitVendorRules;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;

import java.util.List;

/**
 * A peel lying on the floor, as an entity rather than a block (owner 2026-11-28: 「类似便签那种实体触发的」). It has no
 * collision of its own; once armed, every tick it looks for a player whose box overlaps it, and the first one who can
 * slip ({@link BananaPeelService#canSlip}) does. It is never saved (the entity type disables saving), so it keeps no
 * NBT and a peel does not come back with its chunk or after a restart.
 * 躺在地上的果皮，做成实体而不是方块（所有者 2026-11-28：「类似便签那种实体触发的」）。它自身没有碰撞；生效之后每刻寻找
 * 碰撞箱与它重叠的玩家，第一个可被滑倒（{@link BananaPeelService#canSlip}）的人滑倒。它从不存盘（实体类型禁用了保存），
 * 因此不带 NBT，果皮不会随区块重新加载或在重启后回来。
 */
public class BananaPeelEntity extends Entity {

    /** Cleaned up after five minutes so old peels do not pile up forever. / 五分钟后清理，避免旧果皮无限堆积。 */
    public static final int LIFETIME_TICKS = 5 * 60 * 20;

    public BananaPeelEntity(EntityType<? extends BananaPeelEntity> type, World world) {
        super(type, world);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.getWorld().isClient()) {
            return;
        }
        if (this.age > LIFETIME_TICKS) {
            this.discard();
            return;
        }
        // Arming delay, the Hunter trap's idea: a fresh peel catches nobody, the player who dropped it at their own feet
        // included. The entity's age is the timer: it starts at zero on every spawn and the peel is never reloaded.
        // 生效延迟，与猎人捕兽夹同一思路：刚放下的果皮不会滑倒任何人，包括把它放在自己脚下的人。直接用实体的 age 计时：
        // 每次生成都从零开始，而果皮从不重新加载。
        if (this.age < FruitVendorRules.PEEL_ARM_TICKS) {
            return;
        }
        if (!(this.getWorld() instanceof ServerWorld world)) {
            return;
        }
        List<ServerPlayerEntity> touching = world.getEntitiesByClass(ServerPlayerEntity.class,
                this.getBoundingBox().expand(0.05D), BananaPeelService::canSlip);
        for (ServerPlayerEntity player : touching) {
            if (BananaPeelService.slip(player, world.getRandom())) {
                this.discard();
                return;
            }
        }
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
    }

    /** Nothing to collide with: the peel is a decal, the slip is decided in {@link #tick}. / 没有碰撞：果皮是贴地图层，滑倒判定在 tick 里。 */
    @Override
    public boolean isCollidable() {
        return false;
    }
}
