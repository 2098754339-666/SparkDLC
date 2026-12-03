package dev.caecorthus.sparkdlc.trait.killer.combat;

import dev.caecorthus.sparkdlc.trait.api.SparkTraitsApi;
import net.minecraft.item.Item;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Item cooldown modifiers registered through {@code SparkTraitsApi.registerItemCooldownModifier}, applied by
 * {@code ExactItemCooldownMixin} to ordinary server cooldown writes only: after the HEAD modifiers (NoellesRoles'
 * Stimulation among them), before the forced melee floor; never to exact writes, and never when an
 * {@link ItemCooldownWaivers item cooldown waiver} holds (the waiver zeroes the write first). Modifiers chain in
 * registration order. A role feature registers its own modifier; the trait feature names no role here.
 * 通过 {@code SparkTraitsApi.registerItemCooldownModifier} 登记的物品冷却修正，由 {@code ExactItemCooldownMixin} 只作用于
 * 服务端的普通冷却写入：位于 HEAD 修正（含 NoellesRoles 的兴奋）之后、强制近战冷却下限之前；从不作用于精确写入，
 * 物品冷却豁免成立时也不作用（豁免先把写入清零）。各修正按登记顺序串联。由职业功能登记自己的修正；天赋功能在此不点名任何职业。
 */
public final class ItemCooldownModifiers {
    private static final CopyOnWriteArrayList<SparkTraitsApi.ItemCooldownModifier> MODIFIERS = new CopyOnWriteArrayList<>();

    private ItemCooldownModifiers() {
    }

    public static void register(SparkTraitsApi.ItemCooldownModifier modifier) {
        MODIFIERS.addIfAbsent(Objects.requireNonNull(modifier));
    }

    /** The ordinary write's duration after every modifier; unchanged for a null player or item.
     *  经过全部修正后的普通写入时长；玩家或物品为空时不变。 */
    public static int apply(ServerPlayerEntity player, Item item, int ticks) {
        if (player == null || item == null) return ticks;
        for (SparkTraitsApi.ItemCooldownModifier modifier : MODIFIERS) {
            ticks = modifier.modify(player, item, ticks);
        }
        return ticks;
    }
}
