package dev.caecorthus.sparkdlc.trait.killer.combat;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;

import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;

/**
 * Item cooldown waivers registered through {@code SparkTraitsApi.registerItemCooldownWaiver}. While any waiver holds for
 * a player and an item, every server cooldown write for that item lands as zero (exact writes included), a forced melee
 * floor neither applies nor survives a {@code remove}, and the forced melee lock reads 0 on both sides. A role feature
 * registers its own waiver; the trait feature names no role here.
 * 通过 {@code SparkTraitsApi.registerItemCooldownWaiver} 登记的物品冷却豁免。只要任一豁免对某玩家与某物品成立，该物品
 * 的每次服务端冷却写入都按 0 落地（含精确写入），强制近战冷却下限既不生效、也不会在 {@code remove} 时保留，两端读取的
 * 强制近战锁均为 0。由职业功能登记自己的豁免；天赋功能在此不点名任何职业。
 */
public final class ItemCooldownWaivers {
    private static final CopyOnWriteArrayList<BiPredicate<PlayerEntity, Item>> WAIVERS = new CopyOnWriteArrayList<>();

    private ItemCooldownWaivers() {
    }

    public static void register(BiPredicate<PlayerEntity, Item> waiver) {
        WAIVERS.addIfAbsent(Objects.requireNonNull(waiver));
    }

    /** Whether a registered waiver holds; null-safe (a null player or item is never waived). Both sides.
     *  是否有已登记的豁免成立；支持空值（玩家或物品为空时从不豁免）。两端可用。 */
    public static boolean waives(PlayerEntity player, Item item) {
        if (player == null || item == null) return false;
        for (BiPredicate<PlayerEntity, Item> waiver : WAIVERS) {
            if (waiver.test(player, item)) return true;
        }
        return false;
    }
}
